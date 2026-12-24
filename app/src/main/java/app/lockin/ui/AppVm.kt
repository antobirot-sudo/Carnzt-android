package app.lockin.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import app.lockin.LockIn
import app.lockin.data.Arc
import app.lockin.data.Block
import app.lockin.data.Category
import app.lockin.data.Challenge
import app.lockin.data.CustomDay
import app.lockin.data.DayTemplate
import app.lockin.data.Goal
import app.lockin.data.Memory
import app.lockin.data.Planner
import app.lockin.data.Progress
import app.lockin.data.Repo
import app.lockin.data.Session
import app.lockin.data.Settings
import app.lockin.data.Status
import app.lockin.data.WeekChallenge
import app.lockin.data.WeekSlot
import app.lockin.timer.Reminders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

/** Horloge de l'application. [shiftMinutes] ne sert qu'aux tests. */
object Clock {
    @Volatile var shiftMinutes = 0L
    fun now(): LocalDateTime = LocalDateTime.now().plusMinutes(shiftMinutes)
}

@Composable
fun rememberNow(): State<LocalDateTime> {
    val now = remember { mutableStateOf(Clock.now()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                now.value = Clock.now()
                delay(60_000L - now.value.second * 1000L + 50)
            }
        }
    }
    return now
}

val LocalDateTime.minuteOfDay get() = hour * 60 + minute

/** Tout ce que les écrans lisent, en un seul instantané immuable. */
@Immutable
data class Ui(
    val onboarded: Boolean,
    val settings: Settings,
    val arcs: List<Arc>,
    val goals: List<Goal>,
    val progress: List<Progress>,
    val templates: List<DayTemplate>,
    val slots: List<WeekSlot>,
    val blocks: List<Block>,
    val customDays: Set<Long>,
    val sessions: List<Session>,
    val challenges: List<Challenge>,
    val weeks: List<WeekChallenge>,
    val memories: List<Memory>,
) {
    val arc: Arc? = arcs.firstOrNull { it.id == settings.activeArcId } ?: arcs.lastOrNull()
    private val last: Map<Long, Progress> = progress.groupBy { it.goalId }.mapValues { (_, l) -> l.maxBy { it.createdAt } }

    fun current(g: Goal): Double? = last[g.id]?.value ?: g.startValue
    fun history(g: Goal) = progress.filter { it.goalId == g.id }.sortedByDescending { it.createdAt }
    fun day(d: LocalDate) = Planner.blocksFor(d, settings, blocks, slots, customDays)
    fun goal(id: Long?) = goals.firstOrNull { it.id == id }
    fun challenge(id: Long?) = challenges.firstOrNull { it.id == id }
}

/** Ce qu'il y a à faire, sous une forme prête à lancer. */
@Immutable
data class Task(val title: String, val detail: String, val category: Category, val photo: String?, val goalId: Long?, val block: Block?)

/** Une activité de travail reprend la prochaine action de l'objectif auquel elle est reliée. */
fun Ui.task(b: Block): Task {
    val g = goal(b.goalId)
    val useGoal = b.cat.work && g != null && g.nextAction.isNotBlank()
    return Task(
        title = if (useGoal) g!!.nextAction else b.title,
        detail = if (useGoal) g!!.nextDetail.ifBlank { b.detail } else b.detail,
        category = b.cat, photo = b.photo, goalId = b.goalId, block = b,
    )
}

fun task(g: Goal) = Task(g.nextAction.ifBlank { g.title }, g.nextDetail, g.cat, g.photo, g.id, null)

/** Tout ce que l'app sait, tenu à jour. Le widget en prend une photographie. */
@Suppress("UNCHECKED_CAST")
fun Repo.ui(): Flow<Ui> = combine(
    listOf(
        prefs.onboarded, prefs.settings, arcs.all(), goals.all(), goals.progress(), plan.templates(),
        plan.slots(), plan.blocks(), plan.customDays(), sessions.all(), challenges.all(), challenges.weeks(),
        memories.all(),
    ),
) { a ->
    Ui(
        a[0] as Boolean, a[1] as Settings, a[2] as List<Arc>, a[3] as List<Goal>, a[4] as List<Progress>, a[5] as List<DayTemplate>,
        a[6] as List<WeekSlot>, a[7] as List<Block>, (a[8] as List<CustomDay>).mapTo(HashSet()) { it.day }, a[9] as List<Session>,
        a[10] as List<Challenge>, a[11] as List<WeekChallenge>, a[12] as List<Memory>,
    )
}

/** Ce que le bouton lancera sans autre choix : le retard, le moment présent, la suite, puis l'objectif principal. */
fun Ui.suggest(blocks: List<Block>, late: Block?, minute: Int): Task? {
    fun ok(b: Block) = b.open && !b.fixed && b.cat != Category.COURS
    val block = late ?: blocks.firstOrNull { ok(it) && minute in it.startMin until it.endMin } ?: blocks.firstOrNull { ok(it) && it.startMin > minute }
    return block?.let { task(it) } ?: (goals.firstOrNull { it.cat.work } ?: goals.firstOrNull())?.let { task(it) }
}

/** Lance une séance et relie l'activité du jour pour pouvoir la cocher à la fin. */
suspend fun LockIn.begin(task: Task, minutes: Int, chrono: Boolean = false) {
    val block = task.block?.let { repo.pin(Clock.now().toLocalDate(), it) }
    timer.start(task.title, task.category.name, minutes, task.photo, task.goalId, block?.id, chrono).join()
}

class AppVm(app: Application) : AndroidViewModel(app) {
    private val lockin = app as LockIn
    val repo = lockin.repo
    val timer = lockin.timer

    val ui: StateFlow<Ui?> = repo.ui().flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch { timer.load() }
        // Le prochain rappel suit toujours le planning réel.
        viewModelScope.launch {
            combine(repo.plan.blocks(), repo.plan.slots(), repo.plan.customDays(), repo.prefs.settings.map { it.reminders to it.abWeeks }) { b, s, c, r -> listOf(b, s, c, r) }
                .distinctUntilChanged().drop(1).collect { Reminders.schedule(lockin, repo) }
        }
    }

    fun go(block: suspend () -> Unit) { viewModelScope.launch { block() } }

    fun settings(change: (Settings) -> Settings) = go { repo.prefs.update(change) }

    fun start(task: Task, minutes: Int, chrono: Boolean = false) = go { lockin.begin(task, minutes, chrono) }

    fun editToday(change: (List<Block>) -> List<Block>) = go { repo.editDay(Clock.now().toLocalDate(), change) }

    fun setStatus(day: LocalDate, b: Block, status: String) = go {
        repo.editDay(day) { l -> l.map { if (it.id == b.id) it.copy(status = status) else it } }
    }

    fun moveTo(from: LocalDate, b: Block, to: LocalDate, minute: Int = b.startMin) = go {
        repo.editDay(from) { l -> l.map { if (it.id == b.id) it.copy(status = Status.SKIPPED) else it } }
        repo.editDay(to) { l -> l + b.copy(id = 0, day = null, templateId = null, startMin = minute, status = Status.TODO) }
    }

    fun export(uri: Uri, done: (Boolean) -> Unit) = go { done(lockin.backup.export(uri)) }
    fun restore(uri: Uri, done: (Boolean) -> Unit) = go { done(lockin.backup.import(uri)) }
}
