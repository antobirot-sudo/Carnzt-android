package app.lockin.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.lockin.R
import app.lockin.data.Category
import app.lockin.data.Goal
import app.lockin.data.Planner
import app.lockin.data.fr
import app.lockin.ui.kit.Glide
import app.lockin.ui.kit.LocalTilt
import app.lockin.ui.kit.Relief
import app.lockin.ui.kit.View
import app.lockin.ui.kit.Weather
import app.lockin.ui.kit.nightAt
import app.lockin.ui.kit.project
import app.lockin.ui.kit.rememberArt
import app.lockin.ui.theme.C
import app.lockin.ui.theme.LocalHaptics
import app.lockin.ui.theme.LocalReduce
import app.lockin.ui.theme.T
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.sin

/** Un paysage, son temps, et le sentier relevé à la main sur ses crêtes (coordonnées relatives à l'image, du pied au sommet). */
class Land(val asset: String, val weather: Weather, vararg xy: Float) {
    /** Le sentier en points régulièrement espacés : une fraction de progression est une vraie distance parcourue. */
    val trail: List<Offset> = run {
        val p = xy.toList().chunked(2) { Offset(it[0], it[1] * TALL) }
        val fine = ArrayList<Offset>()
        for (i in 0 until p.lastIndex) {
            val a = p[(i - 1).coerceAtLeast(0)]; val b = p[i]; val c = p[i + 1]; val d = p[(i + 2).coerceAtMost(p.lastIndex)]
            val u = b + (c - a) / 6f; val v = c - (d - b) / 6f
            for (k in 0 until 20) { val t = k / 20f; val s = 1f - t; fine += b * (s * s * s) + u * (3 * s * s * t) + v * (3 * s * t * t) + c * (t * t * t) }
        }
        fine += p.last()
        while (fine.size > 40 && fine[1].y / TALL > FOOT) fine.removeAt(0)
        val run = FloatArray(fine.size)
        for (i in 1 until fine.size) run[i] = run[i - 1] + (fine[i] - fine[i - 1]).getDistance()
        var j = 0
        List(POINTS + 1) { i ->
            val s = run.last() * i / POINTS
            while (j < fine.size - 2 && run[j + 1] < s) j++
            val o = fine[j] + (fine[j + 1] - fine[j]) * ((s - run[j]) / (run[j + 1] - run[j]).coerceAtLeast(1e-6f)).coerceIn(0f, 1f)
            Offset(o.x, o.y / TALL)
        }
    }
    /** Part du sentier avant la première étape : elle sort de derrière le bouton et amène l'œil jusqu'au départ. */
    val lead = (trail.indexOfFirst { it.y <= START }.coerceAtLeast(10) / POINTS.toFloat())
    fun along(f: Float) = lead + (1f - lead) * f
    fun at(f: Float): Offset { val s = along(f).coerceIn(0f, 1f) * POINTS; val i = s.toInt().coerceAtMost(POINTS - 1); return trail[i] + (trail[i + 1] - trail[i]) * (s - i) }

    companion object { const val TALL = 1.5f; const val POINTS = 200; const val FOOT = 0.80f; const val START = 0.712f }
}

