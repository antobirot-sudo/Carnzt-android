package com.anto.mur

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private class OverlayOwner : SavedStateRegistryOwner {
    private val reg = LifecycleRegistry(this)
    private val ctrl = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = reg
    override val savedStateRegistry: SavedStateRegistry get() = ctrl.savedStateRegistry
    fun start() { ctrl.performRestore(null); reg.handleLifecycleEvent(Lifecycle.Event.ON_CREATE); reg.handleLifecycleEvent(Lifecycle.Event.ON_START); reg.handleLifecycleEvent(Lifecycle.Event.ON_RESUME) }
    fun stop() { reg.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY) }
}

class MurService : AccessibilityService() {
    companion object { var instance: MurService? = null }

    private lateinit var wm: WindowManager
    private var view: ComposeView? = null
    private var owner: OverlayOwner? = null
    private var current: String = ""
    private var showingFor: BlockApp? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var recheck: Job? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        Mur.load(this)
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        if (e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = e.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui" || pkg.contains("inputmethod") || pkg.contains("honeyboard") || pkg.contains("keyboard")) return
        current = pkg
        val app = Mur.appFor(pkg)
        if (app != null && app.id in Mur.blocked && Mur.activeNow() && !Mur.allowed(app.id)) {
            if (showingFor?.id != app.id) show(app)
        } else if (showingFor != null && app == null) hide()
    }

    fun showTest() { show(Mur.APPS.first(), test = true) }

    private fun show(app: BlockApp, test: Boolean = false) {
        hide()
        Mur.load(this)
        val minutes = Mur.minutesToday(this)
        val o = OverlayOwner().also { it.start() }
        owner = o
        val cv = ComposeView(this).apply {
            setViewTreeLifecycleOwner(o)
            setViewTreeSavedStateRegistryOwner(o)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                Wall(app.label, minutes,
                    onBack = { goHome() },
                    onOpen = {
                        if (!test) Mur.allow(app.id, 10)
                        hide()
                        if (!test) scheduleRecheck(app)
                    },
                    buzz = { buzz() })
            }
            isFocusableInTouchMode = true
            setOnKeyListener { _, code, ev ->
                if (code == KeyEvent.KEYCODE_BACK && ev.action == KeyEvent.ACTION_UP) { goHome(); true } else code == KeyEvent.KEYCODE_BACK
            }
            systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        runCatching { wm.addView(cv, lp); cv.requestFocus() }.onSuccess {
            view = cv; showingFor = app
            Mur.goal = (Mur.goal + 1) % 4; Mur.save(this)
        }.onFailure { o.stop(); owner = null }
    }

    private fun scheduleRecheck(app: BlockApp) {
        recheck?.cancel()
        recheck = scope.launch {
            delay(10 * 60_000L + 500)
            if (current in app.pkgs && Mur.activeNow() && app.id in Mur.blocked) show(app)
        }
    }

    private fun goHome() {
        performGlobalAction(GLOBAL_ACTION_HOME)
        hide()
    }

    fun hide() {
        view?.let { runCatching { wm.removeView(it) } }
        view = null; showingFor = null
        owner?.stop(); owner = null
    }

    private fun buzz() {
        runCatching {
            val v: Vibrator = if (Build.VERSION.SDK_INT >= 31) (getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            else @Suppress("DEPRECATION") (getSystemService(VIBRATOR_SERVICE) as Vibrator)
            v.vibrate(VibrationEffect.createOneShot(40, 180))
        }
    }

    override fun onInterrupt() {}
    override fun onDestroy() { hide(); scope.cancel(); instance = null; super.onDestroy() }
}
