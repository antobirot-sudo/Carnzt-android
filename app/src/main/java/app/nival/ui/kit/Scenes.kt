package app.nival.ui.kit

import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.nival.R
import app.nival.data.Sport
import app.nival.ui.theme.LocalHaptics
import app.nival.ui.theme.LocalMotion
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Passage des coordonnées d'une image de 1080 de large à celles de la page, recadrée en haut et au centre. */
class Fit(page: Size, val iw: Float, ih: Float) {
    val k = max(page.width / iw, page.height / ih); val dx = (page.width - iw * k) / 2
    fun x(v: Float) = dx + v * k
    fun y(v: Float) = v * k
}

private fun DrawScope.cover(img: ImageBitmap, shift: Offset = Offset.Zero, zoom: Float = 1f, alpha: Float = 1f) {
    val f = Fit(size, img.width.toFloat(), img.height.toFloat()); val k = f.k * zoom
    val w = img.width * k; val h = img.height * k
    drawImage(img, IntOffset.Zero, IntSize(img.width, img.height), IntOffset(((size.width - w) / 2 + shift.x).roundToInt(), (shift.y - (h - img.height * f.k) / 2).roundToInt()), IntSize(w.roundToInt(), h.roundToInt()), alpha = alpha)
}

/** Quand le défilement remonte l'image, son bas se fond dans la couleur du lieu au lieu de montrer un bord. */
private fun DrawScope.foot(color: Color, up: Float) {
    if (up <= .5f) return
    val end = size.height - up; val k = (up / 48.dp.toPx()).coerceAtMost(1f); val start = end - size.height * .34f
    drawRect(Brush.verticalGradient(listOf(color.copy(alpha = 0f), color.copy(alpha = k)), start, end - 1f), Offset(0f, start), Size(size.width, end - start))
    drawRect(color, Offset(0f, end - 1f), Size(size.width, up + 2f))
}

/** Paysage plein cadre. [shift] vient du défilement et de l'inclinaison ; [veil] l'embrume quand du texte passe dessus. */
@Composable
fun Landscape(res: Int, modifier: Modifier = Modifier, shift: () -> Offset = { Offset.Zero }, veil: () -> Float = { 0f }, fog: Color = Color(0xFFE6EBF5), mist: (() -> Float)? = null) {
    val img = art(res)
    Spacer(modifier.fillMaxSize().drawBehind {
        drawRect(fog)
        if (img != null) { val at = shift(); cover(img, at, 1.035f); foot(fog, -at.y) }
        if (mist != null) {
            // Deux nappes de brume qui se croisent très lentement, devant les montagnes et derrière l'objet.
            val t = mist()
            for (i in 0..1) {
                val x = size.width * (.5f + .55f * sin(t * (.050f + i * .021f) + i * 2.4f)); val y = size.height * (.27f + i * .13f); val r = size.width * (.62f + i * .15f)
                scale(1.5f, .22f, Offset(x, y)) { drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = .30f), Color.Transparent), Offset(x, y), r), r, Offset(x, y)) }
            }
        }
        val v = veil(); if (v > 0) drawRect(fog.copy(alpha = v.coerceIn(0f, 1f)))
    })
}

/** Quelques cristaux de neige : seize points, un seul passage de dessin. */
@Composable
fun Flakes(time: () -> Float, modifier: Modifier = Modifier, color: Color = Color.White, count: Int = 16) {
    val seeds = remember(count) { val r = java.util.Random(7); List(count) { FloatArray(5) { r.nextFloat() } } }
    Spacer(modifier.fillMaxSize().drawBehind {
        val t = time()
        seeds.forEach { s ->
            val y = ((s[1] + t * (.006f + s[2] * .010f)) % 1f); val x = s[0] + .03f * sin(t * (.2f + s[3] * .3f) + s[4] * 6f)
            val r = (.8f + s[2] * 1.9f) * density; val a = (.30f + .5f * s[3]) * sin(y * 3.14f)
            drawCircle(color.copy(alpha = a.coerceIn(0f, 1f)), r, Offset(x * size.width, y * size.height))
        }
    })
}

