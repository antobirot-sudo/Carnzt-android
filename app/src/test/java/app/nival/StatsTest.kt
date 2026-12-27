package app.nival

import app.nival.data.Backup
import app.nival.data.BackupFile
import app.nival.data.Exercise
import app.nival.data.ExerciseSet
import app.nival.data.Extra
import app.nival.data.F
import app.nival.data.Json
import app.nival.data.Period
import app.nival.data.Seeds
import app.nival.data.SleepSession
import app.nival.data.Stats
import app.nival.data.SwimSet
import app.nival.data.WaterEntry
import app.nival.data.Workout
import app.nival.data.ms
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class StatsTest {
    private val z = ZoneId.of("Europe/Paris")
    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int = 0) = LocalDateTime.of(y, mo, d, h, mi).ms(z)
    private fun plain(s: String) = s.replace('\u202F', ' ')
    private fun run(start: Long, min: Int, km: Double? = null, sport: String = "course") = Workout(sportId = sport, type = "Endurance", startedAt = start, endedAt = start + min * 60_000L, activeMs = min * 60_000L, distanceM = km?.times(1000))
    private fun night(b: Long, w: Long, awake: Int = 0, nap: Boolean = false) = SleepSession(bedAt = b, wakeAt = w, awakeMin = awake, nap = nap)
    private fun set(ex: Long, d: LocalDate, reps: Int, kg: Double) = ExerciseSet(workoutId = 1, exerciseId = ex, setIndex = 1, reps = reps, weightKg = kg, doneAt = d.atTime(18, 0).ms(z))

    @Test fun `31 minutes a 5 min par km font 6,20 km`() {
        assertEquals("6,20", F.km(31.0 / 5.0 * 1000))
        assertEquals("5′00″", F.pace(31 * 60_000L, 6200.0))
        assertEquals("12,0", F.speed(31 * 60_000L, 6200.0))
        assertNull(F.pace(60_000, null)); assertNull(F.pace(60_000, 10.0))
    }

    @Test fun `de 22 h 06 a 6 h 30 la nuit dure 8 h 24 et appartient au reveil`() {
        val n = night(at(2027, 1, 12, 22, 6), at(2027, 1, 13, 6, 30))
        assertEquals("8 h 24", plain(F.hm(Stats.asleepMin(n)!!))); assertEquals(LocalDate.of(2027, 1, 13), Stats.nightDate(n, z))
        assertEquals(504 - 20, Stats.asleepMin(n.copy(awakeMin = 20))); assertEquals(504, Stats.inBedMin(n.copy(awakeMin = 20)))
        assertNull(Stats.asleepMin(n.copy(wakeAt = null)))
    }

    @Test fun `la nuit du changement d'heure compte les heures reelles`() {
        // 28 mars 2027 : 2 h devient 3 h, la nuit perd une heure.
        assertEquals(7 * 60, Stats.asleepMin(night(at(2027, 3, 27, 22), at(2027, 3, 28, 6))))
    }

    @Test fun `le total de la semaine egale la somme des seances`() {
        val l = listOf(run(at(2027, 1, 11, 18), 31, 6.2), run(at(2027, 1, 12, 18), 45, sport = "muscu"), run(at(2027, 1, 13, 7), 20, 4.0), run(at(2027, 1, 5, 18), 50))
        val r = Stats.report(Period.WEEK, LocalDate.of(2027, 1, 13), LocalDate.of(2027, 1, 13), l, emptyList(), emptyList(), emptyList(), z)
        assertEquals(96, r.sportMin); assertEquals(3, r.sessions); assertEquals(r.sportMin, r.sportByBucket.filterNotNull().sum()); assertEquals(r.sportMin, r.activities.sumOf { it.minutes })
        // Mercredi en cours : la semaine d'avant est coupée au même mercredi.
        assertEquals(LocalDate.of(2027, 1, 6), r.previous.to); assertEquals(50, r.previousSportMin); assertEquals(0, r.restDays)
        assertEquals(10200.0, r.activities.first { it.sportId == "course" }.distanceM!!, .01)
    }

    @Test fun `une absence de donnee n'est jamais un zero`() {
        val t = LocalDate.of(2027, 1, 13)
        val r = Stats.report(Period.WEEK, t, t, listOf(run(at(2027, 1, 12, 18), 30)), listOf(night(at(2027, 1, 11, 22), at(2027, 1, 12, 6))), listOf(WaterEntry(at = at(2027, 1, 13, 9), ml = 250)), emptyList(), z)
        assertEquals(listOf(null, 30, 0, null, null, null, null), r.sportByBucket)
        assertEquals(listOf(null, 480, null, null, null, null, null), r.sleepByBucket); assertEquals(480, r.sleepAvg)
        assertEquals(250, r.waterAvg); assertEquals(1, r.waterDays); assertNull(r.previousSportMin); assertNull(r.previousSleepAvg); assertNull(r.previousWaterAvg)
        val e = Stats.report(Period.YEAR, t, t, emptyList(), emptyList(), emptyList(), emptyList(), z)
        assertTrue(e.sportByBucket.all { it == null }); assertNull(e.sleepAvg); assertNull(e.waterAvg); assertEquals(12, e.buckets.size)
    }

    @Test fun `une seance a cheval sur minuit reste entiere le jour du depart`() {
        val w = run(at(2027, 1, 12, 23, 40), 45); val t = LocalDate.of(2027, 1, 13)
        val r = Stats.report(Period.WEEK, t, t, listOf(w), emptyList(), emptyList(), emptyList(), z)
        assertEquals(45, r.sportByBucket[1]); assertEquals(0, r.sportByBucket[2]); assertEquals(45, r.sportMin)
    }

    @Test fun `deux siestes n'entrent pas dans la moyenne des nuits`() {
        val t = LocalDate.of(2027, 1, 13)
        val r = Stats.report(Period.WEEK, t, t, emptyList(), listOf(night(at(2027, 1, 12, 22), at(2027, 1, 13, 6)), night(at(2027, 1, 13, 14), at(2027, 1, 13, 14, 20), nap = true)), emptyList(), emptyList(), z)
        assertEquals(480, r.sleepAvg)
    }

    @Test fun `les periodes couvrent exactement leurs jours`() {
        val d = LocalDate.of(2027, 1, 13)
        for (p in Period.entries) { val s = Stats.span(p, d); val b = Stats.buckets(p, s); assertEquals(s.from, b.first().span.from); assertEquals(s.to, b.last().span.to); assertEquals(s.days, b.sumOf { it.span.days }) }
    }

    @Test fun `l'heure moyenne passe minuit sans se tromper`() {
        assertEquals(0, Stats.clockMean(listOf(23 * 60 + 50, 10))); assertNull(Stats.clockMean(emptyList())); assertNull(Stats.clockSpread(listOf(1, 2))); assertEquals(0, Stats.clockSpread(listOf(1320, 1320, 1320)))
    }

    @Test fun `la comparaison a quatorze jours demande des conditions comparables`() {
        val e = Seeds.exercises.first(); val d = LocalDate.of(2027, 1, 13)
        val f = Stats.fortnight(e, listOf(set(e.id, d.minusDays(14), 8, 42.5), set(e.id, d.minusDays(7), 9, 42.5), set(e.id, d, 11, 42.5)), z)!!
        assertEquals("42,5 kg · 8 → 11 reps", f.headline()); assertEquals("3 répétitions supplémentaires", f.sentence()); assertEquals(14, f.daysApart)
        val g = Stats.fortnight(e, listOf(set(e.id, d.minusDays(14), 8, 40.0), set(e.id, d, 8, 42.5)), z)!!; assertFalse(g.sameLoad); assertEquals("+2,5 kg à répétitions égales", g.sentence())
        assertNull(Stats.fortnight(e, listOf(set(e.id, d.minusDays(14), 8, 40.0), set(e.id, d, 6, 45.0)), z)); assertNull(Stats.fortnight(e, listOf(set(e.id, d.minusDays(3), 8, 40.0), set(e.id, d, 9, 40.0)), z)); assertNull(Stats.fortnight(e, emptyList(), z))
    }

    @Test fun `le record garde sa premiere date`() {
        val e = Seeds.exercises.first(); val d = LocalDate.of(2027, 1, 1)
        val r = Stats.records(emptyList(), listOf(set(e.id, d, 8, 40.0), set(e.id, d.plusDays(9), 8, 40.0), set(e.id, d.plusDays(3), 12, 30.0)), listOf(e)).single()
        assertEquals("40 kg × 8", r.detail); assertEquals(d.atTime(18, 0).ms(z), r.at)
    }

    @Test fun `la distance nagee vient des longueurs`() { assertEquals(1000, Extra(poolM = 25, series = listOf(SwimSet(20, "Crawl"), SwimSet(20, "Dos"))).swimMeters) }

    @Test fun `le repere de sommeil suit l'age`() { assertEquals(480..600, Stats.sleepRange(15)); assertEquals(540..720, Stats.sleepRange(12)); assertEquals(420..540, Stats.sleepRange(30)) }

    @Test fun `une sauvegarde se relit a l'identique et tolere des champs inconnus`() {
        val f = BackupFile(exportedAt = 5, sports = Seeds.sports, exercises = Seeds.exercises, templates = Seeds.templates, workouts = listOf(run(1_000, 31, 6.2)), sleeps = listOf(night(1, 2)), waters = listOf(WaterEntry(at = 3, ml = 250)))
        val t = Json.encodeToString(f); assertEquals(f, Json.decodeFromString<BackupFile>(t)); assertEquals(f, Json.decodeFromString<BackupFile>(t.replaceFirst("{", "{\"nouveau\":1,")))
    }

    @Test fun `le tableau protege les separateurs`() {
        val s = Backup.csv(listOf(run(at(2027, 1, 11, 18), 31, 6.2).copy(notes = "froid; \"vent\"")), emptyList(), emptyList(), Seeds.sports, listOf(night(at(2027, 1, 12, 22, 6), at(2027, 1, 13, 6, 30))), listOf(WaterEntry(at = at(2027, 1, 13, 9), ml = 250)))
        assertTrue(s.contains("6,20")); assertTrue(s.contains("\"froid; \"\"vent\"\"\"")); assertTrue(s.contains("504")); assertEquals(4, s.trim().lines().size)
    }

    @Test fun `aucune charge de depart ne depasse la barre a vide`() { assertTrue(Seeds.exercises.all { it.weightKg <= 20.0 }); assertNotNull(Seeds.sports.firstOrNull { it.favorite }) }
}
