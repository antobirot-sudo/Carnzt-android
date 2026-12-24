package app.lockin.ui.kit

import android.graphics.RuntimeShader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.lockin.ui.theme.C
import app.lockin.ui.theme.LocalHaptics
import app.lockin.ui.theme.LocalReduce
import app.lockin.ui.theme.T
import kotlinx.coroutines.launch

@Composable
fun Txt(
    text: String,
    style: TextStyle = T.Body,
    modifier: Modifier = Modifier,
    color: Color = style.color,
    align: TextAlign = TextAlign.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
) = BasicText(text, modifier, style.copy(color = color, textAlign = align), maxLines = maxLines, overflow = TextOverflow.Ellipsis)

/** Réponse physique au doigt : écrasement sous la pression, rebond au relâchement. */
@Stable
class Press {
    val source = MutableInteractionSource()
    val amount = Animatable(0f)
    var at by mutableStateOf(Offset.Unspecified)
}

@Composable
fun rememberPress(): Press {
    val press = remember { Press() }
    LaunchedEffect(press) {
        press.source.interactions.collect { i ->
            when (i) {
                is PressInteraction.Press -> { press.at = i.pressPosition; launch { press.amount.animateTo(1f, spring(0.7f, 1400f)) } }
                is PressInteraction.Release, is PressInteraction.Cancel -> launch { press.amount.animateTo(0f, spring(0.38f, 520f)) }
            }
        }
    }
    return press
}

fun Modifier.squash(press: Press, depth: Float = 0.035f): Modifier = graphicsLayer {
    val p = press.amount.value
    scaleX = 1f - depth * p
    scaleY = 1f - depth * 1.9f * p
    if (press.at != Offset.Unspecified && size.width > 0f) {
        transformOrigin = TransformOrigin(0.5f + (press.at.x / size.width - 0.5f) * 0.35f, 0.5f)
    }
}

@Composable
fun Modifier.touch(press: Press, enabled: Boolean = true, role: Role = Role.Button, label: String? = null, tick: Boolean = true, onClick: () -> Unit): Modifier {
    val haptics = LocalHaptics.current
    return clickable(press.source, indication = null, enabled = enabled, role = role, onClickLabel = label) {
        if (tick) haptics.select()
        onClick()
    }
}

/** Verre fumé. [light] : position horizontale de l'éclat, de 0 à 1. */
fun Modifier.glass(radius: Dp = 28.dp, light: Float = 0.3f, fill: Float = 0.78f, glow: Float = 1f): Modifier = drawWithCache {
    val shader = RuntimeShader(Shaders.GLASS)
    shader.setFloatUniform("size", size.width, size.height)
    shader.setFloatUniform("radius", radius.toPx())
    shader.setFloatUniform("lx", size.width * light)
    shader.setFloatUniform("fill", fill)
    shader.setFloatUniform("glow", glow)
    shader.setFloatUniform("px", density)
    val brush = ShaderBrush(shader)
    onDrawBehind { drawRect(brush) }
}

/** Or rosé satiné, dont l'éclat rejoint le doigt. */
fun Modifier.satin(press: Press): Modifier = drawWithCache {
    val shader = RuntimeShader(Shaders.SATIN)
    val brush = ShaderBrush(shader)
    shader.setFloatUniform("size", size.width, size.height)
    shader.setFloatUniform("px", density)
    val rest = Offset(size.width * 0.27f, -size.height * 0.55f)
    onDrawBehind {
        val p = press.amount.value.coerceIn(0f, 1f)
        val to = if (press.at == Offset.Unspecified) rest else press.at
        shader.setFloatUniform("light", rest.x + (to.x - rest.x) * p, rest.y + (to.y - rest.y) * p)
        shader.setFloatUniform("press", p)
        drawRect(brush)
    }
}

