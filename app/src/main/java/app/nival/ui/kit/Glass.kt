package app.nival.ui.kit

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.nival.ui.theme.LocalTone
import app.nival.ui.theme.Tone
import kotlin.math.roundToInt

/** Les shaders existent depuis Android 13. En dessous, le verre est peint : translucide, avec les mêmes arêtes. */
val shadersAvailable = Build.VERSION.SDK_INT >= 33

/** Ce qui est derrière le verre, gardé dans un calque que le GPU relit : jamais de capture d'écran. */
class Backdrop(val layer: GraphicsLayer) { var origin = Offset.Zero }

val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

@Composable
fun rememberBackdrop(): Backdrop { val l = rememberGraphicsLayer(); return remember(l) { Backdrop(l) } }

fun Modifier.backdrop(b: Backdrop): Modifier = onGloballyPositioned { b.origin = it.positionInRoot() }.drawWithContent {
    b.layer.record { this@drawWithContent.drawContent() }
    drawLayer(b.layer)
}

/**
 * Peint [shader] sur le contenu réel situé derrière, avec [pad] de marge pour l'ombre.
 * [where] donne la position à l'écran de l'élément, lue au moment du dessin.
 */
@RequiresApi(33)
internal fun DrawScope.drawGlass(lens: GraphicsLayer, back: Backdrop?, shader: RuntimeShader, where: Offset, pad: Float, blur: Float) {
    val w = (size.width + 2 * pad).roundToInt(); val h = (size.height + 2 * pad).roundToInt()
    if (w <= 0 || h <= 0) return
    val glass = RenderEffect.createRuntimeShaderEffect(shader, "content")
    lens.renderEffect = (if (blur > 0f) RenderEffect.createChainEffect(glass, RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP)) else glass).asComposeRenderEffect()
    lens.record(this, layoutDirection, IntSize(w, h)) {
        // Un fond plein évite les bords transparents quand la page ne couvre pas toute la zone.
        drawRect(Color(0xFFB9C6DE))
        if (back != null) translate(pad - where.x + back.origin.x, pad - where.y + back.origin.y) { drawLayer(back.layer) }
    }
    translate(-pad, -pad) { drawLayer(lens) }
}

/** Contour lumineux très fin, plus vif en haut : la signature des surfaces de verre fixes. */
fun DrawScope.glassEdge(tone: Tone, radius: Float, strong: Float = 1f) {
    val w = 1.dp.toPx()
    val b = Brush.verticalGradient(0f to tone.rim.copy(alpha = tone.rim.alpha * strong), 0.5f to tone.rim.copy(alpha = tone.rim.alpha * 0.38f * strong), 1f to tone.rim.copy(alpha = tone.rim.alpha * 0.72f * strong))
    drawRoundRect(b, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(radius, radius), style = Stroke(w))
}

/** Ombre portée floue, préparée une fois puis redessinée sans calcul. */
fun shade(color: Color, blur: Float) = android.graphics.Paint().apply { isAntiAlias = true; this.color = color.toArgb(); maskFilter = android.graphics.BlurMaskFilter(blur, android.graphics.BlurMaskFilter.Blur.NORMAL) }

/** Pastille ou panneau de verre fixe : peint sans relire le fond, donc gratuit au défilement. */
@Composable
fun Modifier.pane(radius: Dp, fill: Color? = null, shadow: Boolean = true): Modifier {
    val tone = LocalTone.current
    return drawWithCache {
        val r = radius.toPx().coerceAtMost(size.minDimension / 2)
        val base = fill ?: tone.fill
        val body = Brush.verticalGradient(listOf(base.copy(alpha = (base.alpha * 1.12f).coerceAtMost(1f)), base.copy(alpha = base.alpha * 0.80f)))
        val sheen = Brush.verticalGradient(0f to Color.White.copy(alpha = if (tone.dark) .07f else .30f), .45f to Color.Transparent, endY = size.height)
        val under = if (shadow) shade(if (tone.dark) Color(0x40000000) else Color(0x243A2A4A), 7.dp.toPx()) else null; val drop = 3.dp.toPx()
        onDrawBehind {
            if (under != null) drawContext.canvas.nativeCanvas.drawRoundRect(0f, drop, size.width, size.height + drop, r, r, under)
            val c = CornerRadius(r, r)
            drawRoundRect(body, cornerRadius = c); drawRoundRect(sheen, cornerRadius = c)
            glassEdge(tone, r)
        }
    }
}

/** Bouton plein bordeaux : satiné, un filet de lumière en haut, une ombre teintée. */
fun Modifier.bordeaux(radius: Dp = 100.dp, pressed: () -> Float = { 0f }): Modifier = drawWithCache {
    val r = radius.toPx().coerceAtMost(size.minDimension / 2); val c = CornerRadius(r, r)
    val body = Brush.verticalGradient(listOf(Color(0xFF8E1239), Color(0xFF6A0B2B), Color(0xFF5D0925)))
    val under = shade(Color(0x594A0720), 10.dp.toPx()); val drop = 5.dp.toPx()
    val edge = Brush.verticalGradient(listOf(Color(0x80FFC9CE), Color(0x1AFFC9CE), Color(0x33FFC9CE)))
    onDrawBehind {
        val p = pressed()
        val fall = drop * (1f - .6f * p); drawContext.canvas.nativeCanvas.drawRoundRect(0f, fall, size.width, size.height + fall, r, r, under)
        drawRoundRect(body, cornerRadius = c)
        if (p > 0) drawRoundRect(Color(0xFFFFB7C2).copy(alpha = .10f * p), cornerRadius = c)
        val w = 1.dp.toPx(); drawRoundRect(edge, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), c, style = Stroke(w))
    }
}

/** Halo doux derrière un texte posé sur un paysage : la lisibilité sans cadre. */
fun Modifier.halo(color: Color, strength: Float = .55f): Modifier = drawBehind {
    drawRect(Brush.radialGradient(listOf(color.copy(alpha = strength), color.copy(alpha = strength * .55f), Color.Transparent), center, size.maxDimension * .62f), Offset(-size.width * .2f, -size.height * .6f), Size(size.width * 1.4f, size.height * 2.2f))
}
