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
    private var pending = ""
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
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        // essais automatiques seulement : jamais actif sur un vrai téléphone
        if (Build.HARDWARE == "ranchu") WebView.setWebContentsDebuggingEnabled(true)
        web = WebView(this)
        web.setBackgroundColor(0xFF02060C.toInt())
        web.overScrollMode = WebView.OVER_SCROLL_NEVER
        web.isVerticalScrollBarEnabled = false
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            textZoom = 100
            mediaPlaybackRequiresUserGesture = false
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
                loaded = true
                syncPriv()
                val js = pending; pending = ""
                if (js.isNotEmpty()) view.postDelayed({ view.evaluateJavascript(js, null) }, 260)
            }
            /** Si le moteur d'affichage tombe, on relance l'écran au lieu de laisser Android fermer l'appli. */
            override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
                (view.parent as? ViewGroup)?.removeView(view)
                runCatching { view.destroy() }
                loaded = false
                if (!isFinishing) recreate()
                return true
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
        if (savedInstanceState == null) pending = route(intent)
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
            // le tracé exact de l'objectif quand Android le donne (12+), sinon sa boîte englobante
            fun ok(b: android.graphics.RectF?) = b != null && b.width() > 4 && b.width() < w / 2 && b.top <= sb + 4
            var box: android.graphics.RectF? = null
            if (Build.VERSION.SDK_INT >= 31) runCatching {
                ins.toWindowInsets()?.displayCutout?.cutoutPath?.let { p -> box = android.graphics.RectF().also { b -> p.computeBounds(b, true) } }
            }
            if (!ok(box)) box = ins.displayCutout?.boundingRects?.firstOrNull { it.top <= sb + 4 && it.width() < w / 2 }?.let { android.graphics.RectF(it) }
            val hole = box
            if (hole != null && ok(hole)) {
                cx = hole.centerX(); cd = minOf(hole.width(), hole.height())
                // certains téléphones comptent la bande au-dessus de l'objectif : le cercle est alors collé en bas de la boîte
                cy = if (hole.top <= 1f && hole.height() > hole.width() * 1.08f) hole.bottom - hole.width() / 2 else hole.centerY()
            }
            Isl.bar = sb / d; Isl.camX = cx / d; Isl.camY = cy / d; Isl.camD = cd / d
            val js = "window.setInsets&&setInsets(${sb / d},${nb / d},${cx / d},${cy / d},${cd / d})"
            // on ne repousse les marges à la page que si elles changent : pas de recalcul pendant une animation
            if (js != insetJs) { insetJs = js; v.post { web.evaluateJavascript(insetJs, null) } }
            ins
        }
        web.loadUrl("file:///android_asset/index.html")
    }

    /** Ce que demande un widget ou une notification, traduit pour la page. */
    private fun route(i: Intent?): String {
        val add = i?.getStringExtra("add") ?: ""
        return when {
            add == "d" || add == "g" || add == "i" -> "window.openAdd&&openAdd('$add')"
            i?.getStringExtra("go") == "home" -> "window.goHome&&goHome()"
            i?.getStringExtra("go") == "rings" -> "window.goTo&&goTo('rings')"
            i?.getStringExtra("go") == "subs" -> "window.goTo&&goTo('subs')"
            else -> ""
        }
    }

    /** L'œil du widget a pu changer l'affichage des montants pendant que l'appli dormait. */
    private fun syncPriv() {
        val s = getSharedPreferences("widget", Context.MODE_PRIVATE)
        if (!s.getBoolean("privChanged", false)) return
        s.edit().putBoolean("privChanged", false).apply()
        web.evaluateJavascript("window.widgetPriv&&widgetPriv(${s.getBoolean("priv", false)})", null)
    }

    override fun onResume() {
        super.onResume(); web.onResume(); if (loaded) syncPriv()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val js = route(intent)
        if (js.isNotEmpty()) { if (loaded) web.postDelayed({ web.evaluateJavascript(js, null) }, 120) else pending = js }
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
            getSharedPreferences("widget", Context.MODE_PRIVATE).edit().putString("data", json)
                .putBoolean("priv", runCatching { JSONObject(json).optBoolean("priv") }.getOrDefault(false)).putBoolean("privChanged", false).apply()
            CoroutineScope(Dispatchers.Default).launch { updateAllWidgets(this@MainActivity) }
        }

        /** Icônes de la barre d'état : sombres sur fond clair, claires sinon. */
        @JavascriptInterface
        fun bars(light: Boolean) {
            runOnUiThread { WindowCompat.getInsetsController(window, window.decorView).apply { isAppearanceLightStatusBars = light; isAppearanceLightNavigationBars = light } }
        }

        /** Confirmation dans la capsule autour de la caméra. */
        @JavascriptInterface
        fun pill(json: String) {
            val o = runCatching { JSONObject(json) }.getOrNull() ?: return
            runOnUiThread {
                Isl.pill = Pill(o.optString("type", "d").firstOrNull() ?: 'd', o.optInt("cat"), o.optString("text"), o.optDouble("old", 0.0).toFloat(), o.optDouble("new", 0.0).toFloat(), o.optBoolean("priv"))
                Isl.pillReq++
            }
        }

        @JavascriptInterface
        fun remind(json: String) { runCatching { Remind.set(applicationContext, json) } }

        @JavascriptInterface
        fun askNotif() {
            if (Build.VERSION.SDK_INT >= 33) runOnUiThread { requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 5) }
        }

        /** Propose de poser un widget sur l'écran d'accueil. */
        @JavascriptInterface
        fun pin(which: String) {
            val k = when (which) { "s" -> SoldeWidgetReceiver::class.java; "o" -> ArgentWidgetReceiver::class.java; else -> DashboardWidgetReceiver::class.java }
            runOnUiThread { runCatching { android.appwidget.AppWidgetManager.getInstance(this@MainActivity).requestPinAppWidget(android.content.ComponentName(this@MainActivity, k), null, null) } }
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
