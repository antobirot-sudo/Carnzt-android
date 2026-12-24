package app.lockin.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.lockin.LockIn
import app.lockin.data.Category
import app.lockin.data.Repo
import app.lockin.widget.TimerWidget
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

internal fun BroadcastReceiver.async(context: Context, block: suspend (LockIn) -> Unit) {
    val pending = goAsync()
    val app = context.applicationContext as LockIn
    app.scope.launch { try { block(app) } finally { pending.finish() } }
}

class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val name = intent.action
        async(context) { app ->
            when (name) {
                END -> app.timer.checkEnd(alert = true)
                TOGGLE -> app.timer.toggle().join()
                ADD -> app.timer.add(5).join()
            }
        }
    }

    companion object {
        const val END = "app.lockin.TIMER_END"
        const val TOGGLE = "app.lockin.TIMER_TOGGLE"
        const val ADD = "app.lockin.TIMER_ADD"
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val minute = intent.getIntExtra("minute", -1)
        val day = intent.getLongExtra("day", -1)
        async(context) { app ->
            if (day == LocalDate.now().toEpochDay()) {
                app.repo.resolved(LocalDate.now()).firstOrNull { it.startMin == minute && it.open }
                    ?.let { Notifications.showReminder(context, it, app.repo.prefs.current().sessionMin) }
            }
            Reminders.schedule(context, app.repo)
        }
    }
}

/** Redémarrage, mise à jour ou changement d'heure : les alarmes système sont à reposer. */
class SystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = async(context) { app ->
        app.timer.load()
        app.timer.checkEnd(alert = true)
        Reminders.schedule(context, app.repo)
        TimerWidget.refresh(app)
    }
}

object Reminders {
    /** Une seule alarme à la fois : la prochaine activité. */
    suspend fun schedule(context: Context, repo: Repo) {
        val am = context.getSystemService(AlarmManager::class.java)
        val now = LocalTime.now().let { it.hour * 60 + it.minute }
        val today = LocalDate.now()
        val next = if (!repo.prefs.current().reminders) null else (0L..2L).firstNotNullOfOrNull { d ->
            val day = today.plusDays(d)
            repo.resolved(day).firstOrNull { it.open && it.cat != Category.COURS && (d > 0 || it.startMin > now) }?.let { day to it }
        }
        val intent = PendingIntent.getBroadcast(
            context, 3,
            Intent(context, ReminderReceiver::class.java).putExtra("minute", next?.second?.startMin ?: -1).putExtra("day", next?.first?.toEpochDay() ?: -1L),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (next == null) { am.cancel(intent); return }
        val at = next.first.atStartOfDay(ZoneId.systemDefault()).plusMinutes(next.second.startMin.toLong()).toInstant().toEpochMilli()
        if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
    }
}
