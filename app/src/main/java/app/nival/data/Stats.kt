package app.nival.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class Period(val label: String, val days: Int) {
    WEEK("7 jours", 7), TWO("14 jours", 14), MONTH("30 jours", 30), QUARTER("3 mois", 91), YEAR("Année", 365)
}

/** Un intervalle de dates, bornes comprises. */
data class Span(val from: LocalDate, val to: LocalDate) {
    val days get() = ChronoUnit.DAYS.between(from, to).toInt() + 1
    operator fun contains(d: LocalDate) = d >= from && d <= to
}

data class Bucket(val label: String, val span: Span)

/** Nul veut dire « pas de donnée » et s'affiche comme tel ; zéro est une vraie valeur. */
data class Report(
    val period: Period,
    val span: Span,
    val previous: Span,
    val buckets: List<Bucket>,
    val sessions: Int,
    val sportMin: Int,
    val previousSportMin: Int?,
    val previousSessions: Int?,
    val sportByBucket: List<Int?>,
    val activities: List<ActivityShare>,
    val restDays: Int,
    val sleepByBucket: List<Int?>,
    val sleepAvg: Int?,
    val previousSleepAvg: Int?,
    val inBedAvg: Int?,
    val bedAvg: Int?,
    val wakeAvg: Int?,
    val bedSpread: Int?,
    val energyAvg: Double?,
    val waterByBucket: List<Int?>,
    val waterAvg: Int?,
    val previousWaterAvg: Int?,
    val waterDays: Int,
    val waterByHour: List<Int>,
)

data class ActivityShare(val sportId: String, val minutes: Int, val sessions: Int, val distanceM: Double?, val activeWithDistance: Long)

/** Comparaison d'un exercice à deux semaines d'écart, dans des conditions comparables. */
data class Fortnight(
    val exercise: Exercise,
    val before: ExerciseSet,
    val now: ExerciseSet,
    val daysApart: Int,
    val sameLoad: Boolean,
) {
    val repsGain get() = now.reps - before.reps
    val kgGain get() = now.weightKg - before.weightKg
    fun headline(): String =
        if (sameLoad) (if (exercise.bodyweight && now.weightKg == 0.0) "" else "${F.kg(now.weightKg)} kg · ") + "${before.reps} → ${now.reps} reps"
        else "${now.reps} reps · ${F.kg(before.weightKg)} → ${F.kg(now.weightKg)} kg"

    fun sentence(): String = when {
        sameLoad && repsGain > 0 -> "$repsGain ${if (repsGain > 1) "répétitions supplémentaires" else "répétition supplémentaire"}"
        sameLoad && repsGain == 0 -> "Performance identique"
        sameLoad -> "${-repsGain} ${if (repsGain < -1) "répétitions" else "répétition"} de moins"
        kgGain > 0 -> "+${F.kg(kgGain)} kg à répétitions égales"
        else -> "−${F.kg(-kgGain)} kg à répétitions égales"
    }
}

data class ExerciseDay(val date: LocalDate, val topKg: Double, val topReps: Int, val volume: Double, val sets: Int)

object Stats {
    /** Sommeil estimé : du moment d'endormissement (ou du coucher) au réveil, moins le temps éveillé déclaré. */
    fun asleepMin(s: SleepSession): Int? {
        val wake = s.wakeAt ?: return null
        return ((wake - (s.asleepAt ?: s.bedAt)) / 60_000.0).roundToInt().minus(s.awakeMin).coerceAtLeast(0)
    }

    fun inBedMin(s: SleepSession): Int? = s.wakeAt?.let { ((it - s.bedAt) / 60_000.0).roundToInt() }

    /** Une nuit appartient au jour du réveil. */
    fun nightDate(s: SleepSession, zone: ZoneId = ZoneId.systemDefault()): LocalDate = (s.wakeAt ?: s.bedAt).date(zone)

    fun minutes(w: Workout): Int = (w.activeMs / 60_000.0).roundToInt()

