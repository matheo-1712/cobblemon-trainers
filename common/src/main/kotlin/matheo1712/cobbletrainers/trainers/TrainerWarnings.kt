package matheo1712.cobbletrainers.trainers

import matheo1712.cobbletrainers.CobblemonTrainers
import net.minecraft.resources.ResourceLocation

/**
 * What a trainer file asked for and cannot have meant, logged once, at load.
 *
 * Gson takes any value of the right shape, so a typo would otherwise silently pick a default.
 * Load is the moment a pack author reads the log; by the battle, the only honest answer is to
 * carry on without what was asked. Every such line starts with the trainer it is about, which is
 * why they all go through here.
 */
internal fun warnTrainer(id: ResourceLocation, message: String, vararg args: Any?) {
    CobblemonTrainers.LOGGER.warn("Trainer {}: $message", id, *args)
}

/**
 * Logs a word field whose [value] is none of [accepted], saying what happens [instead]. Case is
 * ignored, and a blank value counts as unset: there is nothing to warn about.
 */
internal fun warnUnknownWord(
    id: ResourceLocation,
    field: String,
    value: String?,
    accepted: List<String>,
    instead: String
) {
    if (value.isNullOrBlank() || accepted.any { it.equals(value, ignoreCase = true) }) return
    warnTrainer(id, "unknown {} '{}', {}. Expected one of: {}", field, value, instead, accepted.joinToString(", "))
}
