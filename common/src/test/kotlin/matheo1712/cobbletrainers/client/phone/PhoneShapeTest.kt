package matheo1712.cobbletrainers.client.phone

import javax.imageio.ImageIO
import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.*

class PhoneShapeTest {

    @Test fun `the phone leaves some air in the smallest window of the game`() {
        assertTrue(PhoneShape.HEIGHT <= 240 - 20)
    }

    @Test fun `every colour has a frame of the size the parts add up to`() {
        for (color in listOf("", "black/", "green/", "pink/", "red/", "white/", "yellow/")) {
            val path = "/assets/cobblemon-trainers/textures/gui/battle_phone/${color}frame.png"
            val image = ImageIO.read(assertNotNull(javaClass.getResource(path), path))
            assertEquals(PhoneShape.WIDTH to PhoneShape.SHEET_HEIGHT, image.width to image.height, path)
        }
    }

    @Test fun `an open lid is itself, row for row`() {
        val rows = PhoneShape.fold(0f)
        assertEquals((0 until PhoneShape.LID_HEIGHT).toList(), rows.map { it.fromHinge })
        assertEquals(PhoneShape.HINGE_Y - 1, rows.first().y)
        assertTrue(rows.all { it.scale == 1f })
    }

    @Test fun `a closed lid lies on the body at its full length`() {
        val rows = PhoneShape.fold(PI.toFloat())
        assertTrue(rows.size in PhoneShape.LID_HEIGHT - 1..PhoneShape.LID_HEIGHT)
        assertEquals(PhoneShape.HINGE_Y, rows.first().y)
    }

    @Test fun `a turning lid stays whole and swells towards the eye`() {
        for (step in 1..19) {
            val rows = PhoneShape.fold(PI.toFloat() * step / 20)
            assertEquals(rows.map { it.fromHinge }.sorted(), rows.map { it.fromHinge })
            assertTrue(rows.zipWithNext().all { (near, far) -> far.scale >= near.scale })
            assertTrue(rows.all { it.scale in 1f..1.3f })
        }
    }

    @Test fun `nothing lights up before the lid stands still`() {
        for (step in 0..100) {
            val progress = step / 100f
            if (PhoneShape.light(progress) > 0f) assertEquals(0f, PhoneShape.angle(progress))
        }
    }

    @Test fun `it starts hidden, closed and dark, and ends in place, open and lit`() {
        assertEquals(1f, PhoneShape.drop(0f))
        assertTrue(abs(PhoneShape.angle(0f) - PI.toFloat()) < 1e-3)
        assertEquals(0f, PhoneShape.light(0f))
        assertEquals(0f, PhoneShape.drop(1f))
        assertEquals(0f, PhoneShape.angle(1f))
        assertEquals(1f, PhoneShape.light(1f))
    }
}
