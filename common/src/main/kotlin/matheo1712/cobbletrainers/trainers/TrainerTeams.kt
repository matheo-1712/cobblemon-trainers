package matheo1712.cobbletrainers.trainers

import com.cobblemon.mod.common.entity.npc.NPCEntity
import matheo1712.cobbletrainers.parser.ShowdownTeamParser
import net.minecraft.resources.ResourceLocation
import kotlin.random.Random

/**
 * One entry of a trainer's `teams`: the team it fights with up to [maxLevel], inclusive.
 *
 * There is no lower bound: the tier before this one gives it. A tier with no [maxLevel] never
 * caps, which makes it a catch-all for whatever the tiers before it left.
 *
 * A tier replaces the trainer's `team` *and* `teamPool`: Pokémon meant for level 60 have no
 * business completing a level 10 team, so a tier draws from its own [teamPool] or from none.
 */
data class TrainerTeamTier(
    val maxLevel: Int = Int.MAX_VALUE,
    val team: List<String> = emptyList(),
    val teamPool: TrainerTeamPool? = null
)

/**
 * Pokémon drawn at random to complete a team, so that a rematch is not the same fight again.
 *
 * The `team` beside it is the fixed core: always there, always first. The draw is made before
 * every battle - see [TrainerSpawner.redraw].
 *
 * @param count How many are drawn. Left out, as many as it takes to reach six.
 * @param pokemon What they are drawn from, written like a `team`. The written order is kept
 *   among those drawn: the pack decides who comes first and which ace stays last.
 */
data class TrainerTeamPool(
    val count: Int? = null,
    val pokemon: List<String> = emptyList()
)

/**
 * Which team a trainer fights with at a given level: the first of its `teams` whose `maxLevel`
 * covers it, and the plain `team` past all of them.
 *
 * One rule for the spawner, the battle, the team preview and the versus screen, so the team a
 * player is shown is the team they are about to fight. The species are the pack's to choose -
 * walking an evolution line back on its own would trip over every evolution that is not a level
 * (stones, friendship, trades), and would leave a Charmander with a Charizard's moves.
 */
object TrainerTeams {

    /** The key of the plain `team`, past every tier. */
    const val DEFAULT_KEY = "default"

    /** A party holds no more than this, for a trainer as for a player. */
    private const val PARTY_SIZE = 6

    /** What one level tier - or the trainer itself, past them all - fields its team from. */
    private class Roster(val core: List<String>, val pool: TrainerTeamPool?) {
        /** The pool, one Pokémon per entry. */
        val candidates: List<String> = ShowdownTeamParser.entries(pool?.pokemon.orEmpty())

        /** The places the core leaves in the party. */
        val room: Int = (PARTY_SIZE - ShowdownTeamParser.countPokemon(core)).coerceAtLeast(0)

        /** How many are drawn, whatever the pack asked for: never more than there are, or than fit. */
        val drawn: Int = if (pool == null) 0 else (pool.count ?: room).coerceIn(0, minOf(room, candidates.size))
    }

    private fun rosterOf(definition: TrainerDefinition, tier: TrainerTeamTier?): Roster =
        if (tier != null) Roster(tier.team, tier.teamPool) else Roster(definition.team, definition.teamPool)

    private fun rosterFor(definition: TrainerDefinition, level: Int): Roster =
        rosterOf(definition, tierFor(definition, level))

    private fun tierFor(definition: TrainerDefinition, level: Int): TrainerTeamTier? =
        definition.teams.firstOrNull { level <= it.maxLevel }

    /**
     * Names the tier [level] falls in. It is the tier's `maxLevel` rather than its index: a
     * `/reload` that inserts a tier in front leaves the others their key, so a trainer already in
     * the world is not rebuilt for a tier it already has.
     */
    fun keyFor(definition: TrainerDefinition, level: Int): String =
        tierFor(definition, level)?.maxLevel?.toString() ?: DEFAULT_KEY

    /** The Showdown entries the trainer always fights with at [level]: the core, for one with a pool. */
    fun teamFor(definition: TrainerDefinition, level: Int): List<String> =
        tierFor(definition, level)?.team ?: definition.team

    /** Whether part of the team is drawn at [level]. */
    fun draws(definition: TrainerDefinition, level: Int): Boolean = rosterFor(definition, level).drawn > 0

    /** How many Pokémon the trainer fields at [level], the drawn ones included. */
    fun sizeFor(definition: TrainerDefinition, level: Int): Int {
        val roster = rosterFor(definition, level)
        return ShowdownTeamParser.countPokemon(roster.core) + roster.drawn
    }

