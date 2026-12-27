package matheo1712.cobbletrainers.trainers

import com.google.gson.Gson
import kotlin.random.Random
import kotlin.test.*

class TrainerTeamsTest {
    private fun def(json: String) = Gson().fromJson(json, TrainerDefinition::class.java)

    private val tiered = def(
        """{"team":["Charizard"],"teams":[{"maxLevel":15,"team":["Charmander"]},{"maxLevel":35,"team":["Charmeleon"]}]}"""
    )

    @Test fun `first covering tier wins, inclusive`() {
        assertEquals(listOf("Charmander"), TrainerTeams.teamFor(tiered, 1))
        assertEquals(listOf("Charmander"), TrainerTeams.teamFor(tiered, 15))
        assertEquals(listOf("Charmeleon"), TrainerTeams.teamFor(tiered, 16))
        assertEquals(listOf("Charizard"), TrainerTeams.teamFor(tiered, 36))
        assertEquals("15", TrainerTeams.keyFor(tiered, 15))
        assertEquals(TrainerTeams.DEFAULT_KEY, TrainerTeams.keyFor(tiered, 36))
    }

    @Test fun `no tiers keeps the plain team`() {
        val plain = def("""{"team":["Pikachu"]}""")
        assertEquals(listOf("Pikachu"), TrainerTeams.teamFor(plain, 99))
        assertEquals(TrainerTeams.DEFAULT_KEY, TrainerTeams.keyFor(plain, 99))
        assertTrue(TrainerTeams.problems(plain).isEmpty())
        assertTrue(TrainerTeams.problems(tiered).isEmpty())
    }

    @Test fun `problems name unreachable, empty and missing fallback`() {
        val unordered = def("""{"team":["A"],"teams":[{"maxLevel":30,"team":["B"]},{"maxLevel":20,"team":["C"]}]}""")
        assertEquals(1, TrainerTeams.problems(unordered).size)
        val emptyTier = def("""{"team":["A"],"teams":[{"maxLevel":10,"team":[]}]}""")
        assertEquals(1, TrainerTeams.problems(emptyTier).size)
        val noFallback = def("""{"teams":[{"maxLevel":10,"team":["B"]}]}""")
        assertEquals(1, TrainerTeams.problems(noFallback).size)
    }

    @Test fun `team behind an uncapped tier is flagged as never used`() {
        val dead = def("""{"team":["A"],"teams":[{"team":["B"]}]}""")
        assertEquals(1, TrainerTeams.problems(dead).size)
    }

    @Test fun `missing maxLevel never caps`() {
        val open = def("""{"teams":[{"team":["B"]}]}""")
        assertEquals(listOf("B"), TrainerTeams.teamFor(open, 100))
        assertTrue(TrainerTeams.problems(open).isEmpty())
    }

    private val pooled = def("""{"team":["Ace","Partner"],"teamPool":{"count":2,"pokemon":["A","B","C","D"]}}""")

    @Test fun `a draw completes the core in written order, and every candidate comes out`() {
        val seen = mutableSetOf<Int>()
        repeat(200) { seed ->
            val drawn = TrainerTeams.draw(pooled, 50, Random(seed))
            assertEquals(2, drawn.toSet().size)
            assertEquals(drawn.sorted(), drawn)
            seen += drawn
        }
        assertEquals(setOf(0, 1, 2, 3), seen)
        assertEquals(listOf("Ace", "Partner", "B", "D"), TrainerTeams.teamFor(pooled, 50, listOf(1, 3)))
        assertEquals(4, TrainerTeams.sizeFor(pooled, 50))
        assertEquals(listOf("Ace", "Partner", "A", "B"), TrainerTeams.sampleFor(pooled, 50))
        assertTrue(TrainerTeams.problems(pooled).isEmpty())
    }

    @Test fun `without a count the pool fills the party, and never past it`() {
        val names = ('A'..'H').joinToString(",") { "\"$it\"" }
        assertEquals(6, TrainerTeams.draw(def("""{"teamPool":{"pokemon":[$names]}}"""), 1).size)
        val core = def("""{"team":["X","Y"],"teamPool":{"pokemon":[$names]}}""")
        assertEquals(4, TrainerTeams.draw(core, 1).size)
        val greedy = def("""{"team":["X","Y"],"teamPool":{"count":6,"pokemon":[$names]}}""")
        assertEquals(4, TrainerTeams.draw(greedy, 1).size)
        assertEquals(1, TrainerTeams.problems(greedy).size)
    }

    @Test fun `a tier draws from its own pool or from none`() {
        val both = def(
            """{"team":["Z"],"teamPool":{"count":1,"pokemon":["P","Q"]},"teams":[
                {"maxLevel":10,"team":["Low"]},
                {"maxLevel":20,"teamPool":{"count":1,"pokemon":["M","N"]}}]}"""
        )
        assertTrue(TrainerTeams.problems(both).isEmpty())
        assertFalse(TrainerTeams.draws(both, 5))
        assertEquals(listOf("Low"), TrainerTeams.teamFor(both, 5, TrainerTeams.draw(both, 5)))
        assertEquals(listOf("N"), TrainerTeams.teamFor(both, 15, listOf(1)))
        assertEquals(listOf("Z", "Q"), TrainerTeams.teamFor(both, 50, listOf(1)))
        assertEquals(listOf("N"), TrainerTeams.teamNamed(both, "20", listOf(1)))
        // A reload shrank the pool, or took the tier away.
        assertEquals(listOf("Z", "P"), TrainerTeams.teamNamed(both, "99", listOf(0, 7)))
    }

    @Test fun `a pool that cannot do what it says is flagged`() {
        fun flagged(json: String) = TrainerTeams.problems(def(json)).size
        assertEquals(1, flagged("""{"team":["X"],"teamPool":{"count":2}}"""))
        assertEquals(1, flagged("""{"team":["X"],"teamPool":{"count":0,"pokemon":["A","B"]}}"""))
        assertEquals(1, flagged("""{"team":["X"],"teamPool":{"count":2,"pokemon":["A","B"]}}"""))
        assertEquals(1, flagged("""{"team":["1","2","3","4","5","6"],"teamPool":{"pokemon":["A","B"]}}"""))
    }
}
