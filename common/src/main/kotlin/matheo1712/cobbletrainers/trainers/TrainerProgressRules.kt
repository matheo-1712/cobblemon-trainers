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
    val hideAfterDefeat: Boolean = false
) {

    /** False only for the exact word `never`; an unknown value keeps the permissive default. */
    val allowsRematch: Boolean
        get() = !rematch.equals(REMATCH_NEVER, ignoreCase = true)

    fun validate(id: ResourceLocation) {
        warnUnknownWord(id, "progress.rematch", rematch, listOf(REMATCH_UNLIMITED, REMATCH_NEVER), "allowing rematches")
    }

    companion object {
        const val REMATCH_UNLIMITED = "unlimited"
        const val REMATCH_NEVER = "never"
    }
}
