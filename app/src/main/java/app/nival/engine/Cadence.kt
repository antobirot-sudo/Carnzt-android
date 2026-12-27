package app.nival.engine

/**
 * Dénivelé positif : l'altitude GPS tremble de plusieurs mètres, elle est donc lissée, et une montée ne compte qu'à
 * partir de [step] mètres au-dessus du dernier creux.
 */
class Climb(private val step: Double = 4.0, private val ease: Double = .25) {
    private var smooth: Double? = null; private var low = 0.0

    fun add(alt: Double): Double {
        val v = smooth?.let { it + (alt - it) * ease } ?: alt.also { low = it }; smooth = v
        if (v < low) low = v
        if (v - low < step) return 0.0
        return (v - low).also { low = v }
    }

    fun reset() { smooth = null }
}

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
