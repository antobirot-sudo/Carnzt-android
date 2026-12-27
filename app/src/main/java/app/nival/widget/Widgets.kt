package app.nival.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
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
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import app.nival.MainActivity
import app.nival.Nival
import app.nival.R
import app.nival.data.Everything
import app.nival.data.F
import app.nival.data.Stats
import app.nival.data.UserPreferences
import app.nival.data.WaterEntry
import app.nival.data.waterText
import app.nival.engine.Countdown
import app.nival.engine.Live
import app.nival.ui.kit.Art
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.ceil

private const val DEEP = 0xFF650C29.toInt()
private const val INK = 0xFF2B2F45.toInt()
private const val IVORY = 0xFFFBEFEA.toInt()
private const val PEACH = 0xFFF5D4C0.toInt()

/** Redessine les widgets posés sur l'écran d'accueil, et seulement ceux-là. */
suspend fun refreshWidgets(c: Context) = withContext(Dispatchers.IO) {
    val m = GlanceAppWidgetManager(c)
    listOf(WaterWidget(), SleepWidget(), SportWidget(), TimerWidget(), DayWidget(), NivalWidget()).forEach { w -> runCatching { if (m.getGlanceIds(w.javaClass).isNotEmpty()) w.updateAll(c) } }
}

/** Ce que voit un widget : les mêmes données que l'app, relues dès qu'elles changent. */
class Glimpse(val c: Context, val d: Everything, val prefs: UserPreferences, val live: Live?, val timer: Countdown?)

abstract class Base(private val back: Int, private val open: String) : GlanceAppWidget() {
    @Composable abstract fun Body(g: Glimpse)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as Nival; val d0 = app.repo.everything.first { it.loaded }; val p0 = app.prefs.now()
        provideContent {
            val d by app.repo.everything.collectAsState(d0); val p by app.prefs.flow.collectAsState(p0); val live by app.engine.live.collectAsState(); val timer by app.engine.timer.collectAsState()
            Box(GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(28.dp).background(ImageProvider(back), ContentScale.Crop).clickable(go(open))) { Body(Glimpse(LocalContext.current, d, p, live, timer)) }
        }
    }
}

@Composable
private fun go(what: String): Action = actionStartActivity(MainActivity.open(LocalContext.current, what))

/** Texte rendu avec les polices de NIVAL, que les widgets Android ne savent pas charger eux-mêmes. */
@Composable
private fun Words(text: String, size: Int, color: Int = INK, font: Int = R.font.texte_moyen, space: Float = 0f, modifier: GlanceModifier = GlanceModifier, max: Dp = 320.dp) {
    val c = LocalContext.current; val k = c.resources.displayMetrics.density
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = ResourcesCompat.getFont(c, font); textSize = size * k * c.resources.configuration.fontScale.coerceAtMost(1.15f); this.color = color; letterSpacing = space; fontFeatureSettings = "lnum" }
    val limit = max.value * k; val shown = if (paint.measureText(text) <= limit) text else text.take(paint.breakText(text, true, limit - paint.measureText("…"), null)).trimEnd() + "…"
    val fm = paint.fontMetrics; val pad = 2 * k; val w = ceil(paint.measureText(shown) + pad * 2).toInt().coerceAtLeast(1); val h = ceil(fm.descent - fm.ascent).toInt()
    val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas(b).drawText(shown, pad, -fm.ascent, paint)
    Image(ImageProvider(b), text, modifier.width((w / k).dp).height((h / k).dp), ContentScale.FillBounds)
}

@Composable private fun Big(text: String, size: Int, color: Int = DEEP, max: Dp = 320.dp) = Words(text, size, color, R.font.titre_fort, -.02f, max = max)

@Composable
private fun Key(text: String, action: Action, modifier: GlanceModifier = GlanceModifier, solid: Boolean = true) {
    Box(modifier.height(44.dp).cornerRadius(22.dp).background(ImageProvider(if (solid) R.drawable.w_plein else R.drawable.w_verre)).clickable(action), Alignment.Center) { Words(text, 14, if (solid) IVORY else DEEP, R.font.texte_fort) }
}

@Composable
private fun Clock(ms: Long, running: Boolean, down: Boolean, layout: Int, modifier: GlanceModifier) {
    val c = LocalContext.current; val base = SystemClock.elapsedRealtime() + if (down) ms else -ms
    AndroidRemoteViews(RemoteViews(c.packageName, layout).apply { setChronometerCountDown(R.id.temps, down); setChronometer(R.id.temps, base, null, running) }, modifier)
}

private fun sportArt(c: Context, name: String): Bitmap = Art.of(name).let { id -> BitmapFactory.decodeResource(c.resources, id, BitmapFactory.Options().apply { inScaled = false; inSampleSize = 2 }) }

