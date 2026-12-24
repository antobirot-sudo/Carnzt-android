package app.lockin

import app.lockin.ui.kit.Drop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class DropTest {
    private val f = 1f / 120f

    @Test fun `le transfert tient entre 280 et 400 ms et finit exactement en place`() {
        for (to in 1..3) {
            val d = Drop(0f); d.aim(to.toFloat())
            var ms = 0f; var gathered = 0f; var bridge = 0f
            while (!d.resting && ms < 2000) {
                d.step(f); ms += f * 1000
                bridge = maxOf(bridge, d.separation)
                if (gathered == 0f && ms > 60 && d.separation < 0.06f * to) gathered = ms
            }
            assertTrue("rassemblée en $gathered ms", gathered in 240f..400f)
            assertTrue("pont trop court : $bridge", bridge > 0.5f)
            assertTrue("repos en $ms ms", ms < 1100)
            assertEquals(to.toFloat(), d.head, 0f); assertEquals(1f, d.headSize, 0.001f); assertEquals(0f, d.wobble, 0f)
        }
    }

    @Test fun `changer d'avis en plein mouvement ne provoque aucun saut`() {
        val d = Drop(0f); d.aim(3f)
        repeat(9) { d.step(f) }
        val h = d.head; val t = d.tail; val s = d.headSize; val z = d.tailSize
        d.aim(0f)
        assertEquals(h, d.head, 0f); assertEquals(t, d.tail, 0f)
        d.step(f)
        // La goutte garde son élan : au plus le trajet d'une image à sa vitesse, jamais un retour instantané.
        assertTrue(abs(d.head - h) < 0.35f); assertTrue(abs(d.headSize - s) < 0.12f); assertTrue(abs(d.tailSize - z) < 0.45f)
        repeat(200) { d.step(f) }
        assertEquals(0f, d.head, 0f)
    }

    @Test fun `la goutte suit le doigt`() {
        val d = Drop(0f); d.held = true
        var x = 0f
        repeat(60) { x += 0.03f; d.aim(x); d.step(f) }
        assertTrue("retard ${x - d.head}", x - d.head < 0.2f)
        d.held = false; d.aim(2f)
        repeat(200) { d.step(f) }
        assertEquals(2f, d.head, 0f)
    }
}
