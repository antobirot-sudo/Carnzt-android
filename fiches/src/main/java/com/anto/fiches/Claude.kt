package com.anto.fiches

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDateTime
import java.time.ZoneId

object Claude {
    const val PROMPT = "Fais des fiches de révision à partir de cette page de cours. Réponds uniquement par des lignes au format : question :: réponse. Une ligne par fiche, 8 à 15 lignes, questions et réponses courtes, en français, sans numéro ni texte autour."
    private const val MODEL = "claude-haiku-5-5"
    private fun prefs(c: Context) = c.getSharedPreferences("fiches", Context.MODE_PRIVATE)
    fun key(c: Context) = prefs(c).getString("api_key", "") ?: ""
    fun setKey(c: Context, k: String) = prefs(c).edit().putString("api_key", k.trim()).apply()
    fun enabled(c: Context) = key(c).startsWith("sk-")

    private fun jpegBase64(c: Context, uri: Uri): String {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
        val bmp = c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
            ?: throw IllegalStateException("Photo illisible")
        val out = ByteArrayOutputStream(); bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    suspend fun cardsFromPhoto(c: Context, uri: Uri): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val img = jpegBase64(c, uri)
        val con = URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection
        con.requestMethod = "POST"; con.doOutput = true
        con.connectTimeout = 15000; con.readTimeout = 90000
        con.setRequestProperty("content-type", "application/json")
        con.setRequestProperty("x-api-key", key(c))
        con.setRequestProperty("anthropic-version", "2023-06-01")
        val content = JSONArray()
            .put(JSONObject().put("type", "image").put("source", JSONObject().put("type", "base64").put("media_type", "image/jpeg").put("data", img)))
            .put(JSONObject().put("type", "text").put("text", PROMPT))
        val body = JSONObject().put("model", MODEL).put("max_tokens", 2000)
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))
        con.outputStream.use { it.write(body.toString().toByteArray()) }
        val code = con.responseCode
        val txt = (if (code in 200..299) con.inputStream else con.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        if (code !in 200..299) throw IllegalStateException(when (code) { 401 -> "Clé API refusée"; 429 -> "Trop de demandes, réessaie"; 529, 503 -> "Claude est surchargé"; else -> "Erreur $code" })
        val arr = JSONObject(txt).getJSONArray("content")
        val text = (0 until arr.length()).map { arr.getJSONObject(it) }.filter { it.optString("type") == "text" }.joinToString("") { it.optString("text") }
        Store.parse(text)
    }

    /** Sans clé : envoie la photo et la consigne à l'appli Claude. */
    fun share(c: Context, uri: Uri) {
        (c.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Consigne", PROMPT))
        val base = Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_TEXT, PROMPT)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val direct = Intent(base).setPackage("com.anthropic.claude")
        runCatching { c.startActivity(direct) }.onFailure { c.startActivity(Intent.createChooser(base, "Envoyer à Claude")) }
    }
}

object Reminder {
    fun schedule(c: Context) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(c, 1, Intent(c, ReminderReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        var next = LocalDateTime.now().withHour(18).withMinute(30).withSecond(0)
        if (next.isBefore(LocalDateTime.now())) next = next.plusDays(1)
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), AlarmManager.INTERVAL_DAY, pi)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Store.load(c)
        val n = Store.due().size
        if (n == 0 || Store.doneToday()) return
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("rappel", "Rappel de révision", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(c, 2, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val s = Store.shownStreak()
        val notif = android.app.Notification.Builder(c, "rappel")
            .setSmallIcon(R.drawable.ic_fiches_mono)
            .setContentTitle("$n carte${if (n > 1) "s" else ""} à revoir")
            .setContentText(if (s > 0) "5 minutes pour garder ta série de $s jours." else "5 minutes, et c’est fait pour aujourd’hui.")
            .setContentIntent(open).setAutoCancel(true).build()
        runCatching { nm.notify(7, notif) }
    }
}
