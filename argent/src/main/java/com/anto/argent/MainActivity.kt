package com.anto.argent

import android.annotation.SuppressLint
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import android.widget.FrameLayout
import android.view.ViewGroup
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {
    private lateinit var web: WebView
    private var insetJs = ""
    private var pendingAdd = false
    private var loaded = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }

        web = WebView(this)
        web.setBackgroundColor(if (isDark()) 0xFF000000.toInt() else 0xFFF2F2F7.toInt())
        web.overScrollMode = WebView.OVER_SCROLL_NEVER
        web.isVerticalScrollBarEnabled = false
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            textZoom = 100
            mediaPlaybackRequiresUserGesture = false
            offscreenPreRaster = true
        }
        web.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
        // écran Samsung : on demande la fréquence la plus haute disponible (120 Hz si le téléphone l'a)
        runCatching {
            val disp = if (Build.VERSION.SDK_INT >= 30) display else @Suppress("DEPRECATION") windowManager.defaultDisplay
            val cur = disp!!.mode
            val best = disp.supportedModes.filter { it.physicalWidth == cur.physicalWidth && it.physicalHeight == cur.physicalHeight }.maxByOrNull { it.refreshRate }
            if (best != null) window.attributes = window.attributes.apply { preferredDisplayModeId = best.modeId }
        }
        web.addJavascriptInterface(Bridge(), "Native")
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                if (insetJs.isNotEmpty()) view.evaluateJavascript(insetJs, null)
                applyTheme()
                loaded = true
                if (pendingAdd) { pendingAdd = false; view.postDelayed({ Isl.openReq++ }, 350) }
            }
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val u = request.url
                if (u.scheme == "file") return false
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, u)) }
                return true
            }
        }
        web.setOnLongClickListener { true }
        web.isLongClickable = false
        web.isHapticFeedbackEnabled = false
        pendingAdd = intent?.getBooleanExtra("add", false) == true
        widgetPos(intent)
        askGlass()
        val island = ComposeView(this).apply {
            setContent {
                IslandLayer(LocalConfiguration.current.screenWidthDp.dp, onBusy = { busy ->
                    // l'heure et les notifications s'effacent pendant l'animation de l'île
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        if (busy) hide(WindowInsetsCompat.Type.statusBars()) else show(WindowInsetsCompat.Type.statusBars())
                    }
                }) { e, done ->
                    val js = JSONObject().put("type", e.type.toString()).put("amount", e.amount).put("cat", e.cat).put("pro", e.pro).put("dayOff", e.dayOff).put("note", e.note)
                    web.evaluateJavascript("window.nativeAdd?nativeAdd($js):null") { r ->
                        val o = runCatching { JSONObject(r) }.getOrNull()
                        if (o != null) done(Saved(o.optDouble("old").toFloat(), o.optDouble("new").toFloat()))
                    }
                }
            }
        }
        val root = FrameLayout(this)
        root.addView(web, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        root.addView(island, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        setContentView(root)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (Isl.isOpen) { Isl.closeReq++; return }
                web.evaluateJavascript("window.onBack?onBack():false") { r ->
                    if (r != "true") { isEnabled = false; onBackPressedDispatcher.onBackPressed(); isEnabled = true }
                }
            }
        })

        ViewCompat.setOnApplyWindowInsetsListener(web) { v, ins ->
            val d = resources.displayMetrics.density
            val sb = ins.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars()).top
            val nb = ins.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars()).bottom
            val w = if (v.width > 0) v.width else resources.displayMetrics.widthPixels
            var cx = w / 2f
            var cy = sb / 2f
            var cd = 0f
            ins.displayCutout?.boundingRects
                ?.firstOrNull { it.top <= sb + 4 && it.width() < w / 2 }
                ?.let {
                    cx = it.exactCenterX(); cy = it.exactCenterY()
                    cd = minOf(it.width(), it.height()).toFloat()
                }
            Isl.camX = cx / d; Isl.camY = cy / d; Isl.camD = cd / d
            val js = "window.setInsets&&setInsets(${sb / d},${nb / d},${cx / d},${cy / d},${cd / d})"
            // on ne repousse les marges à la page que si elles changent : pas de recalcul pendant une animation
            if (js != insetJs) { insetJs = js; v.post { web.evaluateJavascript(insetJs, null) } }
            ins
        }
        web.loadUrl("file:///android_asset/index.html")
    }

    private fun isDark() = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    private fun applyTheme() {
        val dark = isDark()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
        web.setBackgroundColor(if (dark) 0xFF000000.toInt() else 0xFFF2F2F7.toInt())
        window.decorView.setBackgroundColor(if (dark) 0xFF000000.toInt() else 0xFFF2F2F7.toInt())
        web.evaluateJavascript("window.setTheme&&setTheme($dark)", null)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyTheme()
    }

    // Android donne la position exacte du widget touché : on la garde pour y caler le fond d'écran derrière le verre
    private fun widgetPos(i: Intent?) {
        val wid = i?.getIntExtra("wid", -1) ?: -1
        if (wid < 0 || i?.getBooleanExtra("add", false) == true) return
        if (!Glass.allowed()) { getSharedPreferences("widget", Context.MODE_PRIVATE).edit().putBoolean("glassAsked", false).apply(); askGlass() }
        val sb = i?.sourceBounds ?: return
        Glass.savePos(this, wid, sb)
        CoroutineScope(Dispatchers.Default).launch { updateAllWidgets(applicationContext) }
    }

    private fun anyWidget(): Boolean {
        val m = android.appwidget.AppWidgetManager.getInstance(this)
        return listOf(SoldeWidgetReceiver::class.java, ArgentWidgetReceiver::class.java, DashboardWidgetReceiver::class.java, RingsWidgetReceiver::class.java, MonthWidgetReceiver::class.java, BarsWidgetReceiver::class.java)
            .any { runCatching { m.getAppWidgetIds(android.content.ComponentName(this, it)).isNotEmpty() }.getOrDefault(false) }
    }

    private fun askGlass() {
        val sp = getSharedPreferences("widget", Context.MODE_PRIVATE)
        if (Glass.allowed() || sp.getBoolean("glassAsked", false) || !anyWidget()) return
        sp.edit().putBoolean("glassAsked", true).apply()
        android.app.AlertDialog.Builder(this)
            .setTitle("Widgets en verre réel")
            .setMessage("Pour que tes widgets montrent ton fond d'écran à travers le verre, comme sur iPhone, Android demande l'accès « tous les fichiers ». Argent s'en sert uniquement pour lire ton fond d'écran.\n\nEnsuite, touche chaque widget une fois pour qu'il se cale.")
            .setPositiveButton("Autoriser") { _, _ ->
                runCatching { startActivity(Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName"))) }
                    .onFailure { runCatching { startActivity(Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) } }
            }
            .setNegativeButton("Plus tard", null)
            .show()
    }

    override fun onResume() {
        super.onResume(); web.onResume()
        // accès accordé ou fond d'écran changé : on redessine les widgets
        CoroutineScope(Dispatchers.Default).launch {
            val sp = getSharedPreferences("widget", Context.MODE_PRIVATE)
            val key = "${Glass.allowed()}:" + runCatching { android.app.WallpaperManager.getInstance(applicationContext).getWallpaperId(android.app.WallpaperManager.FLAG_SYSTEM) }.getOrDefault(0)
            if (sp.getString("glassKey", "") != key) { sp.edit().putString("glassKey", key).apply(); updateAllWidgets(applicationContext) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        widgetPos(intent)
        if (intent.getBooleanExtra("add", false)) {
            if (loaded) web.postDelayed({ Isl.openReq++ }, 200) else pendingAdd = true
        }
    }

    override fun onPause() { web.onPause(); super.onPause() }

    private fun vibrator(): Vibrator =
        if (Build.VERSION.SDK_INT >= 31) (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        else @Suppress("DEPRECATION") (getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)

    private fun request(method: String, url: String, body: String): Pair<Boolean, String> {
        var target = url
        var m = method
        var payload: String? = if (method == "POST") body else null
        repeat(6) {
            val c = (URL(target).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15000
                readTimeout = 20000
                requestMethod = m
                setRequestProperty("User-Agent", "ArgentApp/1.0")
                if (payload != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "text/plain;charset=utf-8")
                }
            }
            if (payload != null) c.outputStream.use { it.write(payload!!.toByteArray()) }
            val code = c.responseCode
            if (code in 300..399) {
                val loc = c.getHeaderField("Location") ?: return false to "redirection sans adresse"
                target = URL(URL(target), loc).toString()
                if (code != 307 && code != 308) { m = "GET"; payload = null }
                c.disconnect()
                return@repeat
            }
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val txt = stream?.bufferedReader()?.use(BufferedReader::readText) ?: ""
            c.disconnect()
            return (code in 200..299) to (if (code in 200..299) txt else "HTTP $code")
        }
        return false to "trop de redirections"
    }

    inner class Bridge {
        @JavascriptInterface
        fun buzz(ms: Int) {
            runCatching {
                val v = vibrator()
                v.vibrate(VibrationEffect.createOneShot(ms.coerceIn(1, 80).toLong(), if (ms <= 8) 60 else 140))
            }
        }

        @JavascriptInterface
        fun widget(json: String) {
            getSharedPreferences("widget", Context.MODE_PRIVATE).edit().putString("data", json).apply()
            CoroutineScope(Dispatchers.Default).launch { updateAllWidgets(this@MainActivity) }
        }

        @JavascriptInterface
        fun openIsland() { runOnUiThread { Isl.openReq++ } }

        @JavascriptInterface
        fun islandState(json: String) {
            val o = runCatching { JSONObject(json) }.getOrNull() ?: return
            runOnUiThread { Isl.solde = o.optString("solde"); Isl.prog = o.optDouble("prog", 0.0).toFloat() }
        }

        @JavascriptInterface
        fun copy(text: String) {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Script Suivi Argent", text))
        }

        @JavascriptInterface
        fun open(url: String) {
            runOnUiThread { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
        }

        @JavascriptInterface
        fun request(id: String, method: String, url: String, body: String) {
            thread {
                val (ok, txt) = try { this@MainActivity.request(method, url, body) } catch (e: Exception) { false to (e.message ?: "erreur réseau") }
                runOnUiThread {
                    web.evaluateJavascript("window.__cb(${JSONObject.quote(id)},$ok,${JSONObject.quote(txt)})", null)
                }
            }
        }
    }
}
