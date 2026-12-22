package com.anto.carnet.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.*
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

// Papier : ivoire le jour, espresso la nuit. Minuteur, chrono et Focus restent noirs dans les deux cas.
private val NIGHT = Color(0xFF15120E); private val CREAM = Color(0xFFF4EFE7); private val AMBER = Color(0xFFF2A93B); private val ACC = Color(0xFFC8502C)
private val paper = ColorProvider(CREAM, Color(0xFF17120F))
private val ink = ColorProvider(Color(0xFF1C1A17), CREAM)
private val sub = ColorProvider(Color(0xFF736B60), Color(0xFFA79F92))
private val terra = ColorProvider(ACC, Color(0xFFE77B55))
private val card = ColorProvider(Color(0xFFFAF7F1), Color(0xFF231D18))
private fun one(c: Color) = ColorProvider(c)
private val cream = one(CREAM); private val amber = one(AMBER); private val dim = one(Color(0xFFA39A8C)); private val veil = one(Color(0xFF2A241E))

val TaskKey = ActionParameters.Key<String>("taskId")
val ActKey = ActionParameters.Key<String>("act")

private fun col(s: String): Color = try { Color(android.graphics.Color.parseColor(s)) } catch (e: Exception) { AMBER }
private fun st(size: Int, c: ColorProvider, w: FontWeight = FontWeight.Normal, serif: Boolean = false, italic: Boolean = false) =
    TextStyle(color = c, fontSize = size.sp, fontWeight = w, fontFamily = if (serif) FontFamily.Serif else null, fontStyle = if (italic) FontStyle.Italic else null)

private fun go(c: Context, what: String = "", id: String = ""): Action = actionStartActivity(Intent(c, MainActivity::class.java).apply {
    action = "go.$what.$id"; flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP; if (what.isNotEmpty()) { putExtra("go", what); putExtra("id", id) }
})
private fun act(a: String): Action = actionRunCallback<LiveAction>(actionParametersOf(ActKey to a))

private fun ringBmp(p: Float, color: Color, track: Color, px: Int = 180, stroke: Float = 0.1f): Bitmap {
    val b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888); val c = Canvas(b)
    val w = px * stroke; val q = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = w; strokeCap = Paint.Cap.ROUND }
    q.color = track.toArgb(); c.drawCircle(px / 2f, px / 2f, (px - w) / 2, q)
    q.color = color.toArgb(); if (p > 0f) c.drawArc(w / 2, w / 2, px - w / 2, px - w / 2, -90f, 360f * p.coerceIn(0f, 1f), false, q)
    return b
}
/** Petits pictogrammes blancs, teintés ensuite. */
private fun glyph(k: String): Bitmap {
    val n = 72; val b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888); val c = Canvas(b)
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = -1; strokeWidth = 8f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    when (k) {
        "pause" -> { c.drawRoundRect(18f, 14f, 30f, 58f, 5f, 5f, p); c.drawRoundRect(42f, 14f, 54f, 58f, 5f, 5f, p) }
        "play" -> { p.style = Paint.Style.FILL_AND_STROKE; val h = android.graphics.Path(); h.moveTo(24f, 17f); h.lineTo(56f, 36f); h.lineTo(24f, 55f); h.close(); c.drawPath(h, p) }
        "stop" -> { c.drawLine(20f, 20f, 52f, 52f, p); c.drawLine(52f, 20f, 20f, 52f, p) }
        "plus" -> { c.drawLine(36f, 15f, 36f, 57f, p); c.drawLine(15f, 36f, 57f, 36f, p) }
        "check" -> { c.drawLine(16f, 38f, 30f, 52f, p); c.drawLine(30f, 52f, 57f, 21f, p) }
        "watch" -> { p.style = Paint.Style.STROKE; p.strokeWidth = 6f; c.drawCircle(36f, 41f, 23f, p); c.drawLine(29f, 6f, 43f, 6f, p); c.drawLine(36f, 7f, 36f, 17f, p); c.drawLine(36f, 41f, 45f, 31f, p) }
    }
    return b
}
@Composable private fun G(k: String, size: Int, c: ColorProvider) = Image(ImageProvider(glyph(k)), k, GlanceModifier.size(size.dp), colorFilter = ColorFilter.tint(c))
@Composable private fun RoundB(k: String, size: Int, bg: ColorProvider, fg: ColorProvider, a: Action, icon: Int = 18) = Box(GlanceModifier.size(size.dp).cornerRadius((size / 2).dp).background(bg).clickable(a), contentAlignment = Alignment.Center) { G(k, icon, fg) }

