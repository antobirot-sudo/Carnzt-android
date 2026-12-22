package com.anto.argent

import android.content.Context
import android.graphics.Typeface
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** État partagé entre la page web et l'île native. */
object Isl {
    var camX by mutableFloatStateOf(-1f)   // dp
    var camY by mutableFloatStateOf(18f)
    var camD by mutableFloatStateOf(0f)
    var solde by mutableStateOf("")
    var prog by mutableFloatStateOf(0f)
    var openReq by mutableIntStateOf(0)
    var closeReq by mutableIntStateOf(0)
    var isOpen by mutableStateOf(false)
    var pillReq by mutableIntStateOf(0)
    var pill: Pill? = null
}

/** Mouvement déjà enregistré par la page, à confirmer dans la capsule. */
data class Pill(val type: Char, val cat: Int, val text: String, val old: Float, val new: Float, val priv: Boolean)

data class NCat(val icon: String, val label: String, val color: Color)
private val CATS = mapOf(
    'd' to listOf(NCat("checkroom", "Vêtements", Color(0xFF9CC9EE)), NCat("devices", "High-tech", Color(0xFF6FA6D8)), NCat("bed", "Chambre", Color(0xFF4F86BE)), NCat("sports_soccer", "Loisirs & sport", Color(0xFF84A0BC)), NCat("restaurant", "Nourriture & sorties", Color(0xFF5C93CC)), NCat("school", "Scolaire & divers", Color(0xFF6C8CAF)), NCat("autorenew", "Abonnements", Color(0xFFA9BFD4))),
    'g' to listOf(NCat("language", "Webario", Color(0xFF8FC7F2)), NCat("nfc", "Cartes NFC", Color(0xFF6AA3D6)), NCat("sell", "Vinted", Color(0xFFA9C3DB)), NCat("redeem", "Étrennes", Color(0xFF7D9CBD)), NCat("child_care", "Baby-sitting", Color(0xFF5A8FC6)), NCat("more_horiz", "Autre", Color(0xFF8FA7BF))),
    'i' to listOf(NCat("auto_awesome", "Outils IA", Color(0xFF8FC7F2)), NCat("web", "Sites", Color(0xFF6AA3D6)), NCat("campaign", "Publicité", Color(0xFF5A8FC6)), NCat("inventory_2", "Produit", Color(0xFFA9C3DB)), NCat("recycling", "Achat-revente", Color(0xFF7D9CBD)), NCat("more_horiz", "Autre", Color(0xFF8FA7BF))),
)
private val TYPES = listOf('d' to "Dépense", 'g' to "Gain", 'i' to "Invest.")
private val DAYS = listOf("Aujourd’hui", "Hier", "Avant-hier")
private val BLUE = Color(0xFF91CCF5)
private val KEY = Color(0xFF111E2C)
private val GRAY = Color(0xFF9DB1C4)

private val typefaces = HashMap<String, Typeface>()
private fun inter(c: Context, w: Int): FontFamily = FontFamily(typefaces.getOrPut("i$w") {
    runCatching { Typeface.Builder(c.assets, "fonts/inter.ttf").setFontVariationSettings("'wght' $w").build() }.getOrNull() ?: Typeface.DEFAULT
})
private fun bodoni(c: Context): FontFamily = FontFamily(typefaces.getOrPut("b") {
    runCatching { Typeface.Builder(c.assets, "fonts/bodoni.ttf").setFontVariationSettings("'wght' 500, 'opsz' 18").build() }.getOrNull() ?: Typeface.SERIF
})
private fun symbols(c: Context): FontFamily = FontFamily(typefaces.getOrPut("s") {
    runCatching { Typeface.Builder(c.assets, "fonts/symbols.ttf").setFontVariationSettings("'FILL' 0, 'wght' 400").build() }.getOrNull() ?: Typeface.DEFAULT
})

