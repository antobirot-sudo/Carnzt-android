package app.nival.ui.kit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import app.nival.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Images décodées une seule fois, hors du fil d'affichage, directement en mémoire graphique.
 * Pour remplacer un visuel, il suffit de déposer un fichier du même nom dans res/drawable-nodpi.
 */
object Art {
    private val cache = ConcurrentHashMap<Int, ImageBitmap>()

    fun peek(@DrawableRes id: Int) = cache[id]
    fun load(c: Context, @DrawableRes id: Int): ImageBitmap = cache.getOrPut(id) {
        BitmapFactory.decodeResource(c.resources, id, BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.HARDWARE; inScaled = false })!!.asImageBitmap()
    }

    /** Sous pression mémoire, seuls les objets affichés seront relus. */
    fun trim() = cache.clear()

    fun of(name: String): Int = when (name) {
        "chaussure" -> R.drawable.obj_chaussure; "halteres" -> R.drawable.obj_halteres; "natation" -> R.drawable.obj_natation; "velo" -> R.drawable.obj_velo
        "escalade" -> R.drawable.obj_escalade; "boxe" -> R.drawable.obj_boxe; "ski" -> R.drawable.obj_ski; "marche" -> R.drawable.obj_marche
        "mobilite" -> R.drawable.obj_mobilite; "banc" -> R.drawable.obj_banc; "barre" -> R.drawable.obj_barre; "traction" -> R.drawable.obj_traction
        "kettlebell" -> R.drawable.obj_kettlebell; "roue" -> R.drawable.obj_roue; else -> R.drawable.obj_chrono
    }

    val names = listOf("chaussure" to "Chaussure", "halteres" to "Haltères", "velo" to "Roue", "natation" to "Lunettes", "escalade" to "Chausson", "boxe" to "Gant", "ski" to "Masque", "marche" to "Marche", "mobilite" to "Tapis", "kettlebell" to "Kettlebell", "barre" to "Barre", "banc" to "Banc", "traction" to "Barre fixe", "roue" to "Roue abdo", "chrono" to "Chronomètre")
}

@Composable
fun art(@DrawableRes id: Int): ImageBitmap? {
    val c = LocalContext.current.applicationContext
    var bmp by remember(id) { mutableStateOf(Art.peek(id)) }
    LaunchedEffect(id) { if (bmp == null) bmp = withContext(Dispatchers.IO) { Art.load(c, id) } }
    return bmp
}

/** Inclinaison lissée du téléphone, entre −1 et 1, pour une parallaxe à peine perceptible. Éteinte hors écran. */
@Composable
fun tilt(on: Boolean): State<Offset> {
    val c = LocalContext.current; val out = remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(on) {
        val m = c.getSystemService(SensorManager::class.java); val s = m?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        val l = object : SensorEventListener {
            var ry = Float.NaN
            override fun onSensorChanged(e: SensorEvent) {
                if (ry.isNaN()) ry = e.values[1]
                ry += (e.values[1] - ry) * .01f // la position de tenue devient lentement le nouveau repos
                val t = Offset((-e.values[0] / 5f).coerceIn(-1f, 1f), ((e.values[1] - ry) / 5f).coerceIn(-1f, 1f)); val o = out.value
                val n = o + (t - o) * .12f; if ((n - o).getDistance() > .002f) out.value = n
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (on && s != null) m.registerListener(l, s, SensorManager.SENSOR_DELAY_UI)
        onDispose { m?.unregisterListener(l) }
    }
    return out
}
