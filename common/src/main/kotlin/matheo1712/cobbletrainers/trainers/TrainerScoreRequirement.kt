package matheo1712.cobbletrainers.trainers

import matheo1712.cobbletrainers.CobblemonTrainers
import net.minecraft.resources.ResourceLocation

/**
 * A scoreboard value the player must hold - the bridge to quests the mod knows nothing about.
 *
 * Read from the player's own score, the same one `/scoreboard players get @s` answers. A player
 * with no score at all on the objective does not meet it, whatever the bounds: that is what
 * `execute if score` answers too, and a quest not started yet is not a quest at zero.
 *
 * @param objective The objective's name, as `/scoreboard objectives add` created it.
 * @param min The lowest score accepted. With neither bound, 1.
 * @param max The highest score accepted.
 * @param label What the player reads in place of the objective's display name. A translation
 *   key or plain text. To hide the condition altogether, see [TrainerRequirements.details].
 */
data class TrainerScoreRequirement(
    val objective: String = "",
    val min: Int? = null,
    val max: Int? = null,
    val label: String? = null
) {
    /** The lowest score accepted, once the "no bound means at least 1" default is applied. */
    fun lowest(): Int? = min ?: if (max == null) 1 else null

    fun accepts(score: Int): Boolean =
        (lowest()?.let { score >= it } ?: true) && (max?.let { score <= it } ?: true)

    fun validate(id: ResourceLocation) {
        if (objective.isBlank()) {
            CobblemonTrainers.LOGGER.warn("Trainer {}: a requires.scores entry has no 'objective'", id)
        }
        if (min != null && max != null && min > max) {
            CobblemonTrainers.LOGGER.warn(
                "Trainer {}: requires.scores '{}' asks for min {} above max {}, which no score meets",
                id, objective, min, max
            )
        }
    }
}
