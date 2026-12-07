package com.anto.carnet

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.toBitmap

data class Msg(val key: String, val at: Long, val app: String, val title: String, val text: String, val avatar: Bitmap?, val icon: Bitmap?, val open: PendingIntent?)

/** Les messages reçus (Discord, WhatsApp, SMS…) pour les afficher sur l'île du mode veille. Rien n'est gardé ni envoyé ailleurs. */
object NotifHub {
    var last by mutableStateOf<Msg?>(null)
    fun enabled(c: Context) = NotificationManagerCompat.getEnabledListenerPackages(c).contains(c.packageName)
}

class NotifListener : NotificationListenerService() {
    private val chat = setOf("com.discord", "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger", "com.instagram.android", "com.facebook.orca", "com.snapchat.android",
        "com.google.android.apps.messaging", "com.samsung.android.messaging", "com.android.mms", "com.Slack", "com.microsoft.teams", "org.thoughtcrime.securesms", "com.viber.voip")

    override fun onListenerConnected() { MusicHub.start(this); MacLink.start(this) }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        runCatching {
            if (sbn.packageName == packageName || sbn.isOngoing) return
            val n = sbn.notification
            if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
            if (n.category != Notification.CATEGORY_MESSAGE && sbn.packageName !in chat) return
            val ex = n.extras
            var title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            var text = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()
            @Suppress("DEPRECATION") val msgs = ex.getParcelableArray(Notification.EXTRA_MESSAGES)
            val lastMsg = msgs?.lastOrNull() as? Bundle
            if (lastMsg != null) {
                lastMsg.getCharSequence("text")?.let { text = it.toString() }
                val conv = ex.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString()
                val sender = lastMsg.getCharSequence("sender")?.toString()
                if (!sender.isNullOrBlank()) title = if (!conv.isNullOrBlank() && conv != sender) "$sender · $conv" else sender
            }
            if (title.isBlank() && text.isBlank()) return
            val pm = packageManager
            val app = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(sbn.packageName, 0)).toString() }.getOrDefault(sbn.packageName)
            val icon = runCatching { pm.getApplicationIcon(sbn.packageName).toBitmap(96, 96) }.getOrNull()
            val avatar = runCatching { n.getLargeIcon()?.loadDrawable(this)?.toBitmap(128, 128) }.getOrNull()
            NotifHub.last = Msg(sbn.key + sbn.postTime, System.currentTimeMillis(), app, title, text, avatar, icon, n.contentIntent)
        }
    }
}
