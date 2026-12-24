package app.lockin

import app.lockin.data.Block
import app.lockin.data.Category
import app.lockin.data.DayTemplate
import app.lockin.data.Goal
import app.lockin.data.Planner
import app.lockin.data.Seeds
import app.lockin.data.Settings
import app.lockin.data.Status
import app.lockin.data.WeekSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PlannerTest {
    private fun b(id: Long, start: Int, len: Int, c: Category, fixed: Boolean = false, status: String = Status.TODO) =
        Block(id = id, title = "b$id", category = c.name, startMin = start, durationMin = len, fixed = fixed, status = status)

    private val evening = listOf(
        b(1, 510, 510, Category.COURS, fixed = true),
        b(2, 18 * 60, 60, Category.ECOLE),
        b(3, 20 * 60, 40, Category.REPOS, fixed = true),
        b(4, 20 * 60 + 45, 60, Category.BOUTIQUE),
    )

    @Test fun `19h50 sans avoir commence les devoirs de 18h propose une reprise`() {
        val n = Planner.now(evening, 19 * 60 + 50, workedToday = false)
        assertEquals(2L, n.late?.id)
    }

    @Test fun `pas de reprise si une seance a deja eu lieu ou pendant les cours`() {
        assertNull(Planner.now(evening, 19 * 60 + 50, workedToday = true).late)
        assertNull(Planner.now(evening, 10 * 60, workedToday = false).late)
    }

    @Test fun `une activite faite ou passee n'est plus proposee`() {
        val done = evening.map { if (it.id == 2L) it.copy(status = Status.DONE) else it }
        assertNull(Planner.now(done, 19 * 60 + 50, false).late)
    }

    @Test fun `la reorganisation commence maintenant et ne chevauche rien`() {
        val r = Planner.replan(evening, evening[1], 19 * 60 + 50, 10, 23 * 60)
        val open = r.kept.filter { it.endMin > 19 * 60 + 50 }.sortedBy { it.startMin }
        assertEquals(19 * 60 + 50, open.first { it.id == 2L }.startMin)
        assertEquals(20 * 60, open.first { it.id == 3L }.startMin)
        open.zipWithNext().forEach { (x, y) -> assertTrue("${x.title} chevauche ${y.title}", x.endMin <= y.startMin) }
        assertTrue(r.tomorrow.isEmpty())
    }

    @Test fun `ce qui ne tient pas avant le coucher passe a demain`() {
        val r = Planner.replan(evening, evening[1], 22 * 60 + 40, 15, 23 * 60)
        assertEquals(listOf(4L), r.tomorrow.map { it.id })
        assertTrue(r.kept.none { it.open && !it.fixed && it.endMin > 23 * 60 })
    }

    @Test fun `reporter ne bouge pas les activites fixes`() {
        val l = Planner.postpone(evening, evening[1], 30, 19 * 60 + 50)
        assertEquals(20 * 60 + 20, l.first { it.id == 2L }.startMin)
        assertEquals(20 * 60, l.first { it.id == 3L }.startMin)
        assertEquals(21 * 60 + 15, l.first { it.id == 4L }.startMin)
    }

    @Test fun `semaines A et B alternent, y compris avant la reference`() {
        val ref = LocalDate.of(2027, 1, 11)
        val s = Settings(abWeeks = true, weekARef = ref.toEpochDay())
        assertEquals("A", Planner.weekLetter(ref.plusDays(6), s))
        assertEquals("B", Planner.weekLetter(ref.plusDays(7), s))
        assertEquals("B", Planner.weekLetter(ref.minusDays(1), s))
        assertEquals("A", Planner.weekLetter(ref.plusDays(7), s.copy(abWeeks = false)))
    }

    @Test fun `une date ajustee remplace la journee type`() {
        val day = LocalDate.of(2027, 1, 13)
        val all = listOf(b(1, 60, 30, Category.PERSO).copy(templateId = 9), b(2, 90, 30, Category.PERSO).copy(day = day.toEpochDay()))
        val slots = listOf(WeekSlot("A", 3, 9))
        assertEquals(listOf(1L), Planner.blocksFor(day, Settings(), all, slots, emptySet()).map { it.id })
        assertEquals(listOf(2L), Planner.blocksFor(day, Settings(), all, slots, setOf(day.toEpochDay())).map { it.id })
    }

    @Test fun `la progression ne s'invente pas`() {
        val run = Seeds.goals.first { it.category == "SPORT" }
        assertNull(run.startValue)
        assertNull(Planner.fraction(run, null))
        val school = Goal(category = "ECOLE", title = "Moyenne", unit = "/20", startValue = 12.0, target = 15.0, steps = "13; 14")
        assertEquals(0f, Planner.fraction(school, 12.0)!!, 0.001f)
        assertEquals(1f / 3f, Planner.fraction(school, 13.0)!!, 0.001f)
        assertEquals(listOf(12.0, 13.0, 14.0, 15.0), Planner.steps(school))
    }

    @Test fun `un objectif qui descend a des etapes qui descendent`() {
        val g = Goal(category = "SPORT", title = "10 km", startValue = 58.0, target = 50.0)
        val s = Planner.steps(g)
        assertEquals(58.0, s.first(), 0.0); assertEquals(50.0, s.last(), 0.0)
        assertEquals(s.sortedDescending(), s)
        assertEquals(0.5f, Planner.fraction(g, 54.0)!!, 0.001f)
    }

    @Test fun `les journees d'exemple ne se chevauchent pas`() {
        Seeds.week(Settings()).forEach { (name, l) ->
            l.sortedBy { it.startMin }.zipWithNext().forEach { (x, y) -> assertTrue("$name : ${x.title} / ${y.title}", x.endMin <= y.startMin) }
        }
        assertNotNull(DayTemplate(name = "x")); assertFalse(Seeds.challenges.isEmpty())
    }

    @Test fun `le point revient tous les trois jours`() {
        assertTrue(Planner.checkDue(103, 100, 3)); assertTrue(!Planner.checkDue(102, 100, 3)); assertTrue(!Planner.checkDue(200, 100, 0))
    }

    @Test fun `la projection suit la pente mesurée et se tait sinon`() {
        assertEquals(30L, Planner.projection(listOf(0L to 10.0, 10L to 11.0, 20L to 12.0), 13.0))
        assertEquals(null, Planner.projection(listOf(0L to 10.0, 10L to 11.0), 13.0))
        assertEquals(null, Planner.projection(listOf(0L to 12.0, 10L to 11.0, 20L to 10.0), 13.0))
        assertEquals(null, Planner.projection(listOf(0L to 10.0, 1L to 11.0, 2L to 12.0), 13.0))
    }

    @Test fun `le widget avance de cinq en cinq`() {
        val w = app.lockin.widget.TimerWidget
        assertEquals(15, w.step(10, 1)); assertEquals(5, w.step(10, -1)); assertEquals(1, w.step(5, -1)); assertEquals(5, w.step(1, 1))
        assertEquals(15, w.step(12, 1)); assertEquals(10, w.step(12, -1)); assertEquals(180, w.step(180, 1))
    }
}
