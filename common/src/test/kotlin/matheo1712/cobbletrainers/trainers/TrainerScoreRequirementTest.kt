package matheo1712.cobbletrainers.trainers

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class TrainerScoreRequirementTest {

    @Test
    fun `no bound means at least one`() {
        val requirement = TrainerScoreRequirement(objective = "quest")
        assertFalse(requirement.accepts(0))
        assertTrue(requirement.accepts(1))
        assertTrue(requirement.accepts(50))
    }

    @Test
    fun `bounds are inclusive`() {
        val requirement = TrainerScoreRequirement(objective = "quest", min = 2, max = 4)
        assertFalse(requirement.accepts(1))
        assertTrue(requirement.accepts(2))
        assertTrue(requirement.accepts(4))
        assertFalse(requirement.accepts(5))
    }

    @Test
    fun `a max alone has no floor`() {
        val requirement = TrainerScoreRequirement(objective = "deaths", max = 0)
        assertTrue(requirement.accepts(-3))
        assertTrue(requirement.accepts(0))
        assertFalse(requirement.accepts(1))
    }

    @Test
    fun `a score requirement locks the trainer`() {
        val requires = TrainerRequirements(scores = listOf(TrainerScoreRequirement(objective = "quest")))
        assertNotNull(TrainerDefinition(requires = requires).requirements())
    }
}
