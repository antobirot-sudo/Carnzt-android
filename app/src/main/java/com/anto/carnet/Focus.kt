package com.anto.carnet

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

object FocusAlarm {
    private fun pi(c: Context) = PendingIntent.getBroadcast(c, 7, Intent(c, FocusReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    fun schedule(c: Context, at: Long) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi(c))
    }
    fun cancel(c: Context) { (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pi(c)) }
}

class FocusReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Store.ensure(context)
        val f = Store.state.focus
        val t = f?.let { fo -> Store.state.tasks.firstOrNull { it.id == fo.id } }
        Store.update { it.copy(focus = null) }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("focus", "Focus", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, "focus").setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("Session Focus terminée")
            .setContentText(t?.let { "« ${it.t} » : tu la coches ?" } ?: "Bien joué.")
            .setContentIntent(open).setAutoCancel(true).build()
        try { NotificationManagerCompat.from(context).notify(42, n) } catch (_: SecurityException) {}
    }
}
