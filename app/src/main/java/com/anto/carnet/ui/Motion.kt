package com.anto.carnet.ui

import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.*
import com.anto.carnet.Chrono
import com.anto.carnet.Timer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

/**
 * Moteur d'animations du mode vertical. Tout part d'ici : durées, courbes et ressorts.
 * Les ressorts de référence sont donnés en (raideur, amortissement, masse) ; Compose raisonne à masse 1,
 * d'où raideur/masse et amortissement / (2·√(raideur·masse)).
 */
object Motion {
    val micro = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val standard = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val liquid = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
    const val MICRO = 130
    const val STANDARD = 290
    const val LIQUID = 380
    const val PRESSED = 0.96f

    fun <T> microSpec() = tween<T>(MICRO, easing = micro)
    fun <T> standardSpec(delay: Int = 0) = tween<T>(STANDARD, delay, standard)
    fun <T> liquidSpec(delay: Int = 0) = tween<T>(LIQUID, delay, liquid)
    /** 380 / 30 / 0,85 */
    fun <T> springSpec(threshold: T? = null) = spring(0.835f, 447f, threshold)
    /** 280 / 27 / 0,95 */
    fun <T> expandSpec(threshold: T? = null) = spring(0.828f, 295f, threshold)

    fun smoothstep(t: Float): Float { val x = t.coerceIn(0f, 1f); return x * x * (3f - 2f * x) }
    fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
}

