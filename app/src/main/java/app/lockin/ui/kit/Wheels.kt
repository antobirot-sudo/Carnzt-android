package app.lockin.ui.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lockin.data.clock
import app.lockin.data.fr
import app.lockin.ui.theme.C
import app.lockin.ui.theme.LocalHaptics
import app.lockin.ui.theme.T
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Molette incurvée : un grand disque dont seul le haut dépasse. On la fait tourner, elle garde son élan, puis se cale
 * sur la graduation la plus proche.
 */
@Composable
fun ArcDial(
    labels: List<String>,
    index: Int,
    modifier: Modifier = Modifier,
    minor: Int = 5,
    spread: Float = 15f,
    height: Dp = 190.dp,
    onIndex: (Int) -> Unit,
) {
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    val measurer = rememberTextMeasurer(64)
    val pos = remember { Animatable(index.toFloat()) }
    var shown by remember { mutableIntStateOf(index) }
    val report by rememberUpdatedState(onIndex)
    var job by remember { androidx.compose.runtime.mutableStateOf<Job?>(null) }
    val last = labels.lastIndex.toFloat()

    LaunchedEffect(index) { if (index != shown) { shown = index; pos.animateTo(index.toFloat(), spring(0.8f, 180f)) } }
    LaunchedEffect(labels.size) {
        snapshotFlow { pos.value.roundToInt().coerceIn(0, labels.lastIndex) }.distinctUntilChanged().drop(1).collect {
            if (it != shown) { shown = it; haptics.notch(); report(it) }
        }
    }

    fun settle(to: Float) { job?.cancel(); job = scope.launch { pos.animateTo(to.coerceIn(0f, last), spring(0.62f, 210f)) } }

    Canvas(
        modifier.fillMaxWidth().height(height)
            .semantics {
                stateDescription = labels[shown]
                progressBarRangeInfo = ProgressBarRangeInfo(shown.toFloat(), 0f..last, labels.lastIndex - 1)
                setProgress { settle(it.roundToInt().toFloat()); true }
            }
            .pointerInput(labels.size) {
                detectTapGestures { o ->
                    val r = size.width * 0.92f
                    val angle = Math.toDegrees(kotlin.math.asin(((o.x - size.width / 2f) / r).coerceIn(-1f, 1f)).toDouble()).toFloat()
                    settle((pos.value + angle / spread).roundToInt().toFloat())
                }
            }
            .draggable(
                rememberDraggableState { delta ->
                    job?.cancel()
                    // Résistance élastique aux extrémités.
                    val over = pos.value < 0f || pos.value > last
                    scope.launch { pos.snapTo((pos.value - delta / 190f * (if (over) 0.35f else 1f) * (15f / spread)).coerceIn(-0.6f, last + 0.6f)) }
                },
                Orientation.Horizontal,
                onDragStopped = { v ->
                    job = scope.launch {
                        var end = pos.value
                        AnimationState(pos.value, -v / 190f * (15f / spread)).animateDecay(exponentialDecay(1.6f)) {
                            end = value
                            if (value < -0.4f || value > last + 0.4f || abs(velocity) < 1.6f) cancelAnimation()
                            launch { pos.snapTo(value.coerceIn(-0.45f, last + 0.45f)) }
                        }
                        pos.animateTo(end.roundToInt().toFloat().coerceIn(0f, last), spring(0.55f, 190f))
                    }
                },
            )
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(Brush.horizontalGradient(0f to Color.Transparent, 0.2f to Color.Black, 0.8f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
            },
    ) {
        val r = size.width * 0.92f
        val c = Offset(size.width / 2, r + 66.dp.toPx())
        // Corps du disque, éclairé par le haut.
        drawCircle(
            Brush.radialGradient(
                0f to C.Night.copy(alpha = 0f), 0.80f to C.Wine.copy(alpha = 0.10f), 0.955f to C.Plum.copy(alpha = 0.55f), 1f to C.Rose.copy(alpha = 0.45f),
                center = c, radius = r + 6.dp.toPx(),
            ), r + 6.dp.toPx(), c,
        )
        drawCircle(C.Glow.copy(alpha = 0.55f), r + 6.dp.toPx(), c, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))

        fun at(deg: Float, radius: Float): Offset {
            val a = Math.toRadians(deg.toDouble() - 90)
            return Offset(c.x + (cos(a) * radius).toFloat(), c.y + (sin(a) * radius).toFloat())
        }
        val step = spread / minor
        val total = labels.lastIndex * minor
        for (k in 0..total) {
            val deg = (k - pos.value * minor) * step
            if (abs(deg) > 34f) continue
            val near = (1f - abs(deg) / 34f)
            val major = k % minor == 0
            val hot = (1f - abs(deg) / (step * 1.1f)).coerceIn(0f, 1f)
            val len = (if (major) 20.dp else 10.dp).toPx() + 9.dp.toPx() * hot
            drawLine(
                lerp(C.Gold, C.Glacier, hot).copy(alpha = (if (major) 0.95f else 0.45f) * near), at(deg, r - 4.dp.toPx()), at(deg, r - 4.dp.toPx() - len),
                (if (major) 1.6f else 1f).dp.toPx() * (1 + 0.6f * hot), StrokeCap.Round,
            )
        }
        labels.forEachIndexed { i, label ->
            val deg = (i - pos.value) * spread
            if (abs(deg) > 34f) return@forEachIndexed
            val near = (1f - abs(deg) / spread).coerceIn(0f, 1f)
            val style = T.Sub.copy(color = lerp(C.Mute, C.Ivory, near), fontSize = T.Sub.fontSize * (0.82f + 0.34f * near))
            val m = measurer.measure(label, style)
            val p = at(deg, r - 52.dp.toPx())
            drawText(m, topLeft = Offset(p.x - m.size.width / 2f, p.y - m.size.height / 2f + 8.dp.toPx()), alpha = (0.35f + 0.65f * near) * (1f - abs(deg) / 40f))
        }
        // Repère fixe.
        val top = c.y - r - 6.dp.toPx()
        drawCircle(C.Glacier.copy(alpha = 0.22f), 9.dp.toPx(), Offset(c.x, top - 12.dp.toPx()))
        drawCircle(C.Glacier, 3.2.dp.toPx(), Offset(c.x, top - 12.dp.toPx()))
    }
}

