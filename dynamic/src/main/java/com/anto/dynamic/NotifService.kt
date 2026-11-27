package com.anto.dynamic

import android.app.Notification
import android.app.NotificationManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.drawable.toBitmap

class NotifService : NotificationListenerService() {
    private val skip = setOf("android", "com.android.systemui", "com.samsung.android.app.cocktailbarservice")

    override fun onListenerConnected() {
        super.onListenerConnected()
        IslandService.instance?.initMedia()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!Isl.showNotif) return
        val svc = IslandService.instance ?: return
        val n = sbn.notification ?: return
        if (sbn.packageName == packageName || sbn.packageName in skip) return
        if (sbn.isOngoing || (n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if (n.category == Notification.CATEGORY_TRANSPORT || n.category == Notification.CATEGORY_PROGRESS || n.category == Notification.CATEGORY_SERVICE) return
        try {
            val r = Ranking(); if (currentRanking.getRanking(sbn.key, r) && r.importance < NotificationManager.IMPORTANCE_DEFAULT) return
        } catch (_: Exception) {}
        val ex = n.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (ex.getCharSequence(Notification.EXTRA_TEXT) ?: ex.getCharSequence(Notification.EXTRA_BIG_TEXT))?.toString()?.trim().orEmpty()
        if (title.isBlank() && text.isBlank()) return
        val icon = try { packageManager.getApplicationIcon(sbn.packageName).toBitmap(96, 96) } catch (e: Exception) { null }
        val appName = try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString() } catch (e: Exception) { "" }
        svc.showToast(ToastInfo(ToastInfo.Kind.NOTIF, title.ifBlank { appName }, text, icon, if (n.color != 0) Color(n.color) else Color(0xFF3A3A3C), n.contentIntent))
    }
}
