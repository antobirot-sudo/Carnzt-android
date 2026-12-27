package app.nival

import android.app.Application
import app.nival.data.Backup
import app.nival.data.Prefs
import app.nival.data.Repo
import app.nival.engine.Channels
import app.nival.engine.Engine
import app.nival.engine.Health
import app.nival.ui.kit.Haptics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class Nival : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    lateinit var repo: Repo; private set
    lateinit var prefs: Prefs; private set
    lateinit var haptics: Haptics; private set
    lateinit var engine: Engine; private set
    val backup by lazy { Backup(repo, prefs) }
    val health by lazy { Health(this) }

    override fun onCreate() {
        super.onCreate()
        Channels.create(this)
        repo = Repo(this); prefs = Prefs(this); haptics = Haptics(this)
        engine = Engine(this, repo, scope)
        scope.launch { repo.seed(); prefs.flow.collect { haptics.enabled = it.haptics } }
    }
}