    /** Draws from the pool of [level], as indices into it in written order. Empty without a pool. */
    fun draw(definition: TrainerDefinition, level: Int, random: Random = Random.Default): List<Int> {
        val roster = rosterFor(definition, level)
        return roster.candidates.indices.shuffled(random).take(roster.drawn).sorted()
    }

    /** The team [drawn] makes at [level]: the core, then the Pokémon drawn. */
    fun teamFor(definition: TrainerDefinition, level: Int, drawn: List<Int>): List<String> =
        assemble(rosterFor(definition, level), drawn)

    /**
     * What to show of a pool nobody has faced yet: the core and the head of the pool, which
     * invents nothing and has the right size.
     */
    fun sampleFor(definition: TrainerDefinition, level: Int): List<String> =
        rosterFor(definition, level).let { assemble(it, (0 until it.drawn).toList()) }

    /** The team [npc] holds, read back from the marks [TrainerSpawner] left on it. */
    fun heldBy(npc: NPCEntity, definition: TrainerDefinition): List<String> =
        teamNamed(
            definition,
            TrainerAspects.TEAM.read(npc.appliedAspects) ?: DEFAULT_KEY,
            TrainerAspects.DRAW.read(npc.appliedAspects).orEmpty()
        )

    /**
     * The team of the tier [key] names with [drawn] added. An index a `/reload` left pointing at
     * nothing is dropped, and a tier that is gone answers with the trainer's own team.
     */
    internal fun teamNamed(definition: TrainerDefinition, key: String, drawn: List<Int>): List<String> =
        assemble(rosterOf(definition, definition.teams.firstOrNull { it.maxLevel.toString() == key }), drawn)

    private fun assemble(roster: Roster, drawn: List<Int>): List<String> =
        roster.core + drawn.mapNotNull(roster.candidates::getOrNull)

    /** What is wrong with the tiers and the pools, in plain words. Empty when nothing is. */
    fun problems(definition: TrainerDefinition): List<String> {
        val tiers = definition.teams
        val found = mutableListOf<String>()
        poolProblem("teamPool", Roster(definition.team, definition.teamPool))?.let { found += it }
        tiers.forEachIndexed { index, tier ->
            poolProblem("teams[$index].teamPool", rosterOf(definition, tier))?.let { found += it }
        }
        if (tiers.isEmpty()) return found

        var highest = Int.MIN_VALUE
        tiers.forEachIndexed { index, tier ->
            if (tier.maxLevel <= highest) {
                found += "teams[$index] (maxLevel ${tier.maxLevel}) is never used: an earlier tier " +
                    "already covers up to level $highest. Tiers are tried in order."
            }
            if (tier.team.isEmpty() && tier.teamPool == null) {
                found += "teams[$index] (maxLevel ${tier.maxLevel}) has an empty team."
            }
            highest = maxOf(highest, tier.maxLevel)
        }
        val hasOwn = definition.team.isNotEmpty() || definition.teamPool != null
        if (hasOwn && highest == Int.MAX_VALUE) {
            found += "team is never used: a tier with no maxLevel already covers every level."
        }
        if (!hasOwn && highest < Int.MAX_VALUE) {
            found += "team is empty, so past level $highest - the last tier - the trainer has no " +
                "Pokémon. Fill team, or drop maxLevel from the last tier."
        }
        return found
    }

    /** The first thing that keeps a pool from drawing what it asks for, or null. */
    private fun poolProblem(name: String, roster: Roster): String? {
        val pool = roster.pool ?: return null
        val size = roster.candidates.size
        return when {
            size == 0 -> "$name has no 'pokemon' to draw from."
            pool.count != null && pool.count < 1 -> "$name draws nobody: count is ${pool.count}, expected at least 1."
            roster.room == 0 -> "$name draws nobody: the team beside it already fills the party."
            pool.count != null && pool.count > roster.room ->
                "$name asks for ${pool.count} Pokémon where the team beside it leaves room for " +
                    "${roster.room}: ${roster.drawn} are drawn."
            roster.drawn == size -> "$name holds $size Pokémon and all of them are drawn, so the team never " +
                "changes. Add some, or lower count."
            else -> null
        }
    }

    /** Logs [problems] at load, where the pack author reads them. */
    fun validate(id: ResourceLocation, definition: TrainerDefinition) {
        for (problem in problems(definition)) {
            warnTrainer(id, "{}", problem)
        }
    }
}
