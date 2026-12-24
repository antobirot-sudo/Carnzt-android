package app.lockin.timer

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import app.lockin.MainActivity
import app.lockin.R
import app.lockin.data.Block
import app.lockin.data.clock
import app.lockin.data.minutes

object Notifications {
    private const val TIMER = "timer"
    private const val DONE = "done"
    private const val REMIND = "remind"
    private const val ID_TIMER = 10
    private const val ID_DONE = 11
    private const val ID_REMIND = 12

    fun createChannels(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(TIMER, "Séance en cours", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) },
                NotificationChannel(DONE, "Fin de séance", NotificationManager.IMPORTANCE_HIGH).apply {
                    enableVibration(true); vibrationPattern = longArrayOf(0, 60, 90, 60, 90, 220)
                },
                NotificationChannel(REMIND, "Rappels du planning", NotificationManager.IMPORTANCE_DEFAULT),
            ),
        )
    }

    fun allowed(c: Context) =
        ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun open(c: Context, target: String, code: Int) = PendingIntent.getActivity(
        c, code, Intent(c, MainActivity::class.java).putExtra("open", target).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun action(c: Context, name: String, code: Int) = PendingIntent.getBroadcast(
        c, code, Intent(c, TimerReceiver::class.java).setAction(name),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun base(c: Context, channel: String) = NotificationCompat.Builder(c, channel)
        .setSmallIcon(R.drawable.ic_stat).setColor(0xFFE3AE92.toInt())

    private fun post(c: Context, id: Int, n: Notification) {
        if (allowed(c)) c.getSystemService(NotificationManager::class.java).notify(id, n)
    }

    fun showTimer(c: Context, s: TimerState, now: Instant) {
        val running = s.phase == Phase.RUNNING
        val b = base(c, TIMER)
            .setContentTitle(s.label)
            .setOngoing(true).setOnlyAlertOnce(true).setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open(c, "timer", 20))
        if (running) {
            b.setShowWhen(true).setUsesChronometer(true)
            if (s.chrono) b.setWhen(now.wall - s.elapsedMs(now)).setContentText("Chronomètre")
            else b.setWhen(now.wall + s.remainingMs(now)).setChronometerCountDown(true)
                .setContentText("Séance de ${(s.totalMs / 60_000).toInt().minutes()}")
        } else {
            val ms = if (s.chrono) s.elapsedMs(now) else s.remainingMs(now)
            b.setShowWhen(false).setContentText("En pause · %02d:%02d".format(ms / 60_000, ms / 1000 % 60))
        }
        b.addAction(0, if (running) "Pause" else "Reprendre", action(c, TimerReceiver.TOGGLE, 21))
        if (!s.chrono) b.addAction(0, "+ 5 min", action(c, TimerReceiver.ADD, 22))
        post(c, ID_TIMER, b.build())
    }

    fun showDone(c: Context, s: TimerState) = post(
        c, ID_DONE,
        base(c, DONE).setContentTitle("Séance terminée").setContentText("${s.label} : valider, prolonger ou garder un souvenir.")
            .setCategory(NotificationCompat.CATEGORY_ALARM).setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true).setContentIntent(open(c, "timer", 23)).build(),
    )

    fun showReminder(c: Context, b: Block, minutes: Int) = post(
        c, ID_REMIND,
        base(c, REMIND).setContentTitle(b.title)
            .setContentText(
                if (b.cat.work) "${b.startMin.clock()} · ${minutes.minutes()} suffisent pour commencer."
                else "${b.startMin.clock()} · c'est le moment.",
            )
            .setAutoCancel(true).setContentIntent(open(c, "day", 24)).build(),
    )

    fun clearTimer(c: Context) = c.getSystemService(NotificationManager::class.java).cancel(ID_TIMER)
    fun clearDone(c: Context) = c.getSystemService(NotificationManager::class.java).cancel(ID_DONE)
}
