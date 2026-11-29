package com.anto.argent

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Widgets dessinés en image (verre liquide) avec de simples RemoteViews :
 * les clics passent par des PendingIntent modifiables, ce qui permet à Android de nous donner
 * la position exacte du widget quand on le touche (pour y caler le vrai fond d'écran).
 */
abstract class GlassWidget(private val plus: Boolean) : AppWidgetProvider() {
    abstract fun draw(c: Context, d: WData, w: Float, h: Float, k: Float, wall: Bitmap?): Bitmap

    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        val p = goAsync()
        CoroutineScope(Dispatchers.Default).launch { try { ids.forEach { render(c, m, it) } } finally { p.finish() } }
    }

    override fun onAppWidgetOptionsChanged(c: Context, m: AppWidgetManager, id: Int, o: Bundle) {
        val p = goAsync()
        CoroutineScope(Dispatchers.Default).launch { try { render(c, m, id) } finally { p.finish() } }
    }

    fun render(c: Context, m: AppWidgetManager, id: Int) {
        runCatching {
            val o = m.getAppWidgetOptions(id)
            val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).toFloat().takeIf { it > 40f } ?: 170f
            val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).toFloat().takeIf { it > 40f } ?: 170f
            val k = minOf(c.resources.displayMetrics.density, 2.6f)
            val wall = runCatching { Glass.wallCrop(c, id, (w * k).toInt().coerceAtLeast(40), (h * k).toInt().coerceAtLeast(40)) }.getOrNull()
            val bmp = draw(c, WData.load(c), w, h, k, wall)
            val rv = RemoteViews(c.packageName, if (plus) R.layout.w_plus else R.layout.w_plain)
            rv.setImageViewBitmap(R.id.img, bmp)
            rv.setOnClickPendingIntent(R.id.root, pi(c, id, false))
            if (plus) rv.setOnClickPendingIntent(R.id.plus, pi(c, id, true))
            m.updateAppWidget(id, rv)
        }
    }

    private fun pi(c: Context, id: Int, add: Boolean): PendingIntent {
        val i = Intent(c, MainActivity::class.java).putExtra("wid", id).putExtra("add", add)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        // modifiable : le lanceur y ajoute la position du widget à l'écran
        return PendingIntent.getActivity(c, id * 2 + if (add) 1 else 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
    }
}

class SoldeWidgetReceiver : GlassWidget(true) { override fun draw(c: Context, d: WData, w: Float, h: Float, k: Float, wall: Bitmap?) = Art.small(c, d, w, h, k, wall) }
class ArgentWidgetReceiver : GlassWidget(false) { override fun draw(c: Context, d: WData, w: Float, h: Float, k: Float, wall: Bitmap?) = Art.medium(c, d, w, h, k, wall) }
class DashboardWidgetReceiver : GlassWidget(true) { override fun draw(c: Context, d: WData, w: Float, h: Float, k: Float, wall: Bitmap?) = Art.large(c, d, w, h, k, wall) }
class RingsWidgetReceiver : GlassWidget(false) { override fun draw(c: Context, d: WData, w: Float, h: Float, k: Float, wall: Bitmap?) = Art.ringsOnly(c, d, w, h, k, wall) }
class MonthWidgetReceiver : GlassWidget(true) { override fun draw(c: Context, d: WData, w: Float, h: Float, k: Float, wall: Bitmap?) = Art.month(c, d, w, h, k, wall) }
class BarsWidgetReceiver : GlassWidget(true) { override fun draw(c: Context, d: WData, w: Float, h: Float, k: Float, wall: Bitmap?) = Art.bars(c, d, w, h, k, wall) }

suspend fun updateAllWidgets(c: Context) = withContext(Dispatchers.Default) {
    val m = AppWidgetManager.getInstance(c)
    listOf(SoldeWidgetReceiver(), ArgentWidgetReceiver(), DashboardWidgetReceiver(), RingsWidgetReceiver(), MonthWidgetReceiver(), BarsWidgetReceiver()).forEach { p ->
        runCatching { m.getAppWidgetIds(ComponentName(c, p.javaClass)).forEach { p.render(c, m, it) } }
    }
}
