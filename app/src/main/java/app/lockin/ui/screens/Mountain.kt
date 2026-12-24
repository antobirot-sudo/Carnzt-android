package app.lockin.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import app.lockin.data.Category
import app.lockin.data.Goal
import app.lockin.data.Planner
import app.lockin.data.fr
import app.lockin.ui.kit.Mist
import app.lockin.ui.kit.Photo
import app.lockin.ui.kit.grain
import app.lockin.ui.kit.melt
import app.lockin.ui.theme.C
import app.lockin.ui.theme.LocalHaptics
import app.lockin.ui.theme.LocalReduce
import app.lockin.ui.theme.T
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/** Un paysage et le sentier qui suit son relief, en coordonnées relatives à la photo. */
class Land(val asset: String, val aspect: Float, vararg xy: Float) {
    val points = xy.toList().chunked(2) { Offset(it[0], it[1]) }

    /** Courbe de Catmull-Rom passant par chaque point relevé sur la montagne. */
    fun path(size: Size): Path {
        val p = points.map { Offset(it.x * size.width, it.y * size.height) }
        return Path().apply {
            moveTo(p[0].x, p[0].y)
            for (i in 0 until p.lastIndex) {
                val a = p[(i - 1).coerceAtLeast(0)]
                val b = p[i]
                val c = p[i + 1]
                val d = p[(i + 2).coerceAtMost(p.lastIndex)]
                val u = b + (c - a) / 6f
                val v = c - (d - b) / 6f
                cubicTo(u.x, u.y, v.x, v.y, c.x, c.y)
            }
        }
    }
}

private val ECOLE = Land(
    "land_ecole", 1.607f, .057f, .838f, .095f, .791f, .215f, .773f, .368f, .745f, .431f, .703f, .391f, .671f, .359f, .650f, .391f, .614f, .482f, .593f,
    .589f, .583f, .698f, .579f, .757f, .546f, .732f, .512f, .664f, .494f, .610f, .477f, .652f, .459f, .743f, .441f, .795f, .409f, .777f, .378f, .746f, .350f,
)
private val BOUTIQUE = Land(
    "land_boutique", 1.523f, .06f, .835f, .12f, .790f, .25f, .745f, .42f, .705f, .57f, .660f, .655f, .605f, .58f, .553f, .41f, .527f, .27f, .486f, .29f, .440f,
    .44f, .424f, .585f, .408f, .575f, .374f, .505f, .350f, .470f, .322f,
)
private val SPORT = Land(
    "land_sport", 1.489f, .06f, .855f, .13f, .805f, .28f, .768f, .46f, .735f, .60f, .688f, .555f, .632f, .37f, .604f, .25f, .562f, .33f, .518f, .465f, .492f,
    .505f, .456f, .455f, .424f, .525f, .396f, .635f, .384f, .665f, .350f, .720f, .312f,
)
private val PERSO = Land(
    "land_perso", 1.338f, .06f, .885f, .12f, .835f, .26f, .790f, .46f, .758f, .62f, .708f, .575f, .652f, .39f, .625f, .30f, .575f, .42f, .530f, .585f, .505f,
    .665f, .465f, .605f, .430f, .680f, .397f, .725f, .366f, .757f, .335f,
)

fun landOf(c: Category) = when (c) {
    Category.ECOLE -> ECOLE
    Category.BOUTIQUE -> BOUTIQUE
    Category.SPORT, Category.SCOUT -> SPORT
    else -> PERSO
}

/** Le début du sentier est hors étape : il amène l'œil jusqu'au premier point. */
private const val LEAD = 0.115f
private fun along(f: Float) = LEAD + (1f - LEAD) * f

private class Track(val path: Path, val measure: PathMeasure) {
    val length = measure.length
    fun at(f: Float): Offset = measure.getPosition(length * along(f).coerceIn(0f, 1f))
}

/**
 * La montagne d'un objectif. Glisser la décale, toucher une étape s'en approche. Le chemin lumineux ne couvre que la
 * progression réellement enregistrée.
 */
