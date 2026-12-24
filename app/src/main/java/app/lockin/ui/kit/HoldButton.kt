package app.lockin.ui.kit

import android.graphics.RuntimeShader
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import app.lockin.ui.theme.LocalReduce
import kotlinx.coroutines.cancelChildren
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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

/** Ce que dit la main quand la vague arrive au bout. */
enum class Seal { CONFIRM, VICTORY, LAUNCH }

/**
 * Validation par appui prolongé : la vague remplit le bouton en [holdMs], reflue en 160 ms si on relâche. En mode
 * [Seal.LAUNCH] la vibration monte avec la vague, le bouton tremble, et le choc final part de l'endroit touché.
 */
@Composable
fun HoldButton(
    text: String, modifier: Modifier = Modifier, seal: Seal = Seal.CONFIRM, holdMs: Int = HOLD_MS, gold: Boolean = false, icon: Ic? = null,
    height: Dp = 60.dp, onDoneAt: (Offset) -> Unit = {}, onDone: () -> Unit = {},
) {
    val haptics = LocalHaptics.current
    val calm = LocalReduce.current
    val tilt = LocalTilt.current
    val scope = rememberCoroutineScope()
    val done by rememberUpdatedState(onDone)
    val doneAt by rememberUpdatedState(onDoneAt)
    val fill = remember { Animatable(0f) }
    val press = remember { Animatable(0f) }
    val flash = remember { Animatable(0f) }
    val check = remember { Animatable(0f) }
    var touch by remember { mutableStateOf(Offset.Zero) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var finished by remember { mutableStateOf(false) }
    // Un simple toucher ne valide rien : le bouton dit alors comment faire.
    var hint by remember { mutableStateOf(0) }
    LaunchedEffect(hint) { if (hint > 0) { delay(1500); hint = 0 } }
    val launching = seal == Seal.LAUNCH

    suspend fun finish() {
        finished = true
        when (seal) { Seal.CONFIRM -> haptics.confirm(); Seal.VICTORY -> haptics.victory(); Seal.LAUNCH -> haptics.bam() }
        scope.launch { flash.snapTo(1f); flash.animateTo(0f, tween(if (launching) 1100 else 520, easing = LinearOutSlowInEasing)) }
        scope.launch { press.animateTo(0f, spring(0.35f, 480f)) }
        if (launching) {
            // Rien ne retarde le départ : l'onde quitte le bouton avec la vibration.
            doneAt(origin + touch); done()
            // Le bouton reste incandescent jusqu'à ce que l'onde ait recouvert la page.
            delay(1600)
        } else {
            check.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
            delay(420)
            doneAt(origin + touch); done()
        }
        fill.snapTo(0f); check.snapTo(0f); finished = false
    }

    Box(
        modifier.fillMaxWidth().height(height).onGloballyPositioned { origin = it.positionInRoot() }
            .graphicsLayer {
                val f = fill.value
                scaleX = 1f - 0.022f * press.value + 0.03f * flash.value; scaleY = 1f - 0.05f * press.value + 0.08f * flash.value
                if (launching && !calm && f in 0.25f..0.999f) {
                    val k = (f - 0.25f) / 0.75f
                    translationX = kotlin.math.sin(f * 190f) * 1.9f * k * density
                    translationY = kotlin.math.cos(f * 233f) * 1.0f * k * density
                }
            }
            .drawWithCache {
                val shader = RuntimeShader(Shaders.HOLD)
                val brush = ShaderBrush(shader)
                shader.setFloatUniform("size", size.width, size.height)
                shader.setFloatUniform("px", density)
                shader.setFloatUniform("gold", if (gold) 1f else 0f)
                val halo = if (gold) Brush.radialGradient(listOf(C.Gold.copy(alpha = 0.60f), C.Gold.copy(alpha = 0.18f), Color.Transparent), Offset.Zero, 1f) else null
                onDrawBehind {
                    val f = fill.value
                    if (halo != null) {
                        // Lueur posée sous le bouton : il chauffe à mesure qu'on tient.
                        val a = 0.34f + 0.66f * f
                        withTransform({ translate(size.width / 2, size.height * 0.72f); scale(size.width * 0.60f, size.height * (0.95f + 0.55f * f), Offset.Zero) }) {
                            drawRect(halo, Offset(-1f, -1f), Size(2f, 2f), alpha = a * 0.75f, blendMode = BlendMode.Plus)
                        }
                    }
                    shader.setFloatUniform("touch", touch.x, touch.y)
                    shader.setFloatUniform("fill", f)
                    shader.setFloatUniform("time", f * 0.8f * holdMs / HOLD_MS)
                    shader.setFloatUniform("flash", flash.value)
                    shader.setFloatUniform("shine", 0.30f + tilt.value.x * 0.45f)
                    drawRect(brush)
                }
            }
            .pointerInput(holdMs) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    if (finished) return@awaitEachGesture
                    down.consume()
                    touch = down.position
                    val job: Job = scope.launch {
                        launch { press.animateTo(1f, spring(0.75f, 900f)) }
                        if (launching) launch {
                            // Grondement : de plus en plus serré, de plus en plus fort.
                            while (true) { val f = fill.value; haptics.charge(f); delay((120 - 78 * f).toLong()) }
                        } else launch { delay(holdMs / 2L); haptics.half() }
                        fill.animateTo(1f, tween(((1f - fill.value) * holdMs).toInt().coerceAtLeast(1), easing = LinearEasing))
                        // Une image de plus : si le doigt s'est levé pendant un ralentissement, c'est lui qui a raison.
                        withFrameNanos { }
                        finished = true
                        scope.launch { finish() }
                        coroutineContext.cancelChildren()
                    }
                    // Le doigt peut trembler ou glisser un peu : la page ne lui vole pas l'appui.
                    val margin = 36.dp.toPx()
                    while (true) {
                        val e = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        e.consume()
                        val inside = e.position.x > -margin && e.position.y > -margin && e.position.x < size.width + margin && e.position.y < size.height + margin
                        if (!e.pressed || !inside) break
                    }
                    if (!finished) {
                        job.cancel()
                        if (fill.value < 0.35f) hint++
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
        val ink = if (gold) C.Ink else if (fill.value > 0.5f) lerp(C.Ivory, C.Ink, ((fill.value - 0.5f) * 5f).coerceIn(0f, 1f)) else C.Ivory
        Row(Modifier.graphicsLayer { alpha = 1f - check.value }.silent(), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) { Icon(icon, 20.dp, ink); Spacer(Modifier.width(11.dp)) }
            Txt(if (hint > 0) "Maintiens appuyé" else text, T.Button, color = ink, maxLines = 1)
        }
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
