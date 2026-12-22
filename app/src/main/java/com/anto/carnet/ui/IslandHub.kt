package com.anto.carnet.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anto.carnet.*
import kotlinx.coroutines.delay

/*
 * L'univers de l'île : tirer vers le bas fait couler une goutte, au-delà du seuil un panneau se détache
 * de l'île en liquide (les formes fusionnent comme du mercure), avec un clavier compact intégré
 * ou la liste des tâches du jour. Valider fait se refermer le panneau dans l'île, qui repart en vert.
 */

val IslandGreen = Color(0xFF30D158)

/** Lignes en plus dans le champ de saisie : l'île grandit d'autant. */
object Hub { var extraLines by mutableIntStateOf(0) }
private val Gray = Color(0xFF8E8E93)

/*
 * Verre liquide, même recette que le menu d'Argent : bord bombé au profil squircle
 * (pente (1-(1-x)^4)^-0.75 * (1-x)^3), la lumière est déviée au ras du bord,
 * dispersion rouge / vert / bleu, léger grossissement au centre. Ici c'est un shader AGSL
 * appliqué au fond du mode veille (Android 13+), la zone suit l'île en temps réel.
 */
data class LensSpec(val rect: androidx.compose.ui.geometry.Rect, val rad: Float, val bz: Float, val sc: Float, val frost: Float, val tint: Float, val sweep: Float = 0f)

object Lens { var spec by mutableStateOf<LensSpec?>(null); var ok = true }

// Bord : réfraction nette, saturée, avec dispersion. Intérieur : verre dépoli (flou) teinté sombre pour rester lisible.
// Liseré spéculaire éclairé d'en haut à gauche, contre-reflet plus faible en bas à droite, comme chez Apple.
private const val LENS_SRC = """
uniform shader content;
uniform float4 rect;
uniform float rad;
uniform float bz;
uniform float sc;
uniform float frost;
uniform float tint;
uniform float sweep;
float sdf(float2 p, float2 c, float2 hs, float r) { float2 q = abs(p - c) - hs + r; return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r; }
half3 sat(half3 c, half s) { half l = dot(c, half3(0.299, 0.587, 0.114)); return mix(half3(l), c, s); }
half4 main(float2 p) {
    float2 c = (rect.xy + rect.zw) * 0.5; float2 hs = (rect.zw - rect.xy) * 0.5;
    float d = sdf(p, c, hs, rad);
    half4 outside = content.eval(p);
    if (d > 1.0) return outside;
    float2 n = normalize(float2(sdf(p + float2(1.0, 0.0), c, hs, rad) - sdf(p - float2(1.0, 0.0), c, hs, rad),
                                sdf(p + float2(0.0, 1.0), c, hs, rad) - sdf(p - float2(0.0, 1.0), c, hs, rad)) + 0.00001);
    float x = clamp(-d / bz, 0.04, 1.0);
    float sl = x >= 1.0 ? 0.0 : pow(1.0 - pow(1.0 - x, 4.0), -0.75) * pow(1.0 - x, 3.0);
    float2 off = n * sl * sc;
    half3 refr = half3(content.eval(p + off).r, content.eval(p + off * 0.92).g, content.eval(p + off * 0.84).b);
    // dépoli : 12 échantillons sur deux couronnes (sauté pour les grands panneaux presque opaques)
    half3 acc = content.eval(p + off * 0.5).rgb;
    for (int i = 0; i < 6; i++) {
        if (frost < 0.5) break;
        float a = float(i) * 1.0472;
        float2 v = float2(cos(a), sin(a));
        acc += content.eval(p + off * 0.5 + v * frost * 0.5).rgb;
        acc += content.eval(p + off * 0.5 + float2(v.y, -v.x) * frost).rgb;
    }
    half3 blur = frost < 0.5 ? acc : acc / 13.0;
    float edge = 1.0 - smoothstep(0.0, 1.0, clamp(-d / bz, 0.0, 1.0));
    half3 col = mix(blur, sat(refr, 1.35), edge * 0.85);
    col = mix(col, half3(0.035, 0.035, 0.045), tint * (1.0 - 0.6 * edge));
    float rimW = 1.0 - smoothstep(0.0, 2.6, -d);
    float lit = max(dot(n, normalize(float2(-0.8, -1.0))), 0.0);
    float back = max(dot(n, normalize(float2(0.8, 1.0))), 0.0);
    col += half3(rimW * (0.62 * lit + 0.10) + rimW * 0.22 * back + edge * edge * 0.10 * lit);
    // reflet qui balaie le verre à l'ouverture
    if (sweep > 0.001 && sweep < 0.999) {
        float2 dir = normalize(float2(1.0, 0.55));
        float proj = dot(p - rect.xy, dir) / dot(rect.zw - rect.xy, dir);
        float band = exp(-pow((proj - (sweep * 1.4 - 0.2)) * 6.0, 2.0));
        col += half3(band * (rimW * 0.9 + edge * 0.22 + 0.05));
    }
    // léger ombrage intérieur sous le bord du haut, pour l'épaisseur
    col *= 1.0 - 0.18 * (1.0 - smoothstep(0.0, bz * 1.6, -d)) * max(-n.y, 0.0);
    return mix(outside, half4(col, 1.0), clamp(1.0 - d, 0.0, 1.0));
}
"""

