package app.nival.engine

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.ContextCompat
import app.nival.data.ExerciseSet
import app.nival.data.Extra
import app.nival.data.Json
import app.nival.data.Lap
import app.nival.data.Origin
import app.nival.data.PlanItem
import app.nival.data.Repo
import app.nival.data.Sport
import app.nival.data.SportKind
import app.nival.data.TimerSession
import app.nival.data.TrackPoint
import app.nival.data.Workout
import app.nival.data.newUid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.io.File

@Serializable
private data class Saved(val live: Live? = null, val timer: Countdown? = null)

/**
 * Séance et minuteur. L'état est écrit à chaque changement et se recalcule depuis des horodatages : fermer l'app,
 * verrouiller l'écran ou redémarrer le téléphone ne fait rien perdre.
 */
class Engine(private val context: Context, private val repo: Repo, private val scope: CoroutineScope) {
    private val file = File(context.filesDir, "seance.json")
    private val _live = MutableStateFlow<Live?>(null)
    private val _timer = MutableStateFlow<Countdown?>(null)
    val live: StateFlow<Live?> = _live
    val timer: StateFlow<Countdown?> = _timer

    init {
        runCatching { if (file.exists()) Json.decodeFromString<Saved>(file.readText()).let { _live.value = it.live; _timer.value = it.timer } }
        timer.value?.let { if (it.ticker.running && it.done(now())) _timer.value = null }
        if (live.value != null || timer.value != null) sync()
    }

