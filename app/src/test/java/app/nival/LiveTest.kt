package app.nival

import app.nival.data.Json
import app.nival.data.SportKind
import app.nival.engine.Countdown
import app.nival.engine.Intervals
import app.nival.engine.Live
import app.nival.engine.Now
import app.nival.engine.PhaseKind
import app.nival.engine.Reminders
import app.nival.engine.Ticker
import app.nival.data.Reminder
import app.nival.ui.kit.slideCompletes
import app.nival.ui.kit.waterVolume
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class LiveTest {
    private fun n(s: Long, boot: Int = 1, shift: Long = 0) = Now(s * 1000, 1_800_000_000_000 + s * 1000 + shift, boot)

    @Test fun `le chrono exclut les pauses`() {
        val t = Ticker().start(n(0)).pause(n(60)).start(n(100)); assertEquals(90_000, t.at(n(130))); assertEquals(60_000, Ticker().start(n(0)).pause(n(60)).at(n(999)))
    }

    @Test fun `changer l'heure du telephone ne change pas le chrono`() { assertEquals(60_000, Ticker().start(n(0)).at(n(60, shift = 3_600_000))) }

    @Test fun `apres un redemarrage l'horloge murale prend le relais`() {
        val t = Ticker().start(n(5_000)); assertEquals(300_000, t.at(Now(20_000, 1_800_000_000_000 + 5_300_000, 2)))
        assertEquals(0, t.at(Now(20_000, 1_700_000_000_000, 2)))
    }

    @Test fun `le repos finit pile et se rallonge`() {
        val c = Countdown(90_000, Ticker().start(n(0))); assertEquals(5_000, c.left(n(85))); assertTrue(c.done(n(90))); assertFalse(c.copy(totalMs = 105_000).done(n(90))); assertEquals(0, c.left(n(400)))
    }

    @Test fun `le fractionne enchaine ses phases`() {
        val i = Intervals(300, 60, 30, 2, 120); assertEquals(600_000, i.totalMs)
        assertEquals(PhaseKind.WARMUP, i.at(0).kind); assertEquals(PhaseKind.WORK, i.at(300_000).kind); assertEquals(PhaseKind.REST, i.at(360_000).kind); assertEquals(2, i.at(390_000).round); assertEquals(PhaseKind.COOL, i.at(480_000).kind); assertEquals(PhaseKind.OVER, i.at(600_000).kind)
        assertEquals(i.totalMs, i.phases().sumOf { it.lengthMs }); assertEquals(PhaseKind.WORK, i.copy(warmSec = 0).at(0).kind)
    }

    @Test fun `la seance en cours survit a la fermeture`() {
        val l = Live("u", "course", "Course", SportKind.DISTANCE, "Endurance", 2_400_000, 1, Ticker().start(n(0)), gps = true, distanceM = 1234.5, intervals = Intervals())
        assertEquals(l, Json.decodeFromString<Live>(Json.encodeToString(l)))
    }

    @Test fun `un glissement incomplet ne demarre rien`() { assertFalse(slideCompletes(.89f)); assertTrue(slideCompletes(.90f)) }

    @Test fun `boire davantage ne grossit pas l'eau sans fin`() { assertTrue(waterVolume(500) > waterVolume(0)); assertTrue(waterVolume(6000) - waterVolume(3000) < .03f) }

    @Test fun `le rappel suit les jours choisis`() {
        val r = Reminder("sport", "Séance", 17 * 60 + 30, true, days = 0b0101010); val wed = LocalDateTime.of(2027, 1, 13, 19, 50)
        assertEquals(LocalDateTime.of(2027, 1, 14, 17, 30), Reminders.next(r, wed)); assertNull(Reminders.next(r.copy(days = 0), wed)); assertEquals(LocalDateTime.of(2027, 1, 13, 21, 0), Reminders.next(r.copy(minute = 21 * 60, days = 127), wed))
    }
}
