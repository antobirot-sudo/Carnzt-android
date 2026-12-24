package app.lockin

import android.app.Application
import app.lockin.data.BackupStore
import app.lockin.data.Db
import app.lockin.data.Photos
import app.lockin.data.Prefs
import app.lockin.data.Repo
import app.lockin.timer.Notifications
import app.lockin.timer.TimerEngine
import app.lockin.widget.TimerWidget
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.memory.MemoryCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class LockIn : Application(), ImageLoaderFactory {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val repo by lazy { Repo(Db.open(this), Prefs(this), Photos(this)) }
    val timer by lazy { TimerEngine(this, repo, scope) { TimerWidget.refresh(this) } }
    val backup by lazy { BackupStore(this, repo) }

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
    }

    override fun newImageLoader() = ImageLoader.Builder(this)
        .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.22).build() }
        .diskCache(null) // les photos sont déjà locales et réduites
        .crossfade(220)
        .build()
}