private fun tick(c: Context, strong: Boolean = false) {
    runCatching {
        val v: Vibrator = if (Build.VERSION.SDK_INT >= 31) (c.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        else @Suppress("DEPRECATION") (c.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)
        if (Build.VERSION.SDK_INT >= 29) v.vibrate(VibrationEffect.createPredefined(if (strong) VibrationEffect.EFFECT_CLICK else VibrationEffect.EFFECT_TICK))
        else v.vibrate(VibrationEffect.createOneShot(if (strong) 18 else 6, 120))
    }
}

private enum class Ph { Idle, Open, Saving, Done, Closing }

/** Donnée d'une saisie, envoyée à la page pour l'ajouter au tableau. */
data class Entry(val type: Char, val amount: Double, val cat: Int, val pro: Boolean, val dayOff: Int, val note: String)

private val FR = java.text.NumberFormat.getIntegerInstance(java.util.Locale.FRANCE)
private fun euro0(v: Float) = FR.format(Math.round(v)) + " €"

/** Résultat renvoyé par la page après un ajout : ancien et nouveau solde. */
data class Saved(val old: Float, val new: Float)

@Composable
fun IslandLayer(screenW: Dp, onBusy: (Boolean) -> Unit = {}, onSave: (Entry, (Saved) -> Unit) -> Unit) {
    // la taille de police du téléphone ne doit pas déformer l'île : tout est dessiné à l'échelle 1
    val dens = androidx.compose.ui.platform.LocalDensity.current
    CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(dens.density, 1f)) {
        IslandBody(screenW, onBusy, onSave)
    }
}

