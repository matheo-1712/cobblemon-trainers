package matheo1712.cobbletrainers.trainers

import com.google.gson.Gson
import kotlin.test.*

class TrainerPostTest {
    @Test fun `a post reads back from its aspect`() {
        val post = TrainerPost(-120.5, 64.0, 33.25, -90f)
        val aspect = TrainerAspects.POST.of(post)
        assertEquals("trainer_post:-120.50;64.00;33.25;-90.00", aspect)
        assertEquals(post, TrainerAspects.POST.read(listOf("model-default", aspect)))
    }

    @Test fun `a damaged post is no post`() {
        assertNull(TrainerPost.decode("1;2;3"))
        assertNull(TrainerPost.decode("1;2;three;4"))
        assertNull(TrainerPost.decode(""))
    }

    @Test fun `moving a post keeps the way it faces`() {
        val moved = TrainerPost(0.0, 0.0, 0.0, 45f).movedTo(net.minecraft.world.phys.Vec3(1.0, 2.0, 3.0))
        assertEquals(TrainerPost(1.0, 2.0, 3.0, 45f), moved)
    }

    @Test fun `healing machines are on by default and the range is bounded`() {
        val entity = Gson().fromJson("""{"entity":{"invulnerable":true}}""", TrainerDefinition::class.java).entity
        assertTrue(entity.healAtMachine)
        assertEquals(TrainerEntitySettings.DEFAULT_HEALING_RANGE, entity.healingReach())
        assertEquals(1, TrainerEntitySettings(healingRange = -4).healingReach())
        assertEquals(TrainerEntitySettings.MAX_HEALING_RANGE, TrainerEntitySettings(healingRange = 500).healingReach())
    }
}
