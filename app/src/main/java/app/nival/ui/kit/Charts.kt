package app.nival.ui.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.nival.ui.theme.C
import app.nival.ui.theme.LocalHaptics
import app.nival.ui.theme.LocalMotion
import app.nival.ui.theme.LocalTone
import app.nival.ui.theme.T
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Pas de graduation lisible pour couvrir [max] en trois ou quatre intervalles. */
fun niceStep(max: Double, steps: List<Double>): Double = steps.firstOrNull { ceil(max / it) <= 4 } ?: (ceil(max / 4 / steps.last()) * steps.last())

val MinuteSteps = listOf(5.0, 10.0, 15.0, 30.0, 60.0, 120.0, 180.0, 240.0, 300.0, 600.0, 1200.0)
val MlSteps = listOf(100.0, 250.0, 500.0, 750.0, 1000.0)
val PlainSteps = listOf(1.0, 2.0, 5.0, 10.0, 20.0, 25.0, 50.0, 100.0, 200.0, 500.0, 1000.0)

/** Une valeur d'un graphique : [value] nul = aucune donnée ce jour-là. */
data class Point(val label: String, val value: Double?, val name: String = label)

/**
 * Histogramme NIVAL. Toucher ou glisser : une ligne et une bulle donnent la valeur exacte, un cran par date.
 * Absence de donnée = point creux ; zéro mesuré = trait plein sur la base.
 */