@Composable
private fun IslandBody(screenW: Dp, onBusy: (Boolean) -> Unit, onSave: (Entry, (Saved) -> Unit) -> Unit) {
    val c = androidx.compose.ui.platform.LocalContext.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val f400 = remember { inter(c, 400) }; val f600 = remember { inter(c, 600) }; val f700 = remember { inter(c, 700) }; val fBod = remember { bodoni(c) }
    val sym = remember { symbols(c) }

    // au repos la forme a la taille de la caméra et reste invisible : il n'y a que l'objectif
    val rs = if (Isl.camD > 0f) Isl.camD.coerceIn(14f, 40f) else 22f
    val camX = if (Isl.camX < 0) screenW.value / 2 else Isl.camX
    val camY = Isl.camY
    val openTop = maxOf(4f, camY - rs / 2 - 8f)
    val W = minOf(screenW.value - 24f, 360f)
    val H = camY + rs / 2 - openTop + 10f + 476f
    // la capsule est centrée sur l'objectif, qui reste dans l'espace vide du milieu
    val pillH = (2f * (camY - 3f)).coerceIn(rs + 8f, maxOf(rs + 8f, 40f))
    val gap = rs + 14f
    val pillW = minOf(screenW.value - 24f, 300f)

    var ph by remember { mutableStateOf(Ph.Idle) }
    // valeurs animées : lues seulement pendant la mise en page et le dessin, jamais pendant la composition
    val sw = remember { Animatable(rs) }; val sh = remember { Animatable(rs) }; val sr = remember { Animatable(rs / 2) }
    val bump = remember { Animatable(1f) }
    val panelA = remember { Animatable(0f) }; val pillA = remember { Animatable(0f) }; val scrimA = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }; val body = remember { Animatable(0f) }; val oy = remember { Animatable(0f) }
    val fly = remember { Animatable(0f) }; val flyA = remember { Animatable(0f) }
    val count = remember { Animatable(0f) }
    var showPanel by remember { mutableStateOf(false) }; var showPill by remember { mutableStateOf(false) }
    var showScrim by remember { mutableStateOf(false) }
    var showFly by remember { mutableStateOf(false) };

    var type by remember { mutableStateOf('d') }
    var cat by remember { mutableIntStateOf(4) }
    var pro by remember { mutableStateOf(false) }
    var day by remember { mutableIntStateOf(0) }
    var note by remember { mutableStateOf("") }
    var amt by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(false) }
    var flyText by remember { mutableStateOf("") }
    var flyGain by remember { mutableStateOf(false) }
    var pillCat by remember { mutableStateOf(CATS.getValue('d')[4]) }
    var soldeTxt by remember { mutableStateOf("") }
    val shake = remember { Animatable(0f) }
    var pillJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var pop by remember { mutableIntStateOf(0) }

    val springOpen = spring<Float>(dampingRatio = .82f, stiffness = 340f)
    val springPill = spring<Float>(dampingRatio = .8f, stiffness = 300f)
    val ease = tween<Float>(360, easing = FastOutSlowInEasing)

    fun shapeTo(w: Float, h: Float, r: Float, spec: androidx.compose.animation.core.AnimationSpec<Float>) {
        scope.launch { sw.animateTo(w, spec) }; scope.launch { sh.animateTo(h, spec) }; scope.launch { sr.animateTo(r, spec) }
    }
    /** Un reflet glacier fait une fois le tour du bord. */
    fun shine() { scope.launch { glow.snapTo(0f); glow.animateTo(1f, tween(1150, easing = LinearEasing)); glow.snapTo(0f) } }
    /** Haut de la forme : 0 = centrée sur l'objectif, 1 = panneau ouvert. */
    fun yTo(v: Float, spec: androidx.compose.animation.core.AnimationSpec<Float>) { scope.launch { oy.animateTo(v, spec) } }
    fun shakeIt() { tick(c, true); scope.launch { shake.snapTo(0f); shake.animateTo(1f, tween(320, easing = LinearEasing)); shake.snapTo(0f) } }

    // Une seule chorégraphie qui se chevauche : chaque élément part pendant que le précédent finit, jamais l'un après l'autre.
    val shrink = spring<Float>(dampingRatio = .86f, stiffness = 420f)
    val soft = FastOutSlowInEasing

    fun open() {
        android.util.Log.i("NOXI", "open ph=$ph")
        if (ph == Ph.Open || ph == Ph.Saving) return
        pillJob?.cancel()
        type = 'd'; cat = 4; pro = false; day = 0; note = ""; amt = ""; saved = false
        ph = Ph.Open; Isl.isOpen = true; tick(c)
        showPanel = true; showScrim = true;
        scope.launch { pillA.animateTo(0f, tween(110)); showPill = false }
        scope.launch { scrimA.animateTo(1f, tween(320, easing = soft)) }
        scope.launch { body.snapTo(1f) }; yTo(1f, springOpen); shine()
        shapeTo(W, H, 44f, springOpen)
        scope.launch { delay(40); panelA.animateTo(1f, tween(280, easing = soft)) }
    }

    fun toIdle() {
        android.util.Log.i("NOXI", "toIdle ph=$ph")
        ph = Ph.Closing; Isl.isOpen = false; focus.clearFocus()
        scope.launch { panelA.animateTo(0f, tween(120)); showPanel = false }
        scope.launch { pillA.animateTo(0f, tween(160, easing = soft)); showPill = false }
        scope.launch { scrimA.animateTo(0f, tween(260, easing = soft)); showScrim = false }
        // la forme rentre dans l'objectif et s'efface en y arrivant
        yTo(0f, shrink)
        scope.launch {
            launch { sw.animateTo(rs, shrink) }; launch { sr.animateTo(rs / 2, shrink) }
            sh.animateTo(rs, shrink)
            if (ph == Ph.Closing) { body.animateTo(0f, tween(90)); if (ph == Ph.Closing) ph = Ph.Idle }
        }
    }

    fun save() {
        val v = amt.replace(',', '.').toDoubleOrNull() ?: 0.0
        if (v <= 0) { shakeIt(); return }
        ph = Ph.Saving; saved = true; tick(c, true); focus.clearFocus()
        val e = Entry(type, (v * 100).roundToInt() / 100.0, cat, pro, day, note.trim())
        pillCat = CATS.getValue(type)[cat]
        flyGain = type == 'g'
        flyText = (if (flyGain) "+" else "−") + amt + " €"
        soldeTxt = ""
        onSave(e) { s -> scope.launch { count.snapTo(s.old); soldeTxt = euro0(s.old); delay(650); count.animateTo(s.new, tween(820, easing = soft)) { soldeTxt = euro0(value) }; tick(c); bump.animateTo(1.05f, tween(110)); bump.animateTo(1f, spring(.5f, 500f)) } }
        scope.launch {
            delay(190)
            // le montant quitte le clavier et vole jusqu'à la pilule pendant que la forme se rétracte ;
            // la pilule apparaît pendant le vol, le texte qui vole s'efface en se posant
            fly.snapTo(0f); flyA.snapTo(1f); showFly = true
            pillA.snapTo(0f); showPill = true
            launch { panelA.animateTo(0f, tween(130)); showPanel = false }
            launch { scrimA.animateTo(0f, tween(340, easing = soft)); showScrim = false }
            Isl.isOpen = false
            yTo(0f, springPill); shapeTo(pillW, pillH, pillH / 2, springPill); launch { delay(260); shine() }
            launch { fly.animateTo(1f, spring(dampingRatio = .88f, stiffness = 260f)) }
            launch { delay(230); pillA.animateTo(1f, tween(240, easing = soft)) }
            delay(280); ph = Ph.Done
            flyA.animateTo(0f, tween(200, easing = soft)); showFly = false
            delay(2800)
            if (ph == Ph.Done) toIdle()
        }
    }

    // la page a enregistré un mouvement : la caméra s'étire en capsule, montre l'ancien puis le nouveau solde, et se referme
    fun confirm(p: Pill) {
        if (ph == Ph.Open || ph == Ph.Saving) return
        pillJob?.cancel()
        pillCat = CATS[p.type]?.getOrNull(p.cat) ?: CATS.getValue('d')[4]
        flyGain = p.type == 'g'; flyText = p.text; soldeTxt = if (p.priv) "••••" else euro0(p.old)
        ph = Ph.Done; showPill = true; tick(c)
        scope.launch { body.snapTo(1f) }; yTo(0f, springPill); scope.launch { delay(180); shine() }
        shapeTo(pillW, pillH, pillH / 2, springPill)
        pillJob = scope.launch {
            launch { delay(130); pillA.animateTo(1f, tween(240, easing = soft)) }
            if (!p.priv) { count.snapTo(p.old); delay(620); count.animateTo(p.new, tween(700, easing = soft)) { soldeTxt = euro0(value) } } else delay(1300)
            delay(1700)
            if (ph == Ph.Done) toIdle()
        }
    }

    LaunchedEffect(Isl.pillReq) { if (Isl.pillReq > 0) Isl.pill?.let { confirm(it) } }
    LaunchedEffect(ph == Ph.Idle) { onBusy(ph != Ph.Idle) }
    // préchauffe : le panneau est composé une fois, invisible, pour que la première ouverture ne saccade pas
    LaunchedEffect(Unit) { delay(500); if (ph == Ph.Idle) { panelA.snapTo(0f); showPanel = true; delay(120); if (ph == Ph.Idle) showPanel = false } }
    LaunchedEffect(Isl.openReq) { if (Isl.openReq > 0) open() }
    LaunchedEffect(Isl.closeReq) { if (Isl.closeReq > 0 && ph == Ph.Open) toIdle() }
    LaunchedEffect(rs, camX, camY) { android.util.Log.i("NOXI", "camera x=$camX y=$camY d=$rs") }
    LaunchedEffect(rs) { if (ph == Ph.Idle) { sw.snapTo(rs); sh.snapTo(rs); sr.snapTo(rs / 2) } }

    val onType: (Char) -> Unit = remember { { t: Char -> if (t != type) { type = t; cat = 0; pro = t != 'd'; tick(c) } } }
    val onCat: (Int) -> Unit = remember { { i: Int -> cat = i; tick(c) } }
    val onPro: (Boolean) -> Unit = remember { { p: Boolean -> pro = p; tick(c) } }
    val onDay: () -> Unit = remember { { day = (day + 1) % 3; tick(c) } }
    val onNote: (String) -> Unit = remember { { s: String -> note = s } }
    val onKey: (String) -> Unit = remember {
        { k: String ->
            tick(c)
            when {
                k == "⌫" -> amt = amt.dropLast(1)
                k == "," && (amt.contains(',') || amt.isEmpty()) -> shakeIt()
                k != "," && amt.contains(',') && amt.substringAfter(',').length >= 2 -> shakeIt()
                amt.length >= 7 -> shakeIt()
                else -> { amt = (if (amt == "0" && k != ",") "" else amt) + k; pop++ }
            }
        }
    }
    val onSaveClick: () -> Unit = remember { { save() } }

    Box(Modifier.fillMaxSize()) {
        if (showScrim) Box(
            Modifier.fillMaxSize().graphicsLayer { alpha = scrimA.value }.background(Color(0x80000000))
                .pointerInput(Unit) { detectTapGestures { if (ph == Ph.Open) toIdle() } }
        )

        Box(
            Modifier
                .offset { IntOffset((camX.dp.toPx() - sw.value.dp.toPx() / 2).roundToInt(), ((camY - sh.value / 2) * (1f - oy.value) + openTop * oy.value).dp.roundToPx()) }
                .layout { m, _ ->
                    val w = sw.value.dp.roundToPx().coerceAtLeast(1); val h = sh.value.dp.roundToPx().coerceAtLeast(1)
                    val p = m.measure(androidx.compose.ui.unit.Constraints.fixed(w, h))
                    layout(w, h) { p.place(0, 0) }
                }
                .graphicsLayer {
                    val r = sr.value.coerceIn(0f, minOf(sw.value, sh.value) / 2)
                    alpha = body.value
                    shape = RoundedCornerShape(r.dp); clip = true
                    scaleX = bump.value; scaleY = bump.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(.5f, .5f)
                }
                .background(Color.Black)
                .drawWithContent {
                    // noir pur autour de l'objectif, nuit bleutée vers le bas quand le panneau est ouvert
                    val p = panelA.value.coerceIn(0f, 1f)
                    if (p > 0f) drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, .35f to Color(0x6607121F), 1f to Color(0xFF0C2136)), alpha = p)
                    drawContent()
                    val big = ((sw.value - rs) / 60f).coerceIn(0f, 1f)
                    if (big > 0f) {
                        val r = sr.value.coerceIn(0f, minOf(sw.value, sh.value) / 2).dp.toPx(); val line = 1.dp.toPx()
                        val o = Offset(line / 2, line / 2); val z = androidx.compose.ui.geometry.Size(size.width - line, size.height - line); val cr = androidx.compose.ui.geometry.CornerRadius(r, r)
                        drawRoundRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0x14C8E2F6), Color(0x4DC8E2F6))), o, z, cr, alpha = big, style = Stroke(line))
                        val g = glow.value
                        if (g > 0f && g < 1f) {
                            val at = Offset(size.width * (g * 1.7f - .35f), size.height * (g * 1.7f - .35f))
                            drawRoundRect(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0xFFF2F9FF), Color(0xCC91CCF5), Color.Transparent), at, size.width * .34f), o, z, cr, alpha = kotlin.math.sin(g * Math.PI).toFloat().coerceIn(0f, 1f), style = Stroke(line * 1.8f))
                        }
                    }
                }
        ) {
            if (showPanel) Box(
                Modifier.wrapContentSize(Alignment.TopCenter, unbounded = true).requiredSize(W.dp, H.dp)
                    .graphicsLayer { alpha = panelA.value; translationY = (1f - panelA.value) * -10.dp.toPx() }
            ) {
                Panel(camY + rs / 2 - openTop, fBod, f400, f600, f700, sym, type, cat, pro, day, note, amt, saved, shake.value, pop, onType, onCat, onPro, onDay, onNote, onKey, onSaveClick)
            }
            if (showPill) Row(
                Modifier.wrapContentSize(Alignment.Center, unbounded = true).requiredSize(pillW.dp, pillH.dp)
                    .clickable(remember { MutableInteractionSource() }, null) { if (ph == Ph.Done) toIdle() },
                verticalAlignment = Alignment.CenterVertically
            ) {
                // montant à gauche de l'objectif, solde à droite : les deux sortent du centre
                Row(Modifier.weight(1f).fillMaxHeight().padding(start = 7.dp).graphicsLayer { alpha = pillA.value; translationX = (1f - pillA.value) * 46.dp.toPx(); val k = .7f + .3f * pillA.value; scaleX = k; scaleY = k },
                    verticalAlignment = Alignment.CenterVertically) {
                    val ic = pillH - 13f
                    Box(Modifier.size(ic.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFD6ECFC), Color(0xFF6FA9DC)))), contentAlignment = Alignment.Center) {
                        Text(pillCat.icon, fontFamily = sym, fontSize = (ic * .62f).sp, color = Color(0xFF06101C))
                    }
                    Spacer(Modifier.width(7.dp))
                    Text(flyText, fontFamily = f600, fontSize = 13.5.sp, letterSpacing = (-.2).sp, color = if (flyGain) Color(0xFFBFE1FA) else Color.White, maxLines = 1, softWrap = false)
                }
                Spacer(Modifier.width(gap.dp))
                Row(Modifier.weight(1f).fillMaxHeight().padding(end = 14.dp).graphicsLayer { alpha = pillA.value; translationX = (pillA.value - 1f) * 46.dp.toPx(); val k = .7f + .3f * pillA.value; scaleX = k; scaleY = k },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                    Text(soldeTxt, fontFamily = fBod, fontSize = 18.sp, color = Color(0xFFF5F9FC), maxLines = 1, softWrap = false)
                }
            }
        }
        // zone à toucher, plus large que l'objectif et sans rien dessiner
        if (ph == Ph.Idle) Box(
            Modifier.offset { IntOffset((camX - 26f).dp.roundToPx(), maxOf(0f, camY - 26f).dp.roundToPx()) }.size(52.dp)
                .pointerInput(Unit) {
                    detectTapGestures(onPress = {
                        android.util.Log.i("NOXI", "appui ph=$ph")
                        val job = scope.launch { delay(260); if (ph == Ph.Idle) open() }
                        val ok = tryAwaitRelease()
                        job.cancel(); if (ph == Ph.Idle && ok) open()
                    })
                }
        )
        // le montant qui vole du clavier vers la pilule
        if (showFly) {
            val startY = camY + rs / 2 + 113f; val endY = camY
            val startX = camX; val endX = camX - pillW / 2 + pillH + 3f + flyText.length * 3.7f
            Text(flyText, fontFamily = fBod, fontSize = 50.sp, letterSpacing = (-1).sp, color = if (flyGain) Color(0xFFBFE1FA) else Color.White, maxLines = 1, softWrap = false,
                modifier = Modifier.wrapContentSize(unbounded = true)
                    .layout { m, cons -> val p = m.measure(cons.copy(minWidth = 0, minHeight = 0, maxWidth = androidx.compose.ui.unit.Constraints.Infinity)); layout(0, 0) {
                        val t = fly.value
                        val x = (startX + (endX - startX) * t).dp.roundToPx(); val y = (startY + (endY - startY) * t).dp.roundToPx()
                        p.placeWithLayer(x - p.width / 2, y - p.height / 2) { val s = 1f - t * (1f - 15f / 50f); scaleX = s; scaleY = s; alpha = flyA.value }
                    } })
        }
    }
}

