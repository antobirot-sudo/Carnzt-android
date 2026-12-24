package app.lockin.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import app.lockin.R
import app.lockin.ui.kit.Ic
import app.lockin.ui.kit.band
import app.lockin.ui.theme.C
import app.lockin.ui.theme.T
import kotlin.math.roundToInt

/** Ce que le widget montre à cet instant. */
sealed interface Face {
    /** Choisir une durée et lancer. */
    data class Ready(val title: String, val minutes: Float) : Face
    /** Séance en cours, en pause ou terminée. Les chiffres sont posés par-dessus, dans une vue qu'Android anime. */
    data class Active(val title: String, val note: String, val left: String, val leftIcon: Ic?, val right: String?, val gold: Boolean) : Face
    data class Message(val title: String, val note: String) : Face
}

/** Géométrie en dp, partagée par le dessin et les zones à toucher. */
class Frame(val w: Float, val h: Float) {
    val edge = 14f
    val button = (h * 0.255f).coerceIn(38f, 54f)
    val floor = 12f
    val titled = h >= 158f
    val head = if (titled) 37f else 6f
    val dialH = (h - button - floor - head).coerceAtLeast(40f)
    /** L'horloge garde ses proportions : elle grandit ou se resserre d'un bloc. */
    val scale = minOf(dialH / 108f, w / 262f).coerceIn(0.45f, 1.45f)
    val clock = ((h - button - floor - head - (if (titled) 22f else 18f)) * 0.86f).coerceIn(30f, 92f)
}

/** Dessine le widget avec les mêmes matières que l'application, dans une image unique. */
class Painter(private val context: Context) {
    private val fonts = createFontFamilyResolver(context)
    private val photos = HashMap<Int, ImageBitmap?>()

    private fun photo(id: Int) = photos.getOrPut(id) {
        BitmapFactory.decodeResource(context.resources, id, BitmapFactory.Options().apply { inScaled = false; inSampleSize = 2 })?.asImageBitmap()
    }

    fun paint(face: Face, f: Frame, density: Float): Bitmap {
        val bitmap = Bitmap.createBitmap((f.w * density).roundToInt(), (f.h * density).roundToInt(), Bitmap.Config.ARGB_8888)
        val size = Size(bitmap.width.toFloat(), bitmap.height.toFloat())
        val canvas = Canvas(bitmap.asImageBitmap())
        // Le texte suit la taille du widget, pas celle du système : rien ne doit déborder d'une image.
        val plain = Density(density, 1f)
        CanvasDrawScope().draw(plain, LayoutDirection.Ltr, canvas, size) {
            val texts = TextMeasurer(fonts, plain, LayoutDirection.Ltr, 0)
            when (face) {
                is Face.Ready -> {
                    ground(R.drawable.ph_hero, 0.34f, 0.72f)
                    if (f.titled) line(texts, face.title, T.Sub.copy(fontSize = T.Sub.fontSize * 0.86f), 19f, f)
                }
                is Face.Active -> {
                    ground(R.drawable.ph_active, 0.55f, 0.20f)
                    active(texts, face, f)
                }
                is Face.Message -> {
                    ground(R.drawable.ph_hero, 0.34f, 0.60f)
                    line(texts, face.title, T.Heading, f.h * 0.40f, f); line(texts, face.note, T.Small.copy(color = C.Soft), f.h * 0.64f, f)
                }
            }
        }
        if (face is Face.Ready) {
            val zoomed = Density(density * f.scale, 1f)
            canvas.save()
            canvas.translate(0f, (f.head - 5f * f.scale + (f.dialH - 108f * f.scale).coerceAtLeast(0f) / 2) * density)
            CanvasDrawScope().draw(zoomed, LayoutDirection.Ltr, canvas, Size(size.width, 108f * f.scale * density)) {
                band(face.minutes, TimerWidget.MAX, Offset.Zero, TextMeasurer(fonts, zoomed, LayoutDirection.Ltr, 0))
            }
            canvas.restore()
            CanvasDrawScope().draw(plain, LayoutDirection.Ltr, canvas, size) {
                gold(TextMeasurer(fonts, plain, LayoutDirection.Ltr, 0), "Lancer l'activité", Ic.PLAY, Rect(f.edge, f.h - f.floor - f.button, f.w - f.edge, f.h - f.floor))
            }
        }
        return bitmap
    }

    /** Le décor : la photo, presque éteinte, sous la nuit bordeaux. */
    private fun DrawScope.ground(id: Int, at: Float, dark: Float) {
        drawRect(C.Night)
        photo(id)?.let { p ->
            val k = size.width / p.width
            val h = (size.height / k).roundToInt().coerceAtMost(p.height)
            val y = ((p.height - h) * at).roundToInt()
            drawImage(p, IntOffset(0, y), IntSize(p.width, h), IntOffset.Zero, IntSize(size.width.roundToInt(), (h * k).roundToInt()), filterQuality = FilterQuality.Medium)
        }
        drawRect(Brush.verticalGradient(0f to C.Night.copy(alpha = dark * 0.72f), 0.55f to C.Night.copy(alpha = dark), 1f to C.Night.copy(alpha = (dark + 0.24f).coerceAtMost(1f))))
        drawRect(Brush.radialGradient(listOf(C.Plum.copy(alpha = 0.38f), Color.Transparent), Offset(size.width / 2, size.height * 0.62f), size.width * 0.52f))
    }

