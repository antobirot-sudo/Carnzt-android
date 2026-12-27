package app.nival.ui.kit

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.nival.ui.theme.C
import app.nival.ui.theme.LocalHaptics
import app.nival.ui.theme.LocalMotion
import app.nival.ui.theme.T
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

const val SLIDE_THRESHOLD = .90f

/** Règle de validation, isolée pour être testée : au-delà de 90 %, la séance démarre. */
fun slideCompletes(progress: Float) = progress >= SLIDE_THRESHOLD

/**
 * Au repos, une capsule bordeaux opaque. Sous le doigt, elle fond en verre : une lentille tire la matière jusqu'au
 * bout. [simple] remplace le geste par un appui, pour qui ne peut pas glisser.
 */
@Composable
fun SlideToStart(text: String, modifier: Modifier = Modifier, simple: Boolean = false, onStart: () -> Unit) {
    val h = LocalHaptics.current; val motion = LocalMotion.current; val back = LocalBackdrop.current; val scope = rememberCoroutineScope(); val start by rememberUpdatedState(onStart)
    if (simple) { Primary(text.replace("Glisser pour démarrer", "Démarrer"), modifier.testTag("demarrer"), Ic.Arrow) { h.start(); onStart() }; return }

    val pos = remember { Animatable(0f) }; val melt = remember { Animatable(0f) }; val press = remember { Animatable(0f) }; val pulse = remember { Animatable(0f) }
    var vel by remember { mutableFloatStateOf(0f) }; var time by remember { mutableFloatStateOf(0f) }; var where by remember { mutableStateOf(Offset.Zero) }; var done by remember { mutableStateOf(false) }; var full by remember { mutableFloatStateOf(0f) }
    val lens = rememberGraphicsLayer()
    val shader = remember { if (shadersAvailable) RuntimeShader(Shaders.SLIDE) else null }
    val warp = remember { if (shadersAvailable) RuntimeShader(Shaders.WARP) else null }
    val live = melt.value > .002f || pulse.value > 0f

    // Le liquide n'est animé que pendant le geste ; au repos, rien ne tourne.
    LaunchedEffect(live) {
        if (!live) { vel = 0f; return@LaunchedEffect }
        var last = withFrameNanos { it }; var before = pos.value
        while (true) withFrameNanos {
            val dt = ((it - last) / 1e9f).coerceIn(.001f, .05f); last = it; time += dt
            val v = ((pos.value - before) / dt / 3.2f).coerceIn(-1f, 1f); before = pos.value; vel += (v - vel) * (dt * 14f).coerceAtMost(1f)
        }
    }
    fun launchIt() {
        if (done) return; done = true
        scope.launch {
            launch { melt.animateTo(1f, tween(120)) }
            pos.animateTo(1f, spring(.75f, 900f)); h.start()
            pulse.animateTo(1f, tween(if (motion.reduced) 1 else 360, easing = LinearEasing)); start()
            delay(500); pos.snapTo(0f); melt.snapTo(0f); press.snapTo(0f); pulse.snapTo(0f); done = false
        }
    }

    Box(
        modifier.fillMaxWidth().height(60.dp).testTag("glisser").onGloballyPositioned { where = it.positionInRoot(); full = it.size.width.toFloat() }
            .semantics(mergeDescendants = true) { role = Role.Button; contentDescription = text; onClick("Démarrer sans glisser") { launchIt(); true } }
            .graphicsLayer { val s = 1f - .018f * press.value; scaleX = s; scaleY = 1f - .03f * press.value }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val d = awaitFirstDown(); if (done) return@awaitEachGesture
                    val r = size.height / 2f; val travel = size.width - 2 * r; val v = VelocityTracker()
                    // On peut saisir la capsule n'importe où : la course restante est ramenée à celle du pouce.
                    val gain = (travel / (size.width - r - d.position.x).coerceAtLeast(travel * .34f)).coerceIn(1f, 2.9f)
                    val held: Job = scope.launch { launch { press.animateTo(1f, tween(110)) }; launch { melt.animateTo(.26f, tween(200)) } }
                    h.select(); var sum = 0f; var up = 0f; var drag = false; var mark = 0; var ok = false
                    while (true) {
                        val e = awaitPointerEvent().changes.firstOrNull { it.id == d.id } ?: break
                        if (!drag && e.isConsumed) break
                        v.addPosition(e.uptimeMillis, e.position); sum += e.positionChange().x; up += e.positionChange().y
                        if (!drag && abs(up) > viewConfiguration.touchSlop && abs(up) > abs(sum)) break
                        if (!drag && abs(sum) > viewConfiguration.touchSlop * .6f) { drag = true; held.cancel() }
                        if (drag) {
                            e.consume(); val p = (sum * gain / travel).coerceIn(0f, 1f)
                            scope.launch { pos.snapTo(p); melt.snapTo((.30f + p * 2.4f).coerceAtMost(1f)); press.snapTo(1f) }
                            val m = when { p >= SLIDE_THRESHOLD -> 4; p >= .75f -> 3; p >= .5f -> 2; p >= .25f -> 1; else -> 0 }
                            if (m > mark) { if (m == 4) h.confirm() else h.charge(m * .16f) }; mark = m
                            ok = slideCompletes(p)
                        }
                        if (!e.pressed) { if (drag) e.consume(); break } else ok = ok && drag
                    }
                    if (ok) launchIt() else {
                        held.cancel()
                        if (drag) h.select()
                        scope.launch { press.animateTo(0f, spring(.5f, 420f)) }
                        scope.launch { pos.animateTo(0f, spring(.62f, 210f), -abs(v.calculateVelocity().x) / size.width * .3f) }
                        scope.launch { melt.animateTo(0f, tween(if (drag) 420 else 240)) }
                    }
                }
            }.drawBehind {
                val pad = 26.dp.toPx(); val r = size.height / 2; val x = r + (size.width - 2 * r) * pos.value.coerceIn(-.02f, 1.02f)
                if (!live && press.value < .01f) { rest(0f); return@drawBehind }
                if (shader != null && back != null && Build.VERSION.SDK_INT >= 33) {
                    shader.setFloatUniform("size", size.width + 2 * pad, size.height + 2 * pad); shader.setFloatUniform("pad", pad); shader.setFloatUniform("px", density)
                    shader.setFloatUniform("melt", melt.value.coerceIn(0f, 1f)); shader.setFloatUniform("x", pad + x); shader.setFloatUniform("vel", vel); shader.setFloatUniform("press", press.value.coerceIn(0f, 1f))
                    shader.setFloatUniform("pulse", pulse.value.let { if (it >= 1f) 0f else it }); shader.setFloatUniform("time", time)
                    drawGlass(lens, back, shader, where, pad, if (motion.light) 0f else 1.5.dp.toPx())
                } else {
                    // Sans shader : la capsule s'éclaircit, la matière suit la lentille.
                    val m = melt.value.coerceIn(0f, 1f); val c = CornerRadius(r)
                    rest(m)
                    val body = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, c)) }
                    clipPath(body) { drawRect(Brush.horizontalGradient(listOf(C.Bordeaux.copy(alpha = .75f * m), C.Ruby.copy(alpha = .55f * m), Color.Transparent), 0f, x + r), size = Size(x + r, size.height)) }
                    drawCircle(Brush.verticalGradient(listOf(Color(0xE6C24A69), Color(0xE6810E32))), r * .9f, Offset(x, r), m)
                    drawCircle(Color.White.copy(alpha = .55f * m), r * .9f, Offset(x, r), style = androidx.compose.ui.graphics.drawscope.Stroke(1.2.dp.toPx()))
                }
            },
        Alignment.CenterStart,
    ) {
        Icon(Ic.Arrow, 30.dp, C.Ivory, Modifier.offset {
            // La flèche quitte sa place de repos pour le centre de la lentille.
            val r = 30.dp.toPx(); val home = 52.dp.toPx(); val x = r + (full.coerceAtLeast(2 * r) - 2 * r) * pos.value.coerceIn(0f, 1f)
            val k = melt.value.coerceIn(0f, 1f); IntOffset(((home * (1 - k) + x * k) - 15.dp.toPx()).roundToInt(), 0)
        }, stroke = 1.8f)
        Box(Modifier.fillMaxSize().padding(start = 40.dp).graphicsLayer {
            val m = melt.value.coerceIn(0f, 1f)
            if (warp != null && m > .02f && Build.VERSION.SDK_INT >= 33) {
                val r = size.height / 2; val w = size.width + 40.dp.toPx()
                warp.setFloatUniform("x", r + (w - 2 * r) * pos.value.coerceIn(0f, 1f) - 40.dp.toPx()); warp.setFloatUniform("cy", r); warp.setFloatUniform("r", r * 1.25f); warp.setFloatUniform("amount", ((m - .26f) / .5f).coerceIn(0f, 1f))
                renderEffect = RenderEffect.createRuntimeShaderEffect(warp, "content").asComposeRenderEffect(); clip = true
            } else { renderEffect = null; alpha = 1f - (pos.value * 2.2f).coerceIn(0f, 1f) }
        }, Alignment.Center) {
            Txt(text, T.Action, lerp(C.Ivory, C.Deep, ((melt.value - .5f) * 2f).coerceIn(0f, 1f)), maxLines = 1)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.rest(melt: Float) {
    val r = size.height / 2; val c = CornerRadius(r); val a = 1f - .72f * melt
    for (i in 1..5) { val g = i * 2.6f * density; drawRoundRect(Color(0xFF4A0720).copy(alpha = .040f * a), Offset(-g / 2, g * .55f), Size(size.width + g, size.height + g * .6f), CornerRadius(r + g / 2)) }
    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF8E1239), Color(0xFF6A0B2B), Color(0xFF5D0925))), cornerRadius = c, alpha = a)
    val w = 1.dp.toPx()
    drawRoundRect(Brush.verticalGradient(listOf(Color(0x80FFC9CE), Color(0x1AFFC9CE), Color(0x33FFC9CE))), Offset(w / 2, w / 2), Size(size.width - w, size.height - w), c, style = androidx.compose.ui.graphics.drawscope.Stroke(w))
}

