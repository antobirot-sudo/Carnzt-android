package app.nival

import app.nival.engine.Cadence
import app.nival.engine.Climb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CadenceTest {
    private fun run(c: Cadence, n: Int, ms: (Int) -> Double) = (0 until n).count { c.frame(ms(it)) }

    @Test fun `un telephone fluide garde le verre complet`() = assertEquals(0, run(Cadence(), 5_000) { if (it % 20 == 0) 60.0 else 11.0 })

    @Test fun `une saccade longue mais isolee ne suffit pas`() {
        val c = Cadence(); assertEquals(0, run(c, 180) { 50.0 }); assertEquals(0, run(c, 180) { 10.0 }); assertEquals(0, run(c, 180) { 50.0 })
    }

    @Test fun `un retard durable allege une seule fois`() {
        val c = Cadence(); assertEquals(1, run(c, 2_000) { 48.0 }); assertFalse(c.frame(48.0))
    }

    @Test fun `une altitude qui tremble ne cree pas de denivele`() {
        val c = Climb(); val r = java.util.Random(3); assertEquals(0.0, (0 until 600).sumOf { c.add(200 + (r.nextDouble() - .5) * 6) }, .001)
    }

    @Test fun `une vraie montee de cent metres est comptee`() {
        val c = Climb(); val r = java.util.Random(3); assertEquals(100.0, (0..600).sumOf { c.add(200 + minOf(it, 500) / 5.0 + (r.nextDouble() - .5) * 4) }, 6.0)
    }
}