/** Réglages de pose d'un objet : largeur relative à la scène, hauteur du centre, ombre. */
private class Pose(val width: Float, val y: Float = .5f, val x: Float = .5f, val shadow: Float = .86f, val tall: Float = 1f)

private fun pose(name: String) = when (name) {
    "chaussure" -> Pose(1.0f, .50f, .5f, .93f, 1.06f); "marche" -> Pose(.98f, .50f, .5f, .93f, 1.04f); "halteres" -> Pose(1.05f, .60f, .5f, .92f)
    "velo" -> Pose(.82f, .50f); "natation" -> Pose(.86f, .52f); "ski" -> Pose(.84f, .54f); "boxe" -> Pose(.64f, .50f, .5f, .95f, 1.03f)
    "escalade" -> Pose(.94f, .55f); "mobilite" -> Pose(.68f, .54f); "chrono" -> Pose(.76f, .50f); "kettlebell" -> Pose(.48f, .52f)
    else -> Pose(.76f, .52f)
}

/**
 * L'objet du sport, suspendu dans la scène. Un balayage latéral le remplace : il recule en s'effaçant pendant que le
 * suivant s'avance.
 */
@Composable
fun Stage(sports: List<Sport>, index: Int, time: () -> Float, tilt: () -> Offset, modifier: Modifier = Modifier, dark: Boolean = false, onPick: (Int) -> Unit) {
    if (sports.isEmpty()) return
    val h = LocalHaptics.current; val motion = LocalMotion.current; val scope = rememberCoroutineScope(); val n = sports.size
    val off = remember { Animatable(0f) }; val pick by rememberUpdatedState(onPick)
    // Le choix s'affiche tout de suite, sans attendre son enregistrement : l'ancien objet ne réapparaît jamais.
    var now by remember(index, n) { mutableIntStateOf(index.coerceIn(0, n - 1)) }
    var width by remember { mutableFloatStateOf(1f) }
    fun go(dir: Int, v: Float = 0f) { if (n < 2) return; scope.launch { off.animateTo(-dir.toFloat(), if (motion.reduced) tween(90) else spring(.86f, 260f), v); now = ((now + dir) % n + n) % n; pick(now); off.snapTo(0f) } }
    Box(modifier.semantics {
        contentDescription = "Sport : ${sports.getOrNull(now)?.name}"
        customActions = listOf(CustomAccessibilityAction("Sport suivant") { go(1); true }, CustomAccessibilityAction("Sport précédent") { go(-1); true })
    }.draggable(rememberDraggableState { d -> if (n > 1) scope.launch { val b = off.value; val v = (b + d / width).coerceIn(-1f, 1f); if (abs(b) < .4f && abs(v) >= .4f) h.tab(); off.snapTo(v) } }, Orientation.Horizontal, onDragStopped = { v ->
        val f = v / width; val to = off.value + f * .12f
        when { to < -.35f -> go(1, f); to > .35f -> go(-1, f); else -> off.animateTo(0f, spring(.7f, 300f), f) }
    })) {
        val o = off.value; val next = if (o < 0) 1 else -1
        // L'entrant est dessiné derrière jusqu'à mi-course.
        if (o != 0f && n > 1) { val s = sports[((now + next) % n + n) % n]; Piece(s.art, { (1 - abs(off.value)) }, { next.toFloat() }, time, tilt, dark) {} }
        Piece(sports[now].art, { abs(off.value) }, { if (off.value < 0) -1f else 1f }, time, tilt, dark) { width = it }
    }
}

