package com.anto.argent

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Build
import android.os.Environment
import android.view.WindowManager
import kotlin.math.max
import kotlin.math.min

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

    /** Le fond d'écran exactement derrière le widget, à la taille du dessin du widget (net : c'est le verre qui le courbe et le dépolit). */
    fun wallCrop(c: Context, wid: Int, wPx: Int, hPx: Int): Bitmap? {
        if (wid < 0 || !allowed()) return null
        val p = prefs(c).getString("pos_$wid", null)?.split(",")?.mapNotNull { it.toIntOrNull() } ?: return null
        if (p.size != 4 || p[2] <= p[0] || p[3] <= p[1]) return null
        val w = wallpaper(c) ?: return null
        val bounds = if (Build.VERSION.SDK_INT >= 30) c.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
            else Rect(0, 0, c.resources.displayMetrics.widthPixels, c.resources.displayMetrics.heightPixels)
        val sw = bounds.width().toFloat(); val sh = bounds.height().toFloat()
        val sc = max(sw / w.width, sh / w.height)
        val ox = (sw - w.width * sc) / 2f; val oy = (sh - w.height * sc) / 2f
        val fx = wPx / (p[2] - p[0]).toFloat(); val fy = hPx / (p[3] - p[1]).toFloat()
        val src = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
        Canvas(src).apply {
            scale(fx, fy); translate(-p[0].toFloat(), -p[1].toFloat())
            drawBitmap(w, null, android.graphics.RectF(ox, oy, ox + w.width * sc, oy + w.height * sc), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
        }
        return src
    }
}