/** L'action principale d'un écran. Une seule par écran. */
@Composable
fun GoldButton(
    text: String, modifier: Modifier = Modifier, icon: Ic? = null, trailing: String? = null, enabled: Boolean = true, onClick: () -> Unit,
) {
    val press = rememberPress()
    Row(
        modifier.fillMaxWidth().height(58.dp).squash(press).graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .satin(press).touch(press, enabled, onClick = onClick).padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, 20.dp, C.Ink); Spacer(Modifier.width(12.dp)) }
        Txt(text, T.Button, color = C.Ink, maxLines = 1)
        if (trailing != null) {
            Txt("   ·   ", T.Button, color = C.Ink.copy(alpha = 0.6f))
            Txt(trailing, T.Sub.copy(fontSize = T.Value.fontSize * 1.08f), color = C.Ink, maxLines = 1)
        }
    }
}

@Composable
fun GlassButton(
    text: String, modifier: Modifier = Modifier, icon: Ic? = null, light: Float = 0.3f, height: Dp = 52.dp, onClick: () -> Unit,
) {
    val press = rememberPress()
    Row(
        modifier.heightIn(min = 48.dp).height(height).squash(press).glass(height / 2, light).touch(press, onClick = onClick).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, 19.dp, C.Glow); Spacer(Modifier.width(10.dp)) }
        Txt(text, T.Label, maxLines = 1)
    }
}

/** Action discrète : du texte, une ligne, 48 dp de surface tactile. */
@Composable
fun Quiet(text: String, modifier: Modifier = Modifier, icon: Ic? = null, color: Color = C.Soft, onClick: () -> Unit) {
    val press = rememberPress()
    Row(
        modifier.height(48.dp).squash(press, 0.05f).touch(press, onClick = onClick).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, 16.dp, color); Spacer(Modifier.width(7.dp)) }
        Txt(text, T.Small, color = color, maxLines = 1)
    }
}

@Composable
fun RoundButton(icon: Ic, label: String, modifier: Modifier = Modifier, size: Dp = 48.dp, tint: Color = C.Ivory, onClick: () -> Unit) {
    val press = rememberPress()
    Box(
        modifier.size(size).squash(press, 0.06f).glass(size / 2, 0.35f, 0.6f).touch(press, label = label, onClick = onClick).describe(label),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, size * 0.42f, tint) }
}

/** Un choix parmi d'autres. */
@Composable
fun Choice(text: String, selected: Boolean, modifier: Modifier = Modifier, icon: Ic? = null, onClick: () -> Unit) {
    val press = rememberPress()
    Row(
        modifier.heightIn(min = 46.dp).squash(press, 0.05f)
            .then(if (selected) Modifier.satin(press) else Modifier.glass(23.dp, 0.3f, 0.5f, 0.35f))
            .touch(press, role = Role.RadioButton, onClick = onClick).selectedState(selected).padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        val c = if (selected) C.Ink else C.Ivory
        if (icon != null) { Icon(icon, 18.dp, c); Spacer(Modifier.width(9.dp)) }
        Txt(text, T.Small.copy(fontSize = T.Body.fontSize * 0.96f), color = c, maxLines = 1)
    }
}

/** Intertitre : petites capitales et un filet qui s'éteint. */
@Composable
fun Section(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Txt(text.uppercase(), T.Caps, color = C.Gold)
        Spacer(Modifier.width(16.dp))
        Hairline(Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
fun Hairline(modifier: Modifier = Modifier, strength: Float = 0.45f) {
    Box(modifier.fillMaxWidth().height(1.dp).drawWithCache {
        val b = androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(C.Gold.copy(alpha = strength), C.Gold.copy(alpha = strength * 0.5f), Color.Transparent))
        onDrawBehind { drawRect(b) }
    })
}

/** Apparition en cascade : chaque élément monte de quelques points avec sa lumière. */
@Composable
fun Modifier.arrive(index: Int = 0, key: Any? = Unit): Modifier {
    if (LocalReduce.current) return this
    val a = remember(key) { Animatable(0f) }
    LaunchedEffect(key) {
        kotlinx.coroutines.delay(index * 55L)
        a.animateTo(1f, spring(0.86f, Spring.StiffnessLow))
    }
    return graphicsLayer {
        alpha = a.value.coerceIn(0f, 1f)
        translationY = (1f - a.value) * 26.dp.toPx()
    }
}

@Composable
fun Centered(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) = Box(modifier, Alignment.Center, content = content)

@Composable
fun rememberFlag(initial: Boolean = false) = remember { mutableStateOf(initial) }