private val ECOLE = Land("land_ecole", Weather(fog = 0.62f, dust = 0.35f), .17f, .79f, .28f, .772f, .41f, .756f, .38f, .73f, .3f, .696f, .23f, .666f, .29f, .64f, .38f, .623f, .5f, .61f, .56f, .584f, .6f, .566f, .68f, .57f, .77f, .546f, .815f, .52f, .785f, .5f, .71f, .476f, .62f, .449f, .69f, .434f, .73f, .406f, .76f, .384f, .777f, .35f, .784f, .323f)
private val BOUTIQUE = Land("land_boutique", Weather(fog = 0.55f, dust = 0.9f), .1f, .91f, .22f, .875f, .34f, .836f, .46f, .81f, .53f, .785f, .53f, .756f, .44f, .746f, .37f, .715f, .36f, .686f, .45f, .662f, .54f, .642f, .62f, .616f, .695f, .601f, .62f, .588f, .53f, .57f, .5f, .563f, .56f, .546f, .63f, .532f, .7f, .526f, .68f, .504f, .61f, .486f, .52f, .474f, .44f, .456f, .43f, .434f, .43f, .416f, .45f, .394f, .48f, .366f, .51f, .344f)
private val SPORT = Land("land_sport", Weather(fog = 0.55f, snow = 0.85f), .12f, .892f, .21f, .852f, .287f, .792f, .23f, .804f, .16f, .782f, .08f, .765f, .18f, .748f, .3f, .734f, .28f, .7f, .265f, .67f, .32f, .644f, .355f, .6f, .42f, .574f, .5f, .556f, .565f, .536f, .55f, .51f, .52f, .489f, .58f, .466f, .65f, .44f, .68f, .41f, .69f, .386f, .687f, .363f)
private val SCOUT = Land("land_scout", Weather(fog = 0.7f), .24f, .79f, .15f, .726f, .15f, .68f, .26f, .661f, .38f, .646f, .46f, .634f, .53f, .608f, .58f, .586f, .54f, .57f, .5f, .554f, .58f, .53f, .69f, .504f, .63f, .489f, .56f, .476f, .66f, .462f, .77f, .449f, .74f, .432f, .69f, .418f, .74f, .405f, .81f, .394f, .84f, .379f)
private val PERSO = Land("land_perso", Weather(fog = 0.8f, snow = 0.3f), .2f, .8f, .32f, .806f, .44f, .79f, .51f, .77f, .57f, .744f, .525f, .72f, .54f, .69f, .595f, .665f, .58f, .64f, .62f, .61f, .64f, .58f, .67f, .55f, .685f, .524f, .74f, .51f, .73f, .48f, .755f, .45f, .78f, .42f, .794f, .385f, .8f, .352f)
private val AMIS = Land("land_amis", Weather(fog = 0.75f, snow = 0.7f), .14f, .85f, .27f, .806f, .37f, .762f, .46f, .722f, .55f, .686f, .66f, .66f, .69f, .626f, .62f, .602f, .7f, .586f, .65f, .564f, .56f, .54f, .47f, .524f, .42f, .514f, .5f, .49f, .61f, .464f, .69f, .446f, .66f, .426f, .57f, .418f, .48f, .404f, .435f, .382f, .455f, .359f)

fun landOf(c: Category) = when (c) {
    Category.ECOLE -> ECOLE
    Category.BOUTIQUE -> BOUTIQUE
    Category.SPORT -> SPORT
    Category.SCOUT -> SCOUT
    Category.AMIS -> AMIS
    else -> PERSO
}

/**
 * La montagne d'un objectif : on arrive par le sommet, la caméra descend jusqu'à l'endroit où l'on en est. Deux doigts
 * s'approchent, un doigt déplace, toucher une étape y conduit. La lumière ne couvre que la progression enregistrée.
 */