@RequiresApi(33)
private class LensFx {
    val sh = android.graphics.RuntimeShader(LENS_SRC)
    fun effect(s: LensSpec): RenderEffect {
        sh.setFloatUniform("rect", s.rect.left, s.rect.top, s.rect.right, s.rect.bottom)
        sh.setFloatUniform("rad", s.rad); sh.setFloatUniform("bz", s.bz); sh.setFloatUniform("sc", s.sc)
        sh.setFloatUniform("frost", s.frost); sh.setFloatUniform("tint", s.tint); sh.setFloatUniform("sweep", s.sweep)
        return android.graphics.RenderEffect.createRuntimeShaderEffect(sh, "content").asComposeRenderEffect()
    }
}

fun glassSupported() = Build.VERSION.SDK_INT >= 33 && Lens.ok

/** À poser sur le fond qu'on voit à travers l'île (jamais sur l'île elle-même). */
fun Modifier.lensBackdrop(spec: () -> LensSpec? = { Lens.spec }): Modifier = if (Build.VERSION.SDK_INT < 33) this else composed {
    val fx = remember { runCatching { LensFx() }.onFailure { Lens.ok = false }.getOrNull() }
    graphicsLayer { val s = spec(); renderEffect = if (s != null && fx != null) runCatching { fx.effect(s) }.getOrNull() else null }
}

/** Entrée échelonnée : chaque bloc arrive l'un après l'autre (fondu, montée, léger zoom). */
@Composable
fun Modifier.reveal(i: Int, base: Long = 140L): Modifier {
    var on by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(base + i * 45L); on = true }
    val a by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.78f, stiffness = 240f), label = "rv")
    return this.graphicsLayer { alpha = a.coerceIn(0f, 1f); translationY = (1f - a) * 26f; val k = 0.965f + 0.035f * a; scaleX = k; scaleY = k }
}

/** Le contenu sort du flou en arrivant. */
@Composable
fun BlurIn(content: @Composable BoxScope.() -> Unit) {
    var on by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(60); on = true }
    val r by animateDpAsState(if (on) 0.dp else 14.dp, tween(420, easing = FastOutSlowInEasing), label = "bl")
    Box(Modifier.fillMaxSize().then(if (r > 0.3.dp) Modifier.blur(r) else Modifier), content = content)
}

// ——— Clavier compact ———

private val LETTERS = listOf("azertyuiop", "qsdfghjklm")
private val SYMBOLS = listOf("1234567890", "-/:;()€&@#")

@Composable
private fun Key(label: String, modifier: Modifier, bg: Color = Color.White.copy(alpha = 0.13f), fg: Color = Color.White, size: Int = 17, onLong: (() -> Unit)? = null, onKey: () -> Unit) {
    val view = LocalView.current
    var down by remember { mutableStateOf(false) }
    // toujours l'action la plus récente (sinon la touche garde le texte du moment où elle a été créée)
    val tap by rememberUpdatedState(onKey)
    val long by rememberUpdatedState(onLong)
    val sc by animateFloatAsState(if (down) 1.12f else 1f, spring(dampingRatio = 0.5f, stiffness = 900f), label = "k")
    val col by animateColorAsState(if (down) Color.White.copy(alpha = 0.32f) else bg, tween(if (down) 0 else 180), label = "kc")
    Box(modifier.height(36.dp).graphicsLayer { scaleX = sc; scaleY = sc }.clip(RoundedCornerShape(10.dp)).background(col)
        .pointerInput(label) {
            detectTapGestures(
                onPress = { down = true; view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); tryAwaitRelease(); down = false },
                onLongPress = { long?.invoke() },
                onTap = { tap() },
            )
        }, contentAlignment = Alignment.Center) {
        T(label, size.sp, fg, FontWeight(500), maxLines = 1)
    }
}