    private fun DrawScope.line(m: TextMeasurer, text: String, style: TextStyle, y: Float, f: Frame) {
        val t = m.measure(text, style, TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = ((f.w - 32f) * density).toInt()))
        drawText(t, topLeft = Offset((size.width - t.size.width) / 2f, y * density - t.size.height / 2f))
    }

    private fun DrawScope.active(m: TextMeasurer, a: Face.Active, f: Frame) {
        line(m, a.title, if (f.titled) T.Sub.copy(fontSize = T.Sub.fontSize * 0.86f) else T.Tiny, if (f.titled) 22f else 13f, f)
        val base = f.h - f.floor - f.button
        if (f.titled) line(m, a.note, T.Small.copy(color = C.Soft), base - 15f, f)
        val gap = 10f
        val half = if (a.right == null) f.w - 2 * f.edge else (f.w - 2 * f.edge - gap) / 2
        val first = Rect(f.edge, base, f.edge + half, base + f.button)
        if (a.gold) gold(m, a.left, a.leftIcon, first) else glass(m, a.left, a.leftIcon, first)
        if (a.right != null) glass(m, a.right, Ic.PLUS, Rect(first.right + gap, base, f.w - f.edge, base + f.button))
    }

    private fun DrawScope.gold(m: TextMeasurer, text: String, icon: Ic?, dp: Rect) {
        val r = Rect(dp.left * density, dp.top * density, dp.right * density, dp.bottom * density)
        val corner = CornerRadius(r.height / 2)
        // La lueur posée dessous, l'or satiné, puis le reflet du bord : les trois couches du bouton de l'app.
        withTransform({ translate(r.center.x, r.top + r.height * 0.72f); scale(r.width * 0.58f, r.height * 1.0f, Offset.Zero) }) {
            drawRect(Brush.radialGradient(listOf(C.Gold.copy(alpha = 0.30f), C.Gold.copy(alpha = 0.09f), Color.Transparent), Offset.Zero, 1f), Offset(-1f, -1f), Size(2f, 2f), blendMode = BlendMode.Plus)
        }
        val shape = Path().apply { addRoundRect(RoundRect(r, corner)) }
        clipPath(shape) {
            drawRect(Brush.verticalGradient(0f to Color(0xFFF3C6AC), 0.42f to Color(0xFFE9B598), 0.80f to Color(0xFFCB907A), 1f to Color(0xFFDDA48C), startY = r.top, endY = r.bottom), r.topLeft, r.size)
            drawRect(Brush.horizontalGradient(0f to Color(0x33502018), 0.26f to Color(0x30FFF0E2), 0.60f to Color.Transparent, 1f to Color(0x3D502018), startX = r.left, endX = r.right), r.topLeft, r.size)
        }
        drawPath(shape, Brush.verticalGradient(listOf(Color(0xE6FFF1E4), Color(0x33FFE0CB), Color(0x99FFE0CB)), r.top, r.bottom), style = Stroke(1.2f * density))
        label(m, text, icon, r, C.Ink)
    }

    private fun DrawScope.glass(m: TextMeasurer, text: String, icon: Ic?, dp: Rect) {
        val r = Rect(dp.left * density, dp.top * density, dp.right * density, dp.bottom * density)
        val shape = Path().apply { addRoundRect(RoundRect(r, CornerRadius(r.height / 2))) }
        drawPath(shape, Brush.verticalGradient(listOf(Color(0xB35B2630), Color(0xB33A121D)), r.top, r.bottom))
        drawPath(shape, Brush.linearGradient(listOf(C.Glow.copy(alpha = 0.85f), C.Gold.copy(alpha = 0.22f), C.Gold.copy(alpha = 0.55f)), r.topLeft, r.bottomRight), style = Stroke(1.1f * density))
        label(m, text, icon, r, C.Ivory)
    }

    private fun DrawScope.label(m: TextMeasurer, text: String, icon: Ic?, r: Rect, color: Color) {
        val t = m.measure(text, T.Button.copy(color = color, fontSize = T.Button.fontSize * 0.94f), maxLines = 1)
        // Trop étroit pour les deux : le mot reste, l'icône s'efface.
        val drawn = icon != null && t.size.width + 55f * density < r.width
        val i = if (drawn) 18f * density else 0f
        val gap = if (drawn) 9f * density else 0f
        val x = r.center.x - (t.size.width + i + gap) / 2
        if (drawn && icon != null) withTransform({ translate(x, r.center.y - i / 2); scale(i / 24f, i / 24f, Offset.Zero) }) {
            drawPath(PathParser().parsePathString(icon.d).toPath(), color, style = Stroke(icon.weight, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        drawText(t, topLeft = Offset(x + i + gap, r.center.y - t.size.height / 2f))
    }
}
