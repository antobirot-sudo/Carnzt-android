package app.nival.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

/** Sauvegarde complète. [format] augmente si la structure change, pour relire les anciens fichiers. */
@Serializable
data class BackupFile(
    val app: String = "NIVAL",
    val format: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val profile: UserProfile? = null,
    val preferences: UserPreferences? = null,
    val sports: List<Sport> = emptyList(),
    val exercises: List<Exercise> = emptyList(),
    val templates: List<WorkoutTemplate> = emptyList(),
    val workouts: List<Workout> = emptyList(),
    val sets: List<ExerciseSet> = emptyList(),
    val laps: List<Lap> = emptyList(),
    val points: List<TrackPoint> = emptyList(),
    val timers: List<TimerSession> = emptyList(),
    val sleeps: List<SleepSession> = emptyList(),
    val waters: List<WaterEntry> = emptyList(),
    val containers: List<WaterContainer> = emptyList(),
    val feelings: List<DailyFeeling> = emptyList(),
    val reminders: List<Reminder> = emptyList(),
)

data class ImportResult(val added: Int, val skipped: Int)

class Backup(private val repo: Repo, private val prefs: Prefs) {
    suspend fun json(): String = repo.dao.run {
        Json.encodeToString(
            BackupFile(
                profile = profileNow(), preferences = prefs.now(), sports = sportsNow(), exercises = exercisesNow(), templates = templatesNow(),
                workouts = workoutsNow(), sets = setsNow(), laps = lapsNow(), points = pointsNow(), timers = timersNow(), sleeps = sleepsNow(),
                waters = watersNow(), containers = containersNow(), feelings = feelingsNow(), reminders = remindersNow(),
            ),
        )
    }

    suspend fun csv(): String = repo.dao.run { csv(workoutsNow(), setsNow(), exercisesNow(), sportsNow(), sleepsNow(), watersNow()) }

    /** Fusionne un fichier : les identifiants uniques écartent les doublons, rien n'est écrasé. */
    suspend fun merge(text: String): ImportResult {
        val f = Json.decodeFromString<BackupFile>(text)
        require(f.app == "NIVAL") { "Ce fichier ne vient pas de NIVAL." }
        require(f.format <= 1) { "Ce fichier vient d'une version plus récente de NIVAL." }
        val dao = repo.dao
        var added = 0; var skipped = 0
        fun count(id: Long) { if (id > 0) added++ else skipped++ }

        val known = dao.sportsNow().map { it.id }.toSet()
        dao.putSports(f.sports.filter { it.id !in known })
        val byName = dao.exercisesNow().associateBy { it.name.lowercase() }.toMutableMap()
        val ids = HashMap<Long, Long>()
        f.exercises.forEach { e ->
            val mine = byName[e.name.lowercase()]
            ids[e.id] = mine?.id ?: dao.put(e.copy(id = 0)).also { byName[e.name.lowercase()] = e.copy(id = it) }
        }
        val mineTemplates = dao.templatesNow().map { it.uid }.toSet()
        f.templates.filter { it.uid !in mineTemplates }.forEach { t ->
            val items = runCatching { Json.decodeFromString<List<PlanItem>>(t.items) }.getOrDefault(emptyList()).mapNotNull { i -> ids[i.exerciseId]?.let { i.copy(exerciseId = it) } }
            dao.put(t.copy(id = 0, items = Json.encodeToString(items)))
        }
        val setsBy = f.sets.groupBy { it.workoutId }; val lapsBy = f.laps.groupBy { it.workoutUid }; val pointsBy = f.points.groupBy { it.workoutUid }
        f.workouts.forEach { w ->
            val id = dao.addNew(w.copy(id = 0)); count(id)
            if (id > 0) {
                dao.putSets(setsBy[w.id].orEmpty().mapNotNull { s -> ids[s.exerciseId]?.let { s.copy(id = 0, workoutId = id, exerciseId = it) } })
                dao.putLaps(lapsBy[w.uid].orEmpty().map { it.copy(id = 0) }); dao.putPoints(pointsBy[w.uid].orEmpty().map { it.copy(id = 0) })
            }
        }
        f.sleeps.forEach { count(dao.addNew(it.copy(id = 0))) }
        f.waters.forEach { count(dao.addNew(it.copy(id = 0))) }
        val days = dao.feelingsNow().map { it.day }.toSet()
        f.feelings.filter { it.day !in days }.forEach { dao.put(it) }
        repo.rebuildRecords()
        return ImportResult(added, skipped)
    }

    companion object {
        private fun cell(v: Any?): String = (v?.toString() ?: "").let { if (it.any { c -> c in ";\"\n" }) "\"" + it.replace("\"", "\"\"") + "\"" else it }
        private fun num(v: Double?): String = v?.let { "%.2f".format(Fr, it) } ?: ""

        /** Un seul tableau lisible par Excel en français : point-virgule, virgule décimale, une ligne par donnée. */
        fun csv(workouts: List<Workout>, sets: List<ExerciseSet>, exercises: List<Exercise>, sports: List<Sport>, sleeps: List<SleepSession>, waters: List<WaterEntry>): String {
            val names = sports.associate { it.id to it.name }; val ex = exercises.associate { it.id to it.name }
            val rows = mutableListOf(listOf("type", "date", "heure", "nom", "durée (min)", "distance (km)", "répétitions", "charge (kg)", "volume (ml)", "ressenti", "origine", "notes"))
            fun row(type: String, at: Long, name: String, min: Any? = null, km: String = "", reps: Any? = null, kg: String = "", ml: Any? = null, feel: Any? = null, origin: Origin? = null, notes: String = "") {
                rows += listOf(type, at.date().toString(), F.clock(at), name, min?.toString() ?: "", km, reps?.toString() ?: "", kg, ml?.toString() ?: "", feel?.toString() ?: "", origin?.label ?: "", notes)
            }
            workouts.forEach { w ->
                row("séance", w.startedAt, (names[w.sportId] ?: w.sportId) + " · " + w.type, Stats.minutes(w), num(w.distanceM?.div(1000)), feel = w.effort, origin = w.origin, notes = w.notes)
                sets.filter { it.workoutId == w.id }.forEach { s -> row("série", s.doneAt, ex[s.exerciseId] ?: "Exercice supprimé", reps = s.reps, kg = num(s.weightKg), feel = s.rpe) }
            }
            sleeps.forEach { s -> row(if (s.nap) "sieste" else "nuit", s.bedAt, s.wakeAt?.let { "réveil " + F.clock(it) } ?: "en cours", Stats.asleepMin(s), feel = s.quality, origin = s.origin, notes = s.notes) }
            waters.forEach { row("eau", it.at, it.container, ml = it.ml) }
            return "\uFEFF" + rows.joinToString("\n") { r -> r.joinToString(";") { cell(it) } } + "\n"
        }
    }
}
