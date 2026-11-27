package com.anto.dynamic

import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.media.session.MediaController
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import java.time.LocalDateTime

data class MediaInfo(val title: String, val artist: String, val art: Bitmap?, val playing: Boolean, val pkg: String)
data class ToastInfo(val kind: Kind, val title: String, val text: String, val icon: Bitmap?, val color: Color, val intent: PendingIntent?, val id: Long = System.nanoTime()) {
    enum class Kind { NOTIF, CHARGE, TEST }
}
data class EvInfo(val title: String, val start: LocalDateTime, val end: LocalDateTime, val allDay: Boolean)

/** État partagé entre le service (île) et l’appli (réglages). Même processus. */
object Isl {
    var media by mutableStateOf<MediaInfo?>(null)
    var toast by mutableStateOf<ToastInfo?>(null)
    var soonEvent by mutableStateOf<EvInfo?>(null)
    var nextEvent by mutableStateOf<EvInfo?>(null)
    var battery by mutableIntStateOf(0)
    var charging by mutableStateOf(false)
    var expanded by mutableStateOf(false)
    var hidden by mutableStateOf(false)
    var serviceOn by mutableStateOf(false)
    var mediaAccess by mutableStateOf(false)
    var controller: MediaController? = null
    var tick by mutableLongStateOf(0L)

    // réglages
    var offX by mutableFloatStateOf(0f)      // dp
    var offY by mutableFloatStateOf(0f)      // dp
    var idleW by mutableFloatStateOf(96f)    // dp
    var idleH by mutableFloatStateOf(32f)    // dp
    var showMedia by mutableStateOf(true)
    var showNotif by mutableStateOf(true)
    var showCharge by mutableStateOf(true)
    var showAgenda by mutableStateOf(true)
    var onSettingsChanged: () -> Unit = {}

    private fun p(c: Context) = c.getSharedPreferences("dynamic", Context.MODE_PRIVATE)

    fun load(c: Context) {
        val s = p(c)
        offX = s.getFloat("offX", 0f); offY = s.getFloat("offY", 0f)
        idleW = s.getFloat("idleW", 96f); idleH = s.getFloat("idleH", 32f)
        showMedia = s.getBoolean("media", true); showNotif = s.getBoolean("notif", true)
        showCharge = s.getBoolean("charge", true); showAgenda = s.getBoolean("agenda", true)
    }

    fun save(c: Context) {
        p(c).edit().putFloat("offX", offX).putFloat("offY", offY).putFloat("idleW", idleW).putFloat("idleH", idleH)
            .putBoolean("media", showMedia).putBoolean("notif", showNotif).putBoolean("charge", showCharge).putBoolean("agenda", showAgenda).apply()
        onSettingsChanged()
    }
}