@Composable
fun Bars(
    points: List<Point>, steps: List<Double>, axis: (Double) -> String, exact: (Double) -> String, modifier: Modifier = Modifier, height: Dp? = 176.dp,
    band: ClosedFloatingPointRange<Double>? = null, goal: Double? = null, curve: Boolean = false, floor: Double = 0.0, label: String = "Graphique", missing: String = "Pas de donnée", onPick: (Boolean) -> Unit = {},
) {
    val tone = LocalTone.current; val h = LocalHaptics.current; val motion = LocalMotion.current; val tm = rememberTextMeasurer(); val list by rememberUpdatedState(points)
    val step = remember(points, steps) { niceStep(((points.maxOfOrNull { it.value ?: 0.0 } ?: 0.0).let { maxOf(it, goal ?: 0.0) } - floor).coerceAtLeast(steps.first()), steps) }
    val top = remember(points, step) { val m = maxOf(points.maxOfOrNull { it.value ?: floor } ?: floor, goal ?: floor) - floor; floor + step * ceil((m / step).coerceAtLeast(1.0) - 1e-9) }
    var old by remember { mutableStateOf<List<Double>>(emptyList()) }; var oldTop by remember { mutableStateOf(top) }; val p = remember { Animatable(0f) }; var shown by remember { mutableStateOf<List<Double>>(emptyList()) }
    // Changer de période : les anciennes hauteurs se déforment vers les nouvelles, sans repartir de zéro.
    LaunchedEffect(points) {
        old = shown.ifEmpty { points.map { floor } }; oldTop = top; p.snapTo(if (motion.reduced) 1f else 0f); p.animateTo(1f, tween(520, easing = FastOutSlowInEasing)); shown = points.map { it.value ?: floor }
    }
    var pick by remember(points.size, points.firstOrNull()?.name) { mutableStateOf<Int?>(null) }
    val left = 52.dp; val told by rememberUpdatedState(onPick); LaunchedEffect(pick != null) { told(pick != null) }
    BoxWithConstraints(modifier.fillMaxWidth().then(if (height != null) Modifier.height(height) else Modifier).semantics { contentDescription = label + " : " + points.filter { it.value != null }.joinToString { "${it.name} ${exact(it.value!!)}" }.ifEmpty { missing } }) {
        val full = maxWidth
        Spacer(Modifier.fillMaxSize().pointerInput(points.size) {
            awaitEachGesture {
                val d = awaitFirstDown(); var sx = 0f; var sy = 0f; var drag = false; val had = pick
                fun at(x: Float): Int? { val l = left.toPx(); if (list.isEmpty() || size.width <= l) return null; return ((x - l) / (size.width - l) * list.size).toInt().coerceIn(0, list.lastIndex) }
                while (true) {
                    val e = awaitPointerEvent().changes.firstOrNull { it.id == d.id } ?: break
                    if (e.isConsumed && !drag) break
                    sx += e.positionChange().x; sy += e.positionChange().y
                    if (!drag && abs(sy) > viewConfiguration.touchSlop && abs(sy) > abs(sx)) break
                    if (!drag && abs(sx) > viewConfiguration.touchSlop) drag = true
                    if (drag) { e.consume(); val i = at(e.position.x); if (i != pick) { pick = i; h.notch() } }
                    if (!e.pressed) { if (!drag) { val i = at(e.position.x); pick = if (i == had) null else i; h.notch() }; e.consume(); break }
                }
            }
        }.drawWithCache {
            val l = left.toPx(); val base = size.height - 26.dp.toPx(); val head = 10.dp.toPx(); val n = points.size.coerceAtLeast(1); val slot = (size.width - l) / n; val bw = minOf(slot * .70f, 30.dp.toPx()).coerceAtLeast(2f)
            val small = T.Tiny.copy(color = tone.soft); val count = ((top - floor) / step).roundToInt()
            val ticks = (0..count).map { tm.measure(axis(floor + it * step), small) }
            val every = when { n <= 14 -> 1; n <= 31 -> 5; else -> 1 }
            val names = points.mapIndexed { i, q -> if (n > 12 && points[0].label.length > 2 && i % 4 != 0) null else if (n in 15..31 && i % every != 0) null else tm.measure(q.label, T.Tiny.copy(color = tone.text), maxLines = 1) }
            val fill = if (tone.dark) Brush.verticalGradient(listOf(Color(0xFFFAD9C9), Color(0xFFC9727F)), head, base) else Brush.verticalGradient(listOf(Color(0xFF8E1840), Color(0xFFA42649), Color(0xFFDB94A6)), head, base)
            onDrawBehind {
                fun y(v: Double, t: Double) = (base - (base - head) * ((v - floor) / (t - floor)).coerceIn(0.0, 1.05)).toFloat()
                val f = p.value
                if (band != null && band.start < top) { val a = y(band.endInclusive.coerceAtMost(top), top); val b = y(band.start, top); drawRect(tone.accent.copy(alpha = if (tone.dark) .14f else .08f), Offset(l, a), Size(size.width - l, b - a)) }
                ticks.forEachIndexed { i, t -> val yy = y(floor + i * step, top); drawLine(tone.line, Offset(l, yy), Offset(size.width, yy), 1.dp.toPx()); drawText(t, topLeft = Offset(l - 10.dp.toPx() - t.size.width, yy - t.size.height / 2)) }
                if (goal != null) { val yy = y(goal, top); drawLine(tone.accent.copy(alpha = .8f), Offset(l, yy), Offset(size.width, yy), 1.4.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))) }
                val line = Path(); var pen = false; val dots = ArrayList<Offset>()
                points.forEachIndexed { i, q ->
                    val cx = l + slot * (i + .5f); val v = q.value
                    // Hauteur de départ lue dans l'ancienne série, au même endroit du graphique.
                    val from = if (old.isEmpty()) floor else { val s = (i + .5f) / n * old.size - .5f; val a = s.toInt().coerceIn(0, old.lastIndex); val b = (a + 1).coerceAtMost(old.lastIndex); old[a] + (old[b] - old[a]) * (s - a).coerceIn(0f, 1f) }
                    val now = from + ((v ?: floor) - from) * f; val yy = y(now, top); val dim = if (pick == null || pick == i) 1f else .42f
                    if (curve) { if (v == null) pen = false else { if (pen) line.lineTo(cx, yy) else line.moveTo(cx, yy); pen = true; dots += Offset(cx, yy) } }
                    else if (v != null || f < 1f) {
                        val tall = base - yy
                        if (tall > 2.dp.toPx()) { val r = CornerRadius(minOf(bw / 3.2f, 7.dp.toPx())); drawPath(Path().apply { addRoundRect(RoundRect(cx - bw / 2, yy, cx + bw / 2, base, r, r, CornerRadius.Zero, CornerRadius.Zero)) }, fill, dim) }
                        else if (v != null) drawLine(tone.accent.copy(alpha = .75f * dim), Offset(cx - bw * .3f, base), Offset(cx + bw * .3f, base), 2.4.dp.toPx(), StrokeCap.Round)
                    } else if (n <= 31) drawCircle(tone.soft.copy(alpha = .35f * dim), 2.dp.toPx(), Offset(cx, base - 6.dp.toPx()), style = Stroke(1.dp.toPx()))
                    names[i]?.let { drawText(it, topLeft = Offset((cx - it.size.width / 2).coerceAtMost(size.width - it.size.width), base + 8.dp.toPx()), alpha = if (pick == i) 1f else .85f) }
                }
                if (curve) { drawPath(line, tone.accent, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)); if (n <= 40) dots.forEach { drawCircle(if (tone.dark) Color(0xFF3A1730) else Color(0xFFF1F3F9), 5.dp.toPx(), it); drawCircle(tone.accent, 3.4.dp.toPx(), it) } }
                pick?.let { i -> if (i in points.indices) { val cx = l + slot * (i + .5f); drawLine(tone.accent.copy(alpha = .55f), Offset(cx, 0f), Offset(cx, base), 1.2.dp.toPx()); drawCircle(tone.accent, 3.dp.toPx(), Offset(cx, points[i].value?.let { y(it, top) } ?: base)) } }
            }
        })
        val i = pick
        if (i != null && i in points.indices) {
            val q = points[i]; val w = 132.dp; val cx = left + (full - left) * ((i + .5f) / points.size)
            val x = remember { Animatable(cx.value) }; LaunchedEffect(cx) { if (motion.reduced) x.snapTo(cx.value) else x.animateTo(cx.value, spring(.75f, 700f)) }
            Column(Modifier.offset { IntOffset((x.value.dp - w / 2).coerceIn(0.dp, full - w).roundToPx(), (-34).dp.roundToPx()) }.widthIn(w, w).pane(18.dp, if (tone.dark) Color(0xF03C1B33) else Color(0xF2F8F5F9)).padding(horizontal = 12.dp, vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Txt(q.name, T.Tiny, tone.soft, maxLines = 1)
                if (q.value == null) Txt(missing, T.Label, maxLines = 1) else Rolling(exact(q.value), T.Item, color = { tone.title })
            }
        }
    }
}

