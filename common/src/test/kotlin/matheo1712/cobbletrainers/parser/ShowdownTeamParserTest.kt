package matheo1712.cobbletrainers.parser

import matheo1712.cobbletrainers.parser.ShowdownTeamParser.Name
import matheo1712.cobbletrainers.parser.ShowdownTeamParser.readName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ShowdownTeamParserTest {
    @Test fun `empty entries do not declare Pokemon`() {
        assertEquals(0, ShowdownTeamParser.countPokemon(emptyList()))
        assertEquals(0, ShowdownTeamParser.countPokemon(listOf("", " \r\n\t\n")))
    }

    @Test fun `each array entry starts a new Pokemon`() {
        assertEquals(2, ShowdownTeamParser.countPokemon(listOf("Pikachu\n- Thunderbolt", "Eevee")))
    }

    @Test fun `pasted exports accept all line endings and whitespace separators`() {
        for (newline in listOf("\n", "\r\n", "\r")) {
            val export = listOf("", "Pikachu", "- Thunderbolt", " \t", "", "Eevee", "- Tackle", "")
                .joinToString(newline)
            assertEquals(2, ShowdownTeamParser.countPokemon(listOf(export)), newline)
        }
    }

    @Test fun `large listings count blocks without parsing species or moves`() {
        val listing = List(1000) { List(6) { "Unknown\n- Unknown" }.joinToString("\n\n") }
        assertEquals(6000, ShowdownTeamParser.countPokemon(listing))
    }

    @Test fun `first line reads nickname, species and gender`() {
        assertEquals(Name("Sparky", "Pikachu", "M"), readName("Sparky (Pikachu) (M)"))
        assertEquals(Name("Sparky", "Pikachu", null), readName("Sparky (Pikachu)"))
        assertEquals(Name("", "Pikachu", null), readName("Pikachu"))
    }

    @Test fun `a lone letter in brackets is a gender, not a species`() {
        assertEquals(Name("", "Pikachu", "F"), readName("Pikachu (F)"))
    }

    @Test fun `IVs a team does not write are perfect`() {
        val ivs = ShowdownTeamParser.completeIvs(emptyMap(), null)
        assertEquals(6, ivs.size)
        assertEquals(setOf(31), ivs.values.toSet())
    }

    @Test fun `an IVs line only changes the stats it names`() {
        val ivs = ShowdownTeamParser.completeIvs(ShowdownTeamParser.readStats("0 Atk / 20 Spe"), null)
        assertEquals(0, ivs["attack"])
        assertEquals(20, ivs["speed"])
        assertEquals(listOf(31, 31, 31, 31), (ivs - "attack" - "speed").values.toList())
    }

    @Test fun `a typed Hidden Power is recognised however it is written`() {
        assertEquals("fire", ShowdownTeamParser.hiddenPowerTypeOf("Hidden Power [Fire]"))
        assertEquals("fire", ShowdownTeamParser.hiddenPowerTypeOf("Hidden Power Fire"))
        assertNull(ShowdownTeamParser.hiddenPowerTypeOf("Hidden Power"))
        assertNull(ShowdownTeamParser.hiddenPowerTypeOf("Fire Blast"))
    }

    @Test fun `the IVs given for each Hidden Power type do produce that type`() {
        assertEquals(16, ShowdownTeamParser.HIDDEN_POWER_IVS.size)
        for (type in ShowdownTeamParser.HIDDEN_POWER_IVS.keys) {
            assertEquals(type, hiddenPowerFrom(ShowdownTeamParser.completeIvs(emptyMap(), type)))
        }
    }

    @Test fun `an IVs line wins over the ones a Hidden Power implies`() {
        val ivs = ShowdownTeamParser.completeIvs(mapOf("speed" to 0), "fire")
        assertEquals(0, ivs["speed"])
        assertEquals(31, ivs["attack"])
    }

    /** The games' own formula: the parity of each IV, in this order, picks the type. */
    private fun hiddenPowerFrom(ivs: Map<String, Int>): String {
        val order = listOf("hp", "attack", "defence", "speed", "special_attack", "special_defence")
        val bits = order.withIndex().sumOf { (index, stat) -> (ivs.getValue(stat) % 2) shl index }
        return listOf(
            "fighting", "flying", "poison", "ground", "rock", "bug", "ghost", "steel",
            "fire", "water", "grass", "electric", "psychic", "ice", "dragon", "dark"
        )[bits * 15 / 63]
    }
}
