package matheo1712.cobbletrainers.trainers

import net.minecraft.resources.ResourceLocation

/**
 * Properties of a trainer, loaded from a JSON file.
 *
 * The file is read as it is written: what the trainer *is* at the top level, and everything
 * else in the block it belongs to - [battle] for the fight, [messages] for what is said,
 * [progress] for what beating them changes, [requires] for what it takes to challenge them.
 *
 * Every field has a default, so a trainer file holds only what it wants to change.
 *
 * Text fields ([name], the [messages]) are sent to players as translatable components: put a
 * translation key there and add it to your pack's language files, or put plain text and it is
 * displayed as is.
 *
 * Datapacks never declare an NPC class: every trainer uses one of the two shipped by the mod.
 *
 * @param name Display name shown above the trainer.
 * @param skin Skin configuration.
 * @param team Showdown-formatted team, one Pokémon per entry. With [teams], the team past every
 *   tier.
 * @param teams Teams by level tier: the first whose `maxLevel` covers the level of the battle
 *   replaces [team]. See [TrainerTeams].
 * @param teamPool Pokémon drawn before each battle to complete [team], which is then the fixed
 *   core. A tier of [teams] has its own. See [TrainerTeamPool].
 * @param battle How the fight goes.
 * @param messages What the trainer says.
 * @param progress What a victory over this trainer is worth, and for how long.
 * @param rewards Items handed to the player on victory, in order.
 * @param loseRewards The same, handed to a player who loses to this trainer - every loss, since
 *   nothing records a defeat. A command is the usual use: a teleport, a score, a story flag.
 * @param requires What a player must have done before this trainer accepts a battle. Null -
 *   the default - is a trainer anyone may challenge.
 * @param notCallable Whether this trainer is hidden from Battle Phone calls. False by default.
 * @param location Optional conditions restricting where the trainer may be called. With no
 *   location conditions, they may be called anywhere.
 * @param cosmetics What the trainer wears and holds. Appearance only - see [TrainerCosmetics].
 * @param entity How the trainer's body takes blows and shoves - see [TrainerEntitySettings].
 */
data class TrainerDefinition(
    val name: String = "Trainer",
    val skin: TrainerSkin = TrainerSkin(),
    val team: List<String> = emptyList(),
    val teams: List<TrainerTeamTier> = emptyList(),
    val teamPool: TrainerTeamPool? = null,
    val battle: TrainerBattleSettings = TrainerBattleSettings(),
    val messages: TrainerMessages = TrainerMessages(),
    val progress: TrainerProgressRules = TrainerProgressRules(),
    val rewards: List<TrainerReward> = emptyList(),
    val loseRewards: List<TrainerReward> = emptyList(),
    val requires: TrainerRequirements? = null,
    val notCallable: Boolean = false,
    val location: TrainerLocation? = null,
    val cosmetics: TrainerCosmetics = TrainerCosmetics(),
    val entity: TrainerEntitySettings = TrainerEntitySettings()
) {

    /**
     * The requirements to challenge this trainer, or null when it declares none that matter.
     *
     * A trainer that only sets rules on the player's team reads as not `hidden`, whatever it
     * says: it would otherwise vanish from the battle phone for a legendary taken along, and
     * come back once it is left at the PC, with nothing to tell the player why.
     */
    fun requirements(): TrainerRequirements? = requires?.takeIf { !it.isEmpty }
        ?.let { if (it.hidden && !it.hasMilestones) it.copy(hidden = false) else it }

    /** The rules on the player's team, with the healing [requirements] says nothing about. */
    fun teamRules(): TrainerTeamRules? = requires?.team

    /**
     * Whether a player may summon this trainer from the battle phone. [location] only restricts
     * where they may be called; [notCallable] is the explicit on/off switch.
     */
    fun callable(): Boolean = !notCallable

    /**
     * Logs the values that are words rather than numbers and were not recognised. Gson has no
     * opinion on them, so an unnoticed typo would silently pick the default - once at load is
     * the moment to say so. Skin images are checked when resolved; model IDs and aspects can
     * already be checked here without accessing client resources.
     */
    fun validate(id: ResourceLocation) {
        skin.validate(id)
        battle.validate(id)
        progress.validate(id)
        location?.validate(id)
        cosmetics.validate(id)
        TrainerTeams.validate(id, this)
        requires?.validate(id)
        if (loseRewards.any { it.firstWinOnly }) {
            warnTrainer(id, "firstWinOnly means nothing in loseRewards, where every loss pays. Remove it.")
        }
        if (!messages.hit.isNullOrBlank() && !entity.invulnerable) {
            warnTrainer(
                id, "messages.hit is only said by an invulnerable trainer. Set entity.invulnerable to true, or remove it."
            )
        }
        if (entity.healingRange != entity.healingReach()) {
            warnTrainer(
                id, "entity.healingRange {} is out of range, {} is used. Expected 1 to {}.",
                entity.healingRange, entity.healingReach(), TrainerEntitySettings.MAX_HEALING_RANGE
            )
        }
        if (!messages.away.isNullOrBlank() && !entity.healAtMachine) {
            warnTrainer(id, "messages.away is only said by a trainer who uses healing machines. Set entity.healAtMachine to true, or remove it.")
        }
        if (!messages.alreadyDefeated.isNullOrBlank() && progress.allowsRematch && progress.cooldownMillis == null) {
            warnTrainer(
                id, "messages.alreadyDefeated is only said by a trainer who takes no rematch, or not yet. Set progress.rematch to \"never\" " +
                    "or a progress.cooldown, or remove it."
            )
        }
    }
}
