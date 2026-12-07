package com.anto.carnet

import android.content.Context
import android.graphics.Bitmap
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.ZoneId

/**
 * Lien avec l'appli Mac, sur le même Wi-Fi. Le Mac s'annonce (Bonjour « _carnet._tcp ») ;
 * le téléphone le trouve, lui envoie toutes les 2 s ses tâches, notes, agenda et ce qui tourne
 * (minuteur, chrono, musique), et applique ce que le Mac a modifié. Les messages ne sont jamais envoyés.
 */
object MacLink {
    private const val TYPE = "_carnet._tcp."
    var status by mutableStateOf("off"); private set
    var macName by mutableStateOf(""); private set

    @Volatile private var host: String? = null
    @Volatile private var port = 47800
    private var app: Context? = null
    private var thread: Thread? = null
    private var discovering = false
    private var ackHash = 0
    private var needFull = true
    private var artSent = ""
    private var evAt = 0L
    private var evJson = JSONArray()
    private val main = Handler(Looper.getMainLooper())

    private fun prefs(c: Context) = c.getSharedPreferences("mac", Context.MODE_PRIVATE)
    fun code(c: Context) = prefs(c).getString("code", "") ?: ""
    fun setCode(c: Context, v: String) { prefs(c).edit().putString("code", v.filter { it.isDigit() }).apply(); needFull = true }

    /** Sans risque si répété (service des notifications, ouverture de l'appli). */
    fun start(c: Context) {
        val ac = c.applicationContext
        app = ac
        if (thread?.isAlive == true) return
        Store.ensure(ac)
        runCatching { if (!Timer.active) Timer.load(ac); if (!Chrono.active) Chrono.load(ac) }
        MusicHub.start(ac)
        thread = Thread({ loop() }, "carnet-mac").apply { isDaemon = true; start() }
    }

    private fun loop() {
        var fails = 0
        while (true) {
            val c = app ?: return
            try {
                if (code(c).length < 6) { set("code"); Thread.sleep(4000); continue }
                val h = host
                if (h == null) { set("cherche"); discover(c); Thread.sleep(3000); continue }
                push(c, h, port)
                fails = 0; set("ok"); Thread.sleep(2000)
            } catch (e: SecurityException) {
                set("refuse"); Thread.sleep(8000)
            } catch (e: Exception) {
                fails++; set(if (fails > 2) "cherche" else "ok")
                if (fails >= 3) { host = null; needFull = true }
                Thread.sleep((2000L * fails).coerceAtMost(15000))
            }
        }
    }

    private fun set(s: String) { if (status != s) main.post { status = s } }

