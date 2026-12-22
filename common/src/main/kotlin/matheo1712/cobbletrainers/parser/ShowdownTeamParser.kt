package matheo1712.cobbletrainers.parser

import com.cobblemon.mod.common.api.moves.Moves
import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.api.properties.CustomPokemonProperty
import com.cobblemon.mod.common.api.types.tera.TeraTypes
import com.cobblemon.mod.common.pokemon.Pokemon
import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.battle.ai.PokemonGimmicks
import matheo1712.cobbletrainers.battle.ai.TrainerGimmicks
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import java.text.Normalizer
import java.util.Locale

/**
 * Converts a Pokémon Showdown team into Cobblemon [PokemonProperties].
 *
 * The strategy is to rebuild a Cobblemon property string
 * (`"pikachu level=88 ability=static ..."`) and hand it to [PokemonProperties.parse]. Values
 * that may contain spaces (nickname, held item) are assigned directly on the resulting
 * object, because Cobblemon's property parser splits on spaces.
 *
 * Known limitation: Showdown writes a form as a suffix of the species name (`Raichu-Alola`),
 * which is not translated here - forms are declared with an `Aspects:` line instead.
 *
 * Four lines are ours rather than Showdown's, all written in the shape of theirs: `Aspects:`
 * for forms, `Fallback Item:` for what a Pokémon holds when the mod providing its real item
 * is not installed, `Alpha:` for a Cobblemon 1.8 Alpha, and `Gimmicks:` for which of its
 * trainer's gimmicks this Pokémon may use.
 */
object ShowdownTeamParser {

    private val LOGGER = CobblemonTrainers.LOGGER

    private const val DEFAULT_ITEM_NAMESPACE = "cobblemon"

    /**
     * The line a Pokémon writes to name what it holds when its real item is not there. Not part
     * of the Showdown format - a line of ours, in the shape of theirs, like `Aspects:`.
     */
    private const val FALLBACK_ITEM_LINE = "fallback item"

    /**
     * The line a Pokémon writes to be an Alpha. Ours too, and it rides in the property string
     * rather than in `Aspects:` on purpose: `alpha` is a property of Cobblemon's own, declared by
     * no species feature, so [appendAspect] would turn it away.
     */
    private const val ALPHA_LINE = "alpha"

    /**
     * The line that narrows which of the trainer's gimmicks this Pokémon may use. Ours, and it
     * rides in `customProperties` rather than in the property string: see [PokemonGimmicks].
     */
    private const val GIMMICKS_LINE = "gimmicks"

    private val STAT_NAMES = mapOf(
        "hp" to "hp",
        "atk" to "attack",
        "attack" to "attack",
        "def" to "defence",
        "defense" to "defence",
        "defence" to "defence",
        "spa" to "special_attack",
        "spd" to "special_defence",
        "spe" to "speed",
        "speed" to "speed"
    )

    private const val PERFECT_IV = 31
    private const val HIDDEN_POWER = "hiddenpower"

    /**
     * The IVs Showdown gives a Pokémon for each Hidden Power type, those left at 31 not listed -
     * the `HPivs` of its type chart. The move takes its type from the IVs, so these are what
     * `Hidden Power [Fire]` really asks for.
     */
    internal val HIDDEN_POWER_IVS: Map<String, Map<String, Int>> = mapOf(
        "bug" to listOf("attack", "defence", "special_defence"),
        "dark" to emptyList(),
        "dragon" to listOf("attack"),
        "electric" to listOf("special_attack"),
        "fighting" to listOf("defence", "special_attack", "special_defence", "speed"),
        "fire" to listOf("attack", "special_attack", "speed"),
        "flying" to listOf("hp", "attack", "defence", "special_attack", "special_defence"),
        "ghost" to listOf("defence", "special_defence"),
        "grass" to listOf("attack", "special_attack"),
        "ground" to listOf("special_attack", "special_defence"),
        "ice" to listOf("attack", "defence"),
        "poison" to listOf("defence", "special_attack", "special_defence"),
        "psychic" to listOf("attack", "speed"),
        "rock" to listOf("defence", "special_defence", "speed"),
        "steel" to listOf("special_defence"),
        "water" to listOf("attack", "defence", "special_attack")
    ).mapValues { (_, lowered) -> lowered.associateWith { PERFECT_IV - 1 } }