/** Frise d'une nuit : temps au lit, endormissement, éveils. Les phases n'apparaissent que si un appareil les a mesurées. */
@Composable
fun NightBar(start: Long, end: Long, asleep: Long?, awakeMin: Int, stages: String, modifier: Modifier = Modifier) {
    val tone = LocalTone.current; val grow = remember(start, end) { Animatable(0f) }; val motion = LocalMotion.current
    LaunchedEffect(start, end) { grow.animateTo(1f, tween(if (motion.reduced) 1 else 700, easing = FastOutSlowInEasing)) }
    val parts = remember(stages) { stages.split(';').mapNotNull { s -> s.split('-').takeIf { it.size == 3 }?.let { Triple(it[0].toLongOrNull() ?: return@mapNotNull null, it[1].toLongOrNull() ?: return@mapNotNull null, it[2]) } } }
    Box(modifier.fillMaxWidth().height(34.dp)) {
        Spacer(Modifier.fillMaxSize().drawWithCache {
            val r = CornerRadius(size.height / 2); val clip = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, r)) }; val span = (end - start).coerceAtLeast(1).toFloat()
            onDrawBehind {
                drawPath(clip, tone.accent.copy(alpha = if (tone.dark) .20f else .16f))
                drawContext.canvas.save(); drawContext.canvas.clipPath(clip)
                fun seg(a: Long, b: Long, c: Color) { val x0 = (a - start) / span * size.width; val x1 = (b - start) / span * size.width; drawRect(c, Offset(x0, 0f), Size(((x1 - x0) * grow.value).coerceAtLeast(0f), size.height)) }
                if (parts.isNotEmpty()) parts.forEach { (a, b, k) -> seg(a, b, when (k) { "profond" -> Color(0xFF8E4A66); "paradoxal" -> Color(0xFFF3C9BC); "léger" -> Color(0xFFC98299); else -> Color(0x40F5D4C0) }) }
                else {
                    val a = asleep ?: start; val body = if (tone.dark) Brush.horizontalGradient(listOf(Color(0xFFB5607A), Color(0xFFF0C0B4))) else Brush.horizontalGradient(listOf(C.Bordeaux, Color(0xFFD58A9C)))
                    val x0 = (a - start) / span * size.width
                    // Le temps éveillé déclaré n'a pas d'heure connue : il est retiré en fin de barre, hachuré, jamais placé au hasard.
                    val awake = (awakeMin * 60_000L / span * size.width).coerceIn(0f, size.width - x0); val x1 = size.width - awake
                    drawRect(body, Offset(x0, 0f), Size(((x1 - x0) * grow.value).coerceAtLeast(0f), size.height))
                    if (awake > 2) { var x = x1; while (x < size.width + size.height) { drawLine(tone.accent.copy(alpha = .5f), Offset(x, size.height), Offset(x + size.height * .6f, 0f), 1.dp.toPx()); x += 6.dp.toPx() } }
                }
                drawContext.canvas.restore()
                drawPath(clip, Brush.verticalGradient(listOf(Color.White.copy(alpha = .22f), Color.Transparent))); drawPath(clip, tone.rim.copy(alpha = tone.rim.alpha * .8f), style = Stroke(1.dp.toPx()))
            }
        })
    }
}