@Composable
fun Mountain(
    goal: Goal, current: Double?, hour: Float, time: () -> Float, scroll: () -> Float, lift: Dp, focus: Int?, onFocus: (Int?) -> Unit, modifier: Modifier = Modifier,
) {
    val calm = LocalReduce.current
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    var from by remember { mutableStateOf(goal) }
    var to by remember { mutableStateOf(goal) }
    val turn = remember { Animatable(1f) }
    val grown = remember { Animatable(0f) }
    val pulse = remember { Animatable(0f) }
    val fly = remember { Animatable(if (calm) 0f else 1f) }
    val near = remember { Animatable(0f) }
    val pan = remember { Glide(0f) }
    val pinch = remember { Glide(1f) }
    var aim by remember { mutableStateOf(Offset(0.5f, 0.5f)) }
    val fraction = Planner.fraction(goal, current)
    val pick by rememberUpdatedState(onFocus)
    val steps = remember(to) { Planner.steps(to) }

    if (to.id == goal.id && to != goal) { to = goal; if (from.id == goal.id) from = goal }
    LaunchedEffect(goal.id) {
        val f = fraction ?: 0f
        if (goal.id != to.id) {
            from = to; to = goal
            grown.snapTo(0f); turn.snapTo(0f)
            if (calm) turn.snapTo(1f) else { launch { turn.animateTo(1f, tween(850, easing = FastOutSlowInEasing)); from = to }; fly.snapTo(1f) }
            if (calm) from = to
        }
        if (calm) { grown.snapTo(f); return@LaunchedEffect }
        delay(320)
        launch { fly.animateTo(0f, tween(2300, easing = FastOutSlowInEasing)) }
        delay(900)
        grown.animateTo(f, tween(700 + (1300 * f).toInt(), easing = FastOutSlowInEasing))
    }
    LaunchedEffect(fraction) {
        val f = fraction ?: 0f
        if (goal.id == to.id && !grown.isRunning && fly.value == 0f && abs(f - grown.value) > 0.001f) {
            if (f > grown.value) haptics.climb()
            if (calm) grown.snapTo(f) else grown.animateTo(f, tween(1500, easing = FastOutSlowInEasing))
        }
        if (!calm) repeat(4) { pulse.snapTo(0f); pulse.animateTo(1f, tween(1500, easing = LinearEasing)); delay(250) }
        pulse.snapTo(0f)
    }
    LaunchedEffect(focus, to.id) {
        if (focus != null) {
            val spot = landOf(to.cat).at(stepFraction(to, steps.getOrNull(focus) ?: to.target))
            if (near.value < 0.05f) aim = spot
            else launch { val o = aim; Animatable(0f).animateTo(1f, spring(1f, 120f)) { aim = o + (spot - o) * value } }
        }
        val n = if (focus != null) 1f else 0f
        if (calm) near.snapTo(n) else near.animateTo(n, spring(0.92f, 90f))
    }

    val drop = with(LocalDensity.current) { lift.toPx() }
    val view = {
        val far = fly.value
        val n = near.value
        val z = (1.05f + 0.55f * n + 0.95f * far) * pinch.value
        val summit = landOf(to.cat).trail.last()
        var eye = Offset(0.5f, 0.5f)
        eye += (aim - eye) * n
        eye += (Offset(summit.x, summit.y + 0.10f) - eye) * far
        val half = 0.5f / z
        val x = (eye.x - pan.value / z).coerceIn(half - 0.012f, 1.012f - half)
        // Le ciel ne se décolle jamais du haut ; en bas, la brume et les rochers prennent le relais.
        View(Offset(x, eye.y.coerceAtLeast(half)), z, drop + scroll() * 0.30f)
    }

    val summary = "Parcours ${to.cat.label} : étapes ${steps.joinToString { it.fr() }}. " + (current?.let { "Actuellement ${it.fr()}." } ?: "Aucune mesure pour l'instant.")
    Box(
        modifier.clipToBounds().semantics { contentDescription = summary }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var two = false
                    do {
                        val e = awaitPointerEvent()
                        if (e.changes.count { it.pressed } >= 2) {
                            two = true
                            pinch.drag(pinch.value * (e.calculateZoom() - 1f), 0.96f, 2.6f)
                            pan.drag(e.calculatePan().x / size.width, -0.6f, 0.6f)
                            e.changes.forEach { it.consume() }
                        }
                    } while (e.changes.any { it.pressed })
                    if (two) { pinch.settle(scope, 1f, spring(0.72f, 60f)); pan.settle(scope, 0f, spring(0.72f, 60f)) }
                }
            }
            .draggable(
                rememberDraggableState { d -> pan.drag(d / 900f / (1f + abs(pan.value) * 9f), -0.6f, 0.6f) }, Orientation.Horizontal,
                onDragStopped = { pan.settle(scope, 0f, spring(0.6f, 60f)) },
            ),
    ) {
        for (g in if (from.id != to.id) listOf(from, to) else listOf(to)) key(g.id) {
            val entering = g.id == to.id
            val land = landOf(g.cat)
            Box(Modifier.fillMaxSize().graphicsLayer { if (from.id != to.id && entering) alpha = ((turn.value - 0.10f) / 0.65f).coerceIn(0f, 1f) }) {
                Relief(
                    "asset:" + land.asset, Modifier.fillMaxSize(), time, land.weather, hour, 0.80f,
                    lamp = { if (current == null || !entering) null else land.at(grown.value) to (1f - fly.value) * 0.8f },
                ) { view() }
                if (entering) Trail(g, land, steps, current, time, { grown.value }, { pulse.value }, { ((turn.value - 0.55f) / 0.45f).coerceIn(0f, 1f) * (1f - fly.value * fly.value) }, view) { i ->
                    haptics.select(); pick(if (i == focus) null else i)
                }
            }
        }
        Front(hour, { view().zoom }, { pan.value }, { scroll() })
    }
}

