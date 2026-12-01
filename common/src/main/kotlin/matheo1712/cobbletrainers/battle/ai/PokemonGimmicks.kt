package matheo1712.cobbletrainers.battle.ai

import com.cobblemon.mod.common.api.properties.CustomPokemonProperty
import com.cobblemon.mod.common.pokemon.Pokemon
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.StringTag
import net.minecraft.nbt.Tag
import java.util.Locale

/**
 * Which of its trainer's gimmicks one Pokémon may use: the `Gimmicks:` line of a team.
 *
 * `battle.gimmicks` is per trainer, and for two of the four that is not enough. Mega Evolution
 * and Z-Power are tied to a held item, so a pack already picks *who* by picking who holds the
 * stone or the crystal. Dynamax and Terastallization ask for nothing, so Showdown offers them to
 * whichever Pokémon is out - and the AI picks the moment, never the Pokémon. A pack that wants
 * its ace and only its ace to Dynamax had no way to say so.
 *
 * The line is an **allowlist**, intersected with `battle.gimmicks`: it can take a gimmick away
 * from a Pokémon, never give one the trainer did not declare. Its absence means "everything the
 * trainer declares", so every team written before this line keeps playing exactly as it did.
 *
 * The answer rides in the Pokémon's own `persistentData`, written by [Allowance] when the team is
 * built. That is saved with the trainer's party in NBT, so it survives a restart without the mod
 * keeping any table of its own, and the battle reads it off `originalPokemon` - the trainer's
 * real Pokémon, even in a `_50` format that battles with clones.
 */
object PokemonGimmicks {

    /** The `persistentData` key. Namespaced, since other mods write in the same compound. */
    private const val KEY = "cobblemon-trainers:gimmicks"

    /** The word that forbids every gimmick, alone on its line. */
    const val NONE = "none"

    private val SEPARATOR = Regex("""[,\s]+""")

    /**
     * The gimmicks a `Gimmicks:` line allows, or null when the line says nothing usable and
     * should be ignored.
     *
     * An empty list is `none`. Words that are not a gimmick this mod acts on are handed to
     * [onUnknown] and dropped. A line made only of such words is ignored rather than read as
     * `none`: a mistyped `dynamax` for `max` means "this one may Dynamax", and turning it into
     * "this one may do nothing" would be the exact opposite of what the pack wrote.
     *
     * [vocabulary] is [TrainerGimmicks.SUPPORTED] in the game; it is a parameter only so the rule
     * can be tested without Cobblemon on the classpath.
     */
    fun parse(raw: String, vocabulary: Collection<String>, onUnknown: (String) -> Unit): List<String>? {
        val words = raw.split(SEPARATOR)
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() }
            .distinct()

        if (words == listOf(NONE)) return emptyList()

        val (known, unknown) = words.partition { it in vocabulary }
        unknown.forEach(onUnknown)
        return known.takeIf { it.isNotEmpty() }
    }

    /**
     * Whether [pokemon] may use [gimmick], as far as its own line goes. A Pokémon without one -
     * or no Pokémon at all - is not restricted: the trainer's `battle.gimmicks` still decides.
     */
    fun allows(pokemon: Pokemon?, gimmick: String): Boolean {
        val allowed = pokemon?.let { read(it) } ?: return true
        return allowed.any { it.equals(gimmick, ignoreCase = true) }
    }

    /** The allowlist [pokemon] carries, or null when it carries none. */
    fun read(pokemon: Pokemon): List<String>? {
        val data = pokemon.persistentData
        if (!data.contains(KEY, Tag.TAG_LIST.toInt())) return null
        val list = data.getList(KEY, Tag.TAG_STRING.toInt())
        return List(list.size) { list.getString(it) }
    }

    private fun write(pokemon: Pokemon, gimmicks: List<String>) {
        val list = ListTag()
        gimmicks.forEach { list.add(StringTag.valueOf(it)) }
        pokemon.persistentData.put(KEY, list)
    }

    /**
     * The carrier from the parser to the built Pokémon.
     *
     * `PokemonProperties.apply` runs every entry of `customProperties` on the Pokémon it builds,
     * which is the one path from a parsed team line to a created Pokémon that both callers of
     * `ShowdownTeamParser.createPokemon` already take. It is **not registered** with
     * `CustomPokemonProperty.register`: nothing ever needs to read it back from a property
     * string, and a key in that global list would show up in `/pokespawn` for every player.
     */
    class Allowance(val gimmicks: List<String>) : CustomPokemonProperty {
        override fun asString(): String = "trainer_gimmicks=" + gimmicks.ifEmpty { listOf(NONE) }.joinToString(",")
        override fun apply(pokemon: Pokemon) = write(pokemon, gimmicks)
        override fun matches(pokemon: Pokemon): Boolean = read(pokemon) == gimmicks
    }
}
