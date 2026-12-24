package app.lockin.timer

import kotlinx.serialization.Serializable

/** Repères de temps d'un instant : horloge murale, temps depuis le démarrage, numéro de démarrage. */
data class Instant(val wall: Long, val elapsed: Long, val boot: Int)

enum class Phase { RUNNING, PAUSED, FINISHED }

/**
 * L'état du minuteur ne contient jamais « il reste X » mais des repères absolus. Le temps restant se recalcule
 * donc exactement après une fermeture, un écran verrouillé ou un redémarrage.
 */
@Serializable
data class TimerState(
    val label: String,
    val category: String,
    val photo: String? = null,
    val goalId: Long? = null,
    val blockId: Long? = null,
    val day: Long,
    val chrono: Boolean = false,
    val totalMs: Long,
    /** Durée choisie au départ, avant les ajouts. */
    val plannedMs: Long,
    val doneMs: Long = 0,
    val phase: Phase = Phase.RUNNING,
    val sinceWall: Long,
    val sinceElapsed: Long,
    val boot: Int,
    val startedAt: Long,
    /** Séance déjà enregistrée, une fois terminée. */
    val sessionId: Long = 0,
) {
    fun elapsedMs(now: Instant): Long {
        if (phase != Phase.RUNNING) return doneMs
        val run = if (now.boot == boot && now.elapsed >= sinceElapsed) now.elapsed - sinceElapsed
        else (now.wall - sinceWall).coerceAtLeast(0)
        val all = doneMs + run
        return if (chrono) all else all.coerceAtMost(totalMs)
    }

    fun remainingMs(now: Instant): Long = (totalMs - elapsedMs(now)).coerceAtLeast(0)
    fun isOver(now: Instant) = !chrono && phase == Phase.RUNNING && remainingMs(now) <= 0L

    fun pause(now: Instant) = if (phase != Phase.RUNNING) this else copy(doneMs = elapsedMs(now), phase = Phase.PAUSED)
    fun resume(now: Instant) = if (phase == Phase.RUNNING) this else
        copy(phase = Phase.RUNNING, sinceWall = now.wall, sinceElapsed = now.elapsed, boot = now.boot, sessionId = sessionId)

    fun add(ms: Long) = copy(totalMs = totalMs + ms)
    fun finish(now: Instant) = copy(doneMs = elapsedMs(now), phase = Phase.FINISHED)
}
