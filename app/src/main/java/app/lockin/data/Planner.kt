package app.lockin.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.max
import kotlin.math.min

/** Règles de temps, sans dépendance Android : testées à part. */
object Planner {

    fun monday(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun weekLetter(day: LocalDate, s: Settings): String {
        if (!s.abWeeks) return "A"
        val weeks = (monday(day).toEpochDay() - monday(LocalDate.ofEpochDay(s.weekARef)).toEpochDay()) / 7
        return if (Math.floorMod(weeks, 2L) == 0L) "A" else "B"
    }

    /** Les activités d'une date : la version ajustée si elle existe, sinon la journée type. */
    fun blocksFor(
        day: LocalDate,
        settings: Settings,
        blocks: List<Block>,
        slots: List<WeekSlot>,
        custom: Set<Long>,
    ): List<Block> {
        val epoch = day.toEpochDay()
        if (epoch in custom) return blocks.filter { it.day == epoch }.sortedBy { it.startMin }
        val letter = weekLetter(day, settings)
        val slot = slots.firstOrNull { it.week == letter && it.weekday == day.dayOfWeek.value }
            ?: slots.firstOrNull { it.week == "A" && it.weekday == day.dayOfWeek.value }
            ?: return emptyList()
        return blocks.filter { it.templateId == slot.templateId }.sortedBy { it.startMin }
    }

    /** Ce que l'accueil doit montrer à un instant donné. */
    data class Now(
        val current: Block?,
        val next: Block?,
        /** Travail prévu plus tôt et pas commencé. */
        val late: Block?,
    )

    private const val LATE_AFTER = 30

    fun now(blocks: List<Block>, minute: Int, workedToday: Boolean): Now {
        val open = blocks.filter { it.open }
        val running = open.lastOrNull { minute >= it.startMin && minute < it.endMin && it.cat != Category.COURS }
            ?: open.lastOrNull { minute >= it.startMin && minute < it.endMin }
        val late = if (workedToday) null else open
            .filter { it.cat.work && !it.fixed && it.startMin + min(LATE_AFTER, it.durationMin) <= minute }
            .maxByOrNull { priority(it) * 10_000 - it.startMin }
        val upcoming = open.filter { it.startMin > minute }.sortedBy { it.startMin }
        val current = running ?: upcoming.firstOrNull()
        val next = upcoming.firstOrNull { it.id != current?.id }
        return Now(current, next, late?.takeIf { running?.cat != Category.COURS })
    }

    private fun priority(b: Block) = when (b.cat) {
        Category.ECOLE -> 3
        Category.BOUTIQUE -> 2
        else -> 1
    }

    data class Replan(val kept: List<Block>, val tomorrow: List<Block>)

    /**
     * Refait la suite de la journée à partir de maintenant. L'action choisie commence tout de suite pour
     * [minutes]. Les activités fixes à venir ne bougent pas. Le reste s'insère dans les trous, raccourci si
     * besoin (jamais sous 10 min) ; ce qui ne tient pas avant le coucher est proposé pour demain.
     */
    fun replan(blocks: List<Block>, action: Block, minute: Int, minutes: Int, bedtime: Int): Replan {
        val end = if (bedtime <= 4 * 60) 24 * 60 else bedtime
        val settled = blocks.filter { !it.open }
        val open = blocks.filter { it.open && it.id != action.id }
        val past = open.filter { it.fixed && it.endMin <= minute }
        val fixed = open.filter { it.fixed && it.endMin > minute }.sortedBy { it.startMin }
        val flexible = open.filter { !it.fixed }
            .sortedWith(compareByDescending<Block> { priority(it) }.thenBy { it.startMin })

        val placed = mutableListOf(action.copy(startMin = minute, durationMin = minutes))
        val busy = (fixed.map { it.startMin to it.endMin } + (minute to minute + minutes)).toMutableList()
        val tomorrow = mutableListOf<Block>()

        for (b in flexible) {
            val earliest = max(minute, if (b.startMin > minute) b.startMin else minute)
            val slot = findSlot(busy, earliest, end, b.durationMin)
                ?: findSlot(busy, minute, end, b.durationMin)
                ?: findSlot(busy, minute, end, max(10, b.durationMin / 2))
            if (slot == null) {
                tomorrow += b
            } else {
                placed += b.copy(startMin = slot.first, durationMin = slot.second)
                busy += slot.first to slot.first + slot.second
            }
        }
        return Replan((settled + past + fixed + placed).sortedBy { it.startMin }, tomorrow)
    }

    private fun findSlot(busy: List<Pair<Int, Int>>, from: Int, end: Int, length: Int): Pair<Int, Int>? {
        var t = from
        for ((s, e) in busy.sortedBy { it.first }) {
            if (e <= t) continue
            if (s - t >= length) return t to length
            t = max(t, e)
        }
        return if (end - t >= length) t to length else null
    }

    /** Décale l'action et tout ce qui la suit (hors activités fixes). */
    fun postpone(blocks: List<Block>, target: Block, by: Int, minute: Int): List<Block> {
        val base = max(target.startMin, minute)
        return blocks.map { b ->
            when {
                b.id == target.id -> b.copy(startMin = min(base + by, 24 * 60 - 5))
                b.open && !b.fixed && b.startMin > target.startMin && b.startMin < base + by + target.durationMin ->
                    b.copy(startMin = min(b.startMin + by, 24 * 60 - 5))
                else -> b
            }
        }.sortedBy { it.startMin }
    }

    /** Taille réaliste de l'action pour le temps annoncé. */
    fun adapt(category: Category, detail: String, minutes: Int): String = when {
        minutes <= 5 -> when (category) {
            Category.ECOLE -> "Ouvre le cahier et relis une seule page."
            Category.BOUTIQUE -> "Ouvre la boutique et note le prochain blocage."
            else -> "Prépare tout et fais le premier geste."
        }
        minutes <= 10 -> detail.ifBlank { "Une seule chose, du début à la fin." }
        minutes <= 20 -> if (detail.isBlank()) "Une étape complète, puis tu décides."
        else "$detail Puis une première mise en pratique."
        else -> if (detail.isBlank()) "Un vrai bloc : deux étapes, téléphone loin."
        else "$detail Puis va jusqu'au bout de l'exercice."
    }

    /** Étapes entre départ et cible : celles saisies, sinon un découpage régulier. */
    fun steps(goal: Goal): List<Double> {
        val start = goal.startValue
        val typed = goal.steps.split(';', '|').mapNotNull { it.trim().replace(',', '.').toDoubleOrNull() }
        if (start == null) return (typed + goal.target).distinct()
        val asc = goal.target >= start
        val between = typed.filter { if (asc) it > start && it < goal.target else it < start && it > goal.target }
        val inner = between.ifEmpty { (1..3).map { round(start + (goal.target - start) * it / 4.0, goal.target - start) } }
        val all = (listOf(start) + inner + goal.target).distinct()
        return if (asc) all.sorted() else all.sortedDescending()
    }

    private fun round(v: Double, span: Double): Double {
        val q = when {
            Math.abs(span) >= 1000 -> 50.0
            Math.abs(span) >= 100 -> 5.0
            Math.abs(span) >= 8 -> 1.0
            else -> 0.25
        }
        return Math.round(v / q) * q
    }

    /** Avancement réel, de 0 à 1. Null si rien n'a encore été mesuré. */
    fun fraction(goal: Goal, current: Double?): Float? {
        val start = goal.startValue ?: return null
        val now = current ?: return null
        val span = goal.target - start
        if (span == 0.0) return 1f
        return ((now - start) / span).toFloat().coerceIn(0f, 1f)
    }

    /** Faut-il demander où on en est aujourd'hui ? */
    fun checkDue(today: Long, last: Long, every: Int) = every > 0 && today - last >= every

    /**
     * Jour où la cible serait atteinte en gardant le rythme mesuré (droite des moindres carrés). Null si moins de trois
     * mesures étalées sur une semaine, ou si la tendance ne va pas vers la cible.
     */
    fun projection(points: List<Pair<Long, Double>>, target: Double): Long? {
        if (points.size < 3) return null
        val x0 = points.minOf { it.first }
        if (points.maxOf { it.first } - x0 < 7) return null
        val xs = points.map { (it.first - x0).toDouble() }
        val ys = points.map { it.second }
        val mx = xs.average(); val my = ys.average()
        val den = xs.sumOf { (it - mx) * (it - mx) }
        val slope = xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) } / den
        val last = points.maxBy { it.first }
        val left = target - last.second
        if (slope == 0.0 || left == 0.0 || (left > 0) != (slope > 0)) return null
        val days = left / slope
        return if (days > 3650) null else last.first + Math.ceil(days).toLong()
    }
}
