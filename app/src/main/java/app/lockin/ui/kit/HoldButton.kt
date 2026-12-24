package app.lockin.ui.kit

import android.graphics.RuntimeShader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.lockin.ui.theme.C
import app.lockin.ui.theme.LocalHaptics
import app.lockin.ui.theme.T
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val HOLD_MS = 800
private const val BACK_MS = 160

/** Validation par appui prolongé : 800 ms pour remplir, 160 ms pour refluer. */
@Composable
fun HoldButton(text: String, modifier: Modifier = Modifier, celebrate: Boolean = false, onDone: () -> Unit) {
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    val done by rememberUpdatedState(onDone)
    val fill = remember { Animatable(0f) }
    val press = remember { Animatable(0f) }
    val flash = remember { Animatable(0f) }
    val check = remember { Animatable(0f) }
    var touch by remember { mutableStateOf(Offset.Zero) }
    var finished by remember { mutableStateOf(false) }

    suspend fun finish() {
        finished = true
        if (celebrate) haptics.victory() else haptics.confirm()
        scope.launch { flash.snapTo(1f); flash.animateTo(0f, tween(520, easing = LinearOutSlowInEasing)) }
        scope.launch { press.animateTo(0f, spring(0.35f, 480f)) }
        check.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        delay(420)
        done()
        fill.snapTo(0f); check.snapTo(0f); finished = false
    }

    Box(
        modifier.fillMaxWidth().height(60.dp)
            .graphicsLayer { scaleX = 1f - 0.022f * press.value; scaleY = 1f - 0.05f * press.value }
            .drawWithCache {
                val shader = RuntimeShader(Shaders.HOLD)
                val brush = ShaderBrush(shader)
                shader.setFloatUniform("size", size.width, size.height)
                shader.setFloatUniform("px", density)
                onDrawBehind {
                    shader.setFloatUniform("touch", touch.x, touch.y)
                    shader.setFloatUniform("fill", fill.value)
                    shader.setFloatUniform("time", fill.value * 0.8f)
                    shader.setFloatUniform("flash", flash.value)
                    drawRect(brush)
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    if (finished) return@awaitEachGesture
                    down.consume()
                    touch = down.position
                    val job: Job = scope.launch {
                        launch { press.animateTo(1f, spring(0.75f, 900f)) }
                        launch { delay(HOLD_MS / 2L); haptics.half() }
                        fill.animateTo(1f, tween(((1f - fill.value) * HOLD_MS).toInt().coerceAtLeast(1), easing = LinearEasing))
                        // Une image de plus : si le doigt s'est levé pendant un ralentissement, c'est lui qui a raison.
                        withFrameNanos { }
                        finished = true
                        scope.launch { finish() }
                    }
                    waitForUpOrCancellation()
                    if (!finished) {
                        job.cancel()
                        scope.launch { fill.animateTo(0f, tween(BACK_MS, easing = LinearOutSlowInEasing)) }
                        scope.launch { press.animateTo(0f, spring(0.45f, 700f)) }
                    }
                }
            }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = "$text, appui prolongé"
                onLongClick(text) { scope.launch { finish() }; true }
            },
        contentAlignment = Alignment.Center,
    ) {
        Txt(
            text, T.Button,
            Modifier.graphicsLayer { alpha = 1f - check.value }.silent(),
            color = if (fill.value > 0.5f) lerp(C.Ivory, C.Ink, ((fill.value - 0.5f) * 5f).coerceIn(0f, 1f)) else C.Ivory,
        )
        CheckMark(check.value)
    }
}

/** Coche qui se trace. */
@Composable
fun CheckMark(progress: Float, modifier: Modifier = Modifier, color: androidx.compose.ui.graphics.Color = C.Ink) {
    val measure = remember { PathMeasure() }
    Canvas(modifier.size(30.dp)) {
        if (progress <= 0f) return@Canvas
        val s = size.width / 24f
        val full = Path().apply { moveTo(5f * s, 12.6f * s); lineTo(9.8f * s, 17.4f * s); lineTo(19.4f * s, 6.8f * s) }
        measure.setPath(full, false)
        val cut = Path()
        measure.getSegment(0f, measure.length * progress, cut, true)
        drawPath(cut, color, style = Stroke(2.1f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
