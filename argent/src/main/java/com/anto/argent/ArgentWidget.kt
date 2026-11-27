package com.anto.argent

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import org.json.JSONObject

private val INK = Color(0xFF0E0E10)
private val BLUE = Color(0xFF4C8DFF)
private val MUTED = Color(0xFF8B8B86)
private val RED = Color(0xFFFF7A70)

val AddKey = ActionParameters.Key<Boolean>("add")

private fun st(size: Int, c: Color, w: FontWeight = FontWeight.Normal) = TextStyle(color = ColorProvider(c), fontSize = size.sp, fontWeight = w)

class ArgentWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val raw = context.getSharedPreferences("widget", Context.MODE_PRIVATE).getString("data", null)
        val o = runCatching { JSONObject(raw ?: "{}") }.getOrDefault(JSONObject())
        provideContent { Content(o) }
    }

    @Composable
    private fun Content(o: JSONObject) {
        val has = o.has("solde")
        Column(GlanceModifier.fillMaxSize().cornerRadius(28.dp).background(INK).padding(16.dp).clickable(actionStartActivity<MainActivity>())) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(GlanceModifier.defaultWeight()) {
                    Text("Solde actuel", style = st(12, MUTED))
                    Text(if (has) o.optString("solde") else "Ouvre Argent", style = st(28, Color.White, FontWeight.Bold), maxLines = 1)
                }
                Box(GlanceModifier.size(44.dp).cornerRadius(22.dp).background(BLUE).clickable(actionStartActivity<MainActivity>(actionParametersOf(AddKey to true))), contentAlignment = Alignment.Center) {
                    Text("+", style = st(26, Color.White, FontWeight.Bold))
                }
            }
            Spacer(GlanceModifier.defaultWeight())
            if (has) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(o.optString("mois"), style = st(13, MUTED))
                    Spacer(GlanceModifier.defaultWeight())
                    Text(o.optString("res"), style = st(15, if (o.optBoolean("neg")) RED else BLUE, FontWeight.Bold))
                }
                Spacer(GlanceModifier.height(4.dp))
                Text("Gains ${o.optString("gain")} · Dépenses ${o.optString("dep")} · Invest. ${o.optString("inv")}", style = st(11, MUTED), maxLines = 1)
                val last = o.optString("last")
                if (last.isNotEmpty()) Text("Dernier : $last", style = st(11, Color(0xFFBDBDB8)), maxLines = 1)
            }
        }
    }
}

class ArgentWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ArgentWidget()
}
