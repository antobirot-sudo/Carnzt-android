package app.nival.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate

class Repo(context: Context) {
    private val db = NivalDb.open(context)
    val dao = db.dao()

    suspend fun seed() {
        if (dao.profileNow() == null) dao.put(UserProfile())
        if (dao.sportsNow().isEmpty()) dao.putSports(Seeds.sports)
        if (dao.exercisesNow().isEmpty()) dao.putExercises(Seeds.exercises)
        if (dao.templatesNow().isEmpty()) Seeds.templates.forEach { dao.put(it) }
        if (dao.containersNow().isEmpty()) dao.putContainers(Seeds.containers)
        dao.putReminders(Seeds.reminders)
    }

    /** Efface tout, puis remet les réglages de départ. */
    suspend fun wipe() { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { db.clearAllTables() }; seed() }

    suspend fun waterToday(): Int = LocalDate.now().let { dao.waterBetween(it.startMs(), it.plusDays(1).startMs()) }

    suspend fun saveWorkout(w: Workout, sets: List<ExerciseSet> = emptyList(), laps: List<Lap> = emptyList()): Workout {
        val id = dao.put(w)
        if (sets.isNotEmpty()) { dao.clearSets(id); dao.putSets(sets.map { it.copy(workoutId = id) }) }
        if (laps.isNotEmpty()) { dao.clearLaps(w.uid); dao.putLaps(laps) }
        rebuildRecords()
        return w.copy(id = id)
    }

    /** Tout ce qu'il faut pour annuler la suppression d'une séance. */
    class Removed(val workout: Workout, val sets: List<ExerciseSet>)

    suspend fun removeWorkout(w: Workout): Removed {
        val r = Removed(w, dao.setsOf(w.id))
        dao.clearSets(w.id); dao.remove(w); rebuildRecords()
        return r
    }

    suspend fun restore(r: Removed) {
        val id = dao.put(r.workout); dao.putSets(r.sets.map { it.copy(workoutId = id) }); rebuildRecords()
    }

    suspend fun rebuildRecords() {
        val r = Stats.records(dao.workoutsNow(), dao.setsNow(), dao.exercisesNow())
        dao.clearRecords(); dao.putRecords(r)
    }

    val everything: Flow<Everything> = combine(
        combine(dao.workouts(), dao.sets(), dao.exercises(), dao.templates(), dao.sports()) { w, s, e, t, sp -> Everything(workouts = w, sets = s, exercises = e, templates = t, sports = sp) },
        combine(dao.sleeps(), dao.waters(), dao.containers(), dao.feelings(), dao.records()) { s, w, c, f, r -> Everything(sleeps = s, waters = w, containers = c, feelings = f, records = r) },
        dao.profile(), dao.reminders(),
    ) { a, b, p, r -> a.copy(sleeps = b.sleeps, waters = b.waters, containers = b.containers, feelings = b.feelings, records = b.records, profile = p ?: UserProfile(), reminders = r, loaded = true) }
}

data class Everything(
    val workouts: List<Workout> = emptyList(),
    val sets: List<ExerciseSet> = emptyList(),
    val exercises: List<Exercise> = emptyList(),
    val templates: List<WorkoutTemplate> = emptyList(),
    val sports: List<Sport> = emptyList(),
    val sleeps: List<SleepSession> = emptyList(),
    val waters: List<WaterEntry> = emptyList(),
    val containers: List<WaterContainer> = emptyList(),
    val feelings: List<DailyFeeling> = emptyList(),
    val records: List<PersonalRecord> = emptyList(),
    val reminders: List<Reminder> = emptyList(),
    val profile: UserProfile = UserProfile(),
    val loaded: Boolean = false,
) {
    fun waterOn(d: LocalDate) = waters.filter { it.at.date() == d }
    /** La nuit terminée le jour [d], siestes exclues. */
    fun nightOf(d: LocalDate) = sleeps.firstOrNull { !it.nap && it.wakeAt != null && Stats.nightDate(it) == d }
    val lastNight get() = sleeps.firstOrNull { !it.nap && it.wakeAt != null }
    val openNight get() = sleeps.firstOrNull { it.wakeAt == null }
    fun workoutsOn(d: LocalDate) = workouts.filter { it.startedAt.date() == d }
    fun sport(id: String) = sports.firstOrNull { it.id == id }
}
