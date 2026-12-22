package com.anto.argent

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Trois widgets 2×2 dessinés en image, avec de simples RemoteViews pour les zones à toucher. */
abstract class NoxWidget : AppWidgetProvider() {
    abstract fun views(c: Context, d: WData, id: Int, w: Float, h: Float, k: Float): RemoteViews

    private fun work(block: suspend () -> Unit) {
        val p = goAsync()
        CoroutineScope(Dispatchers.Default).launch { try { block() } finally { p.finish() } }
    }
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = work { ids.forEach { render(c, m, it) } }
    override fun onAppWidgetOptionsChanged(c: Context, m: AppWidgetManager, id: Int, o: Bundle) = work { render(c, m, id) }

    fun render(c: Context, m: AppWidgetManager, id: Int) {
        runCatching {
            val o = m.getAppWidgetOptions(id)
            val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).toFloat().takeIf { it > 40f } ?: 170f
            val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).toFloat().takeIf { it > 40f } ?: 170f
            m.updateAppWidget(id, views(c, WData.load(c), id, w, h, minOf(c.resources.displayMetrics.density, 2.6f)))
        }
    }

    protected fun open(c: Context, code: Int, key: String, v: String): PendingIntent = PendingIntent.getActivity(
        c, code, Intent(c, MainActivity::class.java).setAction("nox.$key.$v").putExtra(key, v).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
}

class SoldeWidgetReceiver : NoxWidget() {
    override fun views(c: Context, d: WData, id: Int, w: Float, h: Float, k: Float) = RemoteViews(c.packageName, R.layout.w_plus).apply {
        setImageViewBitmap(R.id.img, Art.solde(c, d, w, h, k))
        setContentDescription(R.id.img, if (d.priv) "Solde masqué" else "Solde " + d.solde)
        setOnClickPendingIntent(R.id.root, open(c, 1, "go", "home"))
        setOnClickPendingIntent(R.id.plus, PendingIntent.getBroadcast(c, 2, Intent(c, WidgetActions::class.java).setAction("nox.priv"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
    }
}

class ArgentWidgetReceiver : NoxWidget() {
    override fun views(c: Context, d: WData, id: Int, w: Float, h: Float, k: Float) = RemoteViews(c.packageName, R.layout.w_plain).apply {
        setImageViewBitmap(R.id.img, Art.objectif(c, d, w, h, k))
        setContentDescription(R.id.img, d.goal.n + " " + Math.round(d.goal.p * 100) + " %")
        setOnClickPendingIntent(R.id.root, open(c, 3, "go", "rings"))
    }
}

class DashboardWidgetReceiver : NoxWidget() {
    override fun views(c: Context, d: WData, id: Int, w: Float, h: Float, k: Float) = RemoteViews(c.packageName, R.layout.w_add).apply {
        setImageViewBitmap(R.id.img, Art.ajouter(c, w, h, k))
        setOnClickPendingIntent(R.id.a_d, open(c, 4, "add", "d"))
        setOnClickPendingIntent(R.id.a_g, open(c, 5, "add", "g"))
        setOnClickPendingIntent(R.id.a_i, open(c, 6, "add", "i"))
    }
}

/** L'œil du widget Solde : bascule l'affichage des montants, l'appli reprend le même état à l'ouverture. */
class WidgetActions : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != "nox.priv") return
        val s = c.getSharedPreferences("widget", Context.MODE_PRIVATE)
        val v = !WData.load(c).priv
        s.edit().putBoolean("priv", v).putBoolean("privChanged", true).apply()
        val p = goAsync()
        CoroutineScope(Dispatchers.Default).launch { try { updateAllWidgets(c) } finally { p.finish() } }
    }
}

suspend fun updateAllWidgets(c: Context) = withContext(Dispatchers.Default) {
    val m = AppWidgetManager.getInstance(c)
    listOf(SoldeWidgetReceiver(), ArgentWidgetReceiver(), DashboardWidgetReceiver()).forEach { p ->
        runCatching { m.getAppWidgetIds(ComponentName(c, p.javaClass)).forEach { p.render(c, m, it) } }
    }
}
