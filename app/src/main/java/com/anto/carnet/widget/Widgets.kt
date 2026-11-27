package com.anto.carnet.widget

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
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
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
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontStyle
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.anto.carnet.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

private val NIGHT = Color(0xFF15120E)
private val CREAM = Color(0xFFF4EFE7)
private val GOLD = Color(0xFFE9B872)
private val ACC = Color(0xFFC8502C)
private val MUTED = Color(0xFFA39A8C)
private val RED = Color(0xFFFF453A)

val TaskKey = ActionParameters.Key<String>("taskId")

private fun col(s: String): Color = try { Color(android.graphics.Color.parseColor(s)) } catch (e: Exception) { GOLD }

private fun st(size: Int, color: Color, w: FontWeight = FontWeight.Normal, serif: Boolean = false, italic: Boolean = false) =
    TextStyle(color = ColorProvider(color), fontSize = size.sp, fontWeight = w, fontFamily = if (serif) FontFamily.Serif else null, fontStyle = if (italic) FontStyle.Italic else null)

@Composable
private fun CheckBtn(t: Task, size: Int) {
    val c = col(Store.folder(t.f).c)
    Box(GlanceModifier.size(size.dp).cornerRadius((size / 2).dp).background(c).clickable(actionRunCallback<ToggleAction>(actionParametersOf(TaskKey to t.id))), contentAlignment = Alignment.Center) {
        if (t.d) Text("✓", style = st(size / 2, Color.White, FontWeight.Bold))
        else Box(GlanceModifier.size((size - 5).dp).cornerRadius(((size - 5) / 2).dp).background(NIGHT)) {}
    }
}

class MediumWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Store.ensure(context)
        val evs = withContext(Dispatchers.IO) { Agenda.upcoming(context, 3) }
        provideContent { Medium(evs) }
    }

    @Composable
    private fun Medium(evs: List<Ev>) {
        val day = Store.day()
        val nx = day.next
        val ev = evs.firstOrNull()
        val d = LocalDate.now()
        Column(GlanceModifier.fillMaxSize().cornerRadius(28.dp).background(NIGHT).padding(16.dp).clickable(actionStartActivity<MainActivity>())) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(weekday(d), style = st(22, CREAM, FontWeight.Medium, serif = true, italic = true))
                Spacer(GlanceModifier.width(8.dp))
                Text("${d.dayOfMonth} ${monthName(d)}".uppercase(), style = st(11, MUTED, FontWeight.Medium))
                Spacer(GlanceModifier.defaultWeight())
                Text("${day.done}/${day.list.size}", style = st(16, GOLD, FontWeight.Medium, serif = true))
            }
            Spacer(GlanceModifier.height(12.dp))
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (nx != null) CheckBtn(nx, 34) else Box(GlanceModifier.size(34.dp)) {}
                Spacer(GlanceModifier.width(12.dp))
                Column(GlanceModifier.defaultWeight()) {
                    Text("MAINTENANT", style = st(10, MUTED, FontWeight.Medium))
                    Text(nx?.t ?: "Tout est fait.", style = st(17, CREAM, FontWeight.Medium, serif = true), maxLines = 1)
                }
                if (nx != null && nx.time.isNotBlank()) Text(nx.whenLabel(), style = st(13, GOLD, FontWeight.Bold))
            }
            Spacer(GlanceModifier.height(10.dp))
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val ed = ev?.start?.toLocalDate() ?: d
                Column(GlanceModifier.size(34.dp, 36.dp).cornerRadius(8.dp).background(Color.White), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(GlanceModifier.fillMaxWidth().background(RED), contentAlignment = Alignment.Center) { Text(weekdayShort(ed).uppercase(), style = st(8, Color.White, FontWeight.Bold)) }
                    Text("${ed.dayOfMonth}", style = st(16, Color(0xFF1C1C1E)))
                }
                Spacer(GlanceModifier.width(12.dp))
                Column(GlanceModifier.defaultWeight()) {
                    Text("AGENDA", style = st(10, MUTED, FontWeight.Medium))
                    Text(ev?.title ?: if (Agenda.granted(androidx.glance.LocalContext.current)) "Rien de prévu" else "Ouvre Carnet pour autoriser", style = st(15, CREAM, FontWeight.Medium, serif = true), maxLines = 1)
                }
                if (ev != null) Text(Agenda.whenLabel(ev), style = st(13, Color(0xFFFF6B5E), FontWeight.Bold))
            }
        }
    }
}

class SmallWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        Store.ensure(context)
        provideContent { Small() }
    }

    @Composable
    private fun Small() {
        val day = Store.day()
        val nx = day.next
        Column(GlanceModifier.fillMaxSize().cornerRadius(28.dp).background(NIGHT).padding(14.dp).clickable(actionStartActivity<MainActivity>())) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("MAINTENANT", style = st(10, MUTED, FontWeight.Medium))
                Spacer(GlanceModifier.defaultWeight())
                Text("${day.done}/${day.list.size}", style = st(13, GOLD, FontWeight.Medium, serif = true))
            }
            Spacer(GlanceModifier.height(6.dp))
            Text(nx?.t ?: "Tout est fait.", style = st(18, CREAM, FontWeight.Medium, serif = true), maxLines = 3)
            Spacer(GlanceModifier.defaultWeight())
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (nx != null) CheckBtn(nx, 32)
                Spacer(GlanceModifier.defaultWeight())
                if (nx != null && nx.time.isNotBlank()) Text(nx.time, style = st(20, GOLD, FontWeight.Medium, serif = true, italic = true))
            }
        }
    }
}

class ToggleAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        Store.ensure(context)
        parameters[TaskKey]?.let { Store.toggle(it) }
        MediumWidget().updateAll(context)
        SmallWidget().updateAll(context)
    }
}

class MediumWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = MediumWidget() }
class SmallWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = SmallWidget() }
