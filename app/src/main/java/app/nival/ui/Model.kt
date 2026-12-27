package app.nival.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.nival.Nival
import app.nival.data.DailyFeeling
import app.nival.data.Everything
import app.nival.data.Exercise
import app.nival.data.F
import app.nival.data.Json
import app.nival.data.Period
import app.nival.data.PlanItem
import app.nival.data.SleepSession
import app.nival.data.Reminder
import app.nival.data.Sport
import app.nival.data.SportKind
import app.nival.data.Stats
import app.nival.data.UserPreferences
import app.nival.data.UserProfile
import app.nival.data.WaterContainer
import app.nival.data.WaterEntry
import app.nival.data.Workout
import app.nival.data.WorkoutTemplate
import app.nival.data.date
import app.nival.engine.Intervals
import app.nival.engine.LiveSet
import app.nival.engine.Reminders
import app.nival.ui.kit.Toast
import app.nival.widget.refreshWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import java.time.LocalDate

/** Panneaux qui montent du bas. Ils s'empilent ; Retour ferme le dernier. */
sealed interface Sheet {
    data object Calendar : Sheet
    data object Plan : Sheet
    data object Sports : Sheet
    data class SportForm(val sport: Sport?) : Sheet
    data class WorkoutForm(val sportId: String, val edit: Workout? = null) : Sheet
    data class WorkoutView(val uid: String) : Sheet
    data object WaterOther : Sheet
    data class WaterForm(val entry: WaterEntry) : Sheet
    data object Vessels : Sheet
    data class Night(val edit: SleepSession? = null, val nap: Boolean = false, val waking: Boolean = false) : Sheet
    data object SleepGoal : Sheet
    data object Exercises : Sheet
    data class ExerciseForm(val edit: Exercise? = null) : Sheet
    data class ExerciseView(val id: Long) : Sheet
    data object Programs : Sheet
    data class ProgramForm(val edit: WorkoutTemplate? = null) : Sheet
    data object Timer : Sheet
    data object Fractions : Sheet
    data object Assistant : Sheet
    data object Settings : Sheet
    data object Privacy : Sheet
}

class Model(application: Application) : AndroidViewModel(application) {
    val app = application as Nival
    val repo get() = app.repo
    val dao get() = app.repo.dao
    val engine get() = app.engine
    val haptics get() = app.haptics

    val data = repo.everything.stateIn(viewModelScope, SharingStarted.Eagerly, Everything())
    val prefs = app.prefs.flow.stateIn(viewModelScope, SharingStarted.Eagerly, null as UserPreferences?)

    var tab by mutableIntStateOf(0)
    /** Vrai quand la séance en cours occupe l'écran. */
    var immersed by mutableStateOf(false)
    /** Séance qui vient de finir : son bilan attend un ressenti. */
    var finished by mutableStateOf<Workout?>(null)
    val sheets = mutableStateListOf<Sheet>()
    /** Le widget Sport demande un départ immédiat du sport prévu. */
    var launchFromWidget by mutableStateOf(false)
    var toast by mutableStateOf<Toast?>(null)
    /** Les images tombent en retard depuis plusieurs secondes : la qualité automatique allège le rendu. */
    var heavy by mutableStateOf(false)
    var day by mutableStateOf(LocalDate.now())
    var today by mutableStateOf(LocalDate.now()); private set
    var period by mutableStateOf(Period.WEEK)
    /** Compte les verres ajoutés pendant que l'écran Eau est ouvert, pour jouer la goutte. */
    var pours by mutableIntStateOf(0)
    var vessel by mutableIntStateOf(1)

    fun open(s: Sheet) { if (sheets.lastOrNull() != s) sheets += s }
    fun close() { if (sheets.isNotEmpty()) sheets.removeAt(sheets.lastIndex) }
    fun say(text: String, undo: (() -> Unit)? = null) { toast = Toast(text, undo) }
    fun go(block: suspend CoroutineScope.() -> Unit) = viewModelScope.launch(block = block)
    fun set(change: (UserPreferences) -> UserPreferences) = go { app.prefs.update(change) }
    private suspend fun widgets() = refreshWidgets(app)

    /** Minuit peut passer pendant que l'app est ouverte. */
    fun checkDay() { val d = LocalDate.now(); if (d != today) { if (day == today) day = d; today = d } }

    // Eau

    fun addWater(ml: Int, name: String, at: Long = System.currentTimeMillis()) = go {
        if (ml !in 10..3000) { haptics.error(); say("Entre 10 et 3 000 ml."); return@go }
        val e = WaterEntry(at = at, ml = ml, container = name); val id = dao.put(e); haptics.water(); pours++
        say(if (tab == 0 && sheets.isEmpty()) "${F.ml(ml)} · ${F.liters(repo.waterToday())} L" else "${F.ml(ml)} notés") { go { dao.remove(e.copy(id = id)); widgets() } }; widgets()
    }

    fun removeWater(e: WaterEntry) = go { dao.remove(e); say("Verre supprimé") { go { dao.put(e); widgets() } }; widgets() }
    fun updateWater(e: WaterEntry) = go { dao.put(e); widgets() }

