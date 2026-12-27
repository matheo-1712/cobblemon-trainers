package matheo1712.cobbletrainers.trainers

import net.minecraft.resources.ResourceLocation
import java.util.Locale

/**
 * What the player's whole party has to respect to challenge this trainer, and whether it is
 * healed around the battle.
 *
 * Unlike the rest of [TrainerRequirements] this is not something a player achieves: it is met or
 * broken by swapping a Pokémon at the PC. So it refuses the battle like any other requirement,
 * but it never hides the trainer - see [TrainerDefinition.requirements].
 *
 * Every party member counts, fainted ones included. A label is one of Cobblemon's species labels
 * (`legendary`, `gen1`...), or one a pack added to its own species. They are read on the form the
 * Pokémon has: an Alolan Raichu is `gen7`, not `gen1`.
 *
 * @param maxLevel The highest level accepted. The Pokémon's own level, even in a battle format
 *   that adjusts it.
 * @param allowedLabels Every party member needs at least one of these.
 * @param bannedLabels No party member may have any of these.
 * @param heal When the player's party is healed for free: [HEAL_BEFORE], [HEAL_AFTER] - won or
 *   lost - or [HEAL_BOTH]. Locks nothing by itself.
 */
data class TrainerTeamRules(
    val maxLevel: Int? = null,
    val allowedLabels: List<String> = emptyList(),
    val bannedLabels: List<String> = emptyList(),
    val heal: String? = null
) {

    /** Whether no party can be turned down. [heal] is a service, not a condition. */
    val isEmpty: Boolean
        get() = maxLevel == null && allowed().isEmpty() && banned().isEmpty()

    val healsBefore: Boolean
        get() = heals(HEAL_BEFORE)

    val healsAfter: Boolean
        get() = heals(HEAL_AFTER)

    /** [allowedLabels] as they are compared: Cobblemon writes its own in lowercase. */
    fun allowed(): Set<String> = normalized(allowedLabels)

    /** [bannedLabels] as they are compared. */
    fun banned(): Set<String> = normalized(bannedLabels)

    fun acceptsLevel(level: Int): Boolean = maxLevel == null || level <= maxLevel

    /** Whether a Pokémon with these [labels] has one of [allowedLabels], or none is asked. */
    fun hasAllowed(labels: Collection<String>): Boolean {
        val allowed = allowed()
        return allowed.isEmpty() || normalized(labels).any { it in allowed }
    }

    /** Whether a Pokémon with these [labels] has one of [bannedLabels]. */
    fun hasBanned(labels: Collection<String>): Boolean {
        val banned = banned()
        return normalized(labels).any { it in banned }
    }

    fun validate(id: ResourceLocation) {
        if (maxLevel != null && maxLevel < 1) {
            warnTrainer(id, "requires.team.maxLevel {} is below 1, which no Pokémon meets", maxLevel)
        }
        val both = allowed() intersect banned()
        if (both.isNotEmpty()) {
            warnTrainer(id, "requires.team both allows and bans {}: banned wins", both.joinToString(", "))
        }
        warnUnknownWord(id, "requires.team.heal", heal, listOf(HEAL_BEFORE, HEAL_AFTER, HEAL_BOTH), "nobody is healed")
    }

    private fun heals(moment: String): Boolean =
        moment.equals(heal, ignoreCase = true) || HEAL_BOTH.equals(heal, ignoreCase = true)

    private fun normalized(labels: Collection<String>): Set<String> =
        labels.map { it.trim().lowercase(Locale.ROOT) }.filterTo(linkedSetOf()) { it.isNotEmpty() }

    companion object {
        const val HEAL_BEFORE = "before"
        const val HEAL_AFTER = "after"
        const val HEAL_BOTH = "both"
    }
}