/** [away] : 0 au premier plan, 1 parti au loin ; [side] : de quel côté. */
@Composable
private fun Piece(name: String, away: () -> Float, side: () -> Float, time: () -> Float, tilt: () -> Offset, dark: Boolean, onWidth: (Float) -> Unit) {
    val img = art(Art.of(name)); val p = remember(name) { pose(name) }; val pop = remember { Animatable(if (img == null) 0f else 1f) }
    LaunchedEffect(img != null) { if (img != null) pop.animateTo(1f, tween(320)) }
    Spacer(Modifier.fillMaxSize().graphicsLayer {
        onWidth(size.width); val a = away().coerceIn(0f, 1f); val t = time(); val g = tilt()
        translationX = side() * a * size.width * .72f + g.x * 7.dp.toPx(); translationY = sin(t * .62f) * 4.2f.dp.toPx() + g.y * 5.dp.toPx() - a * 14.dp.toPx()
        val s = (1f - .34f * a) * (.96f + .04f * pop.value); scaleX = s; scaleY = s; rotationZ = sin(t * .41f + 1f) * .55f + side() * a * 7f; rotationY = side() * a * -26f; cameraDistance = 14f
        alpha = (1f - a * a * 1.15f).coerceIn(0f, 1f) * pop.value
    }.drawBehind {
        if (img == null) return@drawBehind
        var w = size.width * p.width; var hh = w * img.height / img.width; val limit = size.height * p.tall
        if (hh > limit) { w *= limit / hh; hh = limit }
        val cx = size.width * p.x; val cy = size.height * p.y
        // Ombre : large et pâle au loin, resserrée quand l'objet descend.
        val sy = min(cy + hh * .5f + 10.dp.toPx(), size.height * p.shadow + 16.dp.toPx()); val near = 1f + .06f * sin(time() * .62f); val r = w * .46f * near
        scale(1f, .15f, Offset(cx, sy)) {
            drawCircle(Brush.radialGradient(listOf((if (dark) Color(0xFF12030D) else Color(0xFF2B2A52)).copy(alpha = if (dark) .50f else .34f), Color.Transparent), Offset(cx, sy), r), r, Offset(cx, sy))
        }
        drawImage(img, IntOffset.Zero, IntSize(img.width, img.height), IntOffset((cx - w / 2).roundToInt(), (cy - hh / 2).roundToInt()), IntSize(w.roundToInt(), hh.roundToInt()))
    })
}

/** Petite vignette d'objet, immobile. */
@Composable
fun Mini(name: String, modifier: Modifier = Modifier) {
    val img = art(Art.of(name))
    Spacer(modifier.drawBehind {
        if (img == null) return@drawBehind
        val k = min(size.width / img.width, size.height * .92f / img.height); val w = img.width * k; val hh = img.height * k; val x = (size.width - w) / 2; val y = (size.height * .94f - hh) / 2
        scale(1f, .16f, Offset(size.width / 2, y + hh)) { drawCircle(Brush.radialGradient(listOf(Color(0xFF2B2A52).copy(alpha = .30f), Color.Transparent), Offset(size.width / 2, y + hh), w * .48f), w * .48f, Offset(size.width / 2, y + hh)) }
        drawImage(img, IntOffset.Zero, IntSize(img.width, img.height), IntOffset(x.roundToInt(), y.roundToInt()), IntSize(w.roundToInt(), hh.roundToInt()))
    })
}

/** Volume affiché : il grossit vite au début, puis de moins en moins. Boire davantage n'est jamais mis en scène comme un exploit. */
fun waterVolume(ml: Int): Float = .42f + .68f * (1f - exp(-ml / 900f))

