package matheo1712.cobbletrainers.trainers

/**
 * How the trainer's body reacts to the world around it, outside of battle.
 *
 * [invulnerable] and [pushable] map onto per-entity overrides Cobblemon already has on
 * `NPCEntity` - `isInvulnerable` and `isMovable` - which are why vanilla's own `Invulnerable` tag
 * does nothing on a trainer: `NPCEntity.isInvulnerableTo` reads its own flag and never the vanilla
 * one. They are applied by [TrainerEntityRules], never on the shared NPC class.
 *
 * Neither touches the battle or the right click: a battle never goes through the entity's
 * health, and talking to a trainer is an interaction, not an attack.
 *
 * @param invulnerable Whether players, mobs and the world stop hurting the trainer. Damage that
 *   bypasses invulnerability - `/kill`, the void - still goes through, so an operator keeps a
 *   way to remove one. No damage also means no knockback.
 * @param pushable Whether other entities can push the trainer around by walking into them.
 * @param healAtMachine Whether the trainer walks to a Cobblemon healing machine near their post
 *   when their team needs it, uses it, and walks back. See
 *   [matheo1712.cobbletrainers.life.TrainerHealing] for when "needs it" is. Without a machine in
 *   reach, a trainer heals exactly as `battle.healParty` always made them.
 * @param healingRange How far from their post, in blocks, the trainer looks for a machine.
 */
data class TrainerEntitySettings(
    val invulnerable: Boolean = false,
    val pushable: Boolean = true,
    val healAtMachine: Boolean = true,
    val healingRange: Int = DEFAULT_HEALING_RANGE
) {
    /** [healingRange], kept to what a walk across a gym can reasonably mean. */
    fun healingReach(): Int = healingRange.coerceIn(1, MAX_HEALING_RANGE)

    companion object {
        const val DEFAULT_HEALING_RANGE = 12
        const val MAX_HEALING_RANGE = 32
    }
}