@Composable
fun Mountain(goal: Goal, current: Double?, drift: () -> Float, scroll: () -> Float, focus: Int?, onFocus: (Int?) -> Unit, modifier: Modifier = Modifier) {
    val calm = LocalReduce.current
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    var from by remember { mutableStateOf(goal) }
    var to by remember { mutableStateOf(goal) }
    val turn = remember { Animatable(1f) }
    val grown = remember { Animatable(0f) }
    val pulse = remember { Animatable(0f) }
    val wind = remember { Animatable(0f) }
    val pan = remember { Animatable(0f) }
    val zoom = remember { Animatable(0f) }
    var eye by remember { mutableStateOf(Offset(0.5f, 0.5f)) }
    val fraction = Planner.fraction(goal, current)
    val pick by rememberUpdatedState(onFocus)

    if (to.id == goal.id && to != goal) { to = goal; if (from.id == goal.id) from = goal }
    LaunchedEffect(goal.id) {
        if (goal.id != to.id) {
            from = to
            to = goal
            grown.snapTo(0f)
            turn.snapTo(0f)
            if (calm) turn.snapTo(1f) else turn.animateTo(1f, tween(950, easing = FastOutSlowInEasing))
            from = to
        }
        val f = fraction ?: 0f
        if (calm) grown.snapTo(f) else grown.animateTo(f, tween(500 + (900 * f).toInt(), easing = FastOutSlowInEasing))
    }
    LaunchedEffect(fraction) {
        val f = fraction ?: 0f
        if (goal.id == to.id && turn.value == 1f && kotlin.math.abs(f - grown.value) > 0.001f && grown.value > 0f || (f > 0f && grown.value == 0f && turn.value == 1f && !grown.isRunning)) {
            if (f > grown.value) haptics.climb()
            if (calm) grown.snapTo(f) else grown.animateTo(f, tween(900, easing = FastOutSlowInEasing))
        }
        // Trois respirations, puis le point reste posé.
        if (!calm) repeat(3) { pulse.snapTo(0f); pulse.animateTo(1f, tween(1500, easing = LinearEasing)); delay(250) }
        pulse.snapTo(0f)
    }
    LaunchedEffect(goal.id) { if (!calm) { wind.snapTo(0f); wind.animateTo(1f, tween(7000, easing = LinearEasing)) } }

    val steps = remember(to) { Planner.steps(to) }
    LaunchedEffect(focus, to.id) {
        if (focus != null) {
            val land = landOf(to.cat)
            val f = stepFraction(to, steps.getOrNull(focus) ?: to.target)
            val m = PathMeasure().apply { setPath(land.path(Size(1000f, 1000f * land.aspect)), false) }
            val at = m.getPosition(m.length * along(f))
            val aim = Offset(at.x / 1000f, at.y / (1000f * land.aspect))
            if (zoom.value < 0.05f) eye = aim
            else launch { val o = eye; Animatable(0f).animateTo(1f, spring(1f, 160f)) { eye = o + (aim - o) * value } }
        }
        zoom.animateTo(if (focus != null && !calm) 1f else 0f, spring(0.9f, 130f))
    }

    val summary = "Parcours ${to.cat.label} : étapes ${steps.joinToString { it.fr() }}. " + (current?.let { "Actuellement ${it.fr()}." } ?: "Aucune mesure pour l'instant.")
    Box(
        modifier.clipToBounds().semantics { contentDescription = summary }.draggable(
            rememberDraggableState { d -> scope.launch { pan.snapTo(pan.value + d * 0.35f / (1f + kotlin.math.abs(pan.value) / 90f)) } },
            Orientation.Horizontal,
            onDragStopped = { v -> pan.animateTo(0f, spring(0.55f, 70f), initialVelocity = v * 0.2f) },
        ),
    ) {
        val list = if (from.id != to.id) listOf(from, to) else listOf(to)
        for (g in list) androidx.compose.runtime.key(g.id) {
            val entering = g.id == to.id
            Box(Modifier.fillMaxSize().graphicsLayer {
                val v = turn.value
                val z = 1f + 0.42f * zoom.value
                var s = 1.06f * z
                if (from.id != to.id) {
                    if (entering) { alpha = ((v - 0.30f) / 0.5f).coerceIn(0f, 1f); s *= 1.16f - 0.16f * v }
                    else { alpha = 1f - ((v - 0.12f) / 0.5f).coerceIn(0f, 1f); s *= 1f + 0.14f * v }
                }
                scaleX = s; scaleY = s
                transformOrigin = TransformOrigin(0.5f + (eye.x - 0.5f) * zoom.value, 0.5f + (eye.y - 0.5f) * zoom.value)
                translationX = pan.value
                translationY = scroll() * 0.30f + (0.5f - eye.y) * size.height * 0.22f * zoom.value
            }) {
                Photo(if (g.photo != null && g.photo.startsWith("file:")) g.photo else "asset:" + landOf(g.cat).asset, Modifier.fillMaxSize())
                if (entering) Trail(g, steps, current, { grown.value }, { pulse.value }, { wind.value }, { turn.value }) { i -> haptics.select(); pick(if (i == focus) null else i) }
            }
        }
        // La brume passe entre les deux paysages pendant le changement.
        Mist(drift, Modifier.fillMaxSize().graphicsLayer {
            translationX = pan.value * 1.7f
            translationY = scroll() * 0.18f
            alpha = 0.34f + 0.66f * sin(turn.value * PI).toFloat()
            val s = 1.15f + 0.25f * zoom.value; scaleX = s; scaleY = s
        }, density = 0.8f, speed = 1.3f)
        Spacer(Modifier.fillMaxSize().melt(0.70f).grain())
    }
}

