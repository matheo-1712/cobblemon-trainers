package matheo1712.cobbletrainers.trainers

import com.google.gson.Gson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TrainerTeamRulesTest {

    private val mewtwo = setOf("gen1", "legendary", "restricted")
    private val pikachu = setOf("gen1")
    private val lucario = setOf("gen4")

    @Test
    fun `the level cap is inclusive`() {
        val rules = TrainerTeamRules(maxLevel = 50)
        assertTrue(rules.acceptsLevel(50))
        assertFalse(rules.acceptsLevel(51))
        assertTrue(TrainerTeamRules().acceptsLevel(100))
    }

    @Test
    fun `one allowed label is enough and one banned label is too many`() {
        val rules = TrainerTeamRules(allowedLabels = listOf("gen1", "gen2"), bannedLabels = listOf(" Legendary "))
        assertTrue(rules.hasAllowed(pikachu))
        assertFalse(rules.hasBanned(pikachu))
        assertFalse(rules.hasAllowed(lucario))
        assertTrue(rules.hasAllowed(mewtwo))
        assertTrue(rules.hasBanned(mewtwo))
    }

    @Test
    fun `no label asked accepts a Pokemon that has none`() {
        assertTrue(TrainerTeamRules(allowedLabels = listOf(" ")).hasAllowed(emptySet()))
        assertFalse(TrainerTeamRules().hasBanned(mewtwo))
        assertFalse(TrainerTeamRules(allowedLabels = listOf("gen1")).hasAllowed(emptySet()))
    }

    @Test
    fun `heal reads its moments and ignores anything else`() {
        fun moments(heal: String?) = TrainerTeamRules(heal = heal).let { it.healsBefore to it.healsAfter }
        assertEquals(true to false, moments("before"))
        assertEquals(false to true, moments("After"))
        assertEquals(true to true, moments("both"))
        assertEquals(false to false, moments("sometimes"))
        assertEquals(false to false, moments(null))
    }

    @Test
    fun `healing alone locks nothing but is still read`() {
        val trainer = Gson().fromJson("""{"requires":{"team":{"heal":"both"}}}""", TrainerDefinition::class.java)
        assertNull(trainer.requirements())
        assertEquals(true, trainer.teamRules()?.healsBefore)
    }

    @Test
    fun `rules on the team lock without hiding the trainer`() {
        val rules = TrainerTeamRules(bannedLabels = listOf("legendary"))
        val alone = TrainerDefinition(requires = TrainerRequirements(team = rules)).requirements()
        assertNotNull(alone)
        assertFalse(alone.hidden)

        val withMilestone = TrainerRequirements(team = rules, defeated = listOf("pack:erika"))
        assertEquals(true, TrainerDefinition(requires = withMilestone).requirements()?.hidden)
    }
}
