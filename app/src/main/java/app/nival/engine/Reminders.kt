package app.nival.engine

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.nival.MainActivity
import app.nival.Nival
import app.nival.R
import app.nival.data.Reminder
import app.nival.data.ms
import kotlinx.coroutines.launch
import java.time.LocalDateTime

object Reminders {
    fun next(r: Reminder, from: LocalDateTime = LocalDateTime.now()): LocalDateTime? {
        if (r.days == 0) return null
        for (i in 0..7L) {
            val d = from.toLocalDate().plusDays(i)
            if (r.days shr (d.dayOfWeek.value - 1) and 1 == 0) continue
            val at = d.atTime(r.minute / 60, r.minute % 60)
            if (at > from) return at
        }
        return null
    }

    private fun pi(c: Context, id: String) = PendingIntent.getBroadcast(c, id.hashCode(), Intent(c, ReminderReceiver::class.java).setAction("rappel").putExtra("id", id), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /** Fenêtre de dix minutes : Android regroupe les réveils et la batterie est ménagée. */
    fun plan(c: Context, all: List<Reminder>) {
        val m = c.getSystemService(AlarmManager::class.java)
        all.forEach { r ->
            m.cancel(pi(c, r.id))
            if (r.enabled) next(r)?.let { m.setWindow(AlarmManager.RTC_WAKEUP, it.ms(), 600_000L, pi(c, r.id)) }
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as Nival
        val pending = goAsync()
        app.scope.launch {
            try {
                val all = app.repo.dao.remindersNow()
                if (intent.action == "rappel") all.firstOrNull { it.id == intent.getStringExtra("id") && it.enabled }?.let { r ->
                    val last = app.repo.dao.lastWater()
                    // Rappel d'eau : inutile si un verre vient d'être noté.
                    val quiet = r.quietHours > 0 && last != null && System.currentTimeMillis() - last < r.quietHours * 3_600_000L
                    if (!quiet) show(context, r)
                } else app.engine.sync()
                Reminders.plan(context, all)
            } finally { pending.finish() }
        }
    }

    private fun show(c: Context, r: Reminder) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val (tab, text) = when {
            r.id.startsWith("eau") -> "eau" to "Si tu as soif, c'est le moment. Note-le en un geste."
            r.id == "coucher" -> "sommeil" to "Lumière douce, écran de côté : la récupération commence."
            else -> "jour" to "Quand tu te sens prêt. Une douleur ou une grosse fatigue ? Repose-toi."
        }
        c.getSystemService(NotificationManager::class.java).notify(r.id.hashCode(), NotificationCompat.Builder(c, Channels.REMIND).setSmallIcon(R.drawable.ic_stat)
            .setColor(0xFF810E32.toInt()).setContentTitle(r.label).setContentText(text).setAutoCancel(true).setContentIntent(MainActivity.intent(c, tab)).build())
    }
}
