package app.nival

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import app.nival.engine.Cadence
import app.nival.ui.App
import app.nival.ui.Model
import app.nival.ui.Sheet
import app.nival.ui.kit.Art

class MainActivity : ComponentActivity() {
    private val model: Model by viewModels()
    private var answer: ((Map<String, Boolean>) -> Unit)? = null
    private val launcher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r -> answer?.invoke(r); answer = null }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT), SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT))
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        splash.setKeepOnScreenCondition { model.prefs.value == null || !model.data.value.loaded }
        if (savedInstanceState == null) route(intent)
        val still = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        setContent { App(model, still, ::ask) }
        if (!model.heavy) watch()
    }

    /** En qualité automatique, un téléphone qui peine passe au verre allégé au lieu de saccader. */
    private fun watch() {
        val pace = Cadence()
        window.addOnFrameMetricsAvailableListener(object : Window.OnFrameMetricsAvailableListener {
            override fun onFrameMetricsAvailable(w: Window, f: FrameMetrics, dropped: Int) {
                if (f.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) return
                if (pace.frame(f.getMetric(FrameMetrics.TOTAL_DURATION) / 1e6)) { model.heavy = true; w.removeOnFrameMetricsAvailableListener(this) }
            }
        }, Handler(Looper.getMainLooper()))
    }

    /** Demande une autorisation au moment où elle sert, et rend la réponse à celui qui l'a demandée. */
    private fun ask(wanted: List<String>, then: (Map<String, Boolean>) -> Unit) {
        val missing = wanted.filter { it != Manifest.permission.POST_NOTIFICATIONS || Build.VERSION.SDK_INT >= 33 }
            .filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) then(wanted.associateWith { true }) else { answer = { got -> then(wanted.associateWith { it !in missing || got[it] == true }) }; launcher.launch(missing.toTypedArray()) }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); route(intent) }

    private fun route(i: Intent?) {
        if (i?.action == "android.intent.action.VIEW_PERMISSION_USAGE" || i?.action == "androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE") model.open(Sheet.Privacy)
        when (i?.getStringExtra("ouvrir")) {
            "jour" -> model.tab = 0
            "sport" -> model.tab = 1
            "sommeil" -> model.tab = 2
            "eau" -> model.tab = 3
            "bilan" -> model.tab = 4
            "minuteur" -> { model.tab = 1; model.open(Sheet.Timer) }
            "seance" -> if (model.engine.live.value != null) { if (model.engine.live.value?.kind == app.nival.data.SportKind.STRENGTH) model.tab = 1 else model.immersed = true } else if (model.engine.timer.value != null) model.open(Sheet.Timer)
            "lancer" -> model.launchFromWidget = true
        }
    }

    override fun onStart() { super.onStart(); visible = true; model.checkDay() }
    override fun onStop() { super.onStop(); visible = false }

    @Deprecated("Rappel mémoire du système")
    override fun onTrimMemory(level: Int) { super.onTrimMemory(level); if (level >= TRIM_MEMORY_BACKGROUND) Art.trim() }

    companion object {
        /** L'interface est à l'écran : inutile de doubler une fin de repos par une notification. */
        @Volatile var visible = false

        fun open(c: Context, what: String): Intent = Intent(c, MainActivity::class.java).putExtra("ouvrir", what).setAction("app.nival.$what").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        fun intent(c: Context, what: String): PendingIntent = PendingIntent.getActivity(c, what.hashCode(), open(c, what), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
}