    private val ASPECT_SEPARATOR = Regex("""[,\s]+""")
    private val WHITESPACE = Regex("""\s+""")
    private val DIACRITICS = Regex("""\p{M}+""")
    private val NON_ALPHANUMERIC = Regex("""[^a-z0-9]+""")
    private val ITEM_ELIDED = Regex("""['’.]""")
    private val NICKNAME_SPECIES_GENDER = Regex("""^(.+?)\s*\((.+?)\)\s*\(([MF])\)$""")
    private val SPECIES_GENDER = Regex("""^(.+?)\s*\(([MF])\)$""")
    private val NICKNAME_SPECIES = Regex("""^(.+?)\s*\((.+?)\)$""")

    /**
     * Converts a trainer's `team` array into [PokemonProperties].
     *
     * One entry is one Pokémon, its lines separated by `\n` - the block Showdown exports,
     * pasted as a string. An entry holding several of them, blank line and all, is split like
     * any Showdown text rather than refused.
     */
    fun parse(teamEntries: List<String>): List<PokemonProperties> =
        teamEntries.flatMap(::splitIntoBlocks).mapNotNull { block ->
            try {
                parsePokemon(block)
            } catch (e: Exception) {
                LOGGER.warn("Failed to parse a Pokémon: {}\n{}", e.message, block.joinToString("\n"))
                null
            }
        }

    /**
     * Converts a full Showdown team text into a list of [PokemonProperties]. Pokémon are
     * separated by a blank line - for a caller holding one pasted export rather than an array.
     */
    fun parse(showdownText: String): List<PokemonProperties> = parse(listOf(showdownText))

    /**
     * How many Pokémon a team declares, without building a single one of them.
     *
     * [parse] goes through Cobblemon's registries for every species, move and item, which is
     * far more than a listing wants when all it needs is the size of the team. The split is
     * the same one, stopped a step earlier.
     */
    fun countPokemon(teamEntries: List<String>): Int = teamEntries.sumOf { splitIntoBlocks(it).size }

    /**
     * The Pokémon of a team, one Showdown text each - the split [parse] makes, without parsing
     * anything. What a team pool is drawn from: an entry holding a whole export counts as the
     * Pokémon it holds, not as one.
     */
    fun entries(teamEntries: List<String>): List<String> =
        teamEntries.flatMap(::splitIntoBlocks).map { it.joinToString("\n") }

    /**
     * Builds a Pokémon from [properties], filling in the Tera type the pack left unsaid.
     *
     * Cobblemon does not leave that field empty: a Pokémon created without one is rolled against
     * the `teraTypeRate` config, so a team with no `Tera Type:` line would Terastallize into a
     * type nobody chose - and into a different one on every spawn. Its own primary type is the
     * answer that surprises nobody, and it is what the games do with a Pokémon that has never
     * been given anything else.
     *
     * It has to happen **after** `create()` rather than in the property string, because a form
     * can change the primary type - an Alolan Vulpix is Ice where Vulpix is Fire - and the form
     * only exists once the aspects have been applied. `properties.teraType` is the signal: null
     * means the `Tera Type:` line was absent, so this is the one place that can tell a pack's
     * silence from a pack's choice.
     *
     * Both callers of `create()` go through here, even the battle phone, which does not read the
     * Tera type today: a default decided in two places is a default that ends up disagreeing with
     * itself.
     */
    fun createPokemon(properties: PokemonProperties): Pokemon {
        val pokemon = properties.create()
        if (properties.teraType == null) {
            pokemon.teraType = TeraTypes.forElementalType(pokemon.primaryType)
        }
        return pokemon
    }

    /** One block of Showdown lines per Pokémon, trimmed, blank lines being the separators. */
    private fun splitIntoBlocks(showdownText: String): List<List<String>> {
        val blocks = mutableListOf<List<String>>()
        var current = mutableListOf<String>()

        for (rawLine in showdownText.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                if (current.isNotEmpty()) {
                    blocks.add(current)
                    current = mutableListOf()
                }
            } else {
                current.add(line)
            }
        }
        if (current.isNotEmpty()) blocks.add(current)

