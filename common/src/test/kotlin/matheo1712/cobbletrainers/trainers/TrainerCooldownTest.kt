package matheo1712.cobbletrainers.trainers

import com.google.gson.Gson
import net.minecraft.core.RegistryAccess
import net.minecraft.nbt.CompoundTag
import net.minecraft.resources.ResourceLocation
import java.util.UUID
import kotlin.test.*

class TrainerCooldownTest {
    private val trainer = ResourceLocation.parse("pack:erika")
    private val player = UUID.fromString("00000000-0000-4000-8000-000000000001")
    private val hour = 3_600_000L

    @Test fun `durations are a number and a unit, alone or summed`() {
        assertEquals(24 * hour, TrainerCooldown.parse("24h"))
        assertEquals(36 * hour, TrainerCooldown.parse(" 1D 12h "))
        assertEquals(90_000L, TrainerCooldown.parse("1m30s"))
        for (bad in listOf(null, "", "24", "h", "-1h", "0h", "1.5h", "24h soon")) assertNull(TrainerCooldown.parse(bad), "$bad")
        assertNotNull(TrainerCooldown.parse("99999999999999999999d"))
    }

    @Test fun `the wait ends exactly on time and never outgrows itself`() {
        assertEquals(hour, TrainerCooldown.remaining(0, hour, 0))
        assertEquals(1, TrainerCooldown.remaining(0, hour, hour - 1))
        assertNull(TrainerCooldown.remaining(0, hour, hour))
        assertNull(TrainerCooldown.remaining(null, hour, 0))
        assertNull(TrainerCooldown.remaining(0, null, 0))
        // The server clock was set back.
        assertEquals(hour, TrainerCooldown.remaining(10 * hour, hour, 0))
    }

    @Test fun `a wait reads as its two largest units, rounded up`() {
        assertEquals(listOf(1L to "d"), TrainerCooldown.split(24 * hour))
        assertEquals(listOf(1L to "d", 2L to "h"), TrainerCooldown.split(25 * hour + 1))
        assertEquals(listOf(1L to "d"), TrainerCooldown.split(24 * hour - 1))
        assertEquals(listOf(2L to "h", 5L to "m"), TrainerCooldown.split(2 * hour + 5 * 60_000))
        assertEquals(listOf(1L to "s"), TrainerCooldown.split(1))
    }

    @Test fun `the cooldown reads from the progress block`() {
        fun rules(json: String) = Gson().fromJson(json, TrainerDefinition::class.java).progress
        assertEquals(24 * hour, rules("""{"progress":{"cooldown":"24h"}}""").cooldownMillis)
        assertTrue(rules("""{"progress":{"cooldown":"24h"}}""").allowsRematch)
        assertNull(rules("{}").cooldownMillis)
        assertNull(rules("""{"progress":{"cooldown":"soon"}}""").cooldownMillis)
    }

    @Test fun `every timed win is saved, and forgetting a victory lifts the wait`() {
        val progress = TrainerProgress()
        assertTrue(progress.recordVictory(trainer, player, at = 5))
        progress.setDirty(false)
        assertFalse(progress.recordVictory(trainer, player, at = 9))
        assertTrue(progress.isDirty)

        val loaded = TrainerProgress.load(progress.save(CompoundTag(), RegistryAccess.EMPTY))
        assertEquals(9, loaded.lastVictory(trainer, player))
        assertTrue(loaded.forgetVictory(trainer, player))
        assertNull(loaded.lastVictory(trainer, player))

        // A win before the trainer had a cooldown, or a save from before cooldowns, holds nobody.
        val untimed = TrainerProgress().apply { recordVictory(trainer, player) }
        assertNull(untimed.lastVictory(trainer, player))
    }
}
