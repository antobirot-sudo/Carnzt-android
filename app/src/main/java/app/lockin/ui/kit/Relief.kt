package app.lockin.ui.kit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Color as AColor
import android.graphics.ImageDecoder
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.util.LruCache
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.lockin.R
import app.lockin.data.Photos
import app.lockin.ui.theme.LocalPhotos
import app.lockin.ui.theme.LocalReduce
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.max

/** Inclinaison du téléphone, de -1 à 1, autour de la position où il est tenu. */
val LocalTilt = compositionLocalOf<State<Offset>> { mutableStateOf(Offset.Zero) }

/**
 * Lit la gravité pendant que l'app est visible. La position de repos suit lentement la main : allongé ou debout, l'image
 * revient au centre. Sous un petit seuil rien n'est publié, donc rien n'est redessiné quand le téléphone est posé.
 */
@Composable
fun rememberTilt(): State<Offset> {
    val out = remember { mutableStateOf(Offset.Zero) }
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val calm = LocalReduce.current
    DisposableEffect(owner, calm) {
        val sensors = context.getSystemService(SensorManager::class.java)
        val gravity = sensors?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            var rest: Offset? = null
            var soft = Offset.Zero
            var last = 0L
            override fun onSensorChanged(e: SensorEvent) {
                val now = Offset(e.values[0] / 9.81f, e.values[1] / 9.81f)
                val dt = if (last == 0L) 0.02f else ((e.timestamp - last) / 1e9f).coerceIn(0f, 0.1f)
                last = e.timestamp
                val base = rest ?: now
                rest = base + (now - base) * (dt / 3.5f)
                val aim = (now - base) * 2.4f
                soft += (Offset(-aim.x.coerceIn(-1f, 1f), aim.y.coerceIn(-1f, 1f)) - soft) * (dt / 0.10f).coerceAtMost(1f)
                if (abs(soft.x - out.value.x) + abs(soft.y - out.value.y) > 0.004f) out.value = soft
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
        }
        val watcher = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME && !calm && gravity != null) sensors?.registerListener(listener, gravity, SensorManager.SENSOR_DELAY_GAME)
            if (e == Lifecycle.Event.ON_PAUSE) { sensors?.unregisterListener(listener); listener.last = 0L }
        }
        owner.lifecycle.addObserver(watcher)
        onDispose { owner.lifecycle.removeObserver(watcher); sensors?.unregisterListener(listener) }
    }
    return out
}

/** Une photo et sa carte de profondeur, prêtes pour le GPU. */
class Art(val image: Bitmap, val depth: Bitmap) {
    val aspect = image.height.toFloat() / image.width
    fun depthAt(q: Offset): Float {
        val x = (q.x * depth.width).toInt().coerceIn(0, depth.width - 1)
        val y = (q.y * depth.height).toInt().coerceIn(0, depth.height - 1)
        return AColor.red(depth.getPixel(x, y)) / 255f
    }
}

private object ArtStore {
    private val cache = object : LruCache<String, Art>(64 * 1024) {
        override fun sizeOf(key: String, a: Art) = (a.image.byteCount + a.depth.byteCount) / 1024
    }

    fun peek(ref: String): Art? = cache.get(ref)

    fun load(context: Context, photos: Photos, ref: String): Art? {
        cache.get(ref)?.let { return it }
        val image = when (val m = photos.model(ref)) {
            is Int -> BitmapFactory.decodeResource(context.resources, m, BitmapFactory.Options().apply { inScaled = false })
            is File -> runCatching {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(m)) { d, info, _ ->
                    val k = 1500f / max(info.size.width, info.size.height)
                    if (k < 1f) d.setTargetSize((info.size.width * k).toInt(), (info.size.height * k).toInt())
                    d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            }.getOrNull()
            else -> null
        } ?: return null
        val id = Photos.depths[ref.removePrefix("asset:")]
        val depth = if (id != null) BitmapFactory.decodeResource(context.resources, id, BitmapFactory.Options().apply { inScaled = false }) else slope()
        return Art(image, depth).also { cache.put(ref, it) }
    }

    /** Sans carte connue (photo personnelle), on suppose simplement le bas plus proche que le haut. */
    private fun slope(): Bitmap = Bitmap.createBitmap(2, 32, Bitmap.Config.ARGB_8888).apply {
        for (y in 0 until 32) { val g = (40 + 190 * y / 31); for (x in 0..1) setPixel(x, y, AColor.rgb(g, g, g)) }
    }
}

@Composable
fun rememberArt(ref: String): State<Art?> {
    val context = LocalContext.current
    val photos = LocalPhotos.current
    return produceState(ArtStore.peek(ref), ref) { value = ArtStore.peek(ref) ?: withContext(Dispatchers.IO) { ArtStore.load(context, photos, ref) } }
}