        return blocks
    }

    /** The first line of a Pokémon, minus its item: `Nickname (Species) (M)`, every part but the species optional. */
    internal data class Name(val nickname: String, val species: String, val gender: String?)

    internal fun readName(namePart: String): Name {
        NICKNAME_SPECIES_GENDER.find(namePart)?.destructured?.let { (nickname, species, gender) ->
            return Name(nickname.trim(), species.trim(), gender)
        }
        // Before the nickname form: `Pikachu (M)` matches both, and a lone letter is a gender.
        SPECIES_GENDER.find(namePart)?.destructured?.let { (species, gender) ->
            return Name("", species.trim(), gender)
        }
        NICKNAME_SPECIES.find(namePart)?.destructured?.let { (nickname, species) ->
            return Name(nickname.trim(), species.trim(), null)
        }
        return Name("", namePart, null)
    }

    /** Parses a block of lines describing a single Pokémon. */
    private fun parsePokemon(lines: List<String>): PokemonProperties {
        // First line: "Nickname (Species) (M) @ Item"
        val firstLine = lines.first()
        val name = readName(firstLine.substringBefore('@').trim())
        val itemPart = firstLine.substringAfter('@', "").trim()

        val builder = StringBuilder(normalizeName(name.species))
        name.gender?.let { builder.append(genderProperty(it)) }

        val moves = mutableListOf<String>()
        val aspects = mutableListOf<String>()
        val fallbackItems = mutableListOf<String>()
        var gimmicks: List<String>? = null
        var writtenIvs = emptyMap<String, Int>()
        var hiddenPowerType: String? = null

        for (line in lines.drop(1)) {
            // `Label: value`, every label but the nature and the moves.
            val value = line.substringAfter(':', "").trim()
            when (line.substringBefore(':', "").trim().lowercase(Locale.ROOT)) {
                "aspects" -> aspects += splitAspects(value)
                FALLBACK_ITEM_LINE -> if (value.isNotEmpty()) fallbackItems += value
                "ability" -> builder.append(" ability=${normalizeName(value)}")
                "level" -> value.toIntOrNull()?.let { builder.append(" level=$it") }
                "gender" -> builder.append(genderProperty(value))
                "tera type" -> appendTeraType(builder, value)
                "shiny" -> if (readFlag(line, value) == true) builder.append(" shiny=yes")
                ALPHA_LINE -> if (readFlag(line, value) == true) builder.append(" alpha=yes")
                GIMMICKS_LINE -> {
                    gimmicks = PokemonGimmicks.parse(value, TrainerGimmicks.SUPPORTED) { word ->
                        LOGGER.warn("Ignoring '{}' in '{}': not a gimmick this mod uses", word, line)
                    }
                    if (gimmicks == null) LOGGER.warn("Ignoring '{}': it names no gimmick", line)
                }
                "evs" -> appendStats(builder, readStats(value), "ev")
                "ivs" -> writtenIvs = readStats(value)
                else -> when {
                    line.endsWith("Nature", ignoreCase = true) ->
                        builder.append(" nature=${normalizeName(line.dropLast("Nature".length))}")

                    line.startsWith("-") -> {
                        val move = line.removePrefix("-").trim()
                        hiddenPowerTypeOf(move)?.let { hiddenPowerType = it }
                        readMove(move)?.let(moves::add)
                    }
                }
            }
        }

        appendStats(builder, completeIvs(writtenIvs, hiddenPowerType), "iv")

        for (aspect in aspects.distinct()) {
            appendAspect(builder, aspect)
        }

        if (moves.isNotEmpty()) {
            builder.append(" moves=${moves.joinToString(",")}")
        }

        val properties = PokemonProperties.parse(builder.toString())

        if (name.nickname.isNotBlank() && !name.nickname.equals(name.species, ignoreCase = true)) {
            properties.nickname = Component.literal(name.nickname)
        }
        resolveHeldItem(listOfNotNull(itemPart.takeIf { it.isNotBlank() }) + fallbackItems)?.let {
            properties.heldItem = it
        }
        gimmicks?.let {
            properties.customProperties = (properties.customProperties + PokemonGimmicks.Allowance(it)).toMutableList()
        }

        return properties
    }

    /**
     * The `Tera Type:` line of a Showdown export, as Cobblemon's `tera_type` property.
     *
     * Without it a Pokémon keeps Cobblemon's default Tera type, so a trainer that declares
     * `terastal` would Terastallize into something the pack never chose. The name is checked
     * against [TeraTypes] for the same reason moves go through `Moves.getByName`: the property
     * parser drops what it does not recognise without a word, and a silent default is exactly
     * what this line exists to replace.
     */
    private fun appendTeraType(builder: StringBuilder, name: String) {
        if (name.isEmpty()) return

        val resolved = TeraTypes.getByName(name)
        if (resolved == null) {
            LOGGER.warn("Ignoring unknown Tera type '{}'", name)
            return
        }

        builder.append(" tera_type=${resolved.id}")
    }

    /**
     * A yes/no line, or null when it says neither - and that is warned about rather than passed
     * over in silence.
     *
     * Showdown only ever writes `Yes`, so a `Shiny:` line coming out of the site cannot say
     * anything else. `Alpha:` is written by hand, by someone who has no such export to copy, and
     * a flag that does nothing without a word in the log is the failure this file spends most of
     * its length avoiding. `true` is accepted next to `yes` for the same reason.
     */
    private fun readFlag(line: String, value: String): Boolean? =
        when (value.lowercase(Locale.ROOT)) {
            "yes", "true" -> true
            "no", "false" -> false
            else -> {
                LOGGER.warn("Ignoring '{}': expected yes or no", line)
                null
            }
        }

    /** `M` or `F` as Cobblemon's gender property, or nothing for anything else. */
    private fun genderProperty(letter: String): String =
        when (letter.uppercase(Locale.ROOT)) {
            "M" -> " gender=male"
            "F" -> " gender=female"
            else -> ""
        }

    /**
     * A move as Cobblemon names it, or null. Checked against [Moves]: the property parser drops
     * a move it does not know without a word, and `u-turn` would have been lost that way.
     */
    private fun readMove(raw: String): String? {
        // The typed names are the same move: its type is in the IVs. See [completeIvs].
        val move = if (hiddenPowerTypeOf(raw) != null) HIDDEN_POWER else normalizeName(raw)
        if (move.isEmpty()) return null
        if (Moves.getByName(move) == null) {
            LOGGER.warn("Ignoring unknown move '{}' (read as '{}')", raw, move)
            return null
        }
        return move
    }

    /** `fire` for `Hidden Power [Fire]`, or null for any other move and for an untyped one. */
    internal fun hiddenPowerTypeOf(move: String): String? {
        val name = normalizeName(move)
        if (!name.startsWith(HIDDEN_POWER)) return null
        return name.removePrefix(HIDDEN_POWER).takeIf { it in HIDDEN_POWER_IVS }
    }

    /**
     * The six IVs of a Pokémon, from the ones its team wrote.
     *
     * Showdown never exports an IV of 31, so what a team leaves out is a perfect IV. Cobblemon
     * reads the same silence as "roll one": a pasted set came out weaker than written, and
     * different at every spawn.
     *
     * One thing is left out besides: the IVs a typed Hidden Power implies, which Showdown does not
     * export either as long as there is nothing else to say. An `IVs:` line is taken at its word.
     */
    internal fun completeIvs(written: Map<String, Int>, hiddenPowerType: String?): Map<String, Int> {
        val lowered = written.ifEmpty { HIDDEN_POWER_IVS[hiddenPowerType].orEmpty() }
        return STAT_NAMES.values.distinct().associateWith { lowered[it] ?: PERFECT_IV }
    }

    private fun splitAspects(raw: String): List<String> =
        raw.split(ASPECT_SEPARATOR).map { normalizeAspect(it) }.filter { it.isNotEmpty() }

    /**
     * An aspect keeps its punctuation, unlike a species or a move name: it is already written as
     * an identifier, and `appliance=wash` would lose the pair that makes it mean anything.
     */
    private fun normalizeAspect(raw: String): String = raw.trim().lowercase(Locale.ROOT)

    /**
     * One aspect, as the property that produces it: `rlm` becomes `rlm=true`, and a choice
     * feature written `appliance=wash` goes as it is. A key no species feature declares is
     * refused here, because Cobblemon's parser would drop it without a word.
     */
    private fun appendAspect(builder: StringBuilder, aspect: String) {
        val key = aspect.substringBefore('=')
        val known = CustomPokemonProperty.properties.any { type ->
            type.keys.any { it.equals(key, ignoreCase = true) }
        }
        if (!known) {
            LOGGER.warn("Ignoring unknown aspect '{}': no species feature declares that key", key)
            return
        }

        builder.append(' ').append(if (aspect.contains('=')) aspect else "$aspect=true")
    }

    /**
     * The first of these item names that resolves, or null when none of them does.
     *
     * The list is what the Pokémon asked to hold, in order: the `@` of its first line, then
     * every `Fallback Item:` line it wrote. A pack declares one so that a team stays playable
     * when the mod providing the real item is not installed - a Mega Stone with a Life Orb
     * behind it battles either way. The rule knows nothing about mega stones: it is simply the
     * first name that exists.
     */
    private fun resolveHeldItem(candidates: List<String>): String? =
        candidates.firstNotNullOfOrNull { resolveItem(it) }

    /**
     * One item name, as a registered item ID, or null.
     *
     * A Showdown export writes items for a human (`Heavy-Duty Boots`) and never says which mod
     * they belong to, so an unqualified name is read as Cobblemon's first - that is where the
     * held items of a team come from. Failing that, the same path is looked up in every
     * namespace the game has loaded, which is what lets a pack name an item from another mod
     * (a Mega Stone, say) without writing that mod into its team. Several matches is not an
     * answer, so it is refused rather than guessed.
     *
     * Every refusal is logged here rather than by the caller: each has its own reason, and a
     * name that fails is exactly what a `Fallback Item:` line answers, so silence would leave a
     * pack author with a Pokémon holding the wrong thing and nothing to read.
     */
    private fun resolveItem(raw: String): String? {
        val trimmed = raw.trim()

        if (trimmed.contains(':')) {
            val namespace = trimmed.substringBefore(':').trim().lowercase(Locale.ROOT)
            val qualified = "$namespace:${normalizeItemPath(trimmed.substringAfter(':'))}"
            if (isRegisteredItem(qualified)) return qualified

            LOGGER.warn("Ignoring held item '{}' (read as '{}'): no such item is registered", trimmed, qualified)
            return null
        }

        val path = normalizeItemPath(trimmed)
        val cobblemon = "$DEFAULT_ITEM_NAMESPACE:$path"
        if (isRegisteredItem(cobblemon)) return cobblemon

        val matches = BuiltInRegistries.ITEM.keySet().filter { it.path == path }
        return when (matches.size) {
            0 -> {
                LOGGER.warn("Ignoring held item '{}' (read as '{}'): no such item is registered", trimmed, path)
                null
            }

            1 -> matches.first().toString()

            else -> {
                LOGGER.warn(
                    "Ignoring held item '{}': '{}' is registered in several namespaces ({}). Write the full ID.",
                    trimmed, path, matches.joinToString(", ")
                )
                null
            }
        }
    }

    private fun normalizeItemPath(raw: String): String =
        Normalizer.normalize(raw.trim(), Normalizer.Form.NFD)
            .replace(DIACRITICS, "")
            .lowercase(Locale.ROOT)
            .replace(ITEM_ELIDED, "")
            .replace(NON_ALPHANUMERIC, "_")
            .trim('_')

    /** Whether an item id resolves, the same lookup the vanilla `ItemParser` would perform. */
    private fun isRegisteredItem(id: String): Boolean {
        val location = ResourceLocation.tryParse(id) ?: return false
        return BuiltInRegistries.ITEM.containsKey(location)
    }

    /**
     * "Quick Attack" -> "quickattack"
     * "U-turn" -> "uturn"
     */
    private fun normalizeName(raw: String): String =
        Normalizer.normalize(raw.trim(), Normalizer.Form.NFD)
            .replace(DIACRITICS, "")
            .lowercase(Locale.ROOT)
            .replace(NON_ALPHANUMERIC, "")

    /** Writes stats as Cobblemon properties: ` special_attack_ev=252 speed_ev=252`. */
    private fun appendStats(builder: StringBuilder, stats: Map<String, Int>, suffix: String) {
        stats.forEach { (stat, value) -> builder.append(" ${stat}_$suffix=$value") }
    }

    /** Reads "252 SpA / 4 SpD / 252 Spe", by Cobblemon's stat names. */
    internal fun readStats(statsString: String): Map<String, Int> {
        val stats = mutableMapOf<String, Int>()
        for (part in statsString.split("/")) {
            val tokens = part.trim().split(WHITESPACE)
            if (tokens.size < 2) continue

            val value = tokens[0].toIntOrNull() ?: continue
            val statName = STAT_NAMES[tokens[1].lowercase(Locale.ROOT)]
            if (statName == null) {
                LOGGER.warn("Ignoring unknown stat '{}'", tokens[1])
                continue
            }

            stats[statName] = value
        }
        return stats
    }
}
