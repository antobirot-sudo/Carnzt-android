package app.nival.ui.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.nival.R
import app.nival.data.F
import app.nival.ui.theme.C
import app.nival.ui.theme.LocalHaptics
import app.nival.ui.theme.LocalTone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** Un tour de cadran vaut cinq minutes : soixante crans de cinq secondes. */
const val TURN_MS = 300_000f

internal fun angleOf(p: Offset, c: Offset): Float = Math.toDegrees(atan2((p.x - c.x).toDouble(), (c.y - p.y).toDouble())).toFloat().let { if (it < 0) it + 360f else it }

/** Plus court chemin entre deux angles, signé. */
internal fun turn(from: Float, to: Float): Float { var d = to - from; while (d > 180) d -= 360; while (d < -180) d += 360; return d }

/**
 * Horloge de sport : lunette de métal, verre bombé, graduations fines, aiguille. [left] est lu à chaque image pendant
 * que le temps court. Tourner le doigt règle la durée, un cran par cinq secondes.
 */
@Composable
fun RestDial(left: () -> Float, total: Long, urgency: () -> Float, modifier: Modifier = Modifier, onTurn: (Long) -> Unit, content: @Composable BoxScope.() -> Unit) {
    val dial = art(R.drawable.cadran); val h = LocalHaptics.current; val act by rememberUpdatedState(onTurn); val now by rememberUpdatedState(left)
    Box(
        modifier.aspectRatio(1f).semantics {
            contentDescription = "Cadran, ${F.chrono(total)}"
            progressBarRangeInfo = ProgressBarRangeInfo(total / 1000f, 5f..3600f)
            setProgress { act((it * 1000).toLong() - now().toLong()); true }
        }.pointerInput(Unit) {
            awaitEachGesture {
                val d = awaitFirstDown(); val c = Offset(size.width / 2f, size.height / 2f)
                // Seule la couronne tourne : le centre laisse passer le défilement.
                val dist = hypot(d.position.x - c.x, d.position.y - c.y); if (dist < size.width * .26f || dist > size.width * .56f) return@awaitEachGesture
                d.consume(); var a = angleOf(d.position, c); var acc = 0f
                while (true) {
                    val e = awaitPointerEvent().changes.firstOrNull { it.id == d.id } ?: break
                    val b = angleOf(e.position, c); acc += turn(a, b); a = b; e.consume()
                    val n = (acc / 6f).toInt()
                    if (n != 0) { acc -= n * 6f; h.notch(); act(n * 5_000L) }
                    if (!e.pressed) break
                }
            }
        }.drawWithCache {
            val c = Offset(size.width / 2, size.height / 2); val r = size.width / 2 * .845f; val under = shade(Color(0x422A1B3A), 14.dp.toPx())
            onDrawBehind {
                val u = urgency().coerceIn(0f, 1f); val ms = left(); val sweep = (ms / TURN_MS) * 360f
                drawContext.canvas.nativeCanvas.drawCircle(c.x, c.y + 7.dp.toPx(), size.width / 2 * .97f, under)
                if (dial != null) drawImage(dial, IntOffset.Zero, IntSize(dial.width, dial.height), IntOffset.Zero, IntSize(size.width.roundToInt(), size.height.roundToInt()))
                else drawCircle(Color(0xFFF1EFF4), size.width / 2, c)
                val shown = sweep % 360f; val laps = (sweep / 360f).toInt()
                val w = 7.dp.toPx(); val ra = r - w * .2f
                val box = Offset(c.x - ra, c.y - ra); val sz = Size(ra * 2, ra * 2)
                if (laps > 0) drawArc(C.Rose, -90f, 360f, false, box, sz, style = Stroke(w))
                drawArc(Brush.sweepGradient(0f to C.Ruby, .5f to C.Bordeaux, 1f to C.Ruby, center = c), -90f, shown, false, box, sz, style = Stroke(w + 3.dp.toPx() * u, cap = StrokeCap.Round))
                ticks(c, r - 12.dp.toPx(), shown, laps > 0)
                // Aiguille : une ombre portée, un corps, un contrepoids.
                rotate(shown, c) {
                    val tip = c.y - r + 11.dp.toPx(); val base = c.y - size.width * .215f
                    drawLine(Color(0x33200818), Offset(c.x + 2.dp.toPx(), base), Offset(c.x + 2.dp.toPx(), tip + 2.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
                    drawLine(Brush.verticalGradient(listOf(C.Ruby, C.Deep), tip, base), Offset(c.x, base), Offset(c.x, tip), 2.6.dp.toPx(), StrokeCap.Round)
                }
                // Reflet du verre bombé.
                drawCircle(Brush.linearGradient(listOf(Color.White.copy(alpha = .34f), Color.Transparent), Offset(c.x - r, c.y - r), Offset(c.x + r * .1f, c.y + r * .1f)), r * .985f, c)
                if (u > 0) drawCircle(Brush.radialGradient(listOf(Color.Transparent, C.Ruby.copy(alpha = .30f * u)), c, r), r, c)
            }
        },
        Alignment.Center, content = content,
    )
}

private fun DrawScope.ticks(c: Offset, r: Float, lit: Float, all: Boolean) {
    for (i in 0 until 60) {
        val a = i * 6f * PI.toFloat() / 180f; val big = i % 12 == 0; val mid = i % 6 == 0
        val len = when { big -> 13.dp; mid -> 9.dp; else -> 5.dp }.toPx(); val on = all || i * 6f <= lit
        val d = Offset(sin(a), -cos(a))
        drawLine(if (on) C.Deep.copy(alpha = if (mid) .95f else .7f) else Color(0xFF4A5070).copy(alpha = if (mid) .55f else .28f), c + d * r, c + d * (r - len), (if (big) 2.2.dp else 1.2.dp).toPx(), StrokeCap.Round)
    }
}

/**
 * Anneau de nuit sur 24 heures : deux poignées de verre, coucher et réveil. Vibration tous les 5 minutes. Tirer l'arc
 * déplace la nuit entière.
 */
@Composable
fun SleepRing(bed: Int, wake: Int, modifier: Modifier = Modifier, onChange: (Int, Int) -> Unit, content: @Composable BoxScope.() -> Unit) {
    val tone = LocalTone.current; val h = LocalHaptics.current; val act by rememberUpdatedState(onChange); val b0 by rememberUpdatedState(bed); val w0 by rememberUpdatedState(wake)
    var grip by remember { mutableIntStateOf(0) }; val lift = remember { Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(grip) { lift.animateTo(if (grip == 0) 0f else 1f, spring(.6f, 480f)) }
    Box(
        modifier.aspectRatio(1f).semantics { contentDescription = "Coucher ${F.clock(bed)}, réveil ${F.clock(wake)}" }.pointerInput(Unit) {
            awaitEachGesture {
                val d = awaitFirstDown(); val c = Offset(size.width / 2f, size.height / 2f)
                val dist = hypot(d.position.x - c.x, d.position.y - c.y); if (dist < size.width * .28f) return@awaitEachGesture
                val a0 = angleOf(d.position, c); val ab = b0 / 4f; val aw = w0 / 4f
                val db = abs(turn(a0, ab)); val dw = abs(turn(a0, aw)); val span = ((w0 - b0 + 1440) % 1440) / 4f
                val inside = ((a0 - ab + 360) % 360) < span
                val g = when { db < 17 && db <= dw -> 1; dw < 17 -> 2; inside -> 3; else -> 0 }
                if (g == 0) return@awaitEachGesture
                d.consume(); grip = g; h.select(); var a = a0; var acc = 0f; val sb = b0; val sw = w0; var last = 0
                while (true) {
                    val e = awaitPointerEvent().changes.firstOrNull { it.id == d.id } ?: break
                    val p = angleOf(e.position, c); acc += turn(a, p); a = p; e.consume()
                    fun snap(v: Int) = ((v / 5f).roundToInt() * 5 + 1440) % 1440
                    val step = (acc * 4 / 5f).roundToInt()
                    if (step != last) {
                        last = step; h.notch()
                        val nb = if (g != 2) snap(sb + step * 5) else sb; val nw = if (g != 1) snap(sw + step * 5) else sw
                        // Au moins 5 minutes, au plus 16 heures : au-delà, c'est une erreur de saisie.
                        if ((nw - nb + 1440) % 1440 in 5..960) act(nb, nw)
                    }
                    if (!e.pressed) break
                }
                grip = 0
            }
        }.drawWithCache {
            val c = Offset(size.width / 2, size.height / 2); val w = 38.dp.toPx(); val r = size.width / 2 - w / 2 - 6.dp.toPx(); val box = Offset(c.x - r, c.y - r); val sz = Size(2 * r, 2 * r)
            onDrawBehind {
                drawCircle(if (tone.dark) Color(0x2BF5D4DE) else Color(0x66FFFFFF), r, c, style = Stroke(w))
                drawCircle(tone.rim.copy(alpha = tone.rim.alpha * .5f), r + w / 2, c, style = Stroke(1.dp.toPx())); drawCircle(tone.rim.copy(alpha = tone.rim.alpha * .3f), r - w / 2, c, style = Stroke(1.dp.toPx()))
                for (i in 0 until 48) {
                    val a = i * 7.5f * PI.toFloat() / 180f; val dir = Offset(sin(a), -cos(a)); val big = i % 12 == 0; val rr = r - w / 2 - 8.dp.toPx()
                    drawLine(tone.soft.copy(alpha = if (big) .9f else if (i % 2 == 0) .45f else .2f), c + dir * rr, c + dir * (rr - (if (big) 8.dp else 4.dp).toPx()), 1.2.dp.toPx(), StrokeCap.Round)
                }
                val from = bed / 4f; val sweep = ((wake - bed + 1440) % 1440) / 4f
                rotate(from - 90f, c) {
                    drawArc(Brush.sweepGradient(0f to Color(0xFFB04A66), (sweep / 360f).coerceIn(.01f, .98f) to Color(0xFFF6D2BE), 1f to Color(0xFFB04A66), center = c), 0f, sweep, false, box, sz, style = Stroke(w - 8.dp.toPx(), cap = StrokeCap.Round))
                }
                handle(c, r, from, w, if (grip == 1) lift.value else 0f); handle(c, r, from + sweep, w, if (grip == 2) lift.value else 0f)
            }
        }, Alignment.Center,
    ) { Box(Modifier.fillMaxSize(.6f), Alignment.Center, content = content) }
}

private fun DrawScope.handle(c: Offset, r: Float, deg: Float, w: Float, lift: Float) {
    val a = deg * PI.toFloat() / 180f; val p = c + Offset(sin(a), -cos(a)) * r; val k = w / 2 * (.96f + .20f * lift)
    drawCircle(Color.Black.copy(alpha = .16f), k + 1.5.dp.toPx(), p + Offset(0f, 2.5.dp.toPx()))
    drawCircle(Brush.linearGradient(listOf(Color(0xF7FFF7F2), Color(0xCCF3C6BA), Color(0xE6D98F92)), p - Offset(k, k), p + Offset(k, k)), k, p)
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = .95f), Color.Transparent), p - Offset(k * .32f, k * .42f), k * .55f), k * .55f, p - Offset(k * .32f, k * .42f))
    drawCircle(Color.White.copy(alpha = .85f), k - .6.dp.toPx(), p, style = Stroke(1.2.dp.toPx()))
}