private fun stepFraction(g: Goal, v: Double): Float {
    val s = g.startValue ?: return if (v == g.target) 1f else 0f
    return if (g.target == s) 1f else ((v - s) / (g.target - s)).toFloat().coerceIn(0f, 1f)
}

@Composable
private fun Trail(
    g: Goal, steps: List<Double>, current: Double?, grown: () -> Float, pulse: () -> Float, wind: () -> Float, turn: () -> Float, onStep: (Int) -> Unit,
) {
    val measurer = rememberTextMeasurer(32)
    val land = landOf(g.cat)
    val fractions = remember(g, steps) { steps.map { stepFraction(g, it) } }
    val tap by rememberUpdatedState(onStep)
    Spacer(
        Modifier.fillMaxSize()
            .pointerInput(g.id, fractions) {
                detectTapGestures { o ->
                    val s = Size(size.width.toFloat(), size.height.toFloat())
                    val t = land.path(s).let { p -> Track(p, PathMeasure().apply { setPath(p, false) }) }
                    val i = fractions.indices.minByOrNull { (t.at(fractions[it]) - o).getDistance() } ?: return@detectTapGestures
                    if ((t.at(fractions[i]) - o).getDistance() < 44.dp.toPx()) tap(i) else tap(-1)
                }
            }
            .drawWithCache {
                val path = land.path(size)
                val track = Track(path, PathMeasure().apply { setPath(path, false) })
                val seen = Path()
                val labels = steps.map { measurer.measure(it.fr(), T.Sub) }
                val d = density
                onDrawBehind {
                    val v = ((turn() - 0.6f) / 0.4f).coerceIn(0f, 1f)
                    if (v == 0f) return@onDrawBehind
                    drawPath(path, Brush.verticalGradient(0f to C.Ivory.copy(alpha = 0.50f * v), 0.8f to C.Ivory.copy(alpha = 0.26f * v), 0.86f to Color.Transparent, endY = size.height), style = Stroke(1.3f * d, cap = StrokeCap.Round))

                    val f = grown()
                    if (current != null) {
                        seen.reset()
                        track.measure.getSegment(0f, track.length * along(f), seen, true)
                        val first = track.at(0f)
                        val fade = { c: Color, a: Float -> Brush.linearGradient(listOf(Color.Transparent, c.copy(alpha = a * v)), Offset(first.x - 60 * d, first.y + 34 * d), Offset(first.x - 4 * d, first.y)) }
                        drawPath(seen, fade(C.Glacier, 0.10f), style = Stroke(13f * d, cap = StrokeCap.Round), blendMode = BlendMode.Plus)
                        drawPath(seen, fade(C.Glacier, 0.22f), style = Stroke(6f * d, cap = StrokeCap.Round), blendMode = BlendMode.Plus)
                        drawPath(seen, fade(Color(0xFFEAFDFF), 1f), style = Stroke(2.3f * d, cap = StrokeCap.Round))
                    }
                    fractions.forEachIndexed { i, s ->
                        // Les étapes apparaissent l'une après l'autre, du pied vers le sommet.
                        val born = ((v * 1.6f) - s * 0.6f).coerceIn(0f, 1f)
                        val at = track.at(s)
                        val reached = current != null && f >= s - 0.004f
                        if (reached) light(at, 5.2f * d * born, born) else {
                            drawCircle(C.Night.copy(alpha = 0.75f * born), 5f * d, at)
                            drawCircle(C.Ivory.copy(alpha = 0.85f * born), 4.4f * d * born, at, style = Stroke(1.5f * d))
                        }
                        val text = labels[i]
                        val left = at.x > size.width * 0.62f && i != fractions.lastIndex || at.x > size.width * 0.80f
                        val tx = if (left) at.x - text.size.width - 15 * d else at.x + 14 * d
                        drawText(text, C.Ivory, Offset(tx, at.y - text.size.height - (if (i == fractions.lastIndex) -2f else 3f) * d), alpha = born * (if (reached || i == fractions.lastIndex) 1f else 0.72f))
                    }
                    flag(track.at(1f), wind(), v, d, current != null && f >= 0.999f)
                    if (current != null && f > 0.004f && f < 0.996f) light(track.at(f), 6.6f * d, v)
                    val p = pulse()
                    if (p > 0f && current != null) drawCircle(C.Glacier.copy(alpha = 0.55f * (1 - p) * v), (7 + 22 * p) * d, track.at(f), style = Stroke(1.2f * d))
                }
            },
    )
}

