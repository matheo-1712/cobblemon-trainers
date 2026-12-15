package matheo1712.cobbletrainers.trainers

/**
 * How the trainer's body reacts to the world around it, outside of battle.
 *
 * Both map onto per-entity overrides Cobblemon already has on `NPCEntity` - `isInvulnerable`
 * and `isMovable` - which are why vanilla's own `Invulnerable` tag does nothing on a trainer:
 * `NPCEntity.isInvulnerableTo` reads its own flag and never the vanilla one. They are applied
 * by [TrainerEntityRules], never on the shared NPC class.
 *
 * Neither touches the battle or the right click: a battle never goes through the entity's
 * health, and talking to a trainer is an interaction, not an attack.
 *
 * @param invulnerable Whether players, mobs and the world stop hurting the trainer. Damage that
 *   bypasses invulnerability - `/kill`, the void - still goes through, so an operator keeps a
 *   way to remove one. No damage also means no knockback.
 * @param pushable Whether other entities can push the trainer around by walking into them.
 */
data class TrainerEntitySettings(
    val invulnerable: Boolean = false,
    val pushable: Boolean = true
)
