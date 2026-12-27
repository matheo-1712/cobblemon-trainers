package matheo1712.cobbletrainers.trainers

import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation

/**
 * What a player must have done before this trainer accepts a battle.
 *
 * Every requirement declared here has to be met - they add up, they are never alternatives.
 * A trainer whose requirements are not met turns the player down with [message], and is left
 * out of the battle phone entirely while [hidden] is true.
 *
 * Nothing here is ever consumed: an item requirement is a key the player keeps, which is what
 * makes a rematch possible without farming it again.
 *
 * @param defeated Trainer IDs the player must have beaten. A bare name (`champion`) is read in
 *   the namespace of the trainer that requires it.
 * @param victories A number of trainers beaten, rather than named ones.
 * @param items Items the player must be carrying.
 * @param party Pokémon the player must have with them.
 * @param advancement An advancement the player must have completed. Any ID works, vanilla or
 *   from a pack, which is how a requirement the mod knows nothing about gets expressed.
 * @param scores Scoreboard values the player must hold - see [TrainerScoreRequirement].
 * @param team What the whole party has to respect - level, labels - and whether the player is
 *   healed around the battle. See [TrainerTeamRules]: it refuses, but never hides.
 * @param hidden Whether the trainer is left out of the battle phone while locked. True by
 *   default: a locked trainer is a secret until it is not. Set it to false for a league whose
 *   road you want players to see ahead of time.
 * @param message What the trainer says when it turns a player down. The mod provides a default
 *   that lists what is missing, so this is only for giving them their own words.
 * @param details Whether what is missing is spelled out - in the refusal and in the battle
 *   phone. True by default. False keeps the conditions themselves secret: a quest whose
 *   scoreboard objective is an implementation detail, or a riddle the player has to solve.
 * @param hint Shown in place of the details when [details] is false - the pack's own clue.
 *   Left out, the mod says only that the trainer is not ready yet.
 */
data class TrainerRequirements(
    val defeated: List<String> = emptyList(),
    val victories: TrainerVictoriesRequirement? = null,
    val items: List<TrainerItemRequirement> = emptyList(),
    val party: List<TrainerPartyRequirement> = emptyList(),
    val advancement: String? = null,
    val scores: List<TrainerScoreRequirement> = emptyList(),
    val team: TrainerTeamRules? = null,
    val hidden: Boolean = true,
    val message: String? = null,
    val details: Boolean = true,
    val hint: String? = null
) {

    /** A block holding only presentation fields locks nothing. */
    val isEmpty: Boolean
        get() = !hasMilestones && team?.isEmpty != false

    /** Whether anything but [team] is asked: what a player achieves once, and what may hide a trainer. */
    val hasMilestones: Boolean
        get() = !(defeated.isEmpty() && victories?.isEmpty != false && items.isEmpty() && party.isEmpty() &&
            advancement.isNullOrBlank() && scores.isEmpty())

    /** The pack's [hint] as a component, or null when it wrote none. */
    fun hintLine(): Component? = hint?.takeIf { it.isNotBlank() }?.let { Component.translatable(it) }

    /** Logs what Gson accepted and the pack cannot have meant. */
    fun validate(id: ResourceLocation) {
        scores.forEach { it.validate(id) }
        team?.validate(id)
        if (!hint.isNullOrBlank() && details) {
            warnTrainer(id, "requires.hint is only shown when requires.details is false. Set it, or remove the hint.")
        }
    }
}
