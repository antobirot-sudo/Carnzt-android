package app.lockin.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.lockin.data.Goal
import app.lockin.data.Planner
import app.lockin.data.Progress
import app.lockin.data.fr
import app.lockin.data.full
import app.lockin.data.short
import app.lockin.data.withUnit
import app.lockin.ui.AppVm
import app.lockin.ui.kit.GoldButton
import app.lockin.ui.kit.Ic
import app.lockin.ui.kit.Rolling
import app.lockin.ui.kit.Sheet
import app.lockin.ui.kit.Txt
import app.lockin.ui.theme.C
import app.lockin.ui.theme.LocalHaptics
import app.lockin.ui.theme.LocalReduce
import app.lockin.ui.theme.T
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

private fun Progress.day(): LocalDate = Instant.ofEpochMilli(createdAt).atZone(ZoneId.systemDefault()).toLocalDate()

/** La valeur dans le temps, avec la cible en pointillé. [history] arrive de la plus récente à la plus ancienne. */
@Composable
fun Curve(goal: Goal, history: List<Progress>, modifier: Modifier, detailed: Boolean = false, onScrub: ((Progress?) -> Unit)? = null) {
    val haptics = LocalHaptics.current
    val calm = LocalReduce.current
    val points = remember(history) { history.sortedBy { it.createdAt } }
    val drawn = remember { Animatable(0f) }
    var held by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(points.size) { if (calm) drawn.snapTo(1f) else { drawn.snapTo(0f); drawn.animateTo(1f, tween(1100, 200, FastOutSlowInEasing)) } }
    val spoken = if (points.isEmpty()) "Aucune mesure" else points.takeLast(8).joinToString { it.value.withUnit(goal.unit) + " le " + it.day().short() }
    fun xs(): List<Float> {
        val a = points.first().createdAt; val span = (points.last().createdAt - a).toFloat()
        // Plusieurs mesures la même heure : elles se répartissent pour rester lisibles.
        return if (span < 3_600_000f) points.indices.map { it / points.lastIndex.coerceAtLeast(1).toFloat() } else points.map { (it.createdAt - a) / span }
    }
    Spacer(
        modifier.semantics { contentDescription = "Courbe : $spoken. Cible ${goal.target.withUnit(goal.unit)}." }
            .then(if (onScrub == null) Modifier else Modifier.pointerInput(points) {
                awaitEachGesture {
                    if (points.size < 2) return@awaitEachGesture
                    val x = xs()
                    fun pick(px: Float) {
                        val i = x.indices.minBy { abs(x[it] * size.width - px) }
                        if (i != held) { held = i; haptics.notch(); onScrub(points[i]) }
                    }
                    val down = awaitFirstDown(); down.consume(); pick(down.position.x)
                    while (true) { val e = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break; if (!e.pressed) break; e.consume(); pick(e.position.x) }
                    held = null; onScrub(null)
                }
            })
            .drawWithCache {
                val d = density
                val pad = (if (detailed) 14f else 9f) * d
                val all = points.map { it.value } + goal.target + listOfNotNull(goal.startValue)
                val lo = all.min(); val span = (all.max() - lo).takeIf { it > 0 } ?: 1.0
                fun y(v: Double) = pad + ((size.height - 2 * pad) * (1 - (v - lo) / span)).toFloat()
                val inset = 5f * d
                val pts = if (points.isEmpty()) emptyList() else xs().mapIndexed { i, x -> Offset(if (points.size == 1) size.width / 2 else inset + x * (size.width - 2 * inset), y(points[i].value)) }
                val p = Path(); val area = Path()
                if (pts.size > 1) {
                    p.moveTo(pts[0].x, pts[0].y)
                    for (i in 1..pts.lastIndex) { val a = pts[i - 1]; val b = pts[i]; val m = (a.x + b.x) / 2; p.cubicTo(m, a.y, m, b.y, b.x, b.y) }
                    area.addPath(p); area.lineTo(pts.last().x, size.height); area.lineTo(pts[0].x, size.height); area.close()
                }
                val goalY = y(goal.target)
                onDrawBehind {
                    drawLine(C.Glacier.copy(alpha = 0.55f), Offset(0f, goalY), Offset(size.width, goalY), 1f * d, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * d, 5f * d)))
                    if (pts.isEmpty()) return@onDrawBehind
                    clipRect(right = size.width * drawn.value + 2f * d) {
                        if (pts.size > 1) {
                            drawPath(area, Brush.verticalGradient(listOf(C.Gold.copy(alpha = 0.30f), Color.Transparent), pts.minOf { it.y }, size.height))
                            drawPath(p, C.Gold.copy(alpha = 0.16f), style = Stroke(8f * d, cap = StrokeCap.Round, join = StrokeJoin.Round), blendMode = BlendMode.Plus)
                            drawPath(p, Brush.horizontalGradient(listOf(C.Copper, C.Gold, C.Glow)), style = Stroke(2.2f * d, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                        if (detailed && pts.size < 40) pts.forEach { drawCircle(C.Night, 3.6f * d, it); drawCircle(C.Glow, 2.4f * d, it) }
                        drawCircle(Brush.radialGradient(listOf(C.Glacier.copy(alpha = 0.6f), Color.Transparent), pts.last(), 12f * d), 12f * d, pts.last(), blendMode = BlendMode.Plus)
                        drawCircle(Color(0xFFE6FCFF), 3.6f * d, pts.last())
                    }
                    held?.let { i ->
                        val o = pts[i]
                        drawLine(Brush.verticalGradient(listOf(Color.Transparent, C.Glacier, Color.Transparent)), Offset(o.x, 0f), Offset(o.x, size.height), 1.2f * d)
                        drawCircle(C.Glacier.copy(alpha = 0.3f), 13f * d, o); drawCircle(Color.White, 5f * d, o)
                    }
                }
            },
    )
}

/** Le suivi en grand : le doigt parcourt les mesures, et le rythme réel dit où il mène. */
@Composable
fun ChartSheet(goal: Goal, history: List<Progress>, current: Double?, onAdd: () -> Unit, onDismiss: () -> Unit) = Sheet("Suivi", onDismiss) { close ->
    var held by remember { mutableStateOf<Progress?>(null) }
    val shown = held?.value ?: current
    Txt(goal.title, T.Value, color = C.Gold, maxLines = 1)
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Bottom) {
        if (shown != null) Rolling(shown.fr(), T.Hero) else Txt("À mesurer", T.Heading)
        Column(Modifier.padding(start = 16.dp, bottom = 8.dp)) {
            Txt(held?.day()?.full() ?: "Aujourd'hui", T.Small, color = C.Soft)
            Txt("Cible ${goal.target.withUnit(goal.unit)}", T.Small, color = C.Glacier)
        }
    }
    Curve(goal, history, Modifier.fillMaxWidth().height(220.dp).padding(top = 14.dp), detailed = true) { held = it }
    if (history.size > 1) Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Txt(history.last().day().short(), T.Tiny, color = C.Mute); Spacer(Modifier.weight(1f)); Txt(history.first().day().short(), T.Tiny, color = C.Mute)
    }
    Spacer(Modifier.height(18.dp))
    val start = goal.startValue
    val eta = remember(history) { Planner.projection(history.map { it.day().toEpochDay() to it.value }, goal.target) }
    val since = if (current != null && start != null) current - start else null
    if (since != null && history.isNotEmpty()) Txt("${if (since >= 0) "+" else "−"}${abs(since).withUnit(goal.unit.takeIf { !it.startsWith("/") }.orEmpty())} depuis le départ, en ${history.size} mesure${if (history.size > 1) "s" else ""}.", T.Body)
    Txt(
        when {
            current != null && start != null && Planner.fraction(goal, current) == 1f -> "Cible atteinte."
            eta != null -> "À ce rythme, la cible serait atteinte vers le ${LocalDate.ofEpochDay(eta).full()}. C'est une projection sur tes ${history.size} mesures."
            history.size < 3 -> "À partir de trois mesures sur une semaine, une projection apparaîtra ici."
            else -> "Le rythme actuel ne permet pas encore d'estimer une date."
        }, T.Body, Modifier.padding(top = 4.dp), C.Soft,
    )
    Spacer(Modifier.height(20.dp))
    GoldButton("Ajouter une mesure", icon = Ic.PLUS) { close(); onAdd() }
}