private fun bitmapShader(b: ImageBitmap, m: Matrix? = null) = BitmapShader(b.asAndroidBitmap(), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { if (Build.VERSION.SDK_INT >= 33) filterMode = BitmapShader.FILTER_MODE_LINEAR; if (m != null) setLocalMatrix(m) }

/** Le ruban dans l'image du lac, mesuré sur la composition : coin haut gauche et largeur, sur 1080. */
private const val RIBBON_Y = 455f

/** Le lac et sa sculpture d'eau. [pours] augmente à chaque verre : une goutte tombe, rejoint l'eau, une onde la parcourt. */
@Composable
fun WaterScene(ml: Int, pours: Int, time: () -> Float, modifier: Modifier = Modifier, shift: () -> Float = { 0f }, veil: () -> Float = { 0f }) {
    val bg = art(R.drawable.bg_eau); val rb = art(R.drawable.eau_ruban); val motion = LocalMotion.current
    val vol = remember { Animatable(waterVolume(ml)) }; val fall = remember { Animatable(0f) }; val merge = remember { Animatable(0f) }; val sx = remember { Animatable(.62f) }; val sf = remember { Animatable(0f) }
    val scope = rememberCoroutineScope(); var seen by remember { mutableFloatStateOf(pours.toFloat()) }
    LaunchedEffect(ml, pours) {
        val to = waterVolume(ml)
        if (pours.toFloat() == seen || motion.reduced) { seen = pours.toFloat(); vol.animateTo(to, tween(if (motion.reduced) 1 else 700, easing = FastOutSlowInEasing)); return@LaunchedEffect }
        seen = pours.toFloat(); merge.snapTo(0f); fall.snapTo(.001f)
        fall.animateTo(1f, tween(360, easing = FastOutLinearInEasing))
        scope.launch { merge.animateTo(1f, tween(170)); fall.snapTo(0f) }
        scope.launch { sf.snapTo(0f); sf.animateTo(1f, tween(110)); sf.animateTo(0f, tween(1150, easing = LinearOutSlowInEasing)) }
        scope.launch { sx.snapTo(.62f); sx.animateTo(-.15f, tween(1100, easing = LinearOutSlowInEasing)) }
        vol.animateTo(to, spring(.45f, 60f))
    }
    val shader = remember { if (shadersAvailable) RuntimeShader(Shaders.WATER) else null }
    Spacer(modifier.fillMaxSize().drawWithCache {
        val fit = bg?.let { Fit(size, it.width.toFloat(), it.height.toFloat()) }
        val m = Matrix().apply { fit?.let { setScale(it.k * 1.0f, it.k); postTranslate(it.dx, 0f) } }
        if (shader != null && bg != null && rb != null && fit != null && Build.VERSION.SDK_INT >= 33) {
            shader.setInputShader("scene", bitmapShader(bg, m)); shader.setInputShader("ribbon", bitmapShader(rb))
            shader.setFloatUniform("size", size.width, size.height); shader.setFloatUniform("px", density); shader.setFloatUniform("width", 1080 * fit.k); shader.setFloatUniform("lake", fit.y(655f), fit.y(2100f))
        }
        val brush = shader?.let { ShaderBrush(it) }
        onDrawBehind {
            val s = shift()
            drawRect(Color(0xFFDCE4F1))
            if (bg != null && fit != null) {
                val dropX = fit.x(1080 * .62f); val end = fit.y(RIBBON_Y + 1080 * .19f); val y0 = fit.y(120f); val f = fall.value
                val r = (12.dp.toPx() * (1f + .8f * merge.value)); val y = y0 + (end - y0) * f
                drawContext.canvas.save(); drawContext.canvas.translate(0f, -s * .28f)
                if (shader != null && rb != null && brush != null && Build.VERSION.SDK_INT >= 33) {
                    shader.setFloatUniform("origin", fit.x(0f), fit.y(RIBBON_Y)); shader.setFloatUniform("volume", vol.value); shader.setFloatUniform("time", time())
                    shader.setFloatUniform("surge", sx.value, sf.value); shader.setFloatUniform("drop", dropX, y, if (f > 0f) r else 0f, merge.value)
                    drawRect(brush, size = Size(size.width, size.height + s * .28f + 2f))
                } else {
                    cover(bg)
                    if (rb != null) {
                        val w = 1080 * fit.k; val h0 = rb.height * fit.k; val k = vol.value * (1f + .3f * sf.value)
                        scale(1f, k, Offset(size.width / 2, fit.y(RIBBON_Y) + h0 * .5f)) { drawImage(rb, IntOffset.Zero, IntSize(rb.width, rb.height), IntOffset(fit.dx.roundToInt(), fit.y(RIBBON_Y).roundToInt()), IntSize(w.roundToInt(), h0.roundToInt())) }
                    }
                    if (f > 0f) drawCircle(Brush.radialGradient(listOf(Color(0xE6FFFFFF), Color(0x99A9C6E4)), Offset(dropX - r * .3f, y - r * .4f), r * 1.3f), r, Offset(dropX, y), 1f - merge.value)
                }
                drawContext.canvas.restore()
            }
            foot(Color(0xFFE6EBF5), s * .28f); val v = veil(); if (v > 0) drawRect(Color(0xFFE6EBF5).copy(alpha = v.coerceIn(0f, 1f)))
        }
    })
}

/** Lac de nuit : croissant de lune, étoiles calmes, reflets qui respirent. */
@Composable
fun LakeScene(time: () -> Float, modifier: Modifier = Modifier, shift: () -> Float = { 0f }, veil: () -> Float = { 0f }, moon: Boolean = true) {
    val bg = art(R.drawable.bg_nuit); val mo = art(R.drawable.lune); val shader = remember { if (shadersAvailable) RuntimeShader(Shaders.LAKE) else null }
    val stars = remember { val r = java.util.Random(11); List(26) { FloatArray(4) { r.nextFloat() } } }
    Spacer(modifier.fillMaxSize().drawWithCache {
        val fit = bg?.let { Fit(size, it.width.toFloat(), it.height.toFloat()) }
        if (shader != null && bg != null && fit != null && Build.VERSION.SDK_INT >= 33) {
            shader.setInputShader("scene", bitmapShader(bg, Matrix().apply { setScale(fit.k, fit.k); postTranslate(fit.dx, 0f) })); shader.setFloatUniform("px", density); shader.setFloatUniform("lake", fit.y(800f), fit.y(2211f))
        }
        val brush = shader?.let { ShaderBrush(it) }
        onDrawBehind {
            val s = shift(); val t = time(); drawRect(Color(0xFF2A1024))
            if (bg != null && fit != null) {
                drawContext.canvas.save(); drawContext.canvas.translate(0f, -s * .28f)
                if (shader != null && brush != null) { if (Build.VERSION.SDK_INT >= 33) shader.setFloatUniform("time", t); drawRect(brush, size = Size(size.width, size.height + s * .28f + 2f)) } else cover(bg)
                drawContext.canvas.restore()
                stars.forEach { st -> drawCircle(Color(0xFFFFE9DC).copy(alpha = (.18f + .42f * (.5f + .5f * sin(t * (.35f + st[3] * .5f) + st[2] * 6f))) * (.4f + .6f * st[3])), (.5f + st[2] * .9f) * density, Offset(st[0] * size.width, st[1] * fit.y(420f) - s * .1f)) }
                if (moon && mo != null) {
                    val w = fit.k * 205f; val x = fit.x(745f) + sin(t * .05f) * 3.dp.toPx(); val y = fit.y(235f) + cos(t * .04f) * 3.dp.toPx() - s * .16f; val c = Offset(x + w * .62f, y + w * .55f)
                    drawCircle(Brush.radialGradient(listOf(Color(0xFFF7D0B4).copy(alpha = .20f + .03f * sin(t * .3f)), Color.Transparent), c, w * 1.25f), w * 1.25f, c)
                    drawImage(mo, IntOffset.Zero, IntSize(mo.width, mo.height), IntOffset(x.roundToInt(), y.roundToInt()), IntSize(w.roundToInt(), w.roundToInt()))
                }
            }
            foot(Color(0xFF2A1024), s * .28f); val v = veil(); if (v > 0) drawRect(Color(0xFF2A1024).copy(alpha = v.coerceIn(0f, 1f)))
        }
    })
}

/** Tracé de la piste, relevé sur le paysage : x, y, largeur visible. */
private val TRACK = floatArrayOf(
    60f, 1045f, 86f, 240f, 952f, 80f, 400f, 885f, 72f, 530f, 835f, 66f, 640f, 780f, 72f, 715f, 730f, 78f, 735f, 690f, 74f, 715f, 655f, 60f, 660f, 630f, 42f, 580f, 610f, 26f, 500f, 594f, 18f,
    430f, 575f, 15f, 392f, 555f, 13f, 376f, 530f, 12f, 392f, 502f, 11f, 440f, 478f, 10f, 520f, 458f, 9f, 620f, 442f, 8f, 740f, 426f, 7f, 860f, 412f, 6f, 980f, 402f, 5.5f, 1080f, 394f, 5f,
)

/**
 * La piste de la séance. La bille avance avec la progression réelle ; la piste derrière elle garde sa couleur, celle à
 * venir est encore sous la neige.
 */
@Composable
fun TrackScene(progress: () -> Float, pulse: () -> Float, modifier: Modifier = Modifier) {
    val bg = art(R.drawable.bg_piste); val ball = art(R.drawable.bille)
    Spacer(modifier.fillMaxSize().drawWithCache {
        val fit = bg?.let { Fit(size, it.width.toFloat(), it.height.toFloat()) } ?: Fit(size, 1080f, 2211f)
        val n = TRACK.size / 3; val pts = List(n) { Offset(fit.x(TRACK[it * 3]), fit.y(TRACK[it * 3 + 1])) }; val wide = FloatArray(n) { TRACK[it * 3 + 2] * fit.k }
        val path = Path().apply {
            moveTo(pts[0].x, pts[0].y)
            for (i in 0 until n - 1) { val a = pts[max(i - 1, 0)]; val b = pts[i]; val c = pts[i + 1]; val d = pts[min(i + 2, n - 1)]; cubicTo(b.x + (c.x - a.x) / 6, b.y + (c.y - a.y) / 6, c.x - (d.x - b.x) / 6, c.y - (d.y - b.y) / 6, c.x, c.y) }
        }
        val pm = PathMeasure().apply { setPath(path, false) }; val len = pm.length
        // Distance de chaque point relevé, pour retrouver la largeur de la piste n'importe où.
        val marks = FloatArray(n); run { var j = 0; for (s in 0..600) { val d = len * s / 600; val p = pm.getPosition(d); while (j < n && (p - pts[j]).getDistance() < 9f * fit.k + 4f) { marks[j] = d; j++ } }; for (i in 1 until n) if (marks[i] < marks[i - 1]) marks[i] = marks[i - 1]; marks[n - 1] = len }
        fun width(d: Float): Float { for (i in 1 until n) if (d <= marks[i]) { val s = (marks[i] - marks[i - 1]).coerceAtLeast(1f); val f = (d - marks[i - 1]) / s; return wide[i - 1] + (wide[i] - wide[i - 1]) * f }; return wide[n - 1] }
        val steps = 90; val home = len * .055f
        onDrawBehind {
            drawRect(Color(0xFFDDE5F2)); if (bg != null) cover(bg)
            // La perspective tasse le lointain : la bille y ralentit à l'écran.
            val p = progress().coerceIn(0f, 1f); val eased = 1f - (1f - p) * (1f - p) * (.55f + .45f * (1f - p)); val at = home + (len - home) * (if (p <= 0f) 0f else (p * .55f + eased * .45f))
            val snow = Path(); val left = ArrayList<Offset>(steps); val right = ArrayList<Offset>(steps)
            for (i in 0..steps) { val d = at + (len - at) * i / steps; val o = pm.getPosition(d); val g = pm.getTangent(d); val nx = Offset(-g.y, g.x); val w = width(d) * .50f; left += o + nx * w; right += o - nx * w }
            if (left.isNotEmpty()) { snow.moveTo(left[0].x, left[0].y); left.forEach { snow.lineTo(it.x, it.y) }; for (i in right.indices.reversed()) snow.lineTo(right[i].x, right[i].y); snow.close(); drawPath(snow, Color(0xFFE9EDF6).copy(alpha = .56f)) }
            val o = pm.getPosition(at); val r = max(width(at) * .43f, 7.dp.toPx()); val u = pulse()
            scale(1f, .32f, Offset(o.x, o.y + r * .35f)) { drawCircle(Brush.radialGradient(listOf(Color(0xFF2A0412).copy(alpha = .55f), Color.Transparent), Offset(o.x, o.y + r * .35f), r * 1.5f), r * 1.5f, Offset(o.x, o.y + r * .35f)) }
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFB9A8).copy(alpha = .40f + .25f * u), Color.Transparent), Offset(o.x, o.y - r * .5f), r * (2.0f + .5f * u)), r * (2.0f + .5f * u), Offset(o.x, o.y - r * .5f))
            if (ball != null) { val b = r * 2.06f; drawImage(ball, IntOffset.Zero, IntSize(ball.width, ball.height), IntOffset((o.x - b / 2).roundToInt(), (o.y - r * .55f - b / 2).roundToInt()), IntSize(b.roundToInt(), b.roundToInt())) }
        }
    })
}
