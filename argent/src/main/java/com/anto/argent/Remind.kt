package com.anto.argent

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import org.json.JSONArray

/** Rappels d'échéance : la page envoie la liste, Android la garde et prévient même appli fermée. */
object Remind {
    private const val CH = "echeances"
    private fun pi(c: Context, i: Int, t: String, s: String) = PendingIntent.getBroadcast(
        c, 900 + i, Intent(c, RemindReceiver::class.java).setAction("nox.remind").putExtra("i", i).putExtra("t", t).putExtra("s", s),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun set(c: Context, json: String) {
        c.getSharedPreferences("remind", Context.MODE_PRIVATE).edit().putString("l", json).apply()
        schedule(c)
    }

    fun schedule(c: Context) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        for (i in 0 until 24) am.cancel(pi(c, i, "", ""))
        val a = runCatching { JSONArray(c.getSharedPreferences("remind", Context.MODE_PRIVATE).getString("l", "[]")) }.getOrDefault(JSONArray())
        for (i in 0 until minOf(a.length(), 24)) {
            val o = a.optJSONObject(i) ?: continue
            val at = o.optLong("at")
            // pas d'alarme exacte : quelques minutes d'écart suffisent, et aucune autorisation spéciale n'est demandée
            if (at > System.currentTimeMillis()) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi(c, i, o.optString("t"), o.optString("s")))
        }
    }

    fun show(c: Context, i: Int, t: String, s: String) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CH, "Échéances", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(c, 7, Intent(c, MainActivity::class.java).setAction("nox.go.subs").putExtra("go", "subs").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        runCatching {
            nm.notify(900 + i, NotificationCompat.Builder(c, CH).setSmallIcon(R.drawable.ic_nox_small).setColor(0xFF608BAD.toInt()).setContentTitle(t).setContentText(s).setContentIntent(open).setAutoCancel(true).build())
        }
    }
}

class RemindReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == "nox.remind") Remind.show(c, i.getIntExtra("i", 0), i.getStringExtra("t") ?: "Échéance demain", i.getStringExtra("s") ?: "")
        else if (i.action == Intent.ACTION_BOOT_COMPLETED || i.action == Intent.ACTION_MY_PACKAGE_REPLACED) Remind.schedule(c)
    }
}
