package app.lockin.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import app.lockin.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.max

/**
 * Les photos sont désignées par une référence : `asset:nom` pour une image intégrée, `file:nom.jpg` pour une
 * photo de l'utilisateur, copiée et réduite dans le stockage privé de l'application.
 */
class Photos(private val context: Context) {
    val dir = File(context.filesDir, "photos").apply { mkdirs() }

    data class Stored(val ref: String, val ratio: Float)

    suspend fun import(uri: Uri): Stored? = withContext(Dispatchers.IO) {
        runCatching {
            // ImageDecoder applique l'orientation EXIF et le profil colorimétrique.
            val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, info, _ ->
                val longest = max(info.size.width, info.size.height)
                if (longest > MAX) {
                    val k = MAX.toFloat() / longest
                    d.setTargetSize((info.size.width * k).toInt(), (info.size.height * k).toInt())
                }
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
            val name = UUID.randomUUID().toString() + ".jpg"
            File(dir, name).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            Stored("file:$name", bitmap.width.toFloat() / bitmap.height).also { bitmap.recycle() }
        }.getOrNull()
    }

    fun ratio(ref: String): Float {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        when (val m = model(ref)) {
            is File -> BitmapFactory.decodeFile(m.path, o)
            is Int -> BitmapFactory.decodeResource(context.resources, m, o)
        }
        return if (o.outHeight > 0) o.outWidth.toFloat() / o.outHeight else 1f
    }

    /** Ce que Coil charge : une ressource ou un fichier. */
    fun model(ref: String?): Any = when {
        ref == null -> R.drawable.ph_hero
        ref.startsWith("file:") -> File(dir, ref.removePrefix("file:"))
        else -> assets[ref.removePrefix("asset:")] ?: R.drawable.ph_hero
    }

    fun delete(ref: String?) {
        if (ref != null && ref.startsWith("file:")) File(dir, ref.removePrefix("file:")).delete()
    }

    companion object {
        private const val MAX = 2200
        val assets = mapOf(
            "hero" to R.drawable.ph_hero, "dusk_wide" to R.drawable.ph_dusk_wide, "ridge" to R.drawable.ph_ridge,
            "peaks" to R.drawable.ph_peaks, "welcome" to R.drawable.ph_welcome, "desk" to R.drawable.ph_desk,
            "window" to R.drawable.ph_window, "journal" to R.drawable.ph_journal, "runner" to R.drawable.ph_runner,
            "runners" to R.drawable.ph_runners, "bike" to R.drawable.ph_bike, "cafe" to R.drawable.ph_cafe,
            "cafe_nuit" to R.drawable.ph_cafe_nuit, "friends" to R.drawable.ph_friends,
            "land_ecole" to R.drawable.ph_land_ecole, "land_boutique" to R.drawable.ph_land_boutique,
            "land_sport" to R.drawable.ph_land_sport, "land_perso" to R.drawable.ph_land_perso,
            "th_trajet" to R.drawable.ph_th_trajet, "th_maison" to R.drawable.ph_th_maison,
            "th_carnet" to R.drawable.ph_th_carnet, "th_boutique" to R.drawable.ph_th_boutique,
            "th_diner" to R.drawable.ph_th_diner, "vg_ecole" to R.drawable.ph_vg_ecole, "vg_boutique" to R.drawable.ph_vg_boutique,
            "vg_sport" to R.drawable.ph_vg_sport, "active" to R.drawable.ph_active,
            "land_amis" to R.drawable.ph_land_amis, "land_scout" to R.drawable.ph_land_scout,
        )

        /** Cartes de profondeur calculées à la préparation des images. */
        val depths = mapOf(
            "hero" to R.drawable.dp_hero, "active" to R.drawable.dp_active, "peaks" to R.drawable.dp_peaks, "journal" to R.drawable.dp_journal,
            "ridge" to R.drawable.dp_ridge, "welcome" to R.drawable.dp_welcome, "land_ecole" to R.drawable.dp_land_ecole,
            "land_boutique" to R.drawable.dp_land_boutique, "land_sport" to R.drawable.dp_land_sport, "land_perso" to R.drawable.dp_land_perso,
            "land_amis" to R.drawable.dp_land_amis, "land_scout" to R.drawable.dp_land_scout,
        )

        /** L'image motivante d'un objectif, tant que l'utilisateur n'a pas choisi la sienne. */
        fun vignette(c: Category): String = when (c) {
            Category.ECOLE -> "asset:vg_ecole"
            Category.BOUTIQUE -> "asset:vg_boutique"
            Category.SPORT -> "asset:vg_sport"
            else -> fallback(c)
        }

        /** Photo par défaut d'une activité sans image. */
        fun fallback(c: Category): String = "asset:" + when (c) {
            Category.ECOLE -> "th_carnet"
            Category.BOUTIQUE -> "th_boutique"
            Category.SPORT -> "runner"
            Category.PERSO -> "journal"
            Category.AMIS -> "friends"
            Category.SCOUT -> "land_scout"
            Category.REPOS -> "th_maison"
            Category.COURS -> "th_trajet"
        }
    }
}