/** AZERTY ramassé : quatre rangées, touches de 36 dp, accents français et symboles du langage rapide (« ! », « # », « h »). */
@Composable
fun MiniKeyboard(text: String, onText: (String) -> Unit, modifier: Modifier = Modifier) {
    var shift by remember { mutableStateOf(false) }
    var sym by remember { mutableStateOf(false) }
    val autoCap = text.isEmpty()
    fun type(s: String) { val up = (shift || autoCap) && !sym; onText(text + if (up) s.uppercase() else s); shift = false }
    fun back() { if (text.isNotEmpty()) onText(text.dropLast(1)) }
    fun backWord() { onText(text.trimEnd().let { it.substring(0, (it.lastIndexOf(' ') + 1).coerceAtLeast(0)) }) }
    val gap = 5.dp
    Column(modifier, verticalArrangement = Arrangement.spacedBy(gap)) {
        val rows = if (sym) SYMBOLS else LETTERS
        rows.forEach { r ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                r.forEach { ch -> val c = ch.toString(); Key(if ((shift || autoCap) && !sym) c.uppercase() else c, Modifier.weight(1f)) { type(c) } }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            if (sym) {
                listOf("!", "?", ",", "'", "%", "+", "=", "h").forEach { c -> Key(c, Modifier.weight(1f)) { type(c) } }
            } else {
                Key("⇧", Modifier.weight(1.3f), if (shift) Color.White else Color.White.copy(alpha = 0.22f), if (shift) Color.Black else Color.White) { shift = !shift }
                "wxcvbn".forEach { ch -> val c = ch.toString(); Key(if (shift || autoCap) c.uppercase() else c, Modifier.weight(1f)) { type(c) } }
                Key("'", Modifier.weight(1f)) { type("'") }
            }
            Key("⌫", Modifier.weight(1.3f), Color.White.copy(alpha = 0.22f), onLong = { backWord() }) { back() }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            Key(if (sym) "ABC" else "123", Modifier.weight(1.4f), Color.White.copy(alpha = 0.22f), size = 13) { sym = !sym }
            if (!sym) { Key("é", Modifier.weight(1f)) { type("é") }; Key("è", Modifier.weight(1f)) { type("è") } }
            else { Key("#", Modifier.weight(1f)) { type("#") }; Key(":", Modifier.weight(1f)) { type(":") } }
            Key("espace", Modifier.weight(4f), size = 13) { if (text.isNotEmpty() && !text.endsWith(" ")) onText("$text ") }
            if (!sym) { Key("à", Modifier.weight(1f)) { type("à") }; Key("ç", Modifier.weight(1f)) { type("ç") } }
            else { Key(".", Modifier.weight(1f)) { type(".") }; Key("!", Modifier.weight(1f)) { type("!") } }
        }
    }
}

// ——— Panneau « Nouvelle tâche » ———

