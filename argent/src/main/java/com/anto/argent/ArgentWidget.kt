package com.anto.argent

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size

val AddKey = ActionParameters.Key<Boolean>("add")
val WidKey = ActionParameters.Key<Int>("wid")

private fun scale(c: Context) = minOf(c.resources.displayMetrics.density, 2.6f)

@Composable
private fun Drawn(desc: String, plusDp: Int, plusPad: Int, wid: Int, draw: (Context, Float, Float, Float, Bitmap?) -> Bitmap) {
    val c = LocalContext.current
    val s = LocalSize.current
    val w = s.width.value.takeIf { it > 40f } ?: 170f
    val h = s.height.value.takeIf { it > 40f } ?: 170f
    val k = scale(c)
    // le vrai fond d'écran, réfracté par le verre (si l'accès est autorisé et la position du widget connue)
    val bg = runCatching { Glass.backdrop(c, wid, (w * k).toInt().coerceAtLeast(40), (h * k).toInt().coerceAtLeast(40), k) }.getOrNull()
    val bmp = draw(c, w, h, k, bg)
    Box(GlanceModifier.fillMaxSize().clickable(actionStartActivity<MainActivity>(actionParametersOf(WidKey to wid)))) {
        Image(ImageProvider(bmp), contentDescription = desc, modifier = GlanceModifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        if (plusDp > 0) Box(GlanceModifier.fillMaxSize().padding(plusPad.dp), contentAlignment = Alignment.TopEnd) {
            Box(GlanceModifier.size(plusDp.dp).clickable(actionStartActivity<MainActivity>(actionParametersOf(AddKey to true)))) {}
        }
    }
}

/** Petit (2×2) : solde. */
class SoldeWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = WData.load(context)
        val wid = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(-1)
        provideContent { Drawn("Solde ${d.solde}", 44, 6, wid) { c, w, h, k, bg -> Art.small(c, d, w, h, k, bg) } }
    }
}

/** Moyen (4×2) : objectifs en anneaux. Garde l'ancien nom pour ne pas casser un widget déjà posé. */
class ArgentWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = WData.load(context)
        val wid = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(-1)
        provideContent { Drawn("Objectifs", 0, 0, wid) { c, w, h, k, bg -> Art.medium(c, d, w, h, k, bg) } }
    }
}

/** Grand (4×4) : tableau de bord. */
class DashboardWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = WData.load(context)
        val wid = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(-1)
        provideContent { Drawn("Tableau de bord, solde ${d.solde}", 48, 8, wid) { c, w, h, k, bg -> Art.large(c, d, w, h, k, bg) } }
    }
}

/** Variantes à comparer. */
class RingsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = WData.load(context)
        val wid = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(-1)
        provideContent { Drawn("Anneaux", 0, 0, wid) { c, w, h, k, bg -> Art.ringsOnly(c, d, w, h, k, bg) } }
    }
}

class MonthWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = WData.load(context)
        val wid = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(-1)
        provideContent { Drawn("Ce mois ${d.res}", 52, 8, wid) { c, w, h, k, bg -> Art.month(c, d, w, h, k, bg) } }
    }
}

class BarsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = WData.load(context)
        val wid = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(-1)
        provideContent { Drawn("Six derniers mois", 48, 8, wid) { c, w, h, k, bg -> Art.bars(c, d, w, h, k, bg) } }
    }
}

class RingsWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = RingsWidget() }
class MonthWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = MonthWidget() }
class BarsWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = BarsWidget() }

class SoldeWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = SoldeWidget() }
class ArgentWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = ArgentWidget() }
class DashboardWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = DashboardWidget() }

suspend fun updateAllWidgets(c: Context) {
    runCatching { SoldeWidget().updateAll(c) }
    runCatching { ArgentWidget().updateAll(c) }
    runCatching { DashboardWidget().updateAll(c) }
    runCatching { RingsWidget().updateAll(c) }
    runCatching { MonthWidget().updateAll(c) }
    runCatching { BarsWidget().updateAll(c) }
}
