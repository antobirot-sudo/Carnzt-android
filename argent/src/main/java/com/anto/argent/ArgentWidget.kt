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

private fun scale(c: Context) = minOf(c.resources.displayMetrics.density, 2.6f)

@Composable
private fun Drawn(desc: String, plusDp: Int, plusPad: Int, draw: (Context, Float, Float, Float) -> Bitmap) {
    val c = LocalContext.current
    val s = LocalSize.current
    val w = s.width.value.takeIf { it > 40f } ?: 170f
    val h = s.height.value.takeIf { it > 40f } ?: 170f
    val bmp = draw(c, w, h, scale(c))
    Box(GlanceModifier.fillMaxSize().clickable(actionStartActivity<MainActivity>())) {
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
        provideContent { Drawn("Solde ${d.solde}", 44, 6) { c, w, h, k -> Art.small(c, d, w, h, k) } }
    }
}

/** Moyen (4×2) : objectifs en anneaux. Garde l'ancien nom pour ne pas casser un widget déjà posé. */
class ArgentWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = WData.load(context)
        provideContent { Drawn("Objectifs", 0, 0) { c, w, h, k -> Art.medium(c, d, w, h, k) } }
    }
}

/** Grand (4×4) : tableau de bord. */
class DashboardWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = WData.load(context)
        provideContent { Drawn("Tableau de bord, solde ${d.solde}", 48, 8) { c, w, h, k -> Art.large(c, d, w, h, k) } }
    }
}

/** Variantes à comparer. */
class RingsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = WData.load(context)
        provideContent { Drawn("Anneaux", 0, 0) { c, w, h, k -> Art.ringsOnly(c, d, w, h, k) } }
    }
}

class MonthWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = WData.load(context)
        provideContent { Drawn("Ce mois ${d.res}", 52, 8) { c, w, h, k -> Art.month(c, d, w, h, k) } }
    }
}

class BarsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = WData.load(context)
        provideContent { Drawn("Six derniers mois", 48, 8) { c, w, h, k -> Art.bars(c, d, w, h, k) } }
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
