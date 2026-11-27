package com.anto.mur

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class BlockApp(val id: String, val label: String, val pkgs: List<String>, val default: Boolean)

object Mur {
    val APPS = listOf(
        BlockApp("tiktok", "TikTok", listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"), true),
        BlockApp("insta", "Instagram", listOf("com.instagram.android"), true),
        BlockApp("youtube", "YouTube", listOf("com.google.android.youtube"), true),
        BlockApp("snap", "Snapchat", listOf("com.snapchat.android"), true),
        BlockApp("x", "X", listOf("com.twitter.android"), false),
        BlockApp("facebook", "Facebook", listOf("com.facebook.katana"), false),
        BlockApp("reddit", "Reddit", listOf("com.reddit.frontpage"), false),
    )
    val SUMMER: LocalDate = LocalDate.of(2027, 6, 21)
    const val DETTE = 3500f

    var blocked by mutableStateOf(APPS.filter { it.default }.map { it.id }.toSet())
    var startH by mutableIntStateOf(8)
    var endH by mutableIntStateOf(22)
    var iphoneSaved by mutableFloatStateOf(0f)
    var iphoneTarget by mutableFloatStateOf(1300f)
    var rembourse by mutableFloatStateOf(0f)
    var goal by mutableIntStateOf(0)
    private val allowUntil = mutableMapOf<String, Long>()

    fun load(c: Context) {
        val p = c.getSharedPreferences("mur", Context.MODE_PRIVATE)
        blocked = p.getStringSet("blocked", null) ?: blocked
        startH = p.getInt("startH", 8); endH = p.getInt("endH", 22)
        iphoneSaved = p.getFloat("iphoneSaved", 0f); iphoneTarget = p.getFloat("iphoneTarget", 1300f)
        rembourse = p.getFloat("rembourse", 0f); goal = p.getInt("goal", 0)
    }

    fun save(c: Context) {
        c.getSharedPreferences("mur", Context.MODE_PRIVATE).edit()
            .putStringSet("blocked", blocked).putInt("startH", startH).putInt("endH", endH)
            .putFloat("iphoneSaved", iphoneSaved).putFloat("iphoneTarget", iphoneTarget)
            .putFloat("rembourse", rembourse).putInt("goal", goal).apply()
    }

    fun appFor(pkg: String) = APPS.firstOrNull { pkg in it.pkgs }
    fun activeNow(): Boolean {
        val h = LocalTime.now().hour
        return if (startH <= endH) h in startH until endH else (h >= startH || h < endH)
    }
    fun allowed(id: String) = (allowUntil[id] ?: 0L) > System.currentTimeMillis()
    fun allow(id: String, minutes: Int) { allowUntil[id] = System.currentTimeMillis() + minutes * 60_000L }
    fun daysToSummer(): Long = ChronoUnit.DAYS.between(LocalDate.now(), SUMMER).coerceAtLeast(0)

    fun usageGranted(c: Context): Boolean {
        val ops = c.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= 29) ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName)
        else @Suppress("DEPRECATION") ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Minutes passées aujourd'hui sur les applis freinées, ou -1 sans l'accès. */
    fun minutesToday(c: Context): Int {
        if (!usageGranted(c)) return -1
        return runCatching {
            val usm = c.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val start = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val pk = APPS.filter { it.id in blocked }.flatMap { it.pkgs }.toSet()
            val total = usm.queryAndAggregateUsageStats(start, System.currentTimeMillis())
                .filterKeys { it in pk }.values.sumOf { it.totalTimeInForeground }
            (total / 60000).toInt()
        }.getOrDefault(-1)
    }

    fun accessibilityOn(c: Context): Boolean {
        val s = Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return s.split(':').any { ComponentName.unflattenFromString(it)?.packageName == c.packageName }
    }
}

fun euros(v: Float): String {
    val n = Math.round(v)
    val s = n.toString().reversed().chunked(3).joinToString(" ").reversed()
    return "$s €"
}

fun duree(min: Int): String = if (min < 60) "$min min" else "${min / 60} h ${"%02d".format(min % 60)}"