/** Le temps défile grâce au Chronometer d'Android : exact à la seconde, sans réveiller l'appli. */
@Composable
private fun Clock(ms: Long, running: Boolean, down: Boolean, size: Int, color: Color) {
    if (!running) { Text(if (down) Timer.fmt(ms) else Chrono.fmt(ms), style = st(size, one(color), FontWeight.Medium, serif = true), maxLines = 1); return }
    val rv = RemoteViews(LocalContext.current.packageName, R.layout.w_clock).apply {
        setChronometer(R.id.clock, SystemClock.elapsedRealtime() + if (down) ms else -ms, null, true)
        setChronometerCountDown(R.id.clock, down)
        setTextColor(R.id.clock, color.toArgb()); setTextViewTextSize(R.id.clock, TypedValue.COMPLEX_UNIT_SP, size.toFloat())
    }
    AndroidRemoteViews(rv, GlanceModifier.wrapContentSize())
}

@Composable
private fun CheckBtn(t: Task, size: Int, inner: ColorProvider) {
    val c = one(col(Store.folder(t.f).c))
    Box(GlanceModifier.size((size + 12).dp).clickable(actionRunCallback<ToggleAction>(actionParametersOf(TaskKey to t.id))), contentAlignment = Alignment.Center) {
        Box(GlanceModifier.size(size.dp).cornerRadius((size / 2).dp).background(c), contentAlignment = Alignment.Center) {
            if (t.d) G("check", size * 6 / 10, one(Color.White)) else Box(GlanceModifier.size((size - 4).dp).cornerRadius(((size - 4) / 2).dp).background(inner)) {}
        }
    }
}

private suspend fun ready(c: Context) { Store.ensure(c); if (!Timer.active) Timer.load(c); if (!Chrono.active) Chrono.load(c) }

// ——— 1 · Minuteur 4×2 ———
class TimerWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) { ready(context); provideContent { V() } }
    @Composable private fun V() {
        val c = LocalContext.current; Store.state; val on = Timer.active
        Row(GlanceModifier.fillMaxSize().cornerRadius(28.dp).background(NIGHT).padding(horizontal = 18.dp, vertical = 12.dp).clickable(go(c, "island")), verticalAlignment = Alignment.CenterVertically) {
            Box(GlanceModifier.size(64.dp), contentAlignment = Alignment.Center) {
                Image(ImageProvider(ringBmp(if (on) Timer.progress() else 0f, AMBER, Color(0xFF3A2D18))), null, GlanceModifier.fillMaxSize())
                if (on && !Timer.running) G("pause", 18, amber)
            }
            Spacer(GlanceModifier.width(16.dp))
            Column(GlanceModifier.defaultWeight()) {
                Text(if (!on) "Minuteur" else if (Timer.running) "En cours" else "En pause", style = st(12, amber, FontWeight.Medium))
                if (on) Clock(Timer.remaining(), Timer.running, true, 38, CREAM) else Text("5:00", style = st(38, dim, FontWeight.Medium, serif = true), maxLines = 1)
            }
            if (on) {
                RoundB(if (Timer.running) "pause" else "play", 46, amber, one(NIGHT), act("t"))
                Spacer(GlanceModifier.width(8.dp))
                Box(GlanceModifier.size(46.dp).cornerRadius(23.dp).background(veil).clickable(act("t+")), contentAlignment = Alignment.Center) { Text("+1", style = st(15, cream, FontWeight.Bold)) }
            } else RoundB("play", 46, amber, one(NIGHT), act("t5"))
        }
    }
}

// ——— 2 · Chronomètre 2×2 ———
class ChronoWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) { ready(context); provideContent { V() } }
    @Composable private fun V() {
        val c = LocalContext.current; Store.state
        Column(GlanceModifier.fillMaxSize().cornerRadius(28.dp).background(Color(0xFF1B1611)).padding(14.dp).clickable(go(c, "island"))) {
            G("watch", 22, cream)
            Spacer(GlanceModifier.defaultWeight())
            Clock(Chrono.elapsed(), Chrono.running, false, 34, CREAM)
            Spacer(GlanceModifier.defaultWeight())
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundB(if (Chrono.running) "pause" else "play", 40, cream, one(NIGHT), act("c"), 16)
                if (Chrono.active && !Chrono.running) { Spacer(GlanceModifier.width(8.dp)); RoundB("stop", 40, veil, cream, act("c0"), 14) }
            }
        }
    }
}