/** Vrai si l'utilisateur a coupé les animations dans Android. */
@Composable
fun reducedMotion(): Boolean {
    val c = LocalContext.current
    return remember { Settings.Global.getFloat(c.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

/** Faux quand la page est montée mais cachée : les horloges s'y arrêtent. */
val LocalPageVisible = compositionLocalOf { true }

enum class Hap { TICK, CONFIRM, REJECT, LONG }

fun View.hap(k: Hap) {
    performHapticFeedback(when (k) {
        Hap.TICK -> HapticFeedbackConstants.CLOCK_TICK
        Hap.CONFIRM -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY
        Hap.REJECT -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
        Hap.LONG -> HapticFeedbackConstants.LONG_PRESS
    })
}

/** Appui tactile : compression immédiate, retour au relâchement ; appui long facultatif. */
fun Modifier.press(scale: Float = Motion.PRESSED, onLong: (() -> Unit)? = null, onClick: () -> Unit): Modifier = composed {
    val click by rememberUpdatedState(onClick)
    val long by rememberUpdatedState(onLong)
    var down by remember { mutableStateOf(false) }
    val k by animateFloatAsState(if (down) scale else 1f, Motion.microSpec(), label = "press")
    this.graphicsLayer { scaleX = k; scaleY = k }
        .semantics { role = Role.Button; onClick { click(); true } }
        .pointerInput(onLong != null) {
            detectTapGestures(
                onPress = { down = true; tryAwaitRelease(); down = false },
                onLongPress = if (onLong != null) { _ -> long?.invoke() } else null,
                onTap = { click() },
            )
        }
}

/** Apparition en cascade, sans rejouer quand l'élément reste à l'écran. */
fun Modifier.cascade(i: Int, base: Int = 60, step: Int = 32, rise: Dp = 10.dp): Modifier = composed {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) { a.animateTo(1f, tween(260, base + i * step, Motion.standard)) }
    graphicsLayer { alpha = a.value; translationY = (1f - a.value) * rise.toPx() }
}

// ————— Capsule élastique —————

/** Réglage du « ver » : bord avant, retard du bord arrière, durée du bord arrière (ms). */
data class WormSpec(val lead: Float, val lag: Float, val trail: Float) {
    companion object {
        val Nav = WormSpec(252f, 82f, 250f)
        val NavFar = WormSpec(290f, 70f, 295f)
        val Fast = WormSpec(224f, 62f, 222f)
    }
}

/** Les deux bords de la capsule vivent séparément ; un nouveau départ se fait toujours depuis la géométrie visible. */
@Stable
class WormState {
    var l by mutableFloatStateOf(0f); private set
    var r by mutableFloatStateOf(0f); private set
    private var rest = 1f
    private val settle = Animatable(0f)
    private var ready = false

    /** 0 au repos, 1 quand la capsule fait deux largeurs. */
    val stretch get() = ((r - l) / rest - 1f).coerceIn(0f, 1f)
    /** Écrasement vertical pendant l'étirement, puis léger rebond amorti. */
    val sy get() = 1f - 0.13f * stretch + settle.value * 0.05f
    val sx get() = settle.value * -0.018f

    fun snap(left: Float, right: Float) { l = left; r = right; rest = max(1f, right - left); ready = true }

    suspend fun go(tl: Float, tr: Float, spec: WormSpec, reduced: Boolean) {
        rest = max(1f, tr - tl)
        if (!ready || reduced) { snap(tl, tr); return }
        val il = l; val ir = r
        if (kotlin.math.abs(il - tl) < 0.5f && kotlin.math.abs(ir - tr) < 0.5f) { snap(tl, tr); return }
        val right = (tl + tr) >= (il + ir)
        val total = max(spec.lead, spec.lag + spec.trail)
        val t0 = withFrameNanos { it }
        var t = 0f
        while (t < total) {
            t = withFrameNanos { (it - t0) / 1_000_000f }
            val a = Motion.smoothstep(t / spec.lead)
            val b = Motion.smoothstep((t - spec.lag) / spec.trail)
            l = Motion.lerp(il, tl, if (right) b else a)
            r = Motion.lerp(ir, tr, if (right) a else b)
        }
        l = tl; r = tr
        settle.snapTo(0f)
        settle.animateTo(0f, spring(0.42f, 520f), initialVelocity = 16f)
    }
}

/**
 * Barre à capsule élastique. Le contenu est dessiné deux fois : en teinte de repos, puis en teinte active
 * découpé par la capsule, pour que chaque lettre change de couleur exactement au passage de la matière.
 */
@Composable
fun WormBar(
    count: Int, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier,
    itemWidth: Dp? = null, height: Dp, pill: Color = C.cream,
    spec: (from: Int, to: Int) -> WormSpec = { a, b -> if (kotlin.math.abs(a - b) > 1) WormSpec.NavFar else WormSpec.Nav },
    label: (Int) -> String,
    item: @Composable BoxScope.(i: Int, active: Boolean) -> Unit,
) {
    val worm = remember { WormState() }
    val view = LocalView.current
    val reduced = reducedMotion()
    val sel by rememberUpdatedState(selected)
    val pick by rememberUpdatedState(onSelect)
    // onglet survolé pendant un glissement : la capsule suit, la page ne change qu'au relâchement
    var hover by remember { mutableIntStateOf(-1) }
    val target = if (hover >= 0) hover else selected
    var last by remember { mutableIntStateOf(selected) }

    BoxWithConstraints(modifier.then(if (itemWidth != null) Modifier.width(itemWidth * count) else Modifier.fillMaxWidth()).height(height)) {
        val iw = constraints.maxWidth.toFloat() / count
        LaunchedEffect(iw) { worm.snap(iw * target, iw * (target + 1)) }
        LaunchedEffect(target) {
            val from = last; last = target
            worm.go(iw * target, iw * (target + 1), spec(from, target), reduced)
        }
        val cells: @Composable (Boolean) -> Unit = { on ->
            Row(Modifier.fillMaxSize()) { repeat(count) { i -> Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) { item(i, on) } } }
        }
        Box(Modifier.fillMaxSize().clearAndSetSemantics { }) { cells(false) }
        val path = remember { Path() }
        Box(Modifier.fillMaxSize().clearAndSetSemantics { }.drawWithContent {
            val h = size.height * worm.sy; val top = (size.height - h) / 2f
            val dx = (worm.r - worm.l) * worm.sx
            path.reset()
            path.addRoundRect(RoundRect(worm.l - dx, top, worm.r + dx, top + h, CornerRadius(h / 2f)))
            drawPath(path, pill)
            clipPath(path) { this@drawWithContent.drawContent() }
        }) { cells(true) }
        Row(Modifier.fillMaxSize().pointerInput(count) {
            awaitEachGesture {
                val d = awaitFirstDown()
                val w = size.width.toFloat() / count
                fun at(x: Float) = (x / w).toInt().coerceIn(0, count - 1)
                var cur = at(d.position.x); var moved = 0f; var up = false
                while (true) {
                    val e = awaitPointerEvent().changes.firstOrNull { it.id == d.id } ?: break
                    if (!e.pressed) { up = true; e.consume(); break }
                    if (e.isConsumed) break
                    moved += kotlin.math.abs(e.positionChange().x)
                    if (moved > viewConfiguration.touchSlop) {
                        e.consume()
                        val n = at(e.position.x)
                        if (hover < 0) { hover = sel }
                        if (n != cur || hover != n) { if (hover != n) view.hap(Hap.TICK); cur = n; hover = n }
                    }
                }
                if (up) { if (cur != sel) { if (hover < 0) view.hap(Hap.TICK) }; pick(cur) }
                hover = -1
            }
        }) {
            repeat(count) { i ->
                Box(Modifier.weight(1f).fillMaxHeight().semantics { role = Role.Tab; this.selected = i == sel; contentDescription = label(i); onClick { pick(i); true } })
            }
        }
    }
}

// ————— Chiffres qui roulent —————

@Composable
private fun RollCell(ch: Char, style: TextStyle, w: Dp, h: Dp, up: Boolean, roll: Boolean) {
    var cur by remember { mutableStateOf(ch) }
    var prev by remember { mutableStateOf(ch) }
    val p = remember { Animatable(1f) }
    LaunchedEffect(ch) {
        if (ch == cur) return@LaunchedEffect
        if (!roll) { cur = ch; prev = ch; return@LaunchedEffect }
        prev = cur; cur = ch
        p.snapTo(0f); p.animateTo(1f, tween(260, easing = Motion.standard))
    }
    val s = if (up) 1f else -1f
    Box(Modifier.width(w).height(h).clipToBounds(), contentAlignment = Alignment.Center) {
        if (prev != cur) androidx.compose.material3.Text(prev.toString(), style = style, maxLines = 1, softWrap = false,
            modifier = Modifier.graphicsLayer { translationY = -s * size.height * 0.55f * p.value; alpha = 1f - p.value })
        androidx.compose.material3.Text(cur.toString(), style = style, maxLines = 1, softWrap = false,
            modifier = Modifier.graphicsLayer { val q = if (prev != cur) p.value else 1f; translationY = s * size.height * 0.55f * (1f - q); alpha = q })
    }
}

/**
 * Compteur à chiffres de largeur fixe : seul un chiffre qui change bouge. [up] donne le sens du roulement.
 * Les dixièmes (après la virgule) ne roulent pas : ils changent trop vite pour être lisibles en mouvement.
 */
@Composable
fun Rolling(text: String, size: TextUnit, color: Color, modifier: Modifier = Modifier, weight: FontWeight = FontWeight(500), serif: Boolean = true, up: Boolean = true) {
    val style = TextStyle(fontFamily = if (serif) Serif else Sans, fontSize = size, fontWeight = weight, color = Color.Unspecified, lineHeight = size * 1.15f)
    val tm = rememberTextMeasurer()
    val d = LocalDensity.current
    val m = remember(size, weight, serif, d.density, d.fontScale) {
        val w = ('0'..'9').maxOf { tm.measure(it.toString(), style).size.width }
        val h = tm.measure("0", style).size.height
        with(d) { w.toDp() to h.toDp() }
    }
    fun sepW(c: Char) = with(d) { tm.measure(c.toString(), style).size.width.toDp() }
    val st = style.copy(color = color)
    val comma = text.indexOf(',')
    val base = if (comma < 0) text.length else comma
    Row(modifier.clearAndSetSemantics { contentDescription = text }, verticalAlignment = Alignment.CenterVertically) {
        text.forEachIndexed { i, c ->
            key(base - i) {
                if (c.isDigit()) RollCell(c, st, m.first, m.second, up, roll = comma < 0 || i < comma)
                else Box(Modifier.width(sepW(c)).height(m.second), contentAlignment = Alignment.Center) { androidx.compose.material3.Text(c.toString(), style = st, maxLines = 1, softWrap = false) }
            }
        }
    }
}

// ————— Lecture ↔ pause —————

/** Le triangle se scinde en deux barres : une seule forme, interpolée sommet par sommet. */
@Composable
fun PlayPause(playing: Boolean, color: Color, size: Dp) {
    val p by animateFloatAsState(if (playing) 1f else 0f, Motion.liquidSpec(), label = "pp")
    val path = remember { Path() }
    Canvas(Modifier.size(size)) {
        val w = this.size.width; val h = this.size.height
        fun x(a: Float, b: Float) = Motion.lerp(a, b, p) * w
        fun y(a: Float, b: Float) = Motion.lerp(a, b, p) * h
        path.reset()
        // moitié gauche du triangle → barre gauche
        path.moveTo(x(.22f, .18f), y(.10f, .12f)); path.lineTo(x(.55f, .42f), y(.30f, .12f))
        path.lineTo(x(.55f, .42f), y(.70f, .88f)); path.lineTo(x(.22f, .18f), y(.90f, .88f)); path.close()
        // moitié droite → barre droite
        path.moveTo(x(.545f, .58f), y(.297f, .12f)); path.lineTo(x(.88f, .82f), y(.50f, .12f))
        path.lineTo(x(.88f, .82f), y(.50f, .88f)); path.lineTo(x(.545f, .58f), y(.703f, .88f)); path.close()
        drawPath(path, color)
        drawPath(path, color, style = androidx.compose.ui.graphics.drawscope.Stroke(w * 0.06f, join = StrokeJoin.Round))
    }
}

// ————— Horloge —————

/**
 * Heure système relue à la cadence utile (le temps affiché vient toujours de l'horloge, jamais d'un cumul).
 * S'arrête quand rien ne tourne ou que la page est cachée.
 */
@Composable
fun clockMs(periodMs: Long, on: Boolean = Timer.running || Chrono.running): State<Long> {
    val t = remember { mutableLongStateOf(System.currentTimeMillis()) }
    val vis = LocalPageVisible.current
    LaunchedEffect(on, vis, periodMs, Timer.endAt, Chrono.startAt) {
        t.longValue = System.currentTimeMillis()
        while (on && vis) { delay(periodMs); t.longValue = System.currentTimeMillis() }
    }
    return t
}

/** Petit cercle qui se remplit tant qu'on maintient, puis exécute : pour les suppressions. */
@Composable
fun HoldToConfirm(onConfirm: () -> Unit, onTap: () -> Unit, modifier: Modifier = Modifier, ms: Int = 620, content: @Composable BoxScope.(progress: () -> Float) -> Unit) {
    val p = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val ok by rememberUpdatedState(onConfirm); val hint by rememberUpdatedState(onTap)
    Box(modifier.semantics { role = Role.Button; onClick { hint(); true }; onLongClick { ok(); true } }.pointerInput(Unit) {
        detectTapGestures(onPress = {
            var fired = false
            val j: Job = scope.launch {
                p.animateTo(1f, tween(ms, easing = LinearEasing)); fired = true; view.hap(Hap.CONFIRM); ok(); p.snapTo(0f)
            }
            val t0 = System.currentTimeMillis()
            tryAwaitRelease()
            if (!fired) { j.cancel(); scope.launch { p.animateTo(0f, Motion.springSpec()) }; if (System.currentTimeMillis() - t0 < 250) hint() }
        })
    }.graphicsLayer { val k = 1f - 0.05f * min(1f, p.value * 3f); scaleX = k; scaleY = k }, contentAlignment = Alignment.Center) { content { p.value } }
}
