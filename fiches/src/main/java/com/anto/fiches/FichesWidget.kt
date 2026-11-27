package com.anto.fiches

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
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider

private val INK = Color(0xFF1B2A4A)
private val BLUE = Color(0xFF2F6BFF)
private val MINT = Color(0xFF3DDC97)
private val YELLOW = Color(0xFFFFD43B)
private val PAPER = Color(0xFFFFFDF6)

val ReviewKey = ActionParameters.Key<Boolean>("review")

private fun st(size: Int, c: Color, w: FontWeight = FontWeight.Bold) = TextStyle(color = ColorProvider(c), fontSize = size.sp, fontWeight = w)

class FichesWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Store.load(context)
        val due = Store.due().size
        val streak = Store.shownStreak()
        val decks = Store.decks.map { d -> d.name to Store.due(d.id).size }.filter { it.second > 0 }.take(2)
        provideContent { Content(due, streak, decks) }
    }

    @Composable
    private fun Content(due: Int, streak: Int, decks: List<Pair<String, Int>>) {
        val bg = if (due > 0) BLUE else MINT
        val fg = if (due > 0) Color.White else INK
        Column(GlanceModifier.fillMaxSize().cornerRadius(26.dp).background(INK).padding(3.dp)) {
            Column(GlanceModifier.fillMaxSize().cornerRadius(23.dp).background(bg).padding(14.dp)
                .clickable(actionStartActivity<MainActivity>(actionParametersOf(ReviewKey to (due > 0))))) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("FICHES", style = st(10, fg))
                    Spacer(GlanceModifier.defaultWeight())
                    Box(GlanceModifier.cornerRadius(10.dp).background(YELLOW).padding(horizontal = 8.dp, vertical = 2.dp)) {
                        Text("🔥 $streak", style = st(12, INK))
                    }
                }
                Spacer(GlanceModifier.defaultWeight())
                Text(if (due > 0) "$due" else "✓", style = st(40, fg))
                Text(if (due > 0) "carte${if (due > 1) "s" else ""} à revoir" else "Tout est à jour", style = st(14, fg, FontWeight.Medium))
                decks.forEach { (n, c) -> Text("$c · $n", style = st(11, fg, FontWeight.Medium), maxLines = 1) }
                if (due > 0) {
                    Spacer(GlanceModifier.height(8.dp))
                    Box(GlanceModifier.fillMaxWidth().cornerRadius(16.dp).background(PAPER).padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                        Text("Réviser", style = st(13, INK))
                    }
                }
            }
        }
    }
}

class FichesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FichesWidget()
}