private fun DrawScope.light(at: Offset, r: Float, a: Float) {
    if (r <= 0f) return
    drawCircle(Brush.radialGradient(listOf(C.Glacier.copy(alpha = 0.55f * a), Color.Transparent), at, r * 3.4f), r * 3.4f, at, blendMode = BlendMode.Plus)
    drawCircle(Color(0xFFE6FCFF).copy(alpha = a), r, at)
}

private fun DrawScope.flag(at: Offset, wind: Float, a: Float, d: Float, reached: Boolean) {
    val h = 38f * d
    val top = Offset(at.x, at.y - h)
    val color = if (reached) Color(0xFFE6FCFF) else C.Glacier
    drawLine(color.copy(alpha = a), at, top, 1.6f * d, StrokeCap.Round)
    val calm = 1f - wind
    val w = sin(wind * 38f) * 3.2f * d * calm
    val cloth = Path().apply {
        moveTo(top.x, top.y)
        cubicTo(top.x + 9 * d, top.y + 3 * d + w, top.x + 16 * d, top.y + 3 * d - w, top.x + 24 * d, top.y + 8 * d + w * 0.6f)
        cubicTo(top.x + 15 * d, top.y + 11 * d - w, top.x + 8 * d, top.y + 13 * d + w * 0.5f, top.x, top.y + 16 * d)
        close()
    }
    drawPath(cloth, Brush.linearGradient(listOf(color.copy(alpha = a), color.copy(alpha = a * 0.62f)), top, top + Offset(24 * d, 12 * d)))
}