@Composable
fun HubCompose(text: String, onText: (String) -> Unit, openCount: Int, onTasks: () -> Unit, onClose: () -> Unit, onSubmit: () -> Unit) {
    val parsed = remember(text) { parseTask(text, Store.state.folders) }
    val ok = parsed.t.isNotBlank()
    val caret = rememberInfiniteTransition(label = "caret")
    val ca by caret.animateFloat(1f, 0f, infiniteRepeatable(tween(530, easing = { if (it < .5f) 0f else 1f }), RepeatMode.Reverse), label = "ca")
    val okScale by animateFloatAsState(if (ok) 1f else 0.86f, spring(dampingRatio = 0.5f, stiffness = 500f), label = "ok")
    val okCol by animateColorAsState(if (ok) IslandGreen else Color.White.copy(alpha = 0.1f), label = "okc")
    Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp)) {
        Row(Modifier.reveal(0), verticalAlignment = Alignment.CenterVertically) {
            T("Nouvelle tâche", 13.sp, Gray, FontWeight(600), maxLines = 1)
            Spacer(Modifier.weight(1f))
            Row(Modifier.height(30.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f)).tap(onTasks).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                T("Voir les tâches", 12.sp, Color.White, FontWeight(600), maxLines = 1)
                if (openCount > 0) { Spacer(Modifier.width(6.dp)); Box(Modifier.size(18.dp).clip(CircleShape).background(C.gold), contentAlignment = Alignment.Center) { T("$openCount", 10.sp, Color.Black, FontWeight(700)) } }
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(30.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f)).tap(onClose), contentAlignment = Alignment.Center) { CloseGlyph(Color.White, 10.dp) }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.reveal(1), verticalAlignment = Alignment.Bottom) {
            // le texte passe à la ligne ; jusqu'à 3 lignes l'île grandit, au-delà ça défile avec un fondu en haut
            var lines by remember { mutableIntStateOf(1) }
            LaunchedEffect(lines) { Hub.extraLines = (lines - 1).coerceIn(0, 2) }
            DisposableEffect(Unit) { onDispose { Hub.extraLines = 0 } }
            val vs = rememberScrollState()
            LaunchedEffect(text, vs.maxValue) { vs.animateScrollTo(vs.maxValue, tween(140)) }
            Box(Modifier.weight(1f).heightIn(min = 46.dp, max = 94.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.08f))
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    if (vs.value > 0) drawRect(Brush.verticalGradient(0f to Color.Transparent, (16.dp.toPx() / size.height) to Color.Black), blendMode = BlendMode.DstIn)
                }, contentAlignment = Alignment.CenterStart) {
                if (text.isEmpty()) Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(2.dp).height(20.dp).graphicsLayer { alpha = ca }.background(C.gold))
                    Spacer(Modifier.width(4.dp))
                    T("exo 18 demain 17h ! #maths", 15.sp, Color.White.copy(alpha = 0.3f), maxLines = 1)
                } else {
                    val caretId = "caret"
                    val inline = mapOf(caretId to androidx.compose.foundation.text.InlineTextContent(
                        androidx.compose.ui.text.Placeholder(3.sp, 20.sp, androidx.compose.ui.text.PlaceholderVerticalAlign.TextCenter)) {
                        Box(Modifier.padding(start = 1.dp).fillMaxSize().graphicsLayer { alpha = ca }.background(C.gold))
                    })
                    androidx.compose.material3.Text(
                        androidx.compose.ui.text.buildAnnotatedString { append(text); appendInlineContent(caretId, "|") },
                        Modifier.verticalScroll(vs, enabled = false).padding(horizontal = 14.dp, vertical = 12.dp),
                        color = Color.White, fontSize = 16.sp, lineHeight = 22.sp, fontFamily = Sans, fontWeight = FontWeight(500),
                        inlineContent = inline, onTextLayout = { lines = it.lineCount },
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Box(Modifier.size(46.dp).graphicsLayer { scaleX = okScale; scaleY = okScale }.clip(CircleShape).background(okCol).tap { if (ok) onSubmit() }, contentAlignment = Alignment.Center) {
                CheckMark(if (ok) Color.Black else Color.White.copy(alpha = 0.35f), 18.dp, 1f)
            }
        }
        Box(Modifier.height(20.dp).padding(start = 4.dp, top = 4.dp)) {
            val hint = if (parsed.hits.isNotEmpty()) parsed.hits.joinToString("  ·  ") else if (ok) "Aujourd’hui · ${Store.state.folders.firstOrNull()?.n ?: ""}" else ""
            T(hint, 11.sp, C.gold, FontWeight(700), maxLines = 1)
        }
        Spacer(Modifier.weight(1f))
        MiniKeyboard(text, onText, Modifier.fillMaxWidth().reveal(2))
    }
}

