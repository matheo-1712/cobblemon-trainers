package matheo1712.cobbletrainers.trainers

import net.minecraft.resources.ResourceLocation

/**
 * What beating this trainer is worth, and for how long.
 *
 * Victories are remembered per trainer ID, so every NPC spawned from one definition shares the
 * same record - see [TrainerProgress].
 *
 * @param rematch `unlimited` (the default) or `never`. With `never` the trainer is a one-shot
 *   encounter: it turns down every later challenge from the same player.
 * @param cooldown How long a beaten trainer waits before taking a rematch from the same player:
 *   `24h`, `30m`, `1d12h`. In real time, and from the victory - a defeat may be retried at once.
 *   Left out, there is no wait. See [TrainerCooldown].
 * @param listed Whether the trainer belongs in a progress listing - the battle phone and
 *   `/listtrainers`. Set it to false for a trainer nobody is meant to hunt down: a demo
 *   shipped with a mod, a trainer that never spawns. This is about what is shown, not what is
 *   stored: victories are recorded either way, so [rematch] and the rewards keep working on an
 *   unlisted trainer.
 */
data class TrainerProgressRules(
    val rematch: String = REMATCH_UNLIMITED,
    val listed: Boolean = true,
    /** Hide from a player's Battle Phone after their victory; keep progress and rematch rules. */
    val hideAfterDefeat: Boolean = false,
    val cooldown: String? = null
) {

    /** False only for the exact word `never`; an unknown value keeps the permissive default. */
    val allowsRematch: Boolean
        get() = !rematch.equals(REMATCH_NEVER, ignoreCase = true)

    /** The [cooldown] in milliseconds, or null when there is none - or none that can be read. */
    val cooldownMillis: Long?
        get() = TrainerCooldown.parse(cooldown)

    fun validate(id: ResourceLocation) {
        warnUnknownWord(id, "progress.rematch", rematch, listOf(REMATCH_UNLIMITED, REMATCH_NEVER), "allowing rematches")
        if (!cooldown.isNullOrBlank()) {
            if (cooldownMillis == null) {
                warnTrainer(
                    id, "progress.cooldown '{}' is not a duration, so rematches have no delay. " +
                        "Expected a number and a unit (d, h, m, s): 24h, 30m, 1d12h.", cooldown
                )
            } else if (!allowsRematch) {
                warnTrainer(id, "progress.cooldown means nothing with progress.rematch \"never\". Remove one of them.")
            }
        }
    }

    companion object {
        const val REMATCH_UNLIMITED = "unlimited"
        const val REMATCH_NEVER = "never"
    }
}