class WaterWidget : Base(R.drawable.w_eau, "eau") {
    @Composable override fun Body(g: Glimpse) {
        val ml = g.d.waterOn(LocalDate.now()).sumOf { it.ml }; val cup = g.d.containers.let { l -> l.firstOrNull { it.icon == "glass" } ?: l.firstOrNull() }?.ml ?: 250
        Column(GlanceModifier.fillMaxSize().padding(16.dp)) {
            Words("Eau", 14, DEEP, R.font.texte_fort); Spacer(GlanceModifier.defaultWeight()); Big(waterText(ml), 32); Words("notés aujourd’hui", 12); Spacer(GlanceModifier.height(10.dp))
            Key("+ $cup ml", actionRunCallback<AddWater>(actionParametersOf(ML to cup)), GlanceModifier.fillMaxWidth())
        }
    }
}

class SleepWidget : Base(R.drawable.w_nuit, "sommeil") {
    @Composable override fun Body(g: Glimpse) {
        val open = g.d.openNight; val n = g.d.lastNight; val min = n?.let { Stats.asleepMin(it) }
        Column(GlanceModifier.fillMaxSize().padding(16.dp)) {
            Words("Sommeil", 14, PEACH, R.font.texte_fort); Spacer(GlanceModifier.defaultWeight())
            if (open != null) { Big("Bonne nuit", 28, IVORY); Words("Couché à ${F.clock(open.bedAt)}", 12, PEACH) }
            else if (n == null || min == null) { Big("À noter", 28, IVORY); Words("Aucune nuit enregistrée", 12, PEACH) }
            else { Big(F.hm(min), 32, IVORY); Words("${F.clock(n.bedAt)} – ${F.clock(n.wakeAt!!)}", 12, PEACH); Words(F.relative(Stats.nightDate(n), LocalDate.now()), 12, PEACH) }
        }
    }
}

class SportWidget : Base(R.drawable.w_sport, "sport") {
    @Composable override fun Body(g: Glimpse) {
        val s = g.d.sport(g.prefs.sportId) ?: g.d.sports.firstOrNull() ?: return; val l = g.live; val art = (l?.let { g.d.sport(it.sportId) } ?: s).art
        Row(GlanceModifier.fillMaxSize().padding(start = 18.dp, top = 16.dp, bottom = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.width(172.dp)) {
                Words(if (l != null) "En cours" else "Prochaine séance", 13, DEEP, R.font.texte_fort); Spacer(GlanceModifier.height(2.dp)); Big(l?.sportName ?: s.name, 28, max = 170.dp)
                if (l != null) Clock(l.ticker.at((g.c.applicationContext as Nival).engine.now()), l.ticker.running, false, R.layout.w_temps, GlanceModifier.fillMaxWidth().height(22.dp)) else Words("${s.type} · ${F.dur(s.minutes)}", 13, max = 170.dp)
                Spacer(GlanceModifier.height(12.dp)); Key(if (l != null) "Reprendre l’écran" else "Démarrer", go(if (l != null) "seance" else "lancer"), GlanceModifier.width(152.dp))
            }
            Image(ImageProvider(sportArt(g.c, art)), null, GlanceModifier.defaultWeight().height(130.dp), ContentScale.Fit)
        }
    }
}

class TimerWidget : Base(R.drawable.w_temps, "minuteur") {
    @Composable override fun Body(g: Glimpse) {
        val t = g.timer
        Column(GlanceModifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(GlanceModifier.fillMaxWidth()) { Words(if (t == null) "Minuteur" else if (t.rest) "Repos" else "Minuteur", 14, DEEP, R.font.texte_fort) }; Spacer(GlanceModifier.defaultWeight())
            if (t != null) { Clock(t.left((g.c.applicationContext as Nival).engine.now()), t.ticker.running, true, R.layout.w_repos, GlanceModifier.fillMaxWidth().height(50.dp)); Words(if (t.ticker.running) "restant" else "en pause", 12); Spacer(GlanceModifier.defaultWeight()); Key(if (t.ticker.running) "Pause" else "Reprendre", actionRunCallback<ToggleTimer>(), GlanceModifier.fillMaxWidth()) }
            else { Big("1:30", 38); Spacer(GlanceModifier.defaultWeight()); Row(GlanceModifier.fillMaxWidth()) { Key("1:00", actionRunCallback<StartTimer>(actionParametersOf(SEC to 60)), GlanceModifier.defaultWeight(), false); Spacer(GlanceModifier.width(8.dp)); Key("1:30", actionRunCallback<StartTimer>(actionParametersOf(SEC to 90)), GlanceModifier.defaultWeight()) } }
        }
    }
}

@Composable
private fun Cell(modifier: GlanceModifier, label: String, value: String, detail: String, open: String, size: Int = 24) {
    Column(modifier.clickable(go(open))) { Words(label, 12, DEEP, R.font.texte_fort, max = 104.dp); Spacer(GlanceModifier.height(2.dp)); Big(value, size, max = 104.dp); Words(detail, 12, max = 104.dp) }
}