    fun now() = Now(SystemClock.elapsedRealtime(), System.currentTimeMillis(), Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0))

    @Synchronized
    private fun save() {
        val s = Saved(_live.value, _timer.value)
        if (s.live == null && s.timer == null) { file.delete(); return }
        val tmp = File(file.path + ".tmp"); tmp.writeText(Json.encodeToString(s)); tmp.renameTo(file)
    }

    private fun edit(change: (Live) -> Live) { _live.value?.let { _live.value = change(it); save() } }

    fun begin(sport: Sport, type: String, minutes: Int, gps: Boolean, autoLapM: Int, plan: List<PlanItem> = emptyList(), templateId: Long? = null, intervals: Intervals? = null, extra: Extra = Extra()) {
        if (_live.value != null) return
        val n = now()
        _live.value = Live(
            uid = newUid(), sportId = sport.id, sportName = sport.name, kind = sport.kind, type = type,
            plannedMs = intervals?.totalMs ?: (minutes * 60_000L), startedAt = n.wall, ticker = Ticker().start(n), gps = gps,
            autoLapM = autoLapM, plan = plan, templateId = templateId, intervals = intervals, extra = extra,
        )
        save(); sync()
    }

    /** Active le GPS après coup, une fois l'autorisation donnée ; la distance part de cet instant. */
    fun track(on: Boolean) { edit { it.copy(gps = on) }; sync() }

    fun pause() { edit { it.copy(ticker = it.ticker.pause(now()), segment = it.segment + 1) }; sync() }
    fun resume() { edit { it.copy(ticker = it.ticker.start(now())) }; sync() }

    fun lap() = edit { l -> l.copy(laps = l.laps + LiveLap(l.ticker.at(now()), l.distance)) }

    /** Point GPS accepté : [meters] parcourus depuis le précédent, [climb] mètres gagnés. */
    fun move(meters: Double, climb: Double, alt: Double?) = edit { l ->
        val d = l.distanceM + meters
        val crossed = l.autoLapM > 0 && (d / l.autoLapM).toInt() > (l.distanceM / l.autoLapM).toInt()
        l.copy(distanceM = d, ascentM = l.ascentM + climb, lastAlt = alt ?: l.lastAlt,
            laps = if (crossed) l.laps + LiveLap(l.ticker.at(now()), d) else l.laps)
    }

    fun point(lat: Double, lon: Double, alt: Double?, accuracy: Float) {
        val l = _live.value ?: return
        val at = l.ticker.at(now())
        scope.launch { repo.dao.put(TrackPoint(workoutUid = l.uid, activeMs = at, lat = lat, lon = lon, alt = alt, accuracy = accuracy, segment = l.segment)) }
    }

    fun note(change: (Extra) -> Extra) = edit { it.copy(extra = change(it.extra)) }

    fun goTo(index: Int) = edit { it.copy(index = index.coerceIn(0, (it.plan.size - 1).coerceAtLeast(0))) }
    fun setPlan(plan: List<PlanItem>) = edit { it.copy(plan = plan, index = it.index.coerceIn(0, (plan.size - 1).coerceAtLeast(0))) }

    /** Valide une série et lance son repos. */
    fun validate(set: LiveSet) {
        edit { it.copy(sets = it.sets + set) }
        if (set.restSec > 0) startTimer(set.restSec * 1000L, true) else sync()
    }

    fun undoSet() { edit { it.copy(sets = it.sets.dropLast(1)) }; stopTimer() }

    fun startTimer(ms: Long, rest: Boolean, label: String = "") {
        val n = now()
        _timer.value = Countdown(ms.coerceAtLeast(1000), Ticker().start(n), label, rest, n.wall); save(); sync()
    }

    fun shiftTimer(deltaMs: Long) {
        val t = _timer.value ?: return
        val gone = t.ticker.at(now())
        _timer.value = t.copy(totalMs = (t.totalMs + deltaMs).coerceIn(gone + 1000, 3_600_000)); save(); sync()
    }

    fun toggleTimer() {
        val t = _timer.value ?: return; val n = now()
        _timer.value = t.copy(ticker = if (t.ticker.running) t.ticker.pause(n) else t.ticker.start(n)); save(); sync()
    }

    /** Fin ou abandon du minuteur, gardé dans l'historique des temps. */
    fun stopTimer() {
        val t = _timer.value ?: return
        val gone = t.ticker.at(now()).coerceAtMost(t.totalMs)
        _timer.value = null; save(); sync()
        scope.launch { repo.dao.put(TimerSession(kind = if (t.rest) "repos" else "minuteur", startedAt = t.startedAt, plannedMs = t.totalMs, actualMs = gone, label = t.label)) }
    }

    /** Clôt la séance et rend la fiche enregistrée, ou nul si elle a duré moins de cinq secondes. */
    suspend fun finish(): Workout? {
        val l = _live.value ?: return null
        val n = now(); val active = l.ticker.at(n)
        _live.value = null; _timer.value = null; save(); sync()
        if (active < 5_000) { repo.dao.clearPoints(l.uid); return null }
        val w = Workout(
            uid = l.uid, sportId = l.sportId, type = l.type, startedAt = l.startedAt, endedAt = n.wall, activeMs = active,
            plannedMs = l.plannedMs.takeIf { it > 0 }, distanceM = l.distance, distanceOrigin = if (l.distance != null && l.kind != SportKind.SWIM) Origin.MEASURED else Origin.DECLARED,
            ascentM = l.ascentM.takeIf { l.distance != null && l.lastAlt != null }, templateId = l.templateId, origin = Origin.MEASURED, extra = Json.encodeToString(l.extra),
        )
        val sets = l.sets.groupBy { it.exerciseId }.flatMap { (id, s) ->
            s.mapIndexed { i, v -> ExerciseSet(workoutId = 0, exerciseId = id, setIndex = i + 1, reps = v.reps, weightKg = v.weightKg, rpe = v.rpe, restSec = v.restSec, doneAt = v.at) }
        }
        return repo.saveWorkout(w, sets, l.laps.mapIndexed { i, v -> Lap(workoutUid = l.uid, number = i + 1, activeMs = v.activeMs, distanceM = v.distanceM) })
    }

    fun discard() {
        val l = _live.value ?: return
        _live.value = null; _timer.value = null; save(); sync()
        scope.launch { repo.dao.clearPoints(l.uid) }
    }

    /** Aligne le service et l'alarme de secours sur l'état. */
    fun sync() {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(context, 7, Intent(context, TimerReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val t = _timer.value
        if (t != null && t.ticker.running) {
            val at = SystemClock.elapsedRealtime() + t.left(now()) + 400
            if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()) alarms.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi)
            else alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi)
        } else alarms.cancel(pi)
        val i = Intent(context, SessionService::class.java)
        if (_live.value != null || t != null) runCatching { ContextCompat.startForegroundService(context, i) } else context.stopService(i)
        scope.launch { app.nival.widget.refreshWidgets(context) }
    }

    val canTrack get() = _live.value?.let { it.gps && it.ticker.running && it.kind != SportKind.STRENGTH } == true
}
