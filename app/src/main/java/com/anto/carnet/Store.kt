package com.anto.carnet

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.glance.appwidget.updateAll
import com.anto.carnet.widget.MediumWidget
import com.anto.carnet.widget.SmallWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

object Store {
    var state by mutableStateOf(AppState())
        private set
    private var loaded = false
    private lateinit var app: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var widgetJob: Job? = null

    private fun file(c: Context) = File(c.filesDir, "carnet.json")

    @Synchronized
    fun ensure(context: Context) {
        if (loaded) return
        app = context.applicationContext
        val f = file(app)
        val raw = (if (f.exists()) parseState(f.readText()) else null) ?: seedState()
        state = raw.withCats()
        loaded = true
        if (!f.exists() || raw !== state) write()
    }

    private fun write() {
        try { file(app).writeText(state.toJson()) } catch (_: Exception) {}
    }

    fun update(refreshWidgets: Boolean = true, block: (AppState) -> AppState) {
        state = block(state).copy(at = System.currentTimeMillis())
        write()
        if (refreshWidgets) refreshWidgets()
    }

    fun refreshWidgets() {
        if (!::app.isInitialized) return
        widgetJob?.cancel()
        widgetJob = scope.launch {
            delay(300)
            try { MediumWidget().updateAll(app); SmallWidget().updateAll(app) } catch (_: Exception) {}
        }
    }

    fun folder(n: String): Folder = state.folders.firstOrNull { it.n == n } ?: Folder(n.ifBlank { "Sans dossier" }, "#9ca3af")

    /* ---------- tâches ---------- */
    fun toggle(id: String) = update { s ->
        s.copy(tasks = s.tasks.map { if (it.id == id) it.copy(d = !it.d, doneAt = if (!it.d) System.currentTimeMillis() else 0L) else it },
            focus = if (s.focus?.id == id) null else s.focus)
    }
    fun upsertTask(t: Task) = update { s -> s.copy(tasks = if (s.tasks.any { it.id == t.id }) s.tasks.map { if (it.id == t.id) t else it } else s.tasks + t) }
    fun deleteTask(id: String) = update { s -> s.copy(tasks = s.tasks.filter { it.id != id }) }

    /* ---------- notes ---------- */
    fun upsertNote(n: Note) = update(false) { s -> s.copy(notes = if (s.notes.any { it.id == n.id }) s.notes.map { if (it.id == n.id) n else it } else listOf(n) + s.notes) }
    fun deleteNote(id: String) = update(false) { s -> s.copy(notes = s.notes.filter { it.id != id }) }

    /* ---------- focus ---------- */
    fun startFocus(c: Context, id: String, minutes: Int = 25) {
        val dur = minutes * 60_000L
        update { it.copy(focus = Focus(id, System.currentTimeMillis() + dur, dur)) }
        FocusAlarm.schedule(c, System.currentTimeMillis() + dur)
    }
    fun stopFocus(c: Context) { update { it.copy(focus = null) }; FocusAlarm.cancel(c) }

    /* ---------- données ---------- */
    fun import(json: String): Boolean {
        val s = parseState(json) ?: return false
        update { s.withCats() }
        return true
    }
    fun reset() = update { seedState() }

    fun applyOrganize(r: OrgResult, moves: Set<Int>, tags: Set<Int>, merges: Set<Int>): Int {
        var count = 0
        update { st ->
            var notes = st.notes
            r.moves.forEachIndexed { i, m -> if (i in moves) { notes = notes.map { if (it.id == m.id) it.copy(f = m.folder) else it }; count++ } }
            r.tags.forEachIndexed { i, t -> if (i in tags) { notes = notes.map { if (it.id == t.id) it.copy(tags = (it.tags + t.tags).distinct().take(5)) else it }; count++ } }
            r.merges.forEachIndexed { i, g ->
                if (i in merges) {
                    val a = notes.firstOrNull { it.id == g.a }; val b = notes.firstOrNull { it.id == g.b }
                    if (a != null && b != null) {
                        val merged = a.copy(x = a.x.trim() + "\n\n## " + b.t + "\n" + b.x.trim(), tags = (a.tags + b.tags).distinct(), u = System.currentTimeMillis())
                        notes = notes.filter { it.id != b.id }.map { if (it.id == a.id) merged else it }; count++
                    }
                }
            }
            st.copy(notes = notes)
        }
        return count
    }

    /* ---------- vues ---------- */
    data class Day(val list: List<Task>, val open: List<Task>, val done: Int, val next: Task?)

    fun day(s: AppState = state): Day {
        val k0 = today()
        val list = s.tasks.filter { it.due == k0 || (it.due.isNotBlank() && it.due < k0 && !it.d) }.sortedWith(taskOrder)
        val open = list.filter { !it.d }
        val next = open.firstOrNull() ?: s.tasks.filter { !it.d }.sortedWith(taskOrder).firstOrNull()
        return Day(list, open, list.size - open.size, next)
    }

    val taskOrder = compareBy<Task>({ it.due.ifBlank { "9999" } }, { it.time.ifBlank { "99" } }, { -it.p })
}