private class Today(g: Glimpse) {
    private val now = LocalDate.now(); private val n = g.d.nightOf(now); private val w = g.d.workoutsOn(now); private val s = g.d.sport(g.prefs.sportId)
    val sleep = n?.let { Stats.asleepMin(it) }?.let(F::hm) ?: "—"; val sleepSub = n?.let { "${F.clock(it.bedAt)} – ${F.clock(it.wakeAt!!)}" } ?: "Nuit non notée"
    val water = g.d.waterOn(now).let { l -> if (l.isEmpty()) "—" else waterText(l.sumOf { it.ml }) }; val waterSub = g.d.waterOn(now).size.let { if (it == 0) "Rien de noté" else "$it ${if (it > 1) "prises" else "prise"}" }
    val sport = if (w.isEmpty()) "—" else F.dur(w.sumOf { Stats.minutes(it) }); val sportSub = if (w.isEmpty()) "Prévu : ${s?.name ?: "libre"}" else "${w.size} ${if (w.size > 1) "séances" else "séance"}"
    val date = F.day(now)
}

class DayWidget : Base(R.drawable.w_jour, "jour") {
    @Composable override fun Body(g: Glimpse) {
        val t = Today(g)
        Column(GlanceModifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp)) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Big(t.date, 22); Spacer(GlanceModifier.defaultWeight()); Words("NIVAL", 11, DEEP, R.font.texte_fort, .4f) }; Spacer(GlanceModifier.defaultWeight())
            Row(GlanceModifier.fillMaxWidth()) { Cell(GlanceModifier.defaultWeight(), "Sommeil", t.sleep, t.sleepSub, "sommeil", 22); Cell(GlanceModifier.defaultWeight(), "Eau", t.water, t.waterSub, "eau", 22); Cell(GlanceModifier.defaultWeight(), "Sport", t.sport, t.sportSub, "sport", 22) }
        }
    }
}

class NivalWidget : Base(R.drawable.w_nival, "jour") {
    @Composable override fun Body(g: Glimpse) {
        val t = Today(g); val s = g.d.sport(g.prefs.sportId) ?: g.d.sports.firstOrNull() ?: return; val cup = g.d.containers.let { l -> l.firstOrNull { it.icon == "glass" } ?: l.firstOrNull() }?.ml ?: 250
        Column(GlanceModifier.fillMaxSize().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Words("NIVAL", 13, DEEP, R.font.texte_fort, .42f); Spacer(GlanceModifier.defaultWeight()); Words(t.date, 13, DEEP) }
            Image(ImageProvider(sportArt(g.c, (g.live?.let { g.d.sport(it.sportId) } ?: s).art)), null, GlanceModifier.fillMaxWidth().defaultWeight().padding(vertical = 6.dp, horizontal = 24.dp), ContentScale.Fit)
            Row(GlanceModifier.fillMaxWidth()) { Cell(GlanceModifier.defaultWeight(), "Sommeil", t.sleep, t.sleepSub, "sommeil"); Cell(GlanceModifier.defaultWeight(), "Eau", t.water, t.waterSub, "eau"); Cell(GlanceModifier.defaultWeight(), "Sport", t.sport, t.sportSub, "sport") }; Spacer(GlanceModifier.height(14.dp))
            Row(GlanceModifier.fillMaxWidth()) { Key(if (g.live != null) "Séance en cours" else "Démarrer · ${s.name}", go(if (g.live != null) "seance" else "lancer"), GlanceModifier.defaultWeight()); Spacer(GlanceModifier.width(8.dp)); Key("+ $cup ml", actionRunCallback<AddWater>(actionParametersOf(ML to cup)), GlanceModifier.width(104.dp), false) }
        }
    }
}

private val ML = ActionParameters.Key<Int>("ml")
private val SEC = ActionParameters.Key<Int>("sec")

class AddWater : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext as Nival; val ml = parameters[ML]?.takeIf { it in 10..3000 } ?: return
        app.repo.dao.put(WaterEntry(at = System.currentTimeMillis(), ml = ml, container = "Widget")); app.haptics.water(); refreshWidgets(context)
    }
}

class StartTimer : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) { val app = context.applicationContext as Nival; app.haptics.start(); app.engine.startTimer((parameters[SEC] ?: 90) * 1000L, false) }
}

class ToggleTimer : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) { val app = context.applicationContext as Nival; app.haptics.select(); app.engine.toggleTimer() }
}

class WaterWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = WaterWidget() }
class SleepWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = SleepWidget() }
class SportWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = SportWidget() }
class TimerWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = TimerWidget() }
class DayWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = DayWidget() }
class NivalWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = NivalWidget() }
