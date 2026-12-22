package com.anto.carnet.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Feuille du bas tenue par un ressort : elle suit le doigt, résiste vers le haut et se ferme d'un geste.
 * [open] à faux la fait descendre ; [onGone] est appelé une fois sortie de l'écran.
 */
@Composable
fun LiquidSheet(open: Boolean, onDismiss: () -> Unit, onGone: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val y = remember { Animatable(Float.MAX_VALUE / 4) }
    var h by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val dismiss by rememberUpdatedState(onDismiss)
    val gone by rememberUpdatedState(onGone)
    LaunchedEffect(open, h > 0f) {
        if (h <= 0f) return@LaunchedEffect
        if (y.value > h) y.snapTo(h)
        if (open) y.animateTo(0f, Motion.expandSpec())
        else { y.animateTo(h, spring(1f, 420f), initialVelocity = y.velocity.coerceAtLeast(0f)); gone() }
    }
    fun drag(d: Float) { scope.launch { val v = y.value; y.snapTo(if (v + d < 0f) (v + d * 0.18f).coerceAtLeast(-90f) else v + d) } }
    fun release(v: Float) {
        if (y.value > h * 0.32f || v > 1100f && y.value > 0f) dismiss()
        else scope.launch { y.animateTo(0f, Motion.springSpec(), initialVelocity = v.coerceIn(-4000f, 4000f)) }
    }
    val nested = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
                if (available.y < 0 && y.value > 0f) { val u = maxOf(available.y, -y.value); drag(u); Offset(0f, u) } else Offset.Zero
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                if (available.y > 0 && source == NestedScrollSource.UserInput) { drag(available.y); Offset(0f, available.y) } else Offset.Zero
            override suspend fun onPreFling(available: Velocity): Velocity =
                if (y.value > 0f) { release(available.y); available } else Velocity.Zero
        }
    }
    BackHandler(open) { dismiss() }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (h > 0f) (1f - y.value / h).coerceIn(0f, 1f) else 0f }.background(C.night.copy(alpha = 0.42f))
            .then(if (open) Modifier.pointerInput(Unit) { detectTapGestures { dismiss() } } else Modifier))
        Box(Modifier.statusBarsPadding().padding(top = 60.dp).imePadding().fillMaxWidth().onSizeChanged { h = it.height.toFloat() }
            .graphicsLayer { translationY = y.value.coerceAtLeast(0f) }) {
            Column(Modifier.fillMaxWidth()
                .graphicsLayer { val s = (-y.value / 90f).coerceIn(0f, 1f) * 0.02f; scaleY = 1f + s; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f) }
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).background(C.sheet)
                .pointerInput(Unit) { detectTapGestures { } }
                .draggable(rememberDraggableState { drag(it) }, Orientation.Vertical, onDragStopped = { release(it) })
                .nestedScroll(nested)) {
                Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp, bottom = 6.dp).size(38.dp, 4.dp).clip(CircleShape).background(C.line))
                Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 20.dp), content = content)
            }
        }
    }
}