@Composable
private fun Panel(
    rs: Float, fBod: FontFamily, f400: FontFamily, f600: FontFamily, f700: FontFamily, sym: FontFamily,
    type: Char, cat: Int, pro: Boolean, day: Int, note: String, amt: String, saved: Boolean, shake: Float, pop: Int,
    onType: (Char) -> Unit, onCat: (Int) -> Unit, onPro: (Boolean) -> Unit, onDay: () -> Unit, onNote: (String) -> Unit, onKey: (String) -> Unit, onSave: () -> Unit
) {
    val cats = CATS.getValue(type)
    Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = (rs + 10f).dp, bottom = 16.dp)) {
        Row(Modifier.fillMaxWidth().height(24.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Nouveau mouvement", fontFamily = f400, fontSize = 13.sp, color = GRAY, modifier = Modifier.weight(1f))
            listOf(false to "Perso", true to "Pro").forEach { (v, l) ->
                val on = pro == v
                Box(Modifier.padding(start = 4.dp).clip(CircleShape).background(if (on) Color.White else Color.Transparent).border(1.dp, if (on) Color.White else Color(0xFF24384C), CircleShape)
                    .clickable(remember { MutableInteractionSource() }, null) { onPro(v) }.padding(horizontal = 11.dp, vertical = 3.dp)) {
                    Text(l, fontFamily = f600, fontSize = 12.sp, color = if (on) Color.Black else GRAY)
                }
            }
        }
        // sélecteur à pastille glissante
        val idx = TYPES.indexOfFirst { it.first == type }
        val thumb by animateFloatAsState(idx.toFloat(), spring(.8f, 500f), label = "seg")
        BoxWithConstraints(Modifier.padding(top = 10.dp).fillMaxWidth().height(34.dp).clip(RoundedCornerShape(10.dp)).background(KEY).padding(2.dp)) {
            val cw = maxWidth / 3
            Box(Modifier.offset(x = cw * thumb).width(cw).fillMaxHeight().clip(RoundedCornerShape(8.dp)).background(Color(0xFF2A4059)))
            Row(Modifier.fillMaxSize()) {
                TYPES.forEach { (t, l) ->
                    Box(Modifier.weight(1f).fillMaxHeight().clickable(remember { MutableInteractionSource() }, null) { onType(t) }, contentAlignment = Alignment.Center) {
                        Text(l, fontFamily = if (t == type) f600 else f400, fontSize = 13.sp, color = if (t == type) Color.White else GRAY)
                    }
                }
            }
        }
        // montant
        val popA = remember { Animatable(1f) }
        LaunchedEffect(pop) { if (pop > 0) { popA.snapTo(.86f); popA.animateTo(1f, spring(.45f, 700f)) } }
        val sx = if (shake > 0f) kotlin.math.sin(shake * Math.PI * 6).toFloat() * (1f - shake) * 10f else 0f
        Row(Modifier.padding(top = 6.dp).fillMaxWidth().height(58.dp).graphicsLayer { translationX = sx.dp.toPx(); scaleX = popA.value; scaleY = popA.value },
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text((if (type == 'g' && amt.isNotEmpty()) "+" else "") + amt.ifEmpty { "0" }, fontFamily = fBod, fontSize = 50.sp, letterSpacing = (-1).sp, color = if (amt.isEmpty()) Color(0xFF2A4059) else Color.White, maxLines = 1)
            Text(" €", fontFamily = f600, fontSize = 22.sp, color = Color(0xFF8095A9))
        }
        Text(cats[cat].label, fontFamily = f600, fontSize = 12.sp, color = cats[cat].color, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().height(16.dp))
        Row(Modifier.padding(top = 8.dp).fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
            cats.forEachIndexed { i, cc ->
                val on = i == cat
                val s by animateFloatAsState(if (on) 1.1f else 1f, spring(.55f, 500f), label = "c")
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(40.dp).graphicsLayer { scaleX = s; scaleY = s }.clip(RoundedCornerShape(13.dp)).background(if (on) cc.color else KEY)
                        .clickable(remember { MutableInteractionSource() }, null) { onCat(i) }, contentAlignment = Alignment.Center) {
                        Text(cc.icon, fontFamily = sym, fontSize = 20.sp, color = if (on) Color(0xFF06101C) else cc.color)
                    }
                }
            }
        }
        Row(Modifier.padding(top = 10.dp).fillMaxWidth().height(36.dp)) {
            Row(Modifier.fillMaxHeight().clip(RoundedCornerShape(10.dp)).background(KEY).clickable(remember { MutableInteractionSource() }, null) { onDay() }.padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("calendar_today", fontFamily = sym, fontSize = 16.sp, color = GRAY)
                Spacer(Modifier.width(5.dp))
                Text(DAYS[day], fontFamily = f400, fontSize = 13.sp, color = Color.White)
            }
            Spacer(Modifier.width(6.dp))
            val fm = LocalFocusManager.current
            Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(10.dp)).background(KEY).padding(horizontal = 11.dp), contentAlignment = Alignment.CenterStart) {
                if (note.isEmpty()) Text("Note (facultatif)", fontFamily = f400, fontSize = 14.sp, color = Color(0xFF8095A9))
                BasicTextField(note, { if (it.length <= 60) onNote(it) }, singleLine = true,
                    textStyle = TextStyle(fontFamily = f400, fontSize = 14.sp, color = Color.White), cursorBrush = SolidColor(BLUE),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { fm.clearFocus() }),
                    modifier = Modifier.fillMaxWidth())
            }
        }
        Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf(listOf("1", "2", "3", "⌫"), listOf("4", "5", "6", ","), listOf("7", "8", "9", "0")).forEach { rowK ->
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    rowK.forEach { k ->
                        val src = remember { MutableInteractionSource() }
                        val pressed by src.collectIsPressedAsState()
                        val s by animateFloatAsState(if (pressed) .92f else 1f, spring(.6f, 900f), label = "k")
                        Box(Modifier.weight(1f).height(42.dp).graphicsLayer { scaleX = s; scaleY = s }.clip(RoundedCornerShape(12.dp))
                            .background(if (pressed) Color(0xFF2A4059) else KEY).clickable(src, null) { onKey(k) }, contentAlignment = Alignment.Center) {
                            if (k == "⌫") Text("backspace", fontFamily = sym, fontSize = 22.sp, color = Color.White)
                            else Text(k, fontFamily = f400, fontSize = 20.sp, color = Color.White)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        val src = remember { MutableInteractionSource() }
        val pressed by src.collectIsPressedAsState()
        val s by animateFloatAsState(if (pressed) .97f else 1f, spring(.6f, 800f), label = "ok")
        val doneA by animateFloatAsState(if (saved) 1f else 0f, tween(260), label = "d")
        Box(Modifier.fillMaxWidth().height(48.dp).graphicsLayer { scaleX = s; scaleY = s }.clip(CircleShape).background(BLUE).clickable(src, null) { if (!saved) onSave() }, contentAlignment = Alignment.Center) {
            Text("Enregistrer", fontFamily = f600, fontSize = 16.sp, color = Color(0xFF06101C), modifier = Modifier.graphicsLayer { alpha = 1f - doneA; scaleX = 1f - doneA * .1f; scaleY = 1f - doneA * .1f })
            Text("check", fontFamily = sym, fontSize = 26.sp, color = Color(0xFF06101C), modifier = Modifier.graphicsLayer { alpha = doneA; scaleX = .6f + doneA * .4f; scaleY = .6f + doneA * .4f })
        }
    }
}