// ——— 3 · Prochaine tâche 2×2 ———
class SmallWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) { ready(context); provideContent { V() } }
    @Composable private fun V() {
        val c = LocalContext.current; val day = Store.day(); val nx = day.next
        Column(GlanceModifier.fillMaxSize().cornerRadius(28.dp).background(paper).padding(14.dp).clickable(go(c, "today"))) {
            Text(if (nx == null) "Libre" else nx.time.ifBlank { nx.whenLabel().ifBlank { "À faire" } }, style = st(if (nx != null && nx.time.isNotBlank()) 34 else 24, terra, FontWeight.Medium, serif = true, italic = nx == null || nx.time.isBlank()), maxLines = 1)
            Text(nx?.t ?: "Tout est fait.", style = st(16, ink, FontWeight.Medium, serif = true), maxLines = 2)
            Spacer(GlanceModifier.defaultWeight())
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(nx?.f ?: "${day.done} faites", style = st(12, sub, FontWeight.Medium), maxLines = 1, modifier = GlanceModifier.defaultWeight())
                if (nx != null) CheckBtn(nx, 26, paper)
            }
        }
    }
}

// ——— 4 · Aujourd'hui 4×2 ———
class MediumWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        ready(context)
        val evs = withContext(Dispatchers.IO) { Agenda.upcoming(context, 1) }
        provideContent { V(evs) }
    }
    @Composable private fun V(evs: List<Ev>) {
        val c = LocalContext.current; val day = Store.day(); val d = LocalDate.now(); val ev = evs.firstOrNull { it.start.toLocalDate() == d }
        Row(GlanceModifier.fillMaxSize().cornerRadius(28.dp).background(paper).padding(horizontal = 16.dp, vertical = 12.dp).clickable(go(c, "today")), verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.width(74.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(cap1(weekday(d)), style = st(17, ink, FontWeight.Medium, serif = true, italic = true), maxLines = 1)
                Spacer(GlanceModifier.height(6.dp))
                Box(GlanceModifier.size(62.dp), contentAlignment = Alignment.Center) {
                    Image(ImageProvider(ringBmp(if (day.list.isEmpty()) 0f else day.done.toFloat() / day.list.size, ACC, Color(0x33A3907A))), null, GlanceModifier.fillMaxSize())
                    Text("${day.done}/${day.list.size}", style = st(16, ink, FontWeight.Medium, serif = true))
                }
            }
            Spacer(GlanceModifier.width(6.dp))
            Column(GlanceModifier.defaultWeight()) {
                val l = day.open.take(if (ev == null) 3 else 2)
                if (l.isEmpty()) Text(if (day.list.isEmpty()) "Rien de prévu aujourd’hui" else "Journée terminée", style = st(17, ink, FontWeight.Medium, serif = true), maxLines = 2)
                l.forEach { t -> Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    CheckBtn(t, 19, paper)
                    Text(t.t, style = st(14, ink, FontWeight.Medium), maxLines = 1, modifier = GlanceModifier.defaultWeight().padding(start = 2.dp))
                    if (t.time.isNotBlank()) Text(t.time, style = st(13, sub, FontWeight.Medium, serif = true))
                } }
                if (ev != null) Text("Agenda · ${ev.title}", style = st(12, terra, FontWeight.Medium), maxLines = 1, modifier = GlanceModifier.padding(start = 8.dp, top = 4.dp))
            }
            Spacer(GlanceModifier.width(8.dp))
            RoundB("plus", 38, one(ACC), one(Color.White), go(c, "task"), 15)
        }
    }
}

