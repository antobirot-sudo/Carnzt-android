package com.anto.carnet

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object Updater {
    private const val API = "https://api.github.com/repos/antobirot-sudo/Carnzt-android/releases/latest"
    const val APK = "https://github.com/antobirot-sudo/Carnzt-android/releases/latest/download/carnet.apk"

    fun current(c: Context): Long = try { PackageInfoCompat.getLongVersionCode(c.packageManager.getPackageInfo(c.packageName, 0)) } catch (e: Exception) { 0L }

    /** Numéro de la dernière version publiée (tag v1.0.N → N), ou null. */
    suspend fun latest(): Long? = withContext(Dispatchers.IO) {
        try {
            val con = URL(API).openConnection() as HttpURLConnection
            con.setRequestProperty("Accept", "application/vnd.github+json")
            con.connectTimeout = 6000; con.readTimeout = 6000
            val tag = JSONObject(con.inputStream.bufferedReader().use { it.readText() }).getString("tag_name")
            tag.substringAfterLast('.').toLongOrNull()
        } catch (e: Exception) { null }
    }

    fun download(c: Context) {
        try { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(APK)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
    }
}