/** Coche dessinée, progress de 0 à 1 pour l'animer. */
@Composable
fun CheckMark(col: Color, size: Dp, progress: Float, stroke: Dp = 2.4.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width; val h = this.size.height
        val a = Offset(w * .12f, h * .54f); val b = Offset(w * .40f, h * .80f); val c = Offset(w * .90f, h * .22f)
        val l1 = (b - a).getDistance(); val l2 = (c - b).getDistance(); val total = (l1 + l2) * progress.coerceIn(0f, 1f)
        val p = Path().apply {
            moveTo(a.x, a.y)
            if (total <= l1) { val t = total / l1; lineTo(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t) }
            else { lineTo(b.x, b.y); val t = (total - l1) / l2; lineTo(b.x + (c.x - b.x) * t, b.y + (c.y - b.y) * t) }
        }
        drawPath(p, col, style = Stroke(stroke.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

// ——— Panneau « Tâches » ———

@Composable
fun HubTasks(onNew: () -> Unit, onClose: () -> Unit) {
    val s = Store.state
    val day = Store.day(s)
    val tmr = s.tasks.filter { it.due == tomorrow() && !it.d }
    val view = LocalView.current
    val prog by animateFloatAsState(if (day.list.isEmpty()) 0f else day.done.toFloat() / day.list.size, spring(stiffness = 200f), label = "pg")
    Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 14.dp)) {
        Row(Modifier.reveal(0), verticalAlignment = Alignment.CenterVertically) {
            Ring(prog, IslandGreen, 30.dp, 3.5.dp, track = Color.White.copy(alpha = 0.1f))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                T("Aujourd’hui", 15.sp, Color.White, FontWeight(600), maxLines = 1)
                T(if (day.list.isEmpty()) "Rien de prévu" else "${day.done} sur ${day.list.size} faites", 12.sp, Gray, FontWeight(500), maxLines = 1)
            }
            Row(Modifier.height(30.dp).clip(CircleShape).background(C.gold).tap(onNew).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                T("+ Nouvelle", 12.sp, Color.Black, FontWeight(700), maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(30.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.1f)).tap(onClose), contentAlignment = Alignment.Center) { CloseGlyph(Color.White, 10.dp) }
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 14.dp)) {
            if (day.list.isEmpty()) item { T("Tout est libre aujourd’hui.", 14.sp, Color.White.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 16.dp)) }
            itemsIndexed(day.list, key = { _, it -> it.id }) { i, t -> Box(Modifier.reveal(1 + i.coerceAtMost(8))) { HubTaskRow(t) { view.performHapticFeedback(HapticFeedbackConstants.CONFIRM.takeIf { Build.VERSION.SDK_INT >= 30 } ?: HapticFeedbackConstants.LONG_PRESS); Store.toggle(t.id) } } }
            if (tmr.isNotEmpty()) {
                item { T("DEMAIN", 11.sp, Gray, FontWeight(700), modifier = Modifier.padding(top = 14.dp, bottom = 2.dp, start = 2.dp)) }
                items(tmr, key = { "t" + it.id }) { t -> HubTaskRow(t) { view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); Store.toggle(t.id) } }
            }
        }
    }
}

@Composable
private fun HubTaskRow(t: Task, onToggle: () -> Unit) {
    val fc = softC(Store.folder(t.f).c)
    val fill by animateColorAsState(if (t.d) IslandGreen else Color.Transparent, tween(220), label = "f")
    val draw by animateFloatAsState(if (t.d) 1f else 0f, tween(320, delayMillis = 60), label = "d")
    var bounce by remember { mutableStateOf(false) }
    val sc by animateFloatAsState(if (bounce) 1.25f else 1f, spring(dampingRatio = 0.4f, stiffness = 600f), finishedListener = { bounce = false }, label = "b")
    val rowA by animateFloatAsState(if (t.d) 0.45f else 1f, tween(300), label = "a")
    Row(Modifier.fillMaxWidth().height(48.dp).tap { bounce = true; onToggle() }.graphicsLayer { alpha = rowA }, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(24.dp).graphicsLayer { scaleX = sc; scaleY = sc }.clip(CircleShape).background(fill).border(2.dp, if (t.d) IslandGreen else fc, CircleShape), contentAlignment = Alignment.Center) {
            if (draw > 0f) CheckMark(Color.Black, 13.dp, draw, 2.2.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text0(t.t, t.d)
            T(t.f, 11.sp, Gray, FontWeight(500), maxLines = 1)
        }
        val w = if (t.sec() == Sec.LATE && !t.d) "En retard" else t.time
        if (w.isNotBlank()) T(w, 13.sp, if (t.sec() == Sec.LATE && !t.d) Color(0xFFFF6B5E) else Color.White.copy(alpha = 0.7f), FontWeight(600), maxLines = 1)
    }
}

@Composable
private fun Text0(s: String, done: Boolean) = androidx.compose.material3.Text(
    s, color = Color.White, fontSize = 15.sp, fontFamily = Sans, fontWeight = FontWeight(500), maxLines = 1,
    textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
)

// ——— Validation ———