    // Nuit

    fun startNight(nap: Boolean = false) = go {
        if (data.value.openNight != null) return@go
        val s = SleepSession(bedAt = System.currentTimeMillis(), nap = nap); val id = dao.put(s); haptics.start()
        widgets()
    }

    fun endNight(s: SleepSession) = go {
        val now = System.currentTimeMillis()
        if (now - s.bedAt < 60_000) { dao.remove(s); say("Moins d’une minute : rien n’est enregistré."); return@go }
        val done = s.copy(wakeAt = now); dao.put(done); haptics.confirm(); widgets(); open(Sheet.Night(done, done.nap, waking = true))
    }

    fun saveNight(s: SleepSession) = go { dao.put(s); haptics.confirm(); widgets() }
    fun removeNight(s: SleepSession) = go { dao.remove(s); say(if (s.nap) "Sieste supprimée" else "Nuit supprimée") { go { dao.put(s); widgets() } }; widgets() }

    // Séances

    fun plan(t: WorkoutTemplate?): List<PlanItem> = t?.let { runCatching { Json.decodeFromString<List<PlanItem>>(it.items) }.getOrNull() }.orEmpty().filter { i -> data.value.exercises.any { it.id == i.exerciseId } }

    /** Dernière série faite sur cet exercice : elle sert de point de départ, telle quelle. */
    fun lastSet(exerciseId: Long) = data.value.sets.lastOrNull { it.exerciseId == exerciseId }

    fun begin(sport: Sport, intervals: Intervals? = null, template: WorkoutTemplate? = null) {
        if (engine.live.value != null) { immersed = true; return }
        val p = prefs.value ?: UserPreferences()
        val t = template ?: data.value.templates.firstOrNull { it.name == sport.type }.takeIf { sport.kind == SportKind.STRENGTH } ?: data.value.templates.firstOrNull().takeIf { sport.kind == SportKind.STRENGTH }
        engine.begin(sport, if (intervals != null) "Fractionné" else t?.name ?: sport.type, sport.minutes, sport.gps, p.autoLapM, if (sport.kind == SportKind.STRENGTH) plan(t) else emptyList(), t?.id, intervals)
        if (sport.kind == SportKind.STRENGTH) tab = 1 else immersed = true
        go { widgets() }
    }

    fun validate(item: PlanItem, reps: Int, kg: Double) {
        engine.validate(LiveSet(item.exerciseId, reps, kg, item.restSec, System.currentTimeMillis())); haptics.confirm()
    }

    fun finish() = go { val w = engine.finish(); immersed = false; if (w == null) say("Séance de moins de 5 secondes : rien n’est enregistré.") else { haptics.start(); finished = w }; widgets() }

    fun removeWorkout(w: Workout) = go { val r = repo.removeWorkout(w); say("Séance supprimée") { go { repo.restore(r); widgets() } }; widgets() }
    fun saveWorkout(w: Workout) = go { repo.saveWorkout(w); haptics.confirm(); widgets() }

    /**
     * Réglages : chaque changement part de la dernière valeur enregistrée, l'un après l'autre. Un appui long ou une
     * frappe rapide ne peut donc ni sauter un pas ni effacer le réglage voisin.
     */
    private val turn = Mutex()
    private fun edit(block: suspend () -> Unit) = go { turn.withLock { block() } }
    fun profile(change: (UserProfile) -> UserProfile) = edit { dao.put(change(dao.profileNow() ?: UserProfile())) }
    fun sport(id: String, change: (Sport) -> Sport) = edit { dao.sportsNow().firstOrNull { it.id == id }?.let { dao.put(change(it)); widgets() } }
    fun vessel(id: Long, change: (WaterContainer) -> WaterContainer) = edit { dao.containersNow().firstOrNull { it.id == id }?.let { dao.put(change(it)) } }
    fun feel(day: String, change: (DailyFeeling) -> DailyFeeling) = edit { dao.put(change(dao.feelingsNow().firstOrNull { it.day == day } ?: DailyFeeling(day))) }
    fun reminder(id: String, change: (Reminder) -> Reminder) = edit { dao.remindersNow().firstOrNull { it.id == id }?.let { dao.put(change(it)); Reminders.plan(app, dao.remindersNow()) } }

    fun saveSport(s: Sport) = go { dao.put(s); widgets() }
    fun pickSport(id: String) = set { it.copy(sportId = id) }
    fun saveTemplate(t: WorkoutTemplate, items: List<PlanItem>) = go { dao.put(t.copy(items = Json.encodeToString(items))) }

    fun planReminders() = go { Reminders.plan(app, dao.remindersNow()) }

    /** Jours depuis lesquels il y a au moins une donnée, pour le calendrier. */
    fun marks(d: Everything): Map<LocalDate, Int> {
        val m = HashMap<LocalDate, Int>()
        d.workouts.forEach { m.merge(it.startedAt.date(), 1, Int::or) }; d.sleeps.filter { it.wakeAt != null }.forEach { m.merge(Stats.nightDate(it), 2, Int::or) }; d.waters.forEach { m.merge(it.at.date(), 4, Int::or) }
        return m
    }
}
