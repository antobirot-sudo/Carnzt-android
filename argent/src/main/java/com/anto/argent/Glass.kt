package com.anto.argent

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.os.Build
import android.os.Environment
import android.view.WindowManager
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Verre liquide réel pour les widgets : on prend le vrai fond d'écran à l'endroit exact du widget,
 * on le dépolit légèrement, puis on le courbe sur les bords comme à travers un verre épais
 * (avec une légère séparation des couleurs, comme dans un vrai verre).
 *
 * Il faut deux choses : l'accès « tous les fichiers » (seule façon pour une appli de lire le fond d'écran
 * depuis Android 13), et la position du widget à l'écran, qu'Android donne quand on touche le widget.
 */
object Glass {
    private fun prefs(c: Context) = c.getSharedPreferences("widget", Context.MODE_PRIVATE)

    fun allowed(): Boolean = Build.VERSION.SDK_INT < 30 || Environment.isExternalStorageManager()

    fun savePos(c: Context, wid: Int, r: Rect) {
        prefs(c).edit().putString("pos_$wid", "${r.left},${r.top},${r.right},${r.bottom}").apply()
    }

    fun hasPos(c: Context, wid: Int) = prefs(c).contains("pos_$wid")

    // le fond d'écran est mis en cache : il ne change pas à chaque mise à jour des widgets
    private var wallKey = -1; private var wall: Bitmap? = null

    private fun wallpaper(c: Context): Bitmap? {
        val wm = WallpaperManager.getInstance(c)
        val id = runCatching { wm.getWallpaperId(WallpaperManager.FLAG_SYSTEM) }.getOrDefault(0)
        if (id == wallKey && wall != null) return wall
        val d = runCatching { wm.drawable }.getOrNull() ?: return null
        val bw = d.intrinsicWidth.takeIf { it > 0 } ?: return null
        val bh = d.intrinsicHeight.takeIf { it > 0 } ?: return null
        val s = min(1f, 1600f / max(bw, bh))
        val b = Bitmap.createBitmap((bw * s).toInt(), (bh * s).toInt(), Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, b.width, b.height); d.draw(Canvas(b))
        wall = b; wallKey = id; return b
    }

    fun backdrop(c: Context, wid: Int, wPx: Int, hPx: Int, k: Float): Bitmap? {
        if (wid < 0 || !allowed()) return null
        val p = prefs(c).getString("pos_$wid", null)?.split(",")?.mapNotNull { it.toIntOrNull() } ?: return null
        if (p.size != 4 || p[2] <= p[0] || p[3] <= p[1]) return null
        val w = wallpaper(c) ?: return null
        val bounds = if (Build.VERSION.SDK_INT >= 30) c.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
            else Rect(0, 0, c.resources.displayMetrics.widthPixels, c.resources.displayMetrics.heightPixels)
        val sw = bounds.width().toFloat(); val sh = bounds.height().toFloat()
        // le lanceur affiche le fond d'écran recadré au centre pour remplir l'écran
        val sc = max(sw / w.width, sh / w.height)
        val ox = (sw - w.width * sc) / 2f; val oy = (sh - w.height * sc) / 2f
        // la zone du fond d'écran derrière le widget, à la taille du dessin du widget
        val fx = wPx / (p[2] - p[0]).toFloat(); val fy = hPx / (p[3] - p[1]).toFloat()
        val src = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
        Canvas(src).apply {
            scale(fx, fy); translate(-p[0].toFloat(), -p[1].toFloat())
            drawBitmap(w, null, android.graphics.RectF(ox, oy, ox + w.width * sc, oy + w.height * sc), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
        }
        // dépoli léger (réduction puis agrandissement filtrés)
        // dépoli très léger, comme le menu : le centre reste presque net
        val small = Bitmap.createScaledBitmap(src, max(2, (wPx / 1.8f).toInt()), max(2, (hPx / 1.8f).toInt()), true)
        val frost = Bitmap.createScaledBitmap(small, wPx, hPx, true)
        return refract(frost, wPx, hPx, 24f * k, 26f * k, 24f * k)
    }

    // même profil que le menu : surface « squircle », déviation forte au ras du bord qui s'éteint vite
    private fun slope(x0: Float): Float { val x = max(x0, .04f); return Math.pow((1 - Math.pow((1 - x).toDouble(), 4.0)), -.75).toFloat() * Math.pow((1 - x).toDouble(), 3.0).toFloat() }
    private val S0 = slope(.04f)

    /** Courbure des bords : chaque pixel proche du bord va chercher sa couleur plus vers l'intérieur, R, V et B un peu décalés. */
    private fun refract(b: Bitmap, W: Int, H: Int, rad: Float, bz: Float, S: Float): Bitmap {
        val inp = IntArray(W * H); b.getPixels(inp, 0, W, 0, 0, W, H)
        val out = IntArray(W * H)
        val r = min(rad, min(W, H) / 2f)
        val hw = W / 2f; val hh = H / 2f
        for (j in 0 until H) {
            val py = j + .5f - hh
            for (i in 0 until W) {
                val px = i + .5f - hw
                val qx = abs(px) - (hw - r); val qy = abs(py) - (hh - r)
                val ox = max(qx, 0f); val oy = max(qy, 0f)
                val ins = -(hypot(ox, oy) + min(max(qx, qy), 0f) - r)
                val o = j * W + i
                if (ins < 0f || ins >= bz) { out[o] = inp[o]; continue }
                var nx: Float; var ny: Float
                if (qx > 0f && qy > 0f) { val l = hypot(ox, oy).takeIf { it > 0f } ?: 1f; nx = ox / l; ny = oy / l } else if (qx > qy) { nx = 1f; ny = 0f } else { nx = 0f; ny = 1f }
                if (px < 0) nx = -nx; if (py < 0) ny = -ny
                val m = slope(ins / bz) / S0 * S
                // échantillonnage bilinéaire : pas d'escalier sur les bords courbés
                fun at(s: Float, ch: Int): Int {
                    val fx = (i - nx * m * s).coerceIn(0f, W - 1f); val fy = (j - ny * m * s).coerceIn(0f, H - 1f)
                    val x0 = fx.toInt(); val y0 = fy.toInt(); val x1 = min(x0 + 1, W - 1); val y1 = min(y0 + 1, H - 1)
                    val ax = fx - x0; val ay = fy - y0
                    fun v(p: Int) = (p shr ch) and 0xFF
                    val top = v(inp[y0 * W + x0]) * (1 - ax) + v(inp[y0 * W + x1]) * ax
                    val bot = v(inp[y1 * W + x0]) * (1 - ax) + v(inp[y1 * W + x1]) * ax
                    return (top * (1 - ay) + bot * ay).roundToInt()
                }
                // rouge, vert et bleu déviés un peu différemment : la dispersion colorée du menu
                out[o] = Color.argb(255, at(1f, 16), at(.9f, 8), at(.8f, 0))
            }
        }
        return Bitmap.createBitmap(out, W, H, Bitmap.Config.ARGB_8888)
    }
}
