package app.nival.engine

/**
 * Juge la fluidité réelle : deux fenêtres de suite avec plus de [share] d'images au-delà de [lateMs] et la réponse est
 * vraie, une seule fois. Une saccade isolée, une ouverture ou un gros calcul ne suffisent donc pas.
 */
class Cadence(private val window: Int = 180, private val lateMs: Double = 34.0, private val share: Double = .4) {
    private var seen = 0; private var late = 0; private var bad = 0; private var told = false

    fun frame(ms: Double): Boolean {
        if (told) return false
        seen++; if (ms > lateMs) late++
        if (seen < window) return false
        bad = if (late > window * share) bad + 1 else 0; seen = 0; late = 0
        if (bad == 2) told = true
        return told
    }
}
