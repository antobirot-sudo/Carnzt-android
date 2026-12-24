package app.lockin.ui.kit

import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lockin.ui.theme.C
import app.lockin.ui.theme.LocalHaptics
import app.lockin.ui.theme.T
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * L'horloge minuteur : un ruban courbe gradué à la minute, tenu entre deux arcs, et une pastille de verre qui grossit
 * la valeur choisie. Le ruban suit le doigt, garde son élan et se cale sur une minute entière.
 */
@Composable
fun BandDial(value: Int, modifier: Modifier = Modifier, height: Dp = 132.dp, max: Int = 180, onValue: (Int) -> Unit) {
    val haptics = LocalHaptics.current
    val tilt = LocalTilt.current
    val scope = rememberCoroutineScope()
    val measurer = rememberTextMeasurer(96)
    val pos = remember { Glide(value.toFloat()) }
    var shown by remember { mutableIntStateOf(value) }
    var step by remember { mutableFloatStateOf(1f) }
    val report by rememberUpdatedState(onValue)
    val end = max.toFloat()

    LaunchedEffect(value) { if (value != shown) { shown = value; pos.settle(scope, value.toFloat(), spring(0.8f, 160f)) } }
    LaunchedEffect(max) {
        snapshotFlow { pos.value.roundToInt().coerceIn(1, max) }.distinctUntilChanged().drop(1).collect {
            if (it != shown) { shown = it; if (it % 5 == 0) haptics.select() else haptics.notch(); report(it) }
        }
    }
    fun settle(to: Float, speed: Float = 0f) = pos.settle(scope, to.roundToInt().toFloat().coerceIn(1f, end), spring(0.70f, if (abs(speed) > 20f) 55f else 130f), speed)

    Canvas(
        modifier.fillMaxWidth().height(height)
            .semantics {
                contentDescription = "Durée"
                stateDescription = "$shown minutes"
                progressBarRangeInfo = ProgressBarRangeInfo(shown.toFloat(), 1f..end, max - 2)
                setProgress { settle(it); true }
            }
            .pointerInput(max) { detectTapGestures { o -> settle(pos.value + (o.x - size.width / 2f) / step) } }
            .draggable(
                rememberDraggableState { d -> pos.drag(-d / step * (if (pos.value < 1f || pos.value > end) 0.35f else 1f), -2.5f, end + 3.5f) },
                Orientation.Horizontal,
                onDragStopped = { v -> val s = -v / step; settle(pos.value + s * 0.26f, s.coerceIn(-160f, 160f)) },
            ),
    ) {
        step = size.width * BAND_STEP
        band(pos.value, max, tilt.value, measurer)
    }
}

/** Largeur d'une minute, en part de la largeur totale. */
internal const val BAND_STEP = 0.052f

