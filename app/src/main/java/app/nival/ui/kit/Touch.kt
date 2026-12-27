package app.nival.ui.kit

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import app.nival.ui.theme.LocalHaptics
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Toucher NIVAL : la surface s'enfonce en 80 ms, revient sur un ressort. [repeat] accélère un appui prolongé
 * (boutons + et −).
 */
fun Modifier.tap(
    label: String? = null, enabled: Boolean = true, depth: Float = .035f, haptic: Boolean = true, repeat: Boolean = false,
    press: Animatable<Float, *>? = null, onClick: () -> Unit,
): Modifier = composed {
    val h = LocalHaptics.current; val scope = rememberCoroutineScope()
    @Suppress("UNCHECKED_CAST") val p = (press as? Animatable<Float, androidx.compose.animation.core.AnimationVector1D>) ?: remember { Animatable(0f) }
    val act by rememberUpdatedState(onClick)
    graphicsLayer { val s = 1f - depth * p.value; scaleX = s; scaleY = s }
        .semantics(mergeDescendants = true) {
            role = Role.Button
            if (label != null) contentDescription = label
            if (!enabled) disabled()
            onClick { if (enabled) act(); enabled }
        }
        .pointerInput(enabled, repeat) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                awaitFirstDown()
                var fired = false; var job: Job? = null
                scope.launch { p.animateTo(1f, tween(80)) }
                if (repeat) job = scope.launch {
                    delay(380); var wait = 170L
                    while (true) { fired = true; act(); h.notch(); delay(wait); wait = (wait * .86f).toLong().coerceAtLeast(38) }
                }
                val up = waitForUpOrCancellation()
                job?.cancel()
                scope.launch { p.animateTo(0f, spring(.55f, Spring.StiffnessMediumLow)) }
                if (up != null && !fired) { up.consume(); if (haptic) { if (repeat) h.notch() else h.select() }; act() }
            }
        }
}

/** Horloge d'ambiance, en secondes. Elle bat à 30 images par seconde au plus et s'arrête quand [on] est faux. */
@Composable
fun ambientTime(on: Boolean, fps: Int = 30): State<Float> {
    val t = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(on, fps) {
        if (!on) return@LaunchedEffect
        val step = 1_000_000_000L / fps - 2_000_000L
        val base = t.floatValue; val start = withFrameNanos { it }; var last = start
        while (true) withFrameNanos { if (it - last >= step) { last = it; t.floatValue = base + (it - start) / 1e9f } }
    }
    return t
}
