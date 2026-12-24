package app.lockin

import android.content.Context

object BuildInfo {
    fun version(c: Context): String = runCatching { c.packageManager.getPackageInfo(c.packageName, 0).versionName }.getOrNull().orEmpty()
}
