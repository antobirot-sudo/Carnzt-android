package app.lockin.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import app.lockin.LockIn
import app.lockin.MainActivity
import app.lockin.R
import app.lockin.data.Category
import app.lockin.data.Planner
import app.lockin.data.clock
import app.lockin.data.minutes
import app.lockin.timer.Phase
import app.lockin.timer.TimerReceiver
import app.lockin.timer.async
import app.lockin.ui.Clock
import app.lockin.ui.Task
import app.lockin.ui.Ui
import app.lockin.ui.begin
import app.lockin.ui.kit.Ic
import app.lockin.ui.minuteOfDay
import app.lockin.ui.suggest
import app.lockin.ui.ui
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDateTime

/**
 * Le minuteur sur l'écran d'accueil : la même horloge, le même lancement. Rien ne tourne en arrière-plan : l'image n'est
 * redessinée qu'à un toucher ou à un changement, et les secondes du décompte sont animées par Android lui-même.
 */
class TimerWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        val name = intent.action
        if (name == AppWidgetManager.ACTION_APPWIDGET_DELETED) return
        if (name == AppWidgetManager.ACTION_APPWIDGET_DISABLED) { alarm(context, on = false); return }
        async(context) { app ->
            when (name) {
                LESS, MORE -> turn(app, if (name == MORE) 1 else -1)
                GO -> { go(app, intent); draw(app) }
                else -> draw(app)
            }
        }
    }

    companion object {
        const val MAX = 180
        private const val LESS = "app.lockin.WIDGET_LESS"
        private const val MORE = "app.lockin.WIDGET_MORE"
        private const val GO = "app.lockin.WIDGET_GO"
        private const val TICK = "app.lockin.WIDGET_TICK"
        private val lock = Mutex()
        @Volatile private var turns = 0
        private var painter: Painter? = null

        /** Minute suivante du ruban : de 5 en 5, en retombant toujours sur un multiple. */
        fun step(from: Int, way: Int) = when {
            way > 0 -> (from / 5 + 1) * 5
            from <= 5 -> 1
            else -> ((from - 1) / 5) * 5
        }.coerceIn(1, MAX)

        private fun ids(c: Context): IntArray = AppWidgetManager.getInstance(c).getAppWidgetIds(ComponentName(c, TimerWidget::class.java))

        fun refresh(app: LockIn) { app.scope.launch { draw(app) } }

        /** Propose l'ajout à l'écran d'accueil. Faux si le lanceur ne sait pas le faire. */
        fun pin(c: Context): Boolean = AppWidgetManager.getInstance(c).run { isRequestPinAppWidgetSupported && requestPinAppWidget(ComponentName(c, TimerWidget::class.java), null, null) }

        private suspend fun go(app: LockIn, intent: Intent) {
            app.timer.load()
            // Deux touchers rapprochés ne lancent qu'une séance.
            if (app.timer.state.value.let { it != null && it.phase != Phase.FINISHED }) return
            val minutes = intent.getIntExtra("minutes", 10)
            val cat = Category.entries.firstOrNull { it.name == intent.getStringExtra("category") } ?: Category.PERSO
            val today = Clock.now().toLocalDate()
            val start = intent.getIntExtra("start", -1)
            // L'activité affichée est celle qui part ; elle n'est reliée au planning que si elle y figure toujours.
            val block = if (start < 0 || intent.getLongExtra("day", -1) != today.toEpochDay()) null
            else app.repo.ui().first().day(today).firstOrNull { it.startMin == start && it.open && it.cat == cat }
            app.begin(Task(intent.getStringExtra("title") ?: "Activité libre", "", cat, intent.getStringExtra("photo"), intent.getLongExtra("goal", -1).takeIf { it >= 0 }, block), minutes)
        }

        /** Le ruban glisse jusqu'à la nouvelle minute en quelques images, puis se pose. */
        private suspend fun turn(app: LockIn, way: Int) {
            val mine = ++turns
            val prefs = app.repo.prefs
            val from: Int; val to: Int
            lock.withLock {
                from = prefs.widgetMinutes.first() ?: prefs.current().sessionMin
                to = step(from, way)
                prefs.setWidgetMinutes(to)
            }
            if (!prefs.current().reduceMotion) for (t in floatArrayOf(0.34f, 0.70f, 0.92f)) {
                if (mine != turns) return
                draw(app, from + (to - from) * t)
                delay(28)
            }
            if (mine == turns) draw(app)
        }

        private suspend fun draw(app: LockIn, sliding: Float? = null) {
            val ids = ids(app)
            if (ids.isEmpty()) return
            app.timer.load()
            val ui = app.repo.ui().first()
            val wanted = app.repo.prefs.widgetMinutes.first() ?: ui.settings.sessionMin
            lock.withLock {
                val m = AppWidgetManager.getInstance(app)
                val brush = painter ?: Painter(app).also { painter = it }
                val density = app.resources.displayMetrics.density
                for (id in ids) {
                    val o = m.getAppWidgetOptions(id)
                    val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 344
                    val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 190
                    val f = Frame(w.toFloat().coerceIn(150f, 600f), h.toFloat().coerceIn(90f, 420f))
                    m.updateAppWidget(id, build(app, ui, f, brush, density, wanted, sliding))
                }
                alarm(app, on = true)
            }
        }

        private fun build(app: LockIn, ui: Ui, f: Frame, brush: Painter, density: Float, wanted: Int, sliding: Float?): RemoteViews {
            val v = RemoteViews(app.packageName, R.layout.widget_timer)
            val s = app.timer.state.value
            v.setOnClickPendingIntent(R.id.open, open(app, if (s == null) "day" else "timer", 40))
            v.setViewLayoutHeight(R.id.actions, f.button, TypedValue.COMPLEX_UNIT_DIP)
            fun show(id: Int, on: Boolean) = v.setViewVisibility(id, if (on) View.VISIBLE else View.GONE)
            // Android réapplique ces consignes sur les vues déjà en place : chaque état dit donc tout, y compris ce qui disparaît.
            show(R.id.dial, s == null && ui.onboarded); show(R.id.actions, ui.onboarded)
            for (id in intArrayOf(R.id.gap, R.id.second, R.id.count, R.id.still)) show(id, false)
            if (s?.phase != Phase.RUNNING) v.setChronometer(R.id.count, SystemClock.elapsedRealtime(), null, false)
            fun digits(id: Int, size: Float) {
                show(id, true)
                v.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_DIP, size)
                v.setViewPadding(id, 0, ((f.head + (if (f.titled) 0f else 10f)) * density).toInt(), 0, 0)
            }
            fun press(id: Int, said: String, i: PendingIntent) { v.setOnClickPendingIntent(id, i); v.setContentDescription(id, said) }

            val face: Face = when {
                !ui.onboarded -> { Face.Message("Lock-in", "Ouvre l'app pour commencer.") }
                s == null -> {
                    val now = Clock.now()
                    val task = ui.next(now)
                    v.setViewLayoutHeight(R.id.dial, f.head + f.dialH, TypedValue.COMPLEX_UNIT_DIP)
                    press(R.id.less, "Moins de temps", tap(app, LESS, 41)); press(R.id.more, "Plus de temps", tap(app, MORE, 42))
                    press(R.id.pill, "$wanted minutes. Ouvrir Lock-in.", open(app, "day", 40))
                    val i = Intent(app, TimerWidget::class.java).setAction(GO).putExtra("minutes", wanted).putExtra("title", task.title).putExtra("category", task.category.name)
                        .putExtra("photo", task.photo).putExtra("goal", task.goalId ?: -1L).putExtra("start", task.block?.startMin ?: -1).putExtra("day", now.toLocalDate().toEpochDay())
                    press(R.id.main, "Lancer ${task.title}, $wanted minutes", PendingIntent.getBroadcast(app, 43, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
                    Face.Ready(task.title, sliding ?: wanted.toFloat())
                }
                s.phase == Phase.FINISHED -> {
                    digits(R.id.still, f.clock * 0.86f); v.setTextViewText(R.id.still, (s.doneMs / 60_000).toInt().coerceAtLeast(1).minutes())
                    press(R.id.main, "Valider la séance", open(app, "timer", 40))
                    Face.Active("Séance terminée", s.label, "Valider", Ic.CHECK, null, gold = true)
                }
                else -> {
                    val now = app.timer.now()
                    val running = s.phase == Phase.RUNNING
                    val ms = if (s.chrono) s.elapsedMs(now) else s.remainingMs(now)
                    // Passé une heure, le décompte a deux chiffres de plus : il rentre quand même.
                    digits(if (running) R.id.count else R.id.still, if (ms >= 3_600_000L) f.clock * 0.80f else f.clock)
                    if (!running) v.setTextViewText(R.id.still, still(ms)) else {
                        val at = SystemClock.elapsedRealtime()
                        v.setChronometer(R.id.count, if (s.chrono) at - ms else at + ms, null, true)
                        v.setChronometerCountDown(R.id.count, !s.chrono)
                    }
                    press(R.id.main, if (running) "Mettre en pause" else "Reprendre", timer(app, TimerReceiver.TOGGLE, 44))
                    if (!s.chrono) { show(R.id.gap, true); show(R.id.second, true); press(R.id.second, "Ajouter 5 minutes", timer(app, TimerReceiver.ADD, 45)) }
                    val end = LocalDateTime.now().plusSeconds(ms / 1000)
                    val cat = Category.entries.firstOrNull { it.name == s.category }?.label.orEmpty()
                    val note = if (!running) "En pause. Tout t'attend." else if (s.chrono) cat else "$cat  ·  jusqu'à ${end.minuteOfDay.clock()}"
                    Face.Active(s.label, note, if (running) "Pause" else "Reprendre", if (running) Ic.PAUSE else Ic.PLAY, if (s.chrono) null else "5 min", gold = !running)
                }
            }
            v.setImageViewBitmap(R.id.image, brush.paint(face, f, density))
            return v
        }

        private fun Ui.next(now: LocalDateTime): Task {
            val blocks = day(now.toLocalDate())
            val worked = sessions.any { java.time.Instant.ofEpochMilli(it.startedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate() == now.toLocalDate() && it.actualMs >= 60_000L }
            return suggest(blocks, Planner.now(blocks, now.minuteOfDay, workedToday = worked).late, now.minuteOfDay) ?: Task("Activité libre", "", Category.PERSO, null, null, null)
        }

        private fun still(ms: Long): String {
            val s = ms / 1000
            return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
        }

        private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        private fun tap(c: Context, name: String, code: Int) = PendingIntent.getBroadcast(c, code, Intent(c, TimerWidget::class.java).setAction(name), FLAGS)
        private fun timer(c: Context, name: String, code: Int) = PendingIntent.getBroadcast(c, code, Intent(c, TimerReceiver::class.java).setAction(name), FLAGS)
        private fun open(c: Context, target: String, code: Int) = PendingIntent.getActivity(
            c, code, Intent(c, MainActivity::class.java).putExtra("open", target).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK), FLAGS,
        )

        /** L'activité proposée suit l'heure : une mise à jour par demi-heure, seulement quand le téléphone est déjà éveillé. */
        private fun alarm(c: Context, on: Boolean) {
            val am = c.getSystemService(AlarmManager::class.java)
            val i = tap(c, TICK, 46)
            if (on) am.setInexactRepeating(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + AlarmManager.INTERVAL_HALF_HOUR, AlarmManager.INTERVAL_HALF_HOUR, i) else am.cancel(i)
        }
    }
}
