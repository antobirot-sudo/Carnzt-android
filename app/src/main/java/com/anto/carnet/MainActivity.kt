package com.anto.carnet

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.anto.carnet.ui.CarnetApp
import com.anto.carnet.ui.Standby
import com.anto.carnet.ui.Ui

class MainActivity : ComponentActivity() {
    private val notif = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    private val calendar = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        Ui.calendarGranted = ok
        Store.refreshWidgets()
        askNotifications()
    }

    private fun askNotifications() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notif.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        fastest()
        Store.ensure(this)
        Timer.load(this)
        Chrono.load(this)
        Ui.calendarGranted = Agenda.granted(this)
        Ui.requestCalendar = { calendar.launch(Manifest.permission.READ_CALENDAR) }
        if (savedInstanceState == null) {
            if (!Ui.calendarGranted) calendar.launch(Manifest.permission.READ_CALENDAR) else askNotifications()
        }
        intentGo(intent)
        setContent {
            val land = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            LaunchedEffect(land) { standbyWindow(land) }
            if (land) Standby() else CarnetApp()
        }
    }

    /** Demande la cadence la plus élevée de l'écran (120 Hz sur l'A36), à définition égale. */
    private fun fastest() {
        val d = (if (Build.VERSION.SDK_INT >= 30) display else @Suppress("DEPRECATION") windowManager.defaultDisplay) ?: return
        val now = d.mode
        val best = d.supportedModes.filter { it.physicalWidth == now.physicalWidth && it.physicalHeight == now.physicalHeight }.maxByOrNull { it.refreshRate } ?: return
        window.attributes = window.attributes.apply { preferredDisplayModeId = best.modeId; preferredRefreshRate = best.refreshRate }
    }

    /** Raccourcis des widgets : « nouvelle tâche », « nouvelle note », note précise… */
    private fun intentGo(i: android.content.Intent?) {
        val w = i?.getStringExtra("go") ?: return
        i.removeExtra("go"); com.anto.carnet.ui.Go.to(w, i.getStringExtra("id") ?: "")
    }

    override fun onNewIntent(intent: android.content.Intent) { super.onNewIntent(intent); intentGo(intent) }

    override fun onStart() { super.onStart(); Overlay.stop(this) }

    override fun onStop() { super.onStop(); if (!isChangingConfigurations) Overlay.leave(this) }

    override fun onResume() {
        MacLink.start(this)
        super.onResume()
        Timer.fg = true
        Ui.calendarGranted = Agenda.granted(this)
    }

    override fun onPause() {
        super.onPause()
        Timer.fg = false
        Store.refreshWidgets()
    }

    private fun standbyWindow(on: Boolean) {
        val c = WindowCompat.getInsetsController(window, window.decorView)
        // l'île se cale sur la caméra : on autorise le dessin autour du trou de la caméra
        if (Build.VERSION.SDK_INT >= 28) window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = if (on) WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
        }
        if (on) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            c.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            c.show(WindowInsetsCompat.Type.systemBars())
            c.isAppearanceLightStatusBars = true
            c.isAppearanceLightNavigationBars = true
        }
    }
}
