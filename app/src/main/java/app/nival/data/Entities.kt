package app.nival.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import java.util.UUID

/** D'où vient une donnée : l'interface le dit toujours. */
enum class Origin(val label: String) {
    MEASURED("Mesuré"), DECLARED("Déclaré"), ESTIMATED("Estimé"), IMPORTED("Importé")
}

/** Famille d'un sport : elle choisit les champs et les outils affichés. */
enum class SportKind { STRENGTH, DISTANCE, SWIM, CLIMB, ROUNDS, SKI, FREE }

fun newUid(): String = UUID.randomUUID().toString()

@Serializable
@Entity
data class UserProfile(
    @PrimaryKey val id: Int = 1,
    val name: String = "",
    val age: Int = 15,
    val sleepGoalMin: Int = 540,
    val usualBedMin: Int = 22 * 60,
    val usualWakeMin: Int = 6 * 60 + 30,
    /** Objectif personnel facultatif : 0 = aucun. */
    val waterGoalMl: Int = 0,
    val weekMinutesGoal: Int = 0,
)

@Serializable
@Entity
data class Sport(
    @PrimaryKey val id: String,
    val name: String,
    val kind: SportKind,
    val icon: String,
    val art: String,
    val position: Int,
    val favorite: Boolean = false,
    val type: String = "Séance libre",
    val minutes: Int = 40,
    val gps: Boolean = false,
    /** Noms des champs libres, séparés par « | ». */
    val fields: String = "",
    val custom: Boolean = false,
)

@Serializable
@Entity(indices = [Index("uid", unique = true), Index("startedAt"), Index("sportId")])
data class Workout(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uid: String = newUid(),
    val sportId: String,
    val type: String,
    val startedAt: Long,
    val endedAt: Long,
    /** Temps actif, pauses exclues. */
    val activeMs: Long,
    val plannedMs: Long? = null,
    val distanceM: Double? = null,
    val distanceOrigin: Origin = Origin.DECLARED,
    val ascentM: Double? = null,
    val effort: Int? = null,
    val notes: String = "",
    val templateId: Long? = null,
    val origin: Origin = Origin.MEASURED,
    val extra: String = "{}",
)

@Serializable
data class SwimSet(val lengths: Int, val stroke: String, val restSec: Int = 0)

@Serializable
data class Climb(val grade: String, val style: String, val attempts: Int, val sent: Boolean)

/** Champs propres à certains sports, gardés en JSON dans [Workout.extra]. */
@Serializable
data class Extra(
    val poolM: Int? = null,
    val series: List<SwimSet> = emptyList(),
    val place: String? = null,
    val climbs: List<Climb> = emptyList(),
    val rounds: Int? = null,
    val roundSec: Int? = null,
    val runs: Int? = null,
    val fields: Map<String, String> = emptyMap(),
) {
    val lengths get() = series.sumOf { it.lengths }
    val swimMeters get() = poolM?.let { it * lengths } ?: 0
}

@Serializable
@Entity(indices = [Index("name", unique = true)])
data class Exercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val muscle: String,
    val art: String,
    val sets: Int = 4,
    val reps: Int = 10,
    val weightKg: Double = 0.0,
    val restSec: Int = 90,
    val notes: String = "",
    val stepKg: Double = 1.0,
    /** Sans charge : le poids affiché est un lest facultatif. */
    val bodyweight: Boolean = false,
    val custom: Boolean = false,
)

@Serializable
data class PlanItem(val exerciseId: Long, val sets: Int, val reps: Int, val weightKg: Double, val restSec: Int)

@Serializable
@Entity(indices = [Index("uid", unique = true)])
data class WorkoutTemplate(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uid: String = newUid(),
    val name: String,
    val sportId: String = "muscu",
    val items: String = "[]",
    val position: Int = 0,
)

@Serializable
@Entity(indices = [Index("workoutId"), Index("exerciseId")])
data class ExerciseSet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val exerciseId: Long,
    val setIndex: Int,
    val reps: Int,
    val weightKg: Double,
    val rpe: Int? = null,
    val restSec: Int = 0,
    val doneAt: Long,
)

@Serializable
@Entity(indices = [Index(value = ["scope", "kind"], unique = true)])
data class PersonalRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** « ex:12 » pour un exercice, « sport:course » pour un sport. */
    val scope: String,
    val kind: String,
    val value: Double,
    val detail: String,
    val workoutId: Long,
    val at: Long,
)

@Serializable
@Entity
data class TimerSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,
    val startedAt: Long,
    val plannedMs: Long,
    val actualMs: Long,
    val label: String = "",
)

@Serializable
@Entity(indices = [Index("uid", unique = true), Index("bedAt")])
data class SleepSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uid: String = newUid(),
    val bedAt: Long,
    /** Endormissement estimé, facultatif. */
    val asleepAt: Long? = null,
    /** Nul tant que la nuit est en cours. */
    val wakeAt: Long? = null,
    val awakenings: Int? = null,
    val awakeMin: Int = 0,
    val quality: Int? = null,
    val energy: Int? = null,
    val nap: Boolean = false,
    val notes: String = "",
    val origin: Origin = Origin.DECLARED,
    /** Phases fournies par un appareil compatible, sinon vide. Format « début-fin-type;… ». */
    @ColumnInfo(defaultValue = "") val stages: String = "",
)

@Serializable
@Entity(indices = [Index("uid", unique = true), Index("at")])
data class WaterEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uid: String = newUid(),
    val at: Long,
    val ml: Int,
    val container: String = "",
)

@Serializable
@Entity
data class WaterContainer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val ml: Int,
    val icon: String,
    val position: Int,
)

@Serializable
@Entity
data class DailyFeeling(
    @PrimaryKey val day: String,
    val energy: Int? = null,
    val soreness: Int? = null,
    val rest: Boolean = false,
    val note: String = "",
    val bedPlanMin: Int? = null,
)

@Serializable
@Entity
data class Reminder(
    @PrimaryKey val id: String,
    val label: String,
    val minute: Int,
    val enabled: Boolean = false,
    /** Bit 0 = lundi. */
    val days: Int = 127,
    /** Pour l'eau : silence si un verre a été noté depuis ce nombre d'heures. */
    val quietHours: Int = 0,
)

@Serializable
@Entity(indices = [Index("workoutUid")])
data class TrackPoint(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutUid: String,
    val activeMs: Long,
    val lat: Double,
    val lon: Double,
    val alt: Double? = null,
    val accuracy: Float,
    /** Change après chaque pause : les segments ne sont pas reliés. */
    val segment: Int = 0,
)

@Serializable
@Entity(indices = [Index("workoutUid")])
data class Lap(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutUid: String,
    val number: Int,
    val activeMs: Long,
    val distanceM: Double?,
)
