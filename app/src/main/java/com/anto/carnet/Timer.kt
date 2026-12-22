package com.anto.carnet

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import kotlin.math.max

/** Minuteur : un seul à la fois, gardé même si l'appli est fermée, avec une alarme qui sonne à la fin. */
object Timer {
    var total by mutableLongStateOf(0L)
    var endAt by mutableLongStateOf(0L)
    var left by mutableLongStateOf(0L)
    var running by mutableStateOf(false)
    var done by mutableStateOf(false)
    var fg = false
    private var ring: Ringtone? = null

    val active get() = running || left > 0
    fun remaining(now: Long = System.currentTimeMillis()) = if (running) max(0L, endAt - now) else left
    fun progress(now: Long = System.currentTimeMillis()) = if (total <= 0) 0f else (remaining(now).toFloat() / total).coerceIn(0f, 1f)

    private fun prefs(c: Context) = c.getSharedPreferences("timer", Context.MODE_PRIVATE)
    private fun save(c: Context) = prefs(c).edit().putLong("total", total).putLong("end", endAt).putLong("left", left).putBoolean("run", running).apply().also { Live.changed(c) }

    fun load(c: Context) {
        val p = prefs(c); total = p.getLong("total", 0); endAt = p.getLong("end", 0); left = p.getLong("left", 0); running = p.getBoolean("run", false)
        if (running && endAt <= System.currentTimeMillis()) { running = false; left = 0; save(c) }
    }

    fun start(c: Context, ms: Long) { total = ms; endAt = System.currentTimeMillis() + ms; left = 0; running = true; done = false; save(c); schedule(c) }
    fun pause(c: Context) { if (!running) return; left = remaining(); running = false; save(c); cancel(c) }
    fun resume(c: Context) { if (running || left <= 0) return; endAt = System.currentTimeMillis() + left; left = 0; running = true; save(c); schedule(c) }
    fun add(c: Context, ms: Long) { if (running) { endAt += ms; schedule(c) } else left += ms; total += ms; save(c) }
    fun stop(c: Context) { running = false; left = 0; total = 0; done = false; save(c); cancel(c); silence(c) }

    /** Fin du minuteur pendant que l'appli est ouverte : sonnerie + vibration, l'île affiche l'alerte. */
    fun finish(c: Context) {
        if (!running) return
        running = false; left = 0; done = true; save(c); cancel(c)
        NotificationManagerCompat.from(c).cancel(43)
        alert(c)
    }

    fun alert(c: Context) {
        runCatching {
            ring?.stop()
            ring = RingtoneManager.getRingtone(c, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))?.apply {
                audioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                if (Build.VERSION.SDK_INT >= 28) isLooping = true
                play()
            }
        }
        runCatching {
            val v = if (Build.VERSION.SDK_INT >= 31) (c.getSystemService(VibratorManager::class.java)).defaultVibrator else @Suppress("DEPRECATION") c.getSystemService(Vibrator::class.java)
            v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 220, 160, 220, 160, 420), -1))
        }
    }

    fun silence(c: Context) { runCatching { ring?.stop() }; ring = null; done = false; NotificationManagerCompat.from(c).cancel(43) }

    private fun pi(c: Context) = PendingIntent.getBroadcast(c, 9, Intent(c, TimerReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    private fun schedule(c: Context) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        runCatching {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, pi(c))
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, pi(c))
        }
    }
    private fun cancel(c: Context) { (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pi(c)) }

    fun fmt(ms: Long): String {
        val s = (ms + 999) / 1000; val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
    }
}

/** L'alarme du minuteur quand l'appli n'est pas au premier plan : notification qui sonne. */
class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Timer.load(context)
        if (Timer.fg) { Timer.running = true; Timer.finish(context); return }
        context.getSharedPreferences("timer", Context.MODE_PRIVATE).edit().putBoolean("run", false).putLong("left", 0).apply()
        Timer.running = false; Timer.left = 0
        Live.changed(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("timer2", "Minuteur", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
            enableVibration(true)
        })
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, "timer2").setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("Minuteur terminé").setContentText("Ton minuteur est arrivé à zéro.")
            .setCategory(NotificationCompat.CATEGORY_ALARM).setPriority(NotificationCompat.PRIORITY_MAX)
            .setContentIntent(open).setAutoCancel(true).setDefaults(Notification.DEFAULT_ALL).build()
        try { NotificationManagerCompat.from(context).notify(43, n) } catch (_: SecurityException) {}
    }
}

/** Un compteur a changé d'état : les widgets et la capsule flottante suivent. */
object Live {
    fun changed(c: Context) {
        Store.ensure(c); Store.refreshWidgets(); Overlay.changed()
        minute(c)
    }
    private fun pi(c: Context) = PendingIntent.getBroadcast(c, 11, Intent(c, LiveReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    /** L'anneau des widgets se redessine chaque minute, sans jamais réveiller le téléphone. Les chiffres, eux, sont comptés par Android. */
    fun minute(c: Context) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val f = Store.state.focus
        if (Timer.running || (f != null && f.end > System.currentTimeMillis())) runCatching { am.set(AlarmManager.RTC, System.currentTimeMillis() + 60_000, pi(c)) } else am.cancel(pi(c))
    }
}

class LiveReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Store.ensure(context); if (!Timer.active) Timer.load(context); if (!Chrono.active) Chrono.load(context)
        Store.refreshWidgets(); Live.minute(context)
    }
}

/** Chronomètre : compte vers le haut, avec des tours. Gardé même si l'appli est fermée. */
object Chrono {
    var running by mutableStateOf(false)
    var startAt by mutableLongStateOf(0L)
    var acc by mutableLongStateOf(0L)
    var laps by mutableStateOf(listOf<Long>())

    val active get() = running || acc > 0
    fun elapsed(now: Long = System.currentTimeMillis()) = acc + if (running) now - startAt else 0L

    private fun prefs(c: Context) = c.getSharedPreferences("chrono", Context.MODE_PRIVATE)
    private fun save(c: Context) = prefs(c).edit().putBoolean("run", running).putLong("start", startAt).putLong("acc", acc).putString("laps", laps.joinToString(",")).apply().also { Live.changed(c) }
    fun load(c: Context) {
        val p = prefs(c); running = p.getBoolean("run", false); startAt = p.getLong("start", 0); acc = p.getLong("acc", 0)
        laps = p.getString("laps", "")!!.split(",").mapNotNull { it.toLongOrNull() }
    }

    fun start(c: Context) { if (running) return; startAt = System.currentTimeMillis(); running = true; save(c) }
    fun pause(c: Context) { if (!running) return; acc = elapsed(); running = false; save(c) }
    fun reset(c: Context) { running = false; acc = 0; laps = emptyList(); save(c) }
    fun lap(c: Context) { if (running) { laps = laps + elapsed(); save(c) } }

    fun fmt(ms: Long, tenths: Boolean = false): String {
        val s = ms / 1000; val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60; val d = (ms % 1000) / 100
        val base = if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
        return if (tenths && h == 0L) "$base,$d" else base
    }
}