    private fun discover(c: Context) {
        if (discovering) return
        val nsd = c.getSystemService(NsdManager::class.java) ?: return
        discovering = true
        lateinit var listener: NsdManager.DiscoveryListener
        listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(t: String) {}
            override fun onStartDiscoveryFailed(t: String, e: Int) { discovering = false }
            override fun onStopDiscoveryFailed(t: String, e: Int) {}
            override fun onDiscoveryStopped(t: String) { discovering = false }
            override fun onServiceLost(s: NsdServiceInfo) {}
            override fun onServiceFound(s: NsdServiceInfo) {
                @Suppress("DEPRECATION")
                nsd.resolveService(s, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(i: NsdServiceInfo, e: Int) {}
                    override fun onServiceResolved(i: NsdServiceInfo) {
                        @Suppress("DEPRECATION") val a = i.host?.hostAddress ?: return
                        host = a; port = i.port; main.post { macName = i.serviceName }
                        runCatching { nsd.stopServiceDiscovery(listener) }
                    }
                })
            }
        }
        runCatching { nsd.discoverServices(TYPE, NsdManager.PROTOCOL_DNS_SD, listener) }.onFailure { discovering = false }
        // on arrête la recherche au bout de 20 s pour ne pas vider la batterie ; la boucle relancera
        main.postDelayed({ if (discovering) runCatching { nsd.stopServiceDiscovery(listener) }; discovering = false }, 20_000)
    }

    private fun push(c: Context, h: String, p: Int) {
        val st = Store.state.toJson()
        val hash = st.hashCode()
        val now = System.currentTimeMillis()
        val o = JSONObject().put("now", now).put("device", Build.MODEL).put("hash", hash)
        if (needFull || hash != ackHash) o.put("state", JSONObject(st))
        o.put("live", live(now))
        if (now - evAt > 60_000) {
            evAt = now
            evJson = JSONArray().apply {
                runCatching {
                    Agenda.upcoming(c, 7).take(25).forEach { e ->
                        put(JSONObject().put("t", e.title).put("s", e.start.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
                            .put("e", e.end.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()).put("ad", e.allDay))
                    }
                }
            }
        }
        o.put("events", evJson)
        val con = (URL("http://$h:$p/sync").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true; connectTimeout = 2500; readTimeout = 4000
            setRequestProperty("Content-Type", "application/json"); setRequestProperty("X-Key", code(c))
        }
        con.outputStream.use { it.write(o.toString().toByteArray()) }
        if (con.responseCode == 401) throw SecurityException("code")
        if (con.responseCode !in 200..299) throw IllegalStateException("http ${con.responseCode}")
        val r = JSONObject(con.inputStream.bufferedReader().readText())
        if (o.has("state")) { ackHash = hash; needFull = false }
        if (r.optBoolean("need")) needFull = true
        r.optString("artKey").takeIf { it.isNotEmpty() }?.let { artSent = it }
        if (r.optBoolean("needArt")) artSent = ""
        r.optString("name").takeIf { it.isNotEmpty() }?.let { n -> main.post { macName = n } }
        val ops = r.optJSONArray("ops") ?: return
        if (ops.length() > 0) main.post { for (i in 0 until ops.length()) runCatching { apply(c, ops.getJSONObject(i)) } }
    }

    private fun live(now: Long): JSONObject {
        val o = JSONObject()
        if (Timer.active) o.put("timer", JSONObject().put("total", Timer.total).put("endAt", Timer.endAt).put("left", Timer.left).put("run", Timer.running).put("done", Timer.done))
        if (Chrono.active) o.put("chrono", JSONObject().put("run", Chrono.running).put("start", Chrono.startAt).put("acc", Chrono.acc))
        MusicHub.track?.let { t ->
            val m = JSONObject().put("key", t.key).put("title", t.title).put("artist", t.artist).put("app", t.app)
                .put("color", String.format("#%06X", 0xFFFFFF and t.color)).put("playing", MusicHub.playing)
                .put("dur", t.duration).put("pos", MusicHub.position()).put("posAt", now)
            if (artSent != t.key) t.art?.let { b ->
                val s = Bitmap.createScaledBitmap(b, 160, 160, true)
                val bo = ByteArrayOutputStream(); s.compress(Bitmap.CompressFormat.JPEG, 82, bo)
                m.put("art", Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP))
            }
            o.put("music", m)
        }
        return o
    }

    private fun one(kind: String, o: JSONObject): AppState? =
        parseState(JSONObject().put("folders", JSONArray()).put("tasks", JSONArray().apply { if (kind == "t") put(o) }).put("notes", JSONArray().apply { if (kind == "n") put(o) }).toString())

    private fun apply(c: Context, op: JSONObject) {
        when (op.optString("op")) {
            "toggle" -> Store.toggle(op.getString("id"))
            "task" -> one("t", op.getJSONObject("task"))?.tasks?.firstOrNull()?.let { Store.upsertTask(it) }
            "deltask" -> Store.deleteTask(op.getString("id"))
            "note" -> one("n", op.getJSONObject("note"))?.notes?.firstOrNull()?.let { Store.upsertNote(it) }
            "delnote" -> Store.deleteNote(op.getString("id"))
            "timer" -> when (op.optString("a")) {
                "start" -> Timer.start(c, op.optLong("ms", 300_000)); "pause" -> Timer.pause(c); "resume" -> Timer.resume(c)
                "stop" -> Timer.stop(c); "add" -> Timer.add(c, op.optLong("ms", 60_000)); "silence" -> Timer.silence(c)
            }
            "chrono" -> when (op.optString("a")) { "start" -> Chrono.start(c); "pause" -> Chrono.pause(c); "reset" -> Chrono.reset(c); "lap" -> Chrono.lap(c) }
            "music" -> when (op.optString("a")) { "toggle" -> MusicHub.toggle(); "next" -> MusicHub.next(); "prev" -> MusicHub.prev() }
        }
    }
}
