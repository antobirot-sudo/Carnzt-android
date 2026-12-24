package app.lockin

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.mutableStateOf
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import app.lockin.ui.AppVm
import app.lockin.ui.Root
import app.lockin.widget.TimerWidget

class MainActivity : ComponentActivity() {
    private val vm: AppVm by viewModels()
    private val target = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { vm.ui.value == null }
        val dark = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(dark, dark)
        useBestRefreshRate()
        if (savedInstanceState == null) target.value = intent.getStringExtra("open")
        setContent { Root(vm, target.value) { target.value = null } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        target.value = intent.getStringExtra("open")
    }

    /** En quittant l'app, le widget reprend l'activité du moment. */
    override fun onStop() { super.onStop(); TimerWidget.refresh(application as LockIn) }

    /** Demande le mode le plus fluide proposé par l'écran, à définition égale (120 Hz sur le Galaxy A36). */
    private fun useBestRefreshRate() {
        val screen = display ?: return
        val now = screen.mode
        val best = screen.supportedModes
            .filter { it.physicalWidth == now.physicalWidth && it.physicalHeight == now.physicalHeight }
            .maxByOrNull { it.refreshRate } ?: return
        window.attributes = window.attributes.apply { preferredDisplayModeId = best.modeId }
    }
}
