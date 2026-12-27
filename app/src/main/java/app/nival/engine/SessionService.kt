package app.nival.engine

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import app.nival.MainActivity
import app.nival.Nival
import app.nival.R
import app.nival.data.F
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

object Channels {
    const val SESSION = "seance"
    const val END = "fin"
    const val REMIND = "rappels"

    fun create(c: Context) {
        val m = c.getSystemService(NotificationManager::class.java)
        m.createNotificationChannels(listOf(
            NotificationChannel(SESSION, "Séance en cours", NotificationManager.IMPORTANCE_LOW).apply { setShowBadge(false) },
            NotificationChannel(END, "Fin de repos et changements de phase", NotificationManager.IMPORTANCE_HIGH).apply { enableVibration(true); vibrationPattern = longArrayOf(0, 180, 110, 180, 110, 420) },
            NotificationChannel(REMIND, "Rappels", NotificationManager.IMPORTANCE_DEFAULT),
        ))
    }
}

/**
 * Tient la séance éveillée quand l'écran est verrouillé : position si le GPS est autorisé, changements de phase du
 * fractionné et fin de repos. Le temps lui-même ne dépend pas de ce service.
 */
class SessionService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val engine get() = (application as Nival).engine
    private var gpsOn = false
    private var last: Location? = null
    private var lastSegment = -1
    private var wake: PowerManager.WakeLock? = null
    private var watch: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wake = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "nival:temps").apply { setReferenceCounted(false) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            "pause" -> engine.pause()
            "resume" -> engine.resume()
        }
        val live = engine.live.value
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val type = when {
            Build.VERSION.SDK_INT < 29 -> 0
            live?.gps == true && fine -> ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            Build.VERSION.SDK_INT >= 34 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            else -> 0
        }
        runCatching { ServiceCompat.startForeground(this, 1, notification(), type) }
        if (live == null && engine.timer.value == null) { stopSelf(); return START_NOT_STICKY }
        gps(live != null && live.gps && live.ticker.running && fine)
        if (watch == null) watch = scope.launch {
            combine(engine.live, engine.timer) { l, t -> l to t }.collectLatest { (l, t) ->
                if (l == null && t == null) { stopSelf(); return@collectLatest }
                getSystemService(NotificationManager::class.java).notify(1, notification())
                watchTimes(l, t)
            }
        }
        return START_STICKY
    }

    /** Dort jusqu'au prochain événement utile, puis le signale. Aucun réveil par seconde. */
    private suspend fun watchTimes(l: Live?, t: Countdown?) {
        val rest = t?.takeIf { it.ticker.running }
        val plan = l?.intervals?.takeIf { l.ticker.running }
        if (rest == null && plan == null) { wake?.let { if (it.isHeld) it.release() }; return }
        wake?.acquire(4 * 3_600_000L)
        try {
            while (true) {
                val n = engine.now()
                val left = rest?.left(n)
                if (left != null && left <= 0) { TimerReceiver.ring(this, engine); return }
                val at = l?.ticker?.at(n) ?: 0
                val phase = plan?.at(at)
                val toPhase = phase?.takeIf { it.kind != PhaseKind.OVER }?.let { it.startMs + it.lengthMs - at }
                val wait = listOfNotNull(left, toPhase).minOrNull() ?: return
                delay(wait.coerceAtLeast(1) + 5)
                if (toPhase != null && toPhase <= wait) {
                    val next = plan.at(l!!.ticker.at(engine.now()))
                    (application as Nival).haptics.phase(next.kind == PhaseKind.WORK)
                    alert(this, if (next.kind == PhaseKind.OVER) "Fractionné terminé" else next.kind.label + if (next.round > 0) " · ${next.round} sur ${plan.rounds}" else "", F.chrono(next.lengthMs).takeIf { next.lengthMs > 0 } ?: "Bien joué, reviens au calme.")
                    getSystemService(NotificationManager::class.java).notify(1, notification())
                }
            }
        } finally { wake?.let { if (it.isHeld) it.release() } }
    }

    private fun notification(): Notification {
        val l = engine.live.value; val t = engine.timer.value; val n = engine.now()
        val b = NotificationCompat.Builder(this, Channels.SESSION).setSmallIcon(R.drawable.ic_stat).setColor(0xFF810E32.toInt())
            .setOngoing(true).setOnlyAlertOnce(true).setCategory(NotificationCompat.CATEGORY_WORKOUT).setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE).setContentIntent(MainActivity.intent(this, "seance"))
        if (t != null) {
            b.setContentTitle(if (t.rest) "Repos" else "Minuteur")
            if (t.ticker.running) b.setUsesChronometer(true).setChronometerCountDown(true).setWhen(System.currentTimeMillis() + t.left(n)) else b.setContentText("En pause · " + F.chrono(t.left(n)))
        } else if (l != null) {
            val phase = l.intervals?.at(l.ticker.at(n))
            b.setContentTitle(l.sportName + " · " + (phase?.kind?.label ?: l.type))
            if (l.ticker.running) b.setUsesChronometer(true).setWhen(System.currentTimeMillis() - l.ticker.at(n)) else b.setContentText("En pause · " + F.chrono(l.ticker.at(n))).setShowWhen(false)
            val action = if (l.ticker.running) "pause" else "resume"
            b.addAction(0, if (l.ticker.running) "Pause" else "Reprendre", PendingIntent.getService(this, 3, Intent(this, SessionService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        } else b.setContentTitle("NIVAL")
        return b.build()
    }

    private val listener = object : LocationListener {
        override fun onLocationChanged(p: Location) {
            val l = engine.live.value ?: return
            if (!l.ticker.running || p.accuracy > 25f) return
            if (l.segment != lastSegment) { last = null; lastSegment = l.segment }
            val before = last
            val alt = if (p.hasAltitude()) p.altitude else null
            if (before == null) { last = p; engine.point(p.latitude, p.longitude, alt, p.accuracy); return }
            val d = before.distanceTo(p); val dt = (p.elapsedRealtimeNanos - before.elapsedRealtimeNanos) / 1e9
            // Immobile, le signal tremble : on attend un déplacement supérieur à son incertitude.
            if (d < maxOf(4f, p.accuracy * 0.35f) || dt <= 0) return
            if (d / dt > 40) { last = p; return }
            val climb = if (alt != null && before.hasAltitude()) (alt - before.altitude).takeIf { it > 1.5 } ?: 0.0 else 0.0
            engine.move(d.toDouble(), climb, alt); engine.point(p.latitude, p.longitude, alt, p.accuracy); last = p
        }
        @Deprecated("Requis avant Android 11") override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    @SuppressLint("MissingPermission")
    private fun gps(on: Boolean) {
        if (on == gpsOn) return
        val m = getSystemService(LocationManager::class.java)
        if (on) runCatching {
            val p = if (Build.VERSION.SDK_INT >= 31 && m.hasProvider(LocationManager.FUSED_PROVIDER)) LocationManager.FUSED_PROVIDER else LocationManager.GPS_PROVIDER
            m.requestLocationUpdates(p, 1000L, 2f, listener, Looper.getMainLooper()); gpsOn = true
        } else { m.removeUpdates(listener); last = null; gpsOn = false }
    }

    override fun onDestroy() {
        gps(false); wake?.let { if (it.isHeld) it.release() }; scope.cancel(); super.onDestroy()
    }

    companion object {
        fun alert(c: Context, title: String, text: String) {
            if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
            c.getSystemService(NotificationManager::class.java).notify(2, NotificationCompat.Builder(c, Channels.END).setSmallIcon(R.drawable.ic_stat).setColor(0xFF810E32.toInt())
                .setContentTitle(title).setContentText(text).setAutoCancel(true).setTimeoutAfter(20_000).setCategory(NotificationCompat.CATEGORY_ALARM)
                .setContentIntent(MainActivity.intent(c, "seance")).build())
        }
    }
}

/** Fin d'un repos, réveillée par l'alarme exacte même si le service a été coupé. */
class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = ring(context, (context.applicationContext as Nival).engine)

    companion object {
        @Synchronized
        fun ring(c: Context, engine: Engine) {
            val t = engine.timer.value ?: return
            if (!t.ticker.running || !t.done(engine.now())) return
            engine.stopTimer()
            (c.applicationContext as Nival).haptics.restOver()
            val l = engine.live.value
            if (!MainActivity.visible) SessionService.alert(c, if (t.rest) "Repos terminé" else "Temps écoulé", if (l != null && t.rest) "Série suivante quand tu es prêt." else "Le minuteur est arrivé à zéro.")
        }
    }
}
