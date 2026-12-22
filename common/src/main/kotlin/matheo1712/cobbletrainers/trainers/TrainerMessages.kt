package matheo1712.cobbletrainers.trainers

import net.minecraft.network.chat.Component

/**
 * What the trainer says, shown to the player in Cobblemon's dialogue box - see
 * [matheo1712.cobbletrainers.dialogue.TrainerDialogue].
 *
 * @param greeting Said on right-click, above the Battle / Cancel row. The mod provides a
 *   default, so this is only for giving the trainer their own words.
 * @param start Said after the player accepts, in a box of its own, just before the battle
 *   opens. Left out, accepting goes straight to the battle.
 * @param decline Said to a player who presses Cancel. Left out, Cancel simply closes the box.
 *   It answers the button and not the escape key: escaping is asking to be out of the
 *   conversation.
 * @param win Said once the player has won.
 * @param lose Said once the player has lost.
 * @param hit Said to a player who strikes the trainer while `entity.invulnerable` is on - the
 *   only moment a blow that does nothing can be answered. Ignored, with a warning at load,
 *   for a trainer who can be hurt.
 * @param alreadyDefeated Said in place of the greeting to a player who has beaten a trainer
 *   that takes no rematch (`progress.rematch: never`) or not yet (`progress.cooldown`, the time
 *   left being added under it), and in chat to one who calls them from the Battle Phone. Left out, the mod's own line answers, the same for every trainer.
 * @param away Said in place of the greeting while the trainer is off healing their team at a
 *   machine - see `entity.healAtMachine`. Left out, the mod's own line answers.
 */
data class TrainerMessages(
    val greeting: String? = null,
    val start: String? = null,
    val decline: String? = null,
    val win: String? = null,
    val lose: String? = null,
    val hit: String? = null,
    val alreadyDefeated: String? = null,
    val away: String? = null
) {
    /** The pack's [alreadyDefeated] line as a component, or null when it wrote none. */
    fun alreadyDefeatedLine(): Component? =
        alreadyDefeated?.takeIf { it.isNotBlank() }?.let { Component.translatable(it) }
}