    fun span(period: Period, day: LocalDate): Span =
        if (period == Period.WEEK) day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).let { Span(it, it.plusDays(6)) }
        else if (period == Period.YEAR) Span(day.withDayOfMonth(1).minusMonths(11), day) // douze mois entiers, celui en cours compris
        else Span(day.minusDays(period.days - 1L), day)

    fun buckets(period: Period, span: Span): List<Bucket> = when (period) {
        Period.WEEK, Period.TWO, Period.MONTH -> (0 until span.days).map { i ->
            val d = span.from.plusDays(i.toLong())
            Bucket(if (period == Period.MONTH) d.dayOfMonth.toString() else "LMMJVSD"[d.dayOfWeek.value - 1].toString(), Span(d, d))
        }
        Period.QUARTER -> (0 until 13).map { i -> span.from.plusDays(i * 7L).let { Bucket(F.dayMonth(it), Span(it, it.plusDays(6))) } }
        Period.YEAR -> (11 downTo 0).map { i ->
            val m = span.to.withDayOfMonth(1).minusMonths(i.toLong())
            Bucket("JFMAMJJASOND"[m.monthValue - 1].toString(), Span(maxOf(m, span.from), minOf(m.plusMonths(1).minusDays(1), span.to)))
        }
    }

    /** Moyenne circulaire de minutes dans la journée : 23 h 50 et 0 h 10 donnent minuit. */
    fun clockMean(minutes: List<Int>): Int? {
        if (minutes.isEmpty()) return null
        var x = 0.0; var y = 0.0
        minutes.forEach { val a = it / 1440.0 * 2 * Math.PI; x += Math.cos(a); y += Math.sin(a) }
        if (abs(x) < 1e-9 && abs(y) < 1e-9) return null
        return ((Math.atan2(y, x) / (2 * Math.PI) * 1440).roundToInt() + 1440) % 1440
    }

    /** Écart habituel autour de l'heure moyenne, en minutes. Il faut au moins trois nuits pour en parler. */
    fun clockSpread(minutes: List<Int>): Int? {
        if (minutes.size < 3) return null
        val m = clockMean(minutes) ?: return null
        return sqrt(minutes.map { v -> var d = abs(v - m); if (d > 720) d = 1440 - d; (d * d).toDouble() }.average()).roundToInt()
    }

    private fun List<Int>.mean(): Int? = if (isEmpty()) null else average().roundToInt()

    fun report(
        period: Period, day: LocalDate, today: LocalDate,
        workouts: List<Workout>, sleeps: List<SleepSession>, waters: List<WaterEntry>, feelings: List<DailyFeeling>,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Report {
        val span = span(period, day)
        // Une semaine en cours se compare aux mêmes jours de la semaine d'avant.
        val elapsed = if (today in span) ChronoUnit.DAYS.between(span.from, today).toInt() + 1 else span.days
        val previous = Span(span.from.minusDays(span.days.toLong()), span.from.minusDays((span.days - elapsed + 1).toLong()))
        val buckets = buckets(period, span)

        val byDay = workouts.groupBy { it.startedAt.date(zone) }
        val here = workouts.filter { it.startedAt.date(zone) in span }
        val before = workouts.filter { it.startedAt.date(zone) in previous }
        val first = workouts.minOfOrNull { it.startedAt.date(zone) }
        val nights = sleeps.filter { !it.nap && it.wakeAt != null }.groupBy { nightDate(it, zone) }
        fun nightsIn(s: Span) = nights.filterKeys { it in s }.values.flatten()
        fun sleepAvg(s: Span) = nights.filterKeys { it in s }.values.map { l -> l.sumOf { asleepMin(it) ?: 0 } }.mean()
        val glasses = waters.groupBy { it.at.date(zone) }
        fun waterAvg(s: Span) = glasses.filterKeys { it in s }.values.map { l -> l.sumOf { it.ml } }.mean()
        val inSpan = nightsIn(span)
        val beds = inSpan.map { it.bedAt.time(zone).let { t -> t.hour * 60 + t.minute } }

        return Report(
            period, span, previous, buckets,
            sessions = here.size,
            sportMin = here.sumOf { minutes(it) },
            previousSportMin = if (first == null || first > previous.to) null else before.sumOf { minutes(it) },
            previousSessions = if (first == null || first > previous.to) null else before.size,
            sportByBucket = buckets.map { b ->
                // Un jour futur ou antérieur à la toute première séance n'est pas un zéro.
                if (b.span.from > today || first == null || b.span.to < first) null
                else byDay.filterKeys { it in b.span }.values.flatten().sumOf { minutes(it) }
            },
            activities = here.groupBy { it.sportId }.map { (id, l) ->
                val d = l.filter { it.distanceM != null }
                ActivityShare(id, l.sumOf { minutes(it) }, l.size, if (d.isEmpty()) null else d.sumOf { it.distanceM!! }, d.sumOf { it.activeMs })
            }.sortedByDescending { it.minutes },
            restDays = (0 until elapsed).count { byDay[span.from.plusDays(it.toLong())] == null },
            sleepByBucket = buckets.map { sleepAvg(it.span) },
            sleepAvg = sleepAvg(span),
            previousSleepAvg = sleepAvg(previous),
            inBedAvg = inSpan.mapNotNull { inBedMin(it) }.mean(),
            bedAvg = clockMean(beds),
            wakeAvg = clockMean(inSpan.map { it.wakeAt!!.time(zone).let { t -> t.hour * 60 + t.minute } }),
            bedSpread = clockSpread(beds),
            energyAvg = (inSpan.mapNotNull { it.energy } + feelings.filter { LocalDate.parse(it.day) in span }.mapNotNull { it.energy }).let { if (it.isEmpty()) null else it.average() },
            waterByBucket = buckets.map { waterAvg(it.span) },
            waterAvg = waterAvg(span),
            previousWaterAvg = waterAvg(previous),
            waterDays = glasses.keys.count { it in span },
            waterByHour = IntArray(24).also { h -> glasses.filterKeys { it in span }.values.flatten().forEach { h[it.at.time(zone).hour] += it.ml } }.toList(),
        )
    }

    /** Meilleure série : la plus lourde, puis la plus longue. */
    private val best = compareBy<ExerciseSet>({ it.weightKg }, { it.reps })

    /**
     * Deux séances sont comparables si l'écart est proche de quatorze jours (10 à 21) et si la charge est la même,
     * ou à défaut si le nombre de répétitions est le même. Sinon, on se tait.
     */
    fun fortnight(ex: Exercise, sets: List<ExerciseSet>, zone: ZoneId = ZoneId.systemDefault()): Fortnight? {
        val days = sets.filter { it.exerciseId == ex.id }.groupBy { it.doneAt.date(zone) }.toSortedMap()
        if (days.size < 2) return null
        val last = days.lastKey()
        val candidates = days.keys.filter { ChronoUnit.DAYS.between(it, last) in 10..21 }
            .sortedBy { abs(ChronoUnit.DAYS.between(it, last) - 14) }
        val now = days.getValue(last)
        for (d in candidates) {
            val old = days.getValue(d)
            val gap = ChronoUnit.DAYS.between(d, last).toInt()
            val load = now.map { it.weightKg }.filter { w -> old.any { it.weightKg == w } }.maxOrNull()
            if (load != null) {
                val b = old.filter { it.weightKg == load }.maxBy { it.reps }; val n = now.filter { it.weightKg == load }.maxBy { it.reps }
                return Fortnight(ex, b, n, gap, true)
            }
            val reps = now.map { it.reps }.filter { r -> old.any { it.reps == r } }.maxOrNull()
            if (reps != null) {
                val b = old.filter { it.reps == reps }.maxBy { it.weightKg }; val n = now.filter { it.reps == reps }.maxBy { it.weightKg }
                return Fortnight(ex, b, n, gap, false)
            }
        }
        return null
    }

    fun history(exerciseId: Long, sets: List<ExerciseSet>, zone: ZoneId = ZoneId.systemDefault()): List<ExerciseDay> =
        sets.filter { it.exerciseId == exerciseId }.groupBy { it.doneAt.date(zone) }.toSortedMap().map { (d, l) ->
            val top = l.maxWith(best)
            ExerciseDay(d, top.weightKg, l.filter { it.weightKg == top.weightKg }.maxOf { it.reps }, l.sumOf { it.weightKg * it.reps }, l.size)
        }

    fun records(workouts: List<Workout>, sets: List<ExerciseSet>, exercises: List<Exercise>): List<PersonalRecord> {
        val out = mutableListOf<PersonalRecord>()
        val names = exercises.associateBy { it.id }
        sets.groupBy { it.exerciseId }.forEach { (id, l) ->
            val ex = names[id] ?: return@forEach
            val top = l.filter { it.reps > 0 }.maxWithOrNull(best) ?: return@forEach
            // À performance égale, le record garde sa première date.
            val s = l.filter { it.weightKg == top.weightKg && it.reps == top.reps }.minBy { it.doneAt }
            out += PersonalRecord(scope = "ex:$id", kind = "charge", value = s.weightKg, workoutId = s.workoutId, at = s.doneAt,
                detail = if (ex.bodyweight && s.weightKg == 0.0) "${s.reps} reps" else "${F.kg(s.weightKg)} kg × ${s.reps}")
        }
        workouts.filter { (it.distanceM ?: 0.0) > 0 }.groupBy { it.sportId }.forEach { (id, l) ->
            val far = l.maxBy { it.distanceM!! }
            out += PersonalRecord(scope = "sport:$id", kind = "distance", value = far.distanceM!!, detail = "${F.km(far.distanceM)} km", workoutId = far.id, at = far.startedAt)
        }
        return out
    }

    /**
     * Repères de sommeil de l'American Academy of Sleep Medicine (consensus 2016) :
     * 9 à 12 h de 6 à 12 ans, 8 à 10 h de 13 à 18 ans, 7 h ou plus chez l'adulte.
     */
    fun sleepRange(age: Int): IntRange = when {
        age <= 12 -> 540..720
        age <= 18 -> 480..600
        else -> 420..540
    }
}