/**
 * Maintenir pour valider : la matière remplit le bouton pendant [millis], avec une montée tactile. Relâcher la vide.
 */
@Composable
fun HoldButton(text: String, modifier: Modifier = Modifier, millis: Int = 800, icon: Ic? = null, warm: Boolean = false, onDone: () -> Unit) {
    val h = LocalHaptics.current; val scope = rememberCoroutineScope(); val act by rememberUpdatedState(onDone); val fill = remember { Animatable(0f) }; val press = remember { Animatable(0f) }
    var fired by remember { mutableStateOf(false) }; var time by remember { mutableFloatStateOf(0f) }; val on = fill.value > 0f && !fired
    LaunchedEffect(on) { if (on) { val t0 = withFrameNanos { it }; while (true) withFrameNanos { time = (it - t0) / 1e9f } } }
    val base = if (warm) listOf(Color(0xFFF9E3DC), Color(0xFFEFC4BC)) else listOf(Color(0xFF8E1239), Color(0xFF5D0925))
    val matter = if (warm) listOf(Color(0xFFF0B183), Color(0xFFE08A6E)) else listOf(Color(0xFFD55874), Color(0xFFB02D51))
    val ink = if (warm) C.Deep else C.Ivory
    fun finish() { if (fired) return; fired = true; h.start(); act(); scope.launch { delay(700); fill.snapTo(0f); press.snapTo(0f); fired = false } }
    Box(
        modifier.fillMaxWidth().height(60.dp).semantics(mergeDescendants = true) { role = Role.Button; contentDescription = "$text, maintenir"; onClick("Valider") { finish(); true } }
            .graphicsLayer { val s = 1f - .02f * press.value; scaleX = s; scaleY = s }
            .pointerInput(millis) {
                awaitEachGesture {
                    val d = awaitFirstDown(); if (fired) return@awaitEachGesture; val slop = 60.dp.toPx()
                    val job = scope.launch {
                        launch { press.animateTo(1f, tween(100)) }
                        launch { for (i in 1..7) { delay(millis / 8L); h.charge(i / 8f) } }
                        fill.animateTo(1f, tween(((1 - fill.value) * millis).toInt(), easing = LinearEasing)); finish()
                    }
                    while (true) {
                        val e = awaitPointerEvent().changes.firstOrNull { it.id == d.id } ?: break
                        if (e.isConsumed || !e.pressed || (e.position - d.position).getDistance() > slop) break
                    }
                    if (!fired) { job.cancel(); scope.launch { press.animateTo(0f, spring(.6f, 400f)) }; scope.launch { fill.animateTo(0f, spring(1f, 180f)) } }
                }
            }.drawBehind {
                val r = size.height / 2; val c = CornerRadius(r); val f = fill.value
                for (i in 1..5) { val g = i * 2.6f * density; drawRoundRect(Color(0xFF3A0518).copy(alpha = .04f), Offset(-g / 2, g * .55f), Size(size.width + g, size.height + g * .6f), CornerRadius(r + g / 2)) }
                drawRoundRect(Brush.verticalGradient(base), cornerRadius = c)
                if (f > 0) {
                    val clip = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, c)) }
                    val edge = size.width * f; val wave = Path().apply {
                        moveTo(0f, 0f); val n = 14
                        for (i in 0..n) { val y = size.height * i / n; lineTo(edge + kotlin.math.sin(i * .62f + time * 7f) * 5.dp.toPx() * (1 - f) + (y / size.height) * 14.dp.toPx() * (1 - f), y) }
                        lineTo(0f, size.height); close()
                    }
                    clipPath(clip) { drawPath(wave, Brush.horizontalGradient(matter, 0f, size.width)); drawPath(wave, Color.White.copy(alpha = .35f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx())) }
                }
                val w = 1.dp.toPx()
                drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (warm) .9f else .5f), Color.White.copy(alpha = .1f), Color.White.copy(alpha = .3f))), Offset(w / 2, w / 2), Size(size.width - w, size.height - w), c, style = androidx.compose.ui.graphics.drawscope.Stroke(w))
            },
        Alignment.Center,
    ) {
        androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) { Icon(icon, 22.dp, ink, stroke = 1.7f); Spacer(Modifier.padding(start = 12.dp)) }
            Txt(text, T.Action, ink, maxLines = 1)
        }
    }
}
