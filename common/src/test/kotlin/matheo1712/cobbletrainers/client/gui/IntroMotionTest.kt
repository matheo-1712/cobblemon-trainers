package matheo1712.cobbletrainers.client.gui

import matheo1712.cobbletrainers.intro.IntroLayer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IntroMotionTest {

    @Test fun `every curve starts at zero and lands on one`() {
        for (curve in listOf("out", "in", "linear")) {
            assertEquals(0f, IntroMotion.ease(curve, 0f), curve)
            assertEquals(1f, IntroMotion.ease(curve, 1f), 1e-6f, curve)
        }
        assertEquals(1f, IntroMotion.popped(1f), 1e-6f)
    }

    @Test fun `ease out is clamped outside its range`() {
        assertEquals(0f, IntroMotion.eased(-3f))
        assertEquals(1f, IntroMotion.eased(5f))
    }

    @Test fun `a pop overshoots before it settles`() {
        assertTrue(IntroMotion.popped(0.7f) > 1f)
    }

    @Test fun `an entrance waits for its tick then runs for its length`() {
        val layer = IntroLayer(at = 10, length = 20, ease = "linear")
        assertEquals(0f, IntroMotion.entrance(layer, 5f))
        assertEquals(0.5f, IntroMotion.entrance(layer, 20f))
        assertEquals(1f, IntroMotion.entrance(layer, 60f))
    }

    @Test fun `a zero length entrance lands in one tick`() {
        val layer = IntroLayer(at = 0, length = 0, ease = "linear")
        assertEquals(1f, IntroMotion.entrance(layer, 1f))
    }
}