/** Molette verticale à inertie et aimantation. */
@Composable
fun Wheel(
    count: Int, index: Int, modifier: Modifier = Modifier, itemHeight: Dp = 44.dp, rows: Int = 3, label: (Int) -> String, onIndex: (Int) -> Unit,
) {
    val haptics = LocalHaptics.current
    val state = rememberLazyListState(index.coerceIn(0, (count - 1).coerceAtLeast(0)))
    val fling = rememberSnapFlingBehavior(state)
    val report by rememberUpdatedState(onIndex)
    val center by remember {
        derivedStateOf {
            val info = state.layoutInfo
            val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - mid) }?.index ?: state.firstVisibleItemIndex
        }
    }
    LaunchedEffect(state, count) {
        snapshotFlow { center }.distinctUntilChanged().drop(1).collect { haptics.notch(); report(it) }
    }
    LaunchedEffect(index, count) { if (index != center && !state.isScrollInProgress && index in 0 until count) state.scrollToItem(index) }
    LazyColumn(
        modifier.height(itemHeight * rows)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.38f to Color.Black, 0.62f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
            },
        state, contentPadding = PaddingValues(vertical = itemHeight * ((rows - 1) / 2)), flingBehavior = fling, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(count) { i ->
            Box(Modifier.height(itemHeight).graphicsLayer {
                val info = state.layoutInfo
                val it = info.visibleItemsInfo.firstOrNull { v -> v.index == i } ?: return@graphicsLayer
                val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2f
                val d = ((it.offset + it.size / 2f - mid) / it.size).coerceIn(-2f, 2f)
                rotationX = -d * 26f
                val k = 1f - abs(d) * 0.16f
                scaleX = k; scaleY = k
            }, Alignment.Center) { Txt(label(i), T.Heading.copy(fontSize = T.Heading.fontSize * 0.86f), maxLines = 1) }
        }
    }
}

@Composable
fun TimeWheels(minutes: Int, modifier: Modifier = Modifier, step: Int = 5, onChange: (Int) -> Unit) {
    val m = Math.floorMod(minutes, 24 * 60)
    val latest by rememberUpdatedState(m)
    Row(modifier.semantics { stateDescription = m.clock() }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Wheel(24, m / 60, Modifier.width(74.dp), label = { it.toString() }) { onChange(it * 60 + latest % 60) }
        Txt("h", T.Sub, color = C.Gold)
        Wheel(60 / step, (m % 60) / step, Modifier.width(74.dp), label = { (it * step).toString().padStart(2, '0') }) { onChange(latest / 60 * 60 + it * step) }
    }
}

@Composable
fun DateWheels(day: Long, modifier: Modifier = Modifier, onChange: (Long) -> Unit) {
    val date = LocalDate.ofEpochDay(day)
    val latest by rememberUpdatedState(date)
    val base = remember { LocalDate.now().year - 3 }
    fun set(y: Int, m: Int, d: Int) = onChange(LocalDate.of(y, m, 1).let { it.withDayOfMonth(d.coerceAtMost(it.lengthOfMonth())) }.toEpochDay())
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Wheel(date.lengthOfMonth(), date.dayOfMonth - 1, Modifier.width(58.dp), label = { (it + 1).toString() }) { set(latest.year, latest.monthValue, it + 1) }
        Spacer(Modifier.width(4.dp))
        Wheel(12, date.monthValue - 1, Modifier.width(142.dp), label = { java.time.Month.of(it + 1).fr() }) { set(latest.year, it + 1, latest.dayOfMonth) }
        Spacer(Modifier.width(4.dp))
        Wheel(9, (date.year - base).coerceIn(0, 8), Modifier.width(88.dp), label = { (base + it).toString() }) { set(base + it, latest.monthValue, latest.dayOfMonth) }
    }
}
