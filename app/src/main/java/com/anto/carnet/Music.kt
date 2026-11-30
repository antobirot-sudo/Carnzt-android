package com.anto.carnet

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AColor
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.graphics.drawable.toBitmap

data class Track(
    val key: String, val title: String, val artist: String, val art: Bitmap?, val color: Int,
    val app: String, val appIcon: Bitmap?, val duration: Long,
)

/**
 * La musique en cours (Spotify, YouTube Music, Deezer, Samsung Music…), lue via l'accès aux notifications
 * déjà donné pour les messages. Rien n'est gardé ni envoyé ailleurs.
 */
object MusicHub {
    var track by mutableStateOf<Track?>(null); private set
    var playing by mutableStateOf(false); private set
    /** Dernier changement de morceau (pour l'aperçu sur l'île). */
    var changedAt by mutableStateOf(0L); private set
    private var pos = 0L; private var posAt = 0L; private var speed = 1f
    private var ctrl: MediaController? = null
    private var msm: MediaSessionManager? = null
    private val main = Handler(Looper.getMainLooper())
    private var app: Context? = null

    private val cb = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = refresh()
        override fun onPlaybackStateChanged(state: PlaybackState?) = refresh()
        override fun onSessionDestroyed() { pick() }
    }
    private val sessions = MediaSessionManager.OnActiveSessionsChangedListener { pick() }

    /** À appeler quand l'accès est donné (service des notifications) ou à l'ouverture du mode veille. Sans risque si répété. */
    fun start(c: Context) {
        val ac = c.applicationContext
        main.post {
            if (msm != null || !NotifHub.enabled(ac)) { if (msm != null) pick(); return@post }
            app = ac
            runCatching {
                val m = ac.getSystemService(MediaSessionManager::class.java)
                m.addOnActiveSessionsChangedListener(sessions, ComponentName(ac, NotifListener::class.java), main)
                msm = m
                pick()
            }
        }
    }

    private fun pick() {
        val c = app ?: return; val m = msm ?: return
        val list = runCatching { m.getActiveSessions(ComponentName(c, NotifListener::class.java)) }.getOrDefault(emptyList())
            .filter { it.packageName != c.packageName && it.metadata != null }
        val best = list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: list.firstOrNull { it.packageName == ctrl?.packageName }
            ?: list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PAUSED }
        if (best?.sessionToken != ctrl?.sessionToken) {
            runCatching { ctrl?.unregisterCallback(cb) }
            ctrl = best
            best?.registerCallback(cb, main)
        }
        refresh()
    }

    private fun refresh() {
        val c = app; val ct = ctrl
        val md = ct?.metadata; val st = ct?.playbackState
        if (c == null || ct == null || md == null || st == null || st.state == PlaybackState.STATE_STOPPED || st.state == PlaybackState.STATE_NONE || st.state == PlaybackState.STATE_ERROR) {
            track = null; playing = false; return
        }
        val title = md.getString(MediaMetadata.METADATA_KEY_TITLE) ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: ""
        val artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: ""
        if (title.isBlank()) { track = null; playing = false; return }
        val key = ct.packageName + "|" + title + "|" + artist
        if (track?.key != key) {
            val raw = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART) ?: md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            val art = raw?.let { runCatching { Bitmap.createScaledBitmap(it, 256, 256, true) }.getOrNull() }
            val pm = c.packageManager
            val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(ct.packageName, 0)).toString() }.getOrDefault("")
            val icon = runCatching { pm.getApplicationIcon(ct.packageName).toBitmap(64, 64) }.getOrNull()
            val wasNone = track == null
            track = Track(key, title, artist, art, art?.let { tone(it) } ?: 0xFFFA2D48.toInt(), label, icon, md.getLong(MediaMetadata.METADATA_KEY_DURATION))
            if (!wasNone || st.state == PlaybackState.STATE_PLAYING) changedAt = System.currentTimeMillis()
        }
        playing = st.state == PlaybackState.STATE_PLAYING || st.state == PlaybackState.STATE_BUFFERING
        pos = st.position; posAt = st.lastPositionUpdateTime; speed = if (st.playbackSpeed > 0f) st.playbackSpeed else 1f
    }

    /** Position actuelle en ms, extrapolée entre deux mises à jour du lecteur. */
    fun position(): Long {
        val d = track?.duration ?: 0L
        val p = if (playing && posAt > 0) pos + ((SystemClock.elapsedRealtime() - posAt) * speed).toLong() else pos
        return if (d > 0) p.coerceIn(0, d) else p.coerceAtLeast(0)
    }

    fun toggle() { val t = ctrl?.transportControls ?: return; if (playing) t.pause() else t.play() }
    fun next() { ctrl?.transportControls?.skipToNext() }
    fun prev() { ctrl?.transportControls?.let { if (position() > 4000) it.seekTo(0) else it.skipToPrevious() } }
    fun seek(ms: Long) { ctrl?.transportControls?.seekTo(ms); pos = ms; posAt = SystemClock.elapsedRealtime() }
    fun open() { runCatching { ctrl?.sessionActivity?.send() } }

    /** Couleur vive tirée de la pochette, éclaircie pour rester lisible sur du noir. */
    private fun tone(b: Bitmap): Int {
        val s = Bitmap.createScaledBitmap(b, 24, 24, true)
        val hsv = FloatArray(3); var best = -1f; var pick = 0xFFFA2D48.toInt()
        val bins = HashMap<Int, FloatArray>() // teinte arrondie -> [poids, s, v]
        for (y in 0 until 24) for (x in 0 until 24) {
            AColor.colorToHSV(s.getPixel(x, y), hsv)
            if (hsv[2] < .18f) continue
            val w = hsv[1] * hsv[1] * hsv[2]
            val k = (hsv[0] / 20f).toInt()
            val e = bins.getOrPut(k) { FloatArray(4) }
            e[0] += w; e[1] += hsv[1] * w; e[2] += hsv[2] * w; e[3] += hsv[0] * w
        }
        for ((_, e) in bins) if (e[0] > best && e[0] > 0f) {
            best = e[0]
            pick = AColor.HSVToColor(floatArrayOf(e[3] / e[0], (e[1] / e[0]).coerceIn(.45f, .85f), (e[2] / e[0]).coerceAtLeast(.88f)))
        }
        if (best < 2f) { // pochette grise : blanc doux
            pick = AColor.rgb(235, 235, 240)
        }
        return pick
    }
}
