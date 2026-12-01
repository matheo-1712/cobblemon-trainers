package matheo1712.cobbletrainers.battle.ai

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PokemonGimmicksTest {
    private fun parse(raw: String): Pair<List<String>?, List<String>> {
        val unknown = mutableListOf<String>()
        return PokemonGimmicks.parse(raw, VOCABULARY) { unknown += it } to unknown
    }

    private companion object {
        // TrainerGimmicks.SUPPORTED, written out: Cobblemon is not on the test classpath.
        val VOCABULARY = listOf("mega", "zmove", "max", "terastal")
    }

    @Test fun `none alone forbids every gimmick`() {
        assertEquals(emptyList<String>() to emptyList(), parse(" None "))
    }

    @Test fun `words are an allowlist, commas or spaces, any case`() {
        assertEquals(listOf("max", "terastal") to emptyList(), parse("Max, terastal"))
        assertEquals(listOf("mega", "zmove") to emptyList(), parse("mega zmove mega"))
    }

    @Test fun `unknown words are reported and dropped`() {
        assertEquals(listOf("terastal") to listOf("dynamax"), parse("terastal, dynamax"))
    }

    @Test fun `a line naming no gimmick is ignored rather than read as none`() {
        val (allowed, unknown) = parse("dynamax")
        assertNull(allowed)
        assertEquals(listOf("dynamax"), unknown)
        assertNull(parse("   ").first)
    }

    @Test fun `none mixed with gimmicks is not none`() {
        val (allowed, unknown) = parse("none, max")
        assertEquals(listOf("max"), allowed)
        assertTrue("none" in unknown)
    }
}
