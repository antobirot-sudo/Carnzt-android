package app.lockin.ui.kit

import android.graphics.RuntimeShader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lockin.ui.theme.LocalReduce
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Jauge liquide. [level] nul : rien n'a été mesuré, le tube reste vide. */
@Composable
fun Gauge(level: Float?, modifier: Modifier = Modifier, height: Dp = 13.dp, delayMs: Long = 0) {
    val calm = LocalReduce.current
    val tilt = LocalTilt.current
    val fill = remember { Animatable(0f) }
    val slosh = remember { Animatable(0f) }
    val time = remember { Animatable(0f) }
    LaunchedEffect(level) {
        val to = level ?: 0f
        if (calm) { fill.snapTo(to); return@LaunchedEffect }
        delay(delayMs)
        launch { slosh.snapTo(1f); slosh.animateTo(0f, tween(2200, easing = LinearOutSlowInEasing)) }
        launch { time.snapTo(0f); time.animateTo(2.2f, tween(2200, easing = LinearEasing)) }
        fill.animateTo(to, spring(0.62f, 38f))
    }
    Spacer(modifier.fillMaxWidth().height(height).drawWithCache {
        val shader = RuntimeShader(Shaders.GAUGE)
        val brush = ShaderBrush(shader)
        shader.setFloatUniform("size", size.width, size.height)
        shader.setFloatUniform("px", density)
        onDrawBehind {
            // Une progression encore nulle garde une goutte au départ : le tube est mesuré, pas vide.
            shader.setFloatUniform("level", if (level == null) 0f else fill.value.coerceIn(0.012f, 1f))
            shader.setFloatUniform("slosh", slosh.value)
            shader.setFloatUniform("time", time.value)
            shader.setFloatUniform("shine", 0.35f + tilt.value.x * 0.4f)
            drawRect(brush)
        }
    })
}
