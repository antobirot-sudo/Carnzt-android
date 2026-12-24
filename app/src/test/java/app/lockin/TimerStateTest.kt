package app.lockin

import app.lockin.timer.Instant
import app.lockin.timer.Phase
import app.lockin.timer.TimerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerStateTest {
    private val min = 60_000L
    private fun at(ms: Long, boot: Int = 1, elapsed: Long = 500_000 + ms) = Instant(1_000_000_000 + ms, elapsed, boot)
    private val s = TimerState(label = "Français", category = "ECOLE", day = 0, totalMs = 10 * min, plannedMs = 10 * min,
        sinceWall = at(0).wall, sinceElapsed = at(0).elapsed, boot = 1, startedAt = at(0).wall)

    @Test fun `le temps passe meme sans l'application`() {
        assertEquals(6 * min, s.remainingMs(at(4 * min)))
        assertTrue(s.isOver(at(10 * min)))
        assertEquals(0, s.remainingMs(at(60 * min)))
        assertEquals(10 * min, s.finish(at(60 * min)).doneMs)
    }

    @Test fun `la pause gele le temps`() {
        val p = s.pause(at(3 * min))
        assertEquals(7 * min, p.remainingMs(at(50 * min)))
        val r = p.resume(at(50 * min))
        assertEquals(5 * min, r.remainingMs(at(52 * min)))
        assertEquals(p, p.pause(at(55 * min)))
    }

    @Test fun `changer l'heure du telephone ne fausse pas la seance`() {
        val now = at(2 * min).copy(wall = at(2 * min).wall + 3 * 3_600_000)
        assertEquals(8 * min, s.remainingMs(now))
    }

    @Test fun `un redemarrage s'appuie sur l'heure`() {
        assertEquals(5 * min, s.remainingMs(at(5 * min, boot = 2, elapsed = 20_000)))
    }

    @Test fun `cinq minutes de plus et prolongation`() {
        assertEquals(12 * min, s.add(5 * min).remainingMs(at(3 * min)))
        val over = s.finish(at(10 * min))
        assertEquals(Phase.FINISHED, over.phase)
        val again = over.copy(totalMs = over.elapsedMs(at(11 * min)) + 10 * min).resume(at(11 * min))
        assertEquals(10 * min, again.remainingMs(at(11 * min)))
        assertEquals(12 * min, again.elapsedMs(at(13 * min)))
    }

    @Test fun `le chronometre n'a pas de fin`() {
        val c = s.copy(chrono = true)
        assertFalse(c.isOver(at(300 * min)))
        assertEquals(300 * min, c.elapsedMs(at(300 * min)))
    }
}