/** Le dessin de l'horloge, commun à l'application et au widget. */
internal fun DrawScope.band(pos: Float, max: Int, lean: Offset, measurer: TextMeasurer) {
    val w = size.width
    val d = density
    val step = w * BAND_STEP
    val band = 72f * d
    val r = w * 1.42f
    val c = Offset(w / 2, 24f * d + r)
    val inner = r - band
    val turn = step / r // radians par minute
    fun at(a: Float, radius: Float) = Offset(c.x + sin(a) * radius, c.y - cos(a) * radius)
    fun edge(x: Float) = (1f - ((abs(x - w / 2) / (w / 2) - 0.52f) / 0.46f).coerceIn(0f, 1f)).let { it * it * (3 - 2 * it) }
    val shine = 0.5f + lean.x * 0.30f

    // Le ruban : une matière à peine plus claire que la nuit, bombée au milieu.
    drawCircle(
        Brush.radialGradient(
            0f to Color.Transparent, inner / r - 0.001f to Color.Transparent, inner / r to C.Wine.copy(alpha = 0.55f),
            (inner + band * 0.5f) / r to C.Plum.copy(alpha = 0.42f), 1f to C.Wine.copy(alpha = 0.30f), center = c, radius = r,
        ), r, c, alpha = 0.9f,
    )
    val sweep = Brush.horizontalGradient(
        0f to Color.Transparent, 0.16f to C.Rose.copy(alpha = 0.35f), (shine - 0.10f).coerceIn(0.2f, 0.7f) to C.Glow, (shine + 0.12f).coerceIn(0.3f, 0.8f) to C.Glow,
        0.84f to C.Rose.copy(alpha = 0.35f), 1f to Color.Transparent,
    )
    drawCircle(sweep, r, c, style = Stroke(5f * d), alpha = 0.10f)
    drawCircle(sweep, r, c, style = Stroke(1.3f * d))
    drawCircle(sweep, inner, c, style = Stroke(1f * d), alpha = 0.62f)

    val first = (pos - w / 2 / step).toInt() - 1
    val last = (pos + w / 2 / step).toInt() + 1
    val half = 40f * d
    for (m in first..last) {
        if (m < 0 || m > max) continue
        val a = (m - pos) * turn
        val p = at(a, r)
        val vis = edge(p.x)
        if (vis <= 0.01f) continue
        val five = m % 5 == 0
        val near = (1f - abs(m - pos) / 1.2f).coerceIn(0f, 1f)
        val tone = lerp(if (five) C.Gold else C.Rose, C.Glacier, near)
        val len = (if (five) 14f else 8f) * d + 6f * d * near
        drawLine(tone.copy(alpha = vis * (if (five) 0.95f else 0.55f)), at(a, r - 1f * d), at(a, r - len), (if (five) 1.7f else 1f) * d, StrokeCap.Round)
        drawLine(C.Rose.copy(alpha = vis * (if (five) 0.6f else 0.34f)), at(a, inner + 1f * d), at(a, inner + (if (five) 10f else 7f) * d), 1f * d, StrokeCap.Round)
        if (five && m > 0) {
            val q = at(a, inner + band * 0.46f)
            val clear = ((abs(q.x - w / 2) - half * 0.72f) / (half * 0.55f)).coerceIn(0f, 1f)
            if (clear > 0f) {
                val t = measurer.measure("$m", T.Sub.copy(color = C.Glow))
                rotate(Math.toDegrees(a.toDouble()).toFloat(), q) { drawText(t, topLeft = Offset(q.x - t.size.width / 2f, q.y - t.size.height / 2f), alpha = vis * clear * 0.86f) }
            }
        }
    }

    // La pastille : verre épais, éclairé par-dessous.
    val mid = Offset(w / 2, 24f * d + band / 2)
    val box = Rect(mid.x - half, 24f * d + 2f * d, mid.x + half, 24f * d + band + 5f * d)
    val corner = 24f * d
    val pill = Path().apply { addRoundRect(RoundRect(box, CornerRadius(corner))) }
    drawOval(Brush.radialGradient(listOf(C.Gold.copy(alpha = 0.42f), Color.Transparent), Offset(mid.x, box.bottom), half * 1.6f), Offset(mid.x - half * 1.6f, box.bottom - half * 1.6f), Size(half * 3.2f, half * 3.2f), blendMode = BlendMode.Plus)
    for (k in 1..4) drawRoundRect(Color.Black.copy(alpha = 0.10f), Offset(box.left - k * 2f * d, box.top + k * 2.5f * d), Size(box.width + k * 4f * d, box.height + k * 1.5f * d), CornerRadius(corner + k * 2f * d))
    clipPath(pill) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF5B2630), Color(0xFF6E3A3E), Color(0xFF8A5149)), box.top, box.bottom), box.topLeft, box.size)
        drawOval(Brush.radialGradient(listOf(Color(0x66FFD9C2), Color.Transparent), Offset(mid.x + lean.x * half, box.bottom + 8f * d), half * 1.25f), Offset(mid.x - half * 1.6f, box.bottom - half * 1.2f), Size(half * 3.2f, half * 2.4f), blendMode = BlendMode.Plus)
        // La loupe : les minutes y défilent en grand.
        val base = pos.roundToInt()
        for (m in base - 1..base + 1) {
            if (m < 1 || m > max) continue
            val off = m - pos
            val t = measurer.measure("$m", T.Title.copy(fontSize = T.Title.fontSize * (if (m > 99) 0.80f else 0.94f), color = C.Ivory))
            drawText(t, topLeft = Offset(mid.x + off * half * 1.9f - t.size.width / 2f, box.top + 6f * d), alpha = (1f - abs(off) * 1.15f).coerceIn(0f, 1f))
        }
        val u = measurer.measure("min", T.Tiny.copy(color = C.Glow))
        drawText(u, topLeft = Offset(mid.x - u.size.width / 2f, box.bottom - u.size.height - 9f * d))
        drawOval(Brush.verticalGradient(listOf(Color(0x2EFFFFFF), Color.Transparent), box.top, box.top + 26f * d), Offset(box.left + 6f * d, box.top - 12f * d), Size(box.width - 12f * d, 36f * d))
    }
    drawPath(pill, Brush.verticalGradient(listOf(C.Rose.copy(alpha = 0.55f), C.Gold.copy(alpha = 0.55f), C.Glow), box.top, box.bottom), style = Stroke(1.3f * d))
    val lx = mid.x + lean.x * half * 0.6f
    drawLine(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.95f), Color.Transparent), lx - half * 0.7f, lx + half * 0.7f), Offset(lx - half * 0.7f, box.bottom), Offset(lx + half * 0.7f, box.bottom), 1.8f * d, StrokeCap.Round)

    val tip = Path().apply { moveTo(mid.x - 7f * d, 5f * d); lineTo(mid.x + 7f * d, 5f * d); lineTo(mid.x, 15f * d); close() }
    drawCircle(Brush.radialGradient(listOf(C.Glacier.copy(alpha = 0.45f), Color.Transparent), Offset(mid.x, 10f * d), 15f * d), 15f * d, Offset(mid.x, 10f * d))
    drawPath(tip, Brush.verticalGradient(listOf(C.Glow, C.Glacier), 5f * d, 15f * d))
}
