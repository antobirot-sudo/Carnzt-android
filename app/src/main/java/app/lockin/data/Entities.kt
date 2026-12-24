package app.lockin.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** Univers d'une activité ou d'un objectif. */
enum class Category(val label: String, val work: Boolean) {
    ECOLE("École", true),
    BOUTIQUE("Boutique", true),
    SPORT("Sport", false),
    PERSO("Projets", true),
    AMIS("Amis", false),
    SCOUT("Scouts", false),
    REPOS("Repos", false),
    COURS("Cours", false);

    companion object {
        fun of(name: String) = entries.firstOrNull { it.name == name } ?: PERSO
        /** Catégories qu'on peut poursuivre sur plusieurs semaines. */
        val goals = listOf(ECOLE, BOUTIQUE, SPORT, PERSO, AMIS, SCOUT)
    }
}

@Serializable
@Entity(tableName = "arc")
data class Arc(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startDay: Long,
    val endDay: Long,
    val photo: String,
)

@Serializable
@Entity(tableName = "goal")
data class Goal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val title: String,
    val unit: String = "",
    /** Valeur de départ. Null tant que l'utilisateur n'a rien mesuré : rien n'est inventé. */
    val startValue: Double? = null,
    val target: Double,
    val steps: String = "",
    val deadline: Long? = null,
    val motivation: String = "",
    val photo: String? = null,
    val nextAction: String = "",
    val nextDetail: String = "",
    val position: Int = 0,
) {
    val cat get() = Category.of(category)
}

@Serializable
@Entity(tableName = "progress", indices = [Index("goalId")])
data class Progress(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    val value: Double,
    val note: String = "",
    val photo: String? = null,
    val createdAt: Long,
)

/** Une journée type. */
@Serializable
@Entity(tableName = "day_template")
data class DayTemplate(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)

/** Quelle journée type pour quel jour, en semaine A ou B. */
@Serializable
@Entity(tableName = "week_slot", primaryKeys = ["week", "weekday"])
data class WeekSlot(val week: String, val weekday: Int, val templateId: Long)

/**
 * Une activité. Elle appartient soit à une journée type ([templateId]), soit à une date précise ([day])
 * dès que cette date a été ajustée.
 */
@Serializable
@Entity(tableName = "block", indices = [Index("templateId"), Index("day")])
data class Block(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val templateId: Long? = null,
    val day: Long? = null,
    val title: String,
    val detail: String = "",
    val category: String,
    val startMin: Int,
    val durationMin: Int,
    val photo: String? = null,
    val goalId: Long? = null,
    /** Une activité fixe (cours, repas) n'est jamais déplacée par la réorganisation. */
    val fixed: Boolean = false,
    val status: String = Status.TODO,
) {
    val cat get() = Category.of(category)
    val endMin get() = startMin + durationMin
    val open get() = status == Status.TODO
}

object Status {
    const val TODO = "TODO"
    const val DONE = "DONE"
    const val SKIPPED = "SKIPPED"
}

/** Marque une date dont les activités ont été copiées pour être ajustées. */
@Serializable
@Entity(tableName = "custom_day")
data class CustomDay(@PrimaryKey val day: Long)

@Serializable
@Entity(tableName = "session", indices = [Index("startedAt")])
data class Session(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val category: String,
    val goalId: Long? = null,
    val chrono: Boolean = false,
    val plannedMs: Long,
    val actualMs: Long,
    val startedAt: Long,
    val endedAt: Long,
    val completed: Boolean,
)

@Serializable
@Entity(tableName = "challenge")
data class Challenge(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val detail: String,
    val theme: String,
    val photo: String,
    val custom: Boolean = false,
    val doneCount: Int = 0,
)

/** Le grand défi retenu pour une semaine (clé : lundi). */
@Serializable
@Entity(tableName = "week_challenge")
data class WeekChallenge(
    @PrimaryKey val monday: Long,
    val challengeId: Long,
    val day: Long? = null,
    val minute: Int? = null,
    val doneAt: Long? = null,
)

@Serializable
@Entity(tableName = "memory", indices = [Index("day")])
data class Memory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val photo: String,
    val caption: String = "",
    val day: Long,
    val goalId: Long? = null,
    val challengeId: Long? = null,
    val ratio: Float = 1f,
    val createdAt: Long,
)