/**
 * Horloge d'ambiance, en secondes. Elle tourne tant qu'on regarde vraiment l'écran, puis ralentit et s'arrête ; [wake]
 * la relance. La brume et la neige ne vident donc pas la batterie d'un téléphone oublié sur une table.
 */
@Composable
fun rememberLife(wake: Any? = Unit, seconds: Float = 45f): State<Float> {
    val time = rememberSaveable { mutableFloatStateOf(8f) }
    val owner = LocalLifecycleOwner.current
    if (!LocalReduce.current) LaunchedEffect(wake) {
        var left = seconds
        var due = 0f
        var last = withFrameNanos { it }
        while (left > 0f) withFrameNanos { t ->
            val dt = ((t - last) / 1e9f).coerceAtMost(0.05f)
            last = t
            if (owner.lifecycle.currentState == Lifecycle.State.RESUMED) {
                left -= dt
                // Soixante images par seconde suffisent à la brume, même sur un écran à 120 Hz.
                due += dt
                if (due >= 0.014f) { time.floatValue += due * (left / 5f).coerceIn(0f, 1f); due = 0f }
            }
        }
    }
    return time
}

/** Où regarde la caméra : un point de la photo, un grossissement, et la hauteur où la photo est posée. */
data class View(val eye: Offset = Offset(0.5f, 0.5f), val zoom: Float = 1.08f, val top: Float = 0f)

private const val REACH = 26f

/** Position à l'écran d'un point de la photo, relief compris : le sentier reste collé à la roche. */
fun Art.project(q: Offset, view: View, tilt: Offset, size: Size, density: Float) = project(q, depthAt(q), view, tilt, size, density)

fun Art.project(q: Offset, depth: Float, view: View, tilt: Offset, size: Size, density: Float): Offset {
    val h = size.width * aspect
    val lift = (depth - 0.30f) * REACH * density * view.zoom
    return Offset(
        size.width * (0.5f + (q.x - view.eye.x) * view.zoom) + tilt.x * lift,
        view.top + h * (0.5f + (q.y - view.eye.y) * view.zoom) + tilt.y * lift,
    )
}

class Weather(val fog: Float = 0.8f, val snow: Float = 0f, val dust: Float = 0f)

/** Nuit et aube selon l'heure, en douceur. */
fun nightAt(hour: Float) = when {
    hour < 6f -> 1f
    hour < 8f -> 1f - (hour - 6f) / 2f
    hour < 18f -> 0f
    hour < 21f -> (hour - 18f) / 3f
    else -> 1f
}
fun dawnAt(hour: Float) = (1f - abs(hour - 7.8f) / 2.2f).coerceIn(0f, 1f).let { m -> max(m, (1f - abs(hour - 18.6f) / 2f).coerceIn(0f, 1f) * 0.6f) }

@Composable
fun Relief(
    ref: String, modifier: Modifier, time: () -> Float, weather: Weather = Weather(), hour: Float = 15f, melt: Float = 0.72f,
    lamp: () -> Pair<Offset, Float>? = { null }, view: () -> View = { View() },
) {
    val art by rememberArt(ref)
    val tilt = LocalTilt.current
    val context = LocalContext.current
    val a = art
    if (a == null) { Spacer(modifier); return }
    val noise = remember { BitmapFactory.decodeResource(context.resources, R.drawable.tx_noise, BitmapFactory.Options().apply { inScaled = false }) }
    Spacer(modifier.drawWithCache {
        val shader = RuntimeShader(Shaders.RELIEF)
        fun input(name: String, b: Bitmap, t: Shader.TileMode) = shader.setInputShader(name, BitmapShader(b, t, t).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR })
        input("img", a.image, Shader.TileMode.CLAMP)
        input("dep", a.depth, Shader.TileMode.CLAMP)
        input("noise", noise, Shader.TileMode.REPEAT)
        val brush = ShaderBrush(shader)
        shader.setFloatUniform("size", size.width, size.height)
        shader.setFloatUniform("imgSize", a.image.width.toFloat(), a.image.height.toFloat())
        shader.setFloatUniform("depSize", a.depth.width.toFloat(), a.depth.height.toFloat())
        shader.setFloatUniform("fog", weather.fog)
        shader.setFloatUniform("snow", weather.snow)
        shader.setFloatUniform("dust", weather.dust)
        shader.setFloatUniform("night", nightAt(hour))
        shader.setFloatUniform("dawn", dawnAt(hour))
        shader.setFloatUniform("melt", melt)
        shader.setFloatUniform("px", density)
        onDrawBehind {
            val v = view()
            val l = lamp()
            val at = l?.let { a.project(it.first, v, tilt.value, size, density) } ?: Offset.Zero
            shader.setFloatUniform("cam", v.eye.x, v.eye.y, v.zoom, v.top)
            shader.setFloatUniform("tilt", tilt.value.x, tilt.value.y)
            shader.setFloatUniform("time", time())
            shader.setFloatUniform("lamp", at.x, at.y, l?.second ?: 0f)
            drawRect(brush)
        }
    })
}
