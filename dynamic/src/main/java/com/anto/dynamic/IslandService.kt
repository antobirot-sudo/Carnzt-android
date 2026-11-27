package com.anto.dynamic

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.CalendarContract
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

private class OverlayOwner : SavedStateRegistryOwner {
    private val reg = LifecycleRegistry(this)
    private val ctrl = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = reg
    override val savedStateRegistry: SavedStateRegistry get() = ctrl.savedStateRegistry
    fun start() { ctrl.performRestore(null); reg.handleLifecycleEvent(Lifecycle.Event.ON_CREATE); reg.handleLifecycleEvent(Lifecycle.Event.ON_START); reg.handleLifecycleEvent(Lifecycle.Event.ON_RESUME) }
    fun stop() { reg.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY) }
}

class IslandService : AccessibilityService() {
    companion object { var instance: IslandService? = null }

    private lateinit var wm: WindowManager
    private var view: ComposeView? = null
    private var lp: WindowManager.LayoutParams? = null
    private val owner = OverlayOwner()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val main = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Isl.load(this)
        Isl.serviceOn = true
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        owner.start()
        addOverlay()
        Isl.onSettingsChanged = { main.post { place() } }
        registerBattery()
        initMedia()
        scope.launch { while (isActive) { pollCalendar(); Isl.tick = System.currentTimeMillis(); delay(30_000) } }
        scope.launch { while (isActive) { delay(20_000); if (!Isl.mediaAccess) initMedia() } }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        Isl.hidden = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        view?.visibility = if (Isl.hidden) View.GONE else View.VISIBLE
        place()
    }

    override fun onDestroy() {
        instance = null
        Isl.serviceOn = false
        try { unregisterReceiver(battery) } catch (_: Exception) {}
        try { msm?.removeOnActiveSessionsChangedListener(sessions) } catch (_: Exception) {}
        callbacks.forEach { (c, cb) -> try { c.unregisterCallback(cb) } catch (_: Exception) {} }
        view?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        owner.stop()
        scope.cancel()
        super.onDestroy()
    }

    /* ---------------- fenêtre ---------------- */

    @SuppressLint("ClickableViewAccessibility")
    private fun addOverlay() {
        val v = ComposeView(this)
        v.setViewTreeLifecycleOwner(owner)
        v.setViewTreeSavedStateRegistryOwner(owner)
        v.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        v.setContent { Island(onTap = ::tap, onLong = ::longPress) }
        v.setOnTouchListener { _, e -> if (e.action == MotionEvent.ACTION_OUTSIDE && Isl.expanded) Isl.expanded = false; false }
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        )
        p.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        if (Build.VERSION.SDK_INT >= 28) p.layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30) WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        lp = p
        view = v
        place(add = true)
    }

    /** Centre l’île sur la caméra (découpe d’écran) + réglages de l’utilisateur. */
    private fun place(add: Boolean = false) {
        val p = lp ?: return; val v = view ?: return
        val d = resources.displayMetrics.density
        var camX = resources.displayMetrics.widthPixels / 2f
        var camY = 14f * d
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                val m = wm.currentWindowMetrics
                camX = m.bounds.width() / 2f
                val r = m.windowInsets.displayCutout?.boundingRectTop
                if (r != null && !r.isEmpty) { camX = r.exactCenterX(); camY = r.exactCenterY() }
            }
        } catch (_: Exception) {}
        val screenW = if (Build.VERSION.SDK_INT >= 30) wm.currentWindowMetrics.bounds.width() else resources.displayMetrics.widthPixels
        p.x = (camX - screenW / 2f + Isl.offX * d).toInt()
        p.y = (camY - Isl.idleH * d / 2f + Isl.offY * d).toInt().coerceAtLeast(0)
        try { if (add) wm.addView(v, p) else wm.updateViewLayout(v, p) } catch (_: Exception) {}
    }

    private fun buzz(ms: Long = 12) {
        try {
            val vib = getSystemService(VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= 26) vib.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (_: Exception) {}
    }

    private fun tap() {
        val t = Isl.toast
        if (t != null) { try { t.intent?.send() } catch (_: Exception) {}; Isl.toast = null; return }
        Isl.expanded = !Isl.expanded
        buzz(10)
    }

    private fun longPress() {
        buzz(25)
        Isl.expanded = false
        val pkg = Isl.media?.pkg
        try {
            val act = Isl.controller?.sessionActivity
            if (act != null && Isl.showMedia && Isl.media != null) { act.send(); return }
            val launch = if (pkg != null) packageManager.getLaunchIntentForPackage(pkg) else null
            startActivity((launch ?: Intent(this, MainActivity::class.java)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {}
    }

    /* ---------------- notifications (appelé par NotifService) ---------------- */

    fun showToast(t: ToastInfo) { main.post { Isl.toast = t; buzz(15) } }

    /* ---------------- batterie ---------------- */

    private val battery = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    val lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1); val sc = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                    if (lvl >= 0) Isl.battery = (lvl * 100 / sc.coerceAtLeast(1))
                    val st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    Isl.charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
                }
                Intent.ACTION_POWER_CONNECTED -> if (Isl.showCharge) main.postDelayed({ Isl.toast = ToastInfo(ToastInfo.Kind.CHARGE, "En charge", "", null, Color(0xFF30D158), null); buzz(20) }, 400)
            }
        }
    }

    private fun registerBattery() {
        val f = IntentFilter().apply { addAction(Intent.ACTION_BATTERY_CHANGED); addAction(Intent.ACTION_POWER_CONNECTED) }
        ContextCompat.registerReceiver(this, battery, f, ContextCompat.RECEIVER_EXPORTED)
    }

    /* ---------------- musique ---------------- */

    private var msm: MediaSessionManager? = null
    private val callbacks = mutableListOf<Pair<MediaController, MediaController.Callback>>()
    private val sessions = MediaSessionManager.OnActiveSessionsChangedListener { list -> bind(list ?: emptyList()) }

    fun initMedia() {
        try {
            val m = getSystemService(MEDIA_SESSION_SERVICE) as MediaSessionManager
            val cn = ComponentName(this, NotifService::class.java)
            if (msm == null) { m.addOnActiveSessionsChangedListener(sessions, cn); msm = m }
            bind(m.getActiveSessions(cn))
            Isl.mediaAccess = true
        } catch (e: SecurityException) { Isl.mediaAccess = false } catch (_: Exception) {}
    }

    private fun bind(list: List<MediaController>) {
        callbacks.forEach { (c, cb) -> try { c.unregisterCallback(cb) } catch (_: Exception) {} }
        callbacks.clear()
        list.forEach { c ->
            val cb = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) = refreshMedia(list)
                override fun onMetadataChanged(metadata: MediaMetadata?) = refreshMedia(list)
                override fun onSessionDestroyed() = refreshMedia(list)
            }
            try { c.registerCallback(cb, main); callbacks += c to cb } catch (_: Exception) {}
        }
        refreshMedia(list)
    }

    private fun refreshMedia(list: List<MediaController>) {
        val playing = list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        val c = playing ?: list.firstOrNull { it.metadata != null && it.playbackState?.state == PlaybackState.STATE_PAUSED }
        Isl.controller = c
        if (c == null || c.metadata == null) { Isl.media = null; return }
        val md = c.metadata!!
        val art: Bitmap? = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART) ?: md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val small = art?.let { try { Bitmap.createScaledBitmap(it, 160, 160 * it.height / it.width.coerceAtLeast(1), true) } catch (e: Exception) { it } }
        Isl.media = MediaInfo(
            md.getString(MediaMetadata.METADATA_KEY_TITLE) ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: "",
            md.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: "",
            small, c.playbackState?.state == PlaybackState.STATE_PLAYING, c.packageName
        )
    }

    /* ---------------- agenda ---------------- */

    private suspend fun pollCalendar() {
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) { Isl.nextEvent = null; Isl.soonEvent = null; return }
        val evs = withContext(Dispatchers.IO) {
            val out = mutableListOf<EvInfo>()
            val now = System.currentTimeMillis()
            val start = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also { android.content.ContentUris.appendId(it, start); android.content.ContentUris.appendId(it, now + 3 * 86_400_000L) }.build()
            try {
                contentResolver.query(uri, arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.STATUS), null, null, CalendarContract.Instances.BEGIN + " ASC")?.use { c ->
                    while (c.moveToNext()) {
                        if (c.getInt(4) == CalendarContract.Instances.STATUS_CANCELED) continue
                        val all = c.getInt(3) == 1; val z = if (all) ZoneOffset.UTC else ZoneId.systemDefault()
                        val s = LocalDateTime.ofInstant(Instant.ofEpochMilli(c.getLong(1)), z); val e = LocalDateTime.ofInstant(Instant.ofEpochMilli(c.getLong(2)), z)
                        if (e.isBefore(LocalDateTime.now())) continue
                        out += EvInfo(c.getString(0) ?: "Sans titre", s, e, all)
                    }
                }
            } catch (_: Exception) {}
            out.sortedBy { it.start }
        }
        Isl.nextEvent = evs.firstOrNull()
        val now = LocalDateTime.now()
        Isl.soonEvent = evs.firstOrNull { !it.allDay && it.start.isBefore(now.plusMinutes(15)) && it.start.isAfter(now.minusMinutes(10)) }
    }
}
