package app.lockin.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings.Global
import app.lockin.MainActivity
import app.lockin.data.AppJson
import app.lockin.data.Repo
import app.lockin.data.Session
import app.lockin.data.Status
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import java.time.LocalDate

/**
 * Minuteur sans service permanent : l'état est écrit sur disque, la fin est confiée à une alarme système exacte et
 * le décompte de la notification est animé par Android. Rien ne tourne en arrière-plan entre-temps.
 */
class TimerEngine(private val context: Context, private val repo: Repo, private val scope: CoroutineScope, private val onChange: () -> Unit) {
    private val lock = Mutex()
    private val _state = MutableStateFlow<TimerState?>(null)
    val state: StateFlow<TimerState?> = _state
    private val boot by lazy { Global.getInt(context.contentResolver, Global.BOOT_COUNT, 0) }
    private var loaded = false

    fun now() = Instant(System.currentTimeMillis(), SystemClock.elapsedRealtime(), boot)

    suspend fun load() = lock.withLock { ensure() }

    private suspend fun ensure() {
        if (loaded) return
        _state.value = repo.prefs.timer.first()?.let { runCatching { AppJson.decodeFromString<TimerState>(it) }.getOrNull() }
        loaded = true
        val s = _state.value ?: return
        if (s.isOver(now())) complete(s, alert = false) else publish(s)
    }

    private suspend fun save(s: TimerState?) {
        _state.value = s
        repo.prefs.setTimer(s?.let { AppJson.encodeToString(it) })
        if (s == null) { cancelAlarm(); Notifications.clearTimer(context) } else publish(s)
        onChange()
    }

    private fun publish(s: TimerState) {
        if (s.phase == Phase.RUNNING && !s.chrono) setAlarm(System.currentTimeMillis() + s.remainingMs(now())) else cancelAlarm()
        if (s.phase != Phase.FINISHED) Notifications.showTimer(context, s, now())
    }

    fun start(
        label: String, category: String, minutes: Int, photo: String?, goalId: Long?, blockId: Long?,
        chrono: Boolean = false,
    ) = scope.launch {
        lock.withLock {
            ensure()
            val n = now()
            val ms = minutes * 60_000L
            save(
                TimerState(
                    label = label, category = category, photo = photo, goalId = goalId, blockId = blockId,
                    day = LocalDate.now().toEpochDay(), chrono = chrono, totalMs = ms, plannedMs = ms,
                    sinceWall = n.wall, sinceElapsed = n.elapsed, boot = n.boot, startedAt = n.wall,
                ),
            )
        }
    }

    fun toggle() = change { if (it.phase == Phase.RUNNING) it.pause(now()) else it.resume(now()) }
    fun pause() = change { it.pause(now()) }
    fun resume() = change { it.resume(now()) }
    fun add(minutes: Int) = change { it.add(minutes * 60_000L) }

    /** Après la fin : on repart pour quelques minutes, dans la même séance. */
    fun extend(minutes: Int) = change { s ->
        s.copy(totalMs = s.elapsedMs(now()) + minutes * 60_000L).resume(now()).also { Notifications.clearDone(context) }
    }

    private fun change(f: (TimerState) -> TimerState) = scope.launch {
        lock.withLock { ensure(); _state.value?.let { save(f(it)) } }
    }

    /** Termine maintenant (arrêt confirmé ou fin de chronomètre). */
    fun finishNow() = scope.launch { lock.withLock { ensure(); _state.value?.let { complete(it, alert = false) } } }

    /** Appelé par l'alarme, ou par l'écran quand le temps est écoulé. */
    suspend fun checkEnd(alert: Boolean) = lock.withLock {
        ensure()
        val s = _state.value ?: return@withLock
        if (s.isOver(now())) complete(s, alert) else if (s.phase == Phase.RUNNING) publish(s)
    }

    private suspend fun complete(s: TimerState, alert: Boolean) {
        val n = now()
        val done = s.finish(n)
        val id = repo.sessions.put(
            Session(
                id = s.sessionId, label = s.label, category = s.category, goalId = s.goalId, chrono = s.chrono,
                plannedMs = s.plannedMs, actualMs = done.doneMs, startedAt = s.startedAt, endedAt = n.wall,
                completed = s.chrono || done.doneMs >= s.plannedMs,
            ),
        )
        save(done.copy(sessionId = id))
        Notifications.clearTimer(context)
        if (alert) Notifications.showDone(context, s)
    }

    /** Ferme la séance ; [validated] coche aussi l'activité du planning. */
    fun close(validated: Boolean) = scope.launch {
        lock.withLock {
            val s = _state.value ?: return@withLock
            if (validated && s.blockId != null) {
                repo.editDay(LocalDate.ofEpochDay(s.day)) { l -> l.map { if (it.id == s.blockId) it.copy(status = Status.DONE) else it } }
            }
            Notifications.clearDone(context)
            save(null)
        }
    }

    private fun alarmIntent() = PendingIntent.getBroadcast(
        context, 1, Intent(context, TimerReceiver::class.java).setAction(TimerReceiver.END),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun setAlarm(at: Long) {
        val am = context.getSystemService(AlarmManager::class.java)
        val open = PendingIntent.getActivity(
            context, 2, Intent(context, MainActivity::class.java).putExtra("open", "timer"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (am.canScheduleExactAlarms()) am.setAlarmClock(AlarmManager.AlarmClockInfo(at, open), alarmIntent())
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent())
    }

    private fun cancelAlarm() = context.getSystemService(AlarmManager::class.java).cancel(alarmIntent())
}