@Composable
fun SuccessContent(title: String) {
    var go by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(120); go = true }
    val p by animateFloatAsState(if (go) 1f else 0f, tween(420, easing = FastOutSlowInEasing), label = "sc")
    val ring by animateFloatAsState(if (go) 1f else 0.6f, spring(dampingRatio = 0.45f, stiffness = 400f), label = "r")
    Row(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(IslandGreen.copy(alpha = 0.22f), Color.Transparent))).padding(start = 10.dp, end = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(32.dp).graphicsLayer { scaleX = ring; scaleY = ring }.clip(CircleShape).background(IslandGreen), contentAlignment = Alignment.Center) { CheckMark(Color.Black, 16.dp, p) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            T("Ajoutée", 12.sp, IslandGreen, FontWeight(700), maxLines = 1)
            T(title, 14.sp, Color.White, FontWeight(600), maxLines = 1)
        }
    }
}


// ——— Tâche à l'heure ———

object TaskAlerts {
    private val fired = HashSet<String>()
    private val snoozed = HashMap<String, Long>()
    private var prefs: android.content.SharedPreferences? = null
    /** Garde en mémoire les échéances déjà signalées, même si l'appli est relancée dans la foulée. */
    fun load(c: android.content.Context) {
        if (prefs != null) return
        prefs = c.applicationContext.getSharedPreferences("alerts", 0).also { fired.addAll(it.getStringSet("fired", emptySet())!!) }
    }
    private fun mark(k: String) { fired.add(k); prefs?.edit()?.putStringSet("fired", fired.filter { today() in it }.toSet())?.apply() }
    fun snooze(id: String, minutes: Int = 10) { snoozed[id] = System.currentTimeMillis() + minutes * 60_000L }
    /** Tâche non faite dont l'heure vient d'arriver (à la minute près, rattrapée sur 2 min), ou dont le report de 10 min est écoulé. */
    fun due(): Task? {
        val now = System.currentTimeMillis()
        val tasks = Store.state.tasks
        snoozed.entries.firstOrNull { it.value <= now }?.let { e ->
            snoozed.remove(e.key); tasks.firstOrNull { it.id == e.key && !it.d }?.let { return it }
        }
        val nowT = java.time.LocalTime.now(); val nm = nowT.hour * 60 + nowT.minute
        for (t in tasks) {
            if (t.d || t.due != today() || t.time.length < 5) continue
            val m = (t.time.substring(0, 2).toIntOrNull() ?: continue) * 60 + (t.time.substring(3, 5).toIntOrNull() ?: continue)
            val key = t.id + t.due + t.time
            if (key in fired) continue
            if (nm - m in 0..2) { mark(key); return t } else if (nm > m) mark(key)
        }
        return null
    }
}

@Composable
fun AlertContent(t: Task, onDone: () -> Unit, onLater: () -> Unit) {
    val f = Store.folder(t.f)
    val tr = rememberInfiniteTransition(label = "al")
    val ring by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(1300, easing = LinearEasing)), label = "ring")
    val swing by tr.animateFloat(-14f, 14f, infiniteRepeatable(tween(260, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "sw")
    var go by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(150); go = true }
    val rise by animateFloatAsState(if (go) 1f else 0f, tween(520, easing = FastOutSlowInEasing), label = "rise")
    Column(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(C.gold.copy(alpha = 0.22f), Color.Transparent))).padding(horizontal = 16.dp, vertical = 12.dp)
        .graphicsLayer { alpha = rise; translationY = (1f - rise) * 14f }, verticalArrangement = Arrangement.SpaceBetween) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(38.dp).graphicsLayer { val k = 0.7f + 0.6f * ring; scaleX = k; scaleY = k; alpha = 1f - ring }.clip(CircleShape).background(C.gold.copy(alpha = 0.55f)))
                Box(Modifier.size(30.dp).clip(CircleShape).background(C.gold), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.Text("🔔", fontSize = 15.sp, modifier = Modifier.graphicsLayer { rotationZ = swing })
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                T("C'EST L'HEURE · ${t.time}", 11.sp, C.gold, FontWeight(700), maxLines = 1)
                T(t.t, 18.sp, Color.White, FontWeight(600), serif = true, maxLines = 2, lineHeight = 21.sp)
                T(f.n, 12.sp, Color.White.copy(alpha = 0.6f), FontWeight(500), maxLines = 1)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).height(34.dp).clip(CircleShape).background(C.gold).tap(onDone), contentAlignment = Alignment.Center) { T("Fait", 14.sp, Color.Black, FontWeight(700)) }
            Box(Modifier.weight(1f).height(34.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).tap(onLater), contentAlignment = Alignment.Center) { T("Dans 10 min", 13.sp, Color.White, FontWeight(600)) }
        }
    }
}
