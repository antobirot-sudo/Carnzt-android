package app.nival.engine

import app.nival.data.Extra
import app.nival.data.PlanItem
import app.nival.data.SportKind
import kotlinx.serialization.Serializable

/** Les deux horloges du téléphone. [elapsed] ne dérive pas ; [wall] prend le relais après un redémarrage. */
data class Now(val elapsed: Long, val wall: Long, val boot: Int)

/** Temps qui s'écoule entre deux instants enregistrés : rien n'est compté image par image. */
@Serializable
data class Ticker(val baseMs: Long = 0, val elapsed: Long? = null, val wall: Long? = null, val boot: Int = 0) {
    val running get() = elapsed != null

    fun at(n: Now): Long {
        val e = elapsed ?: return baseMs
        val gone = if (n.boot == boot) n.elapsed - e else n.wall - (wall ?: n.wall)
        return baseMs + gone.coerceAtLeast(0)
    }

    fun start(n: Now) = if (running) this else copy(elapsed = n.elapsed, wall = n.wall, boot = n.boot)
    fun pause(n: Now) = Ticker(at(n))
}

@Serializable
data class LiveSet(val exerciseId: Long, val reps: Int, val weightKg: Double, val restSec: Int, val at: Long, val rpe: Int? = null)

@Serializable
data class LiveLap(val activeMs: Long, val distanceM: Double?)

/** Compte à rebours : repos entre deux séries ou minuteur libre. */
@Serializable
data class Countdown(val totalMs: Long, val ticker: Ticker, val label: String = "", val rest: Boolean = true, val startedAt: Long = 0) {
    fun left(n: Now) = (totalMs - ticker.at(n)).coerceAtLeast(0)
    fun done(n: Now) = ticker.at(n) >= totalMs
}

enum class PhaseKind(val label: String) { WARMUP("Échauffement"), WORK("Effort"), REST("Récupération"), COOL("Retour au calme"), OVER("Terminé") }

data class Phase(val kind: PhaseKind, val round: Int, val startMs: Long, val lengthMs: Long)

@Serializable
data class Intervals(val warmSec: Int = 300, val workSec: Int = 60, val restSec: Int = 60, val rounds: Int = 8, val coolSec: Int = 300) {
    val totalMs get() = (warmSec + rounds * (workSec + restSec) + coolSec) * 1000L

    fun phases(): List<Phase> {
        val out = mutableListOf<Phase>(); var t = 0L
        fun add(k: PhaseKind, r: Int, s: Int) { if (s > 0) { out += Phase(k, r, t, s * 1000L); t += s * 1000L } }
        add(PhaseKind.WARMUP, 0, warmSec)
        for (r in 1..rounds) { add(PhaseKind.WORK, r, workSec); add(PhaseKind.REST, r, restSec) }
        add(PhaseKind.COOL, 0, coolSec)
        return out
    }

    fun at(ms: Long): Phase = phases().firstOrNull { ms < it.startMs + it.lengthMs } ?: Phase(PhaseKind.OVER, 0, totalMs, 0)
}

/** La séance en cours, entière et sérialisable : l'app peut être coupée, elle repart d'ici. */
@Serializable
data class Live(
    val uid: String,
    val sportId: String,
    val sportName: String,
    val kind: SportKind,
    val type: String,
    val plannedMs: Long,
    val startedAt: Long,
    val ticker: Ticker,
    val laps: List<LiveLap> = emptyList(),
    val gps: Boolean = false,
    val distanceM: Double = 0.0,
    val ascentM: Double = 0.0,
    val lastAlt: Double? = null,
    val segment: Int = 0,
    val autoLapM: Int = 0,
    val templateId: Long? = null,
    val plan: List<PlanItem> = emptyList(),
    val index: Int = 0,
    val sets: List<LiveSet> = emptyList(),
    val intervals: Intervals? = null,
    /** Longueurs, voies, descentes… notées pendant la séance. */
    val extra: Extra = Extra(),
) {
    val current get() = plan.getOrNull(index)
    fun doneFor(exerciseId: Long) = sets.count { it.exerciseId == exerciseId }
    val distance get() = if (kind == SportKind.SWIM) extra.swimMeters.toDouble().takeIf { it > 0 } else distanceM.takeIf { gps && it > 0 }
}