private fun stepFraction(g: Goal, v: Double): Float {
    val s = g.startValue ?: return if (v == g.target) 1f else 0f
    return if (g.target == s) 1f else ((v - s) / (g.target - s)).toFloat().coerceIn(0f, 1f)
}

@Composable
private fun Trail(
    g: Goal, land: Land, steps: List<Double>, current: Double?, time: () -> Float, grown: () -> Float, pulse: () -> Float, shown: () -> Float, view: () -> View, onStep: (Int) -> Unit,
) {
    val art by rememberArt("asset:" + land.asset)
    val a = art ?: return
    val tilt = LocalTilt.current
    val measurer = rememberTextMeasurer(32)
    val fractions = remember(g, steps) { steps.map { stepFraction(g, it) } }
    val depths = remember(a, land) { FloatArray(land.trail.size) { a.depthAt(land.trail[it]) } }
    val tap by rememberUpdatedState(onStep)
    Spacer(
        Modifier.fillMaxSize()
            .pointerInput(g.id, fractions, a) {
                detectTapGestures { o ->
                    val s = Size(size.width.toFloat(), size.height.toFloat())
                    fun spot(i: Int) = a.project(land.at(fractions[i]), view(), tilt.value, s, density)
                    val i = fractions.indices.minByOrNull { (spot(it) - o).getDistance() } ?: return@detectTapGestures
                    if ((spot(i) - o).getDistance() < 44.dp.toPx()) tap(i) else tap(-1)
                }
            }
            .drawWithCache {
                val style = T.Sub.copy(shadow = Shadow(C.Night.copy(alpha = 0.85f), Offset(0f, 1.5f * density), 9f * density))
                val labels = steps.map { measurer.measure(it.fr(), style) }
                // Chaque valeur choisit, autour de son étape, la place où elle ne couvre pas le sentier.
                val plain = View(zoom = 1.05f, top = 40f * density)
                val still = land.trail.mapIndexed { i, q -> a.project(q, depths[i], plain, Offset.Zero, size, density) }
                val places = labels.mapIndexed { i, t ->
                    val s = land.at(fractions[i]).let { a.project(it, plain, Offset.Zero, size, density) }
                    val w = t.size.width.toFloat(); val h = t.size.height.toFloat(); val g = 13f * density
                    if (i == labels.lastIndex) Offset(if (s.x + 30 * density + w > size.width - 8 * density) -w - g else 30f * density, -h - 12f * density)
                    else listOf(
                        Offset(g, -h * 0.55f), Offset(-w - g, -h * 0.55f), Offset(g, -h * 1.02f), Offset(-w - g, -h * 1.02f), Offset(g, 0f), Offset(-w - g, 0f),
                        Offset(-w / 2, -h - 9f * density), Offset(-w / 2, 9f * density),
                    ).minBy { o ->
                        val x0 = s.x + o.x; val y0 = s.y + o.y
                        val covered = still.count { it.x > x0 - 5 * density && it.x < x0 + w + 5 * density && it.y > y0 + h * 0.10f && it.y < y0 + h * 0.90f }
                        covered * 10 + (if (x0 < 12 * density || x0 + w > size.width - 12 * density) 1000 else 0) + (if (y0 + h > size.height - 92 * density) 40 else 0)
                    }
                }
                val whole = Path()
                val seen = Path()
                val d = density
                val pts = Array(land.trail.size) { Offset.Zero }
                onDrawBehind {
                    val v = shown()
                    if (v <= 0.01f) return@onDrawBehind
                    val cam = view()
                    val lean = tilt.value
                    for (i in pts.indices) pts[i] = a.project(land.trail[i], depths[i], cam, lean, size, d)
                    fun on(f: Float): Offset { val s = land.along(f).coerceIn(0f, 1f) * Land.POINTS; val i = s.toInt().coerceAtMost(Land.POINTS - 1); return pts[i] + (pts[i + 1] - pts[i]) * (s - i) }
                    whole.rewind(); whole.moveTo(pts[0].x, pts[0].y)
                    for (i in 1 until pts.size) whole.lineTo(pts[i].x, pts[i].y)
                    val foot = pts[0]
                    val step = on(0f)
                    fun fade(c: Color, al: Float) = Brush.verticalGradient(listOf(c.copy(alpha = al * v), Color.Transparent), step.y, maxOf(foot.y, step.y + 1f))
                    // Une ombre portée ancre le tracé dans la roche, puis la ligne en attente.
                    drawPath(whole, fade(C.Night, 0.42f), style = Stroke(4.6f * d, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    drawPath(whole, fade(C.Ivory, 0.50f), style = Stroke(1.5f * d, cap = StrokeCap.Round, join = StrokeJoin.Round))

                    val f = grown()
                    if (current != null) {
                        val end = land.along(f) * Land.POINTS
                        seen.rewind(); seen.moveTo(pts[0].x, pts[0].y)
                        for (i in 1..end.toInt().coerceAtMost(pts.lastIndex)) seen.lineTo(pts[i].x, pts[i].y)
                        on(f).let { seen.lineTo(it.x, it.y) }
                        val k = 0.75f + 0.25f * cam.zoom
                        fun line(c: Color, al: Float, w: Float) = drawPath(seen, fade(c, al), style = Stroke(w * d * k, cap = StrokeCap.Round, join = StrokeJoin.Round), blendMode = BlendMode.Plus)
                        line(C.Glacier, 0.07f, 15f); line(C.Glacier, 0.20f, 6.5f)
                        drawPath(seen, fade(Color(0xFFEAFDFF), 1f), style = Stroke(2.5f * d * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        // Des lueurs montent vers la position actuelle : le chemin fait continue de porter.
                        if (f > 0.05f) for (n in 0 until 3) {
                            val s = ((time() * 0.085f + n / 3f) % 1f)
                            light(on(f * s), 2.6f * d * k, v * sin(s * 3.1416f))
                        }
                    }
                    fractions.forEachIndexed { i, s ->
                        // Les étapes apparaissent l'une après l'autre, du pied vers le sommet.
                        val born = ((v * 1.6f) - s * 0.6f).coerceIn(0f, 1f)
                        val at = on(s)
                        val reached = current != null && f >= s - 0.004f
                        if (reached) light(at, 4.8f * d * born, born) else {
                            drawCircle(C.Night.copy(alpha = 0.80f * born), 6f * d, at)
                            drawCircle(C.Ivory.copy(alpha = 0.95f * born), 4.8f * d * born, at, style = Stroke(1.6f * d))
                        }
                        val text = labels[i]
                        val top = i == fractions.lastIndex
                        drawText(text, C.Ivory, at + places[i], alpha = born * (if (reached || top) 1f else 0.82f))
                    }
                    flag(on(1f), time(), v, d, current != null && f >= 0.999f)
                    if (current != null && f > 0.004f && f < 0.996f) light(on(f), 6.8f * d, v)
                    val p = pulse()
                    if (p > 0f && current != null) drawCircle(C.Glacier.copy(alpha = 0.6f * (1 - p) * v), (7 + 26 * p) * d, on(f), style = Stroke(1.3f * d))
                }
            },
    )
}

private fun DrawScope.light(at: Offset, r: Float, a: Float) {
    if (r <= 0f || a <= 0f) return
    drawCircle(Brush.radialGradient(listOf(C.Glacier.copy(alpha = 0.42f * a), Color.Transparent), at, r * 3.2f), r * 3.2f, at, blendMode = BlendMode.Plus)
    drawCircle(Color(0xFFE6FCFF).copy(alpha = a), r, at)
}

private fun DrawScope.flag(at: Offset, time: Float, a: Float, d: Float, reached: Boolean) {
    val h = 34f * d
    val top = Offset(at.x, at.y - h)
    val color = if (reached) Color(0xFFE6FCFF) else C.Glacier
    drawLine(color.copy(alpha = a), at, top, 1.6f * d, StrokeCap.Round)
    val w = sin(time * 3.6f) * 1.9f * d
    val x = sin(time * 3.6f + 1.7f) * 2.4f * d
    val cloth = Path().apply {
        moveTo(top.x, top.y)
        cubicTo(top.x + 8 * d, top.y + 2 * d + w, top.x + 15 * d, top.y + 3 * d - x, top.x + 22 * d, top.y + 7 * d + x)
        cubicTo(top.x + 14 * d, top.y + 10 * d - w, top.x + 7 * d, top.y + 12 * d + w, top.x, top.y + 14 * d)
        close()
    }
    drawPath(cloth, Brush.linearGradient(listOf(color.copy(alpha = a), color.copy(alpha = a * 0.62f)), top, top + Offset(22 * d, 10 * d)))
}

/** Le tout premier plan : pins et rochers, tenus près de l'œil. Ils bougent plus que la montagne, c'est ce qui creuse l'image. */
@Composable
private fun Front(hour: Float, zoom: () -> Float, pan: () -> Float, scroll: () -> Float) {
    val context = LocalContext.current
    val tilt = LocalTilt.current
    val image by produceState<ImageBitmap?>(null) {
        value = withContext(Dispatchers.IO) { BitmapFactory.decodeResource(context.resources, R.drawable.fg_front, BitmapFactory.Options().apply { inScaled = false })?.asImageBitmap() }
    }
    val night = ColorFilter.tint(lerp(Color.White, Color(0xFF9A7D92), nightAt(hour)), BlendMode.Modulate)
    val i = image ?: return
    Spacer(Modifier.fillMaxSize().drawBehind {
        val z = 1.10f + (zoom() - 1.05f) * 0.85f
        val w = size.width * z
        val h = w * i.height / i.width
        val x = (size.width - w) / 2 + tilt.value.x * 15.dp.toPx() + pan() * size.width * 1.5f
        val y = size.height - h * (1f - 0.02f) + (z - 1.10f) * size.height * 0.42f + (tilt.value.y * 9.dp.toPx()).coerceAtLeast(0f) + scroll() * 0.12f
        drawImage(i, IntOffset.Zero, IntSize(i.width, i.height), IntOffset(x.toInt(), y.toInt()), IntSize(w.toInt(), h.toInt()), colorFilter = night, filterQuality = FilterQuality.Low)
        // Le sol se perd dans la nuit de la page.
        val from = size.height - 74.dp.toPx()
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, C.Night), from, size.height), Offset(0f, from), Size(size.width, size.height - from))
    })
}