// ——— 5 · Notes 4×2 ———
class NotesWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) { ready(context); provideContent { V() } }
    @Composable private fun V() {
        val c = LocalContext.current
        val l = Store.state.notes.sortedWith(compareByDescending<Note> { it.pin }.thenByDescending { it.u }).take(2)
        Column(GlanceModifier.fillMaxSize().cornerRadius(28.dp).background(paper).padding(14.dp).clickable(go(c, "notes"))) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Mes ", style = st(21, ink, FontWeight.Medium, serif = true)); Text("notes", style = st(21, terra, FontWeight.Medium, serif = true, italic = true))
                Spacer(GlanceModifier.defaultWeight())
                RoundB("plus", 38, one(ACC), one(Color.White), go(c, "note"), 15)
            }
            Spacer(GlanceModifier.height(8.dp))
            if (l.isEmpty()) Text("Aucune note pour l’instant", style = st(14, sub))
            Row(GlanceModifier.fillMaxWidth().defaultWeight()) {
                l.forEachIndexed { i, n ->
                    if (i > 0) Spacer(GlanceModifier.width(8.dp))
                    Column(GlanceModifier.defaultWeight().fillMaxHeight().cornerRadius(18.dp).background(card).padding(horizontal = 12.dp, vertical = 8.dp).clickable(go(c, "open", n.id))) {
                        Text(n.t.ifBlank { "Sans titre" }, style = st(15, ink, FontWeight.Medium, serif = true), maxLines = 1)
                        Text(n.excerpt().ifBlank { n.f }, style = st(12, sub), maxLines = 2)
                    }
                }
            }
        }
    }
}

// ——— 6 · Focus 4×2 ———
class FocusWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) { ready(context); provideContent { V() } }
    @Composable private fun V() {
        val c = LocalContext.current; val s = Store.state; val now = System.currentTimeMillis()
        val f = s.focus?.takeIf { it.end > now }
        val t = f?.let { fo -> s.tasks.firstOrNull { it.id == fo.id } } ?: Store.day().next
        Row(GlanceModifier.fillMaxSize().cornerRadius(28.dp).background(NIGHT).padding(horizontal = 18.dp, vertical = 12.dp).clickable(go(c, "today")), verticalAlignment = Alignment.CenterVertically) {
            Image(ImageProvider(ringBmp(if (f != null) (f.end - now).toFloat() / f.dur else 0f, AMBER, Color(0xFF3A2D18))), null, GlanceModifier.size(58.dp))
            Spacer(GlanceModifier.width(14.dp))
            Column(GlanceModifier.defaultWeight()) {
                if (f != null) Clock(f.end - now, true, true, 28, AMBER) else Text("Focus · 25 min", style = st(12, amber, FontWeight.Medium))
                Text(t?.t ?: "Tout est fait.", style = st(17, cream, FontWeight.Medium, serif = true), maxLines = if (f != null) 1 else 2)
            }
            if (t != null) { Spacer(GlanceModifier.width(8.dp)); RoundB(if (f != null) "stop" else "play", 46, if (f != null) veil else amber, if (f != null) cream else one(NIGHT), act(if (f != null) "f0" else "f:${t.id}"), if (f != null) 15 else 18) }
        }
    }
}

suspend fun updateEveryWidget(c: Context) {
    listOf(MediumWidget(), SmallWidget(), TimerWidget(), ChronoWidget(), NotesWidget(), FocusWidget()).forEach { try { it.updateAll(c) } catch (_: Exception) {} }
}

class ToggleAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        ready(context)
        withContext(Dispatchers.Main) { parameters[TaskKey]?.let { Store.toggle(it) } }
        updateEveryWidget(context)
    }
}

/** Commandes des compteurs depuis les widgets. */
class LiveAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        ready(context)
        withContext(Dispatchers.Main) {
            when (val a = parameters[ActKey] ?: "") {
                "t" -> if (Timer.running) Timer.pause(context) else Timer.resume(context)
                "t+" -> Timer.add(context, 60_000)
                "t5" -> Timer.start(context, 5 * 60_000)
                "c" -> if (Chrono.running) Chrono.pause(context) else Chrono.start(context)
                "c0" -> Chrono.reset(context)
                "f0" -> Store.stopFocus(context)
                else -> if (a.startsWith("f:")) Store.startFocus(context, a.drop(2))
            }
        }
        updateEveryWidget(context)
    }
}

class MediumWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = MediumWidget() }
class SmallWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = SmallWidget() }
class TimerWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = TimerWidget() }
class ChronoWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = ChronoWidget() }
class NotesWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = NotesWidget() }
class FocusWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = FocusWidget() }
