package matheo1712.cobbletrainers.battle.ai

import java.util.UUID
import kotlin.test.*

class ExpectedHitTest {
    private val left = UUID.randomUUID()
    private val right = UUID.randomUUID()

    // Repeated because equal foes are drawn at random: a wrong order must not pass by luck.
    private fun assertAimedAtLeft(left: ExpectedHit, right: ExpectedHit) = repeat(20) {
        assertEquals(this.left, mapOf(this.left to left, this.right to right).bestTarget())
    }

    @Test fun `the foe that takes the most is aimed at`() =
        assertAimedAtLeft(ExpectedHit(damage = 80.0), ExpectedHit(damage = 40.0))

    @Test fun `a knockout comes before raw damage`() =
        assertAimedAtLeft(ExpectedHit(damage = 20.0, kills = true), ExpectedHit(damage = 150.0))

    @Test fun `an immune foe is never preferred`() =
        assertAimedAtLeft(ExpectedHit(guarded = true), ExpectedHit(useless = true))

    @Test fun `a hit is not wasted into a guard`() =
        assertAimedAtLeft(ExpectedHit(damage = 30.0), ExpectedHit(damage = 90.0, guarded = true))

    @Test fun `only foes within reach are considered`() {
        val hits = mapOf(left to ExpectedHit(damage = 80.0), right to ExpectedHit(damage = 40.0))
        assertEquals(right, hits.bestTarget(listOf(right, UUID.randomUUID())))
        assertNull(hits.bestTarget(emptyList()))
    }
}
