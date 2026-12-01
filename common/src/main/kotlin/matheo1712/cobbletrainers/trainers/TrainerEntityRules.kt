package matheo1712.cobbletrainers.trainers

import com.cobblemon.mod.common.entity.npc.NPCEntity
import matheo1712.cobbletrainers.dialogue.TrainerDialogue
import matheo1712.cobbletrainers.platform.Platform
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity

/**
 * Applies a trainer's [TrainerEntitySettings] to its entity.
 *
 * Points worth not rediscovering:
 * - **Cobblemon already has the switches, per entity.** `NPCEntity.isInvulnerable` and
 *   `isMovable` are nullable overrides of the NPC class's own flags, read by
 *   `isInvulnerableTo` and `isPushable`. Writing them on the entity, never on the class, is
 *   what lets two trainers sharing `trainer.json` differ - the class is a singleton.
 * - **The hook is entity load, not spawn**, as for [TrainerGaze]. Loading also fires for a
 *   fresh spawn (`addFreshEntity`), so one rule covers the spawner block's respawn, a call
 *   and a command, and it also reaches trainers that were placed before the pack declared the
 *   block - a server does not have to respawn its gym leaders. A `/reload` reaches a trainer
 *   the next time its chunk loads.
 * - **Both values are always written**, defaults included. The trainer file is the source of
 *   truth: a pack that removes `invulnerable: true` must get a trainer that can be hurt again,
 *   not one stuck with what the entity saved to disk.
 * - **`messages.hit` answers the attack, not the damage.** An invulnerable trainer's `hurt`
 *   returns before anything happens, so the player's swing - a loader event - is the only
 *   trace of the blow. Melee only: an arrow is not someone walking up to the trainer.
 */
object TrainerEntityRules {

    fun register() {
        Platform.current.onEntityLoad { entity, _ -> apply(entity) }
        Platform.current.onPlayerAttack(::answerBlow)
    }

    private fun answerBlow(player: ServerPlayer, target: Entity) {
        if (target !is NPCEntity) return
        val definition = TrainerRegistry.findByAspects(target.aspects) ?: return
        if (!definition.entity.invulnerable) return
        TrainerDialogue.hit(target, player, definition)
    }

    private fun apply(entity: Entity) {
        if (entity !is NPCEntity) return
        val settings = TrainerRegistry.findByAspects(entity.aspects)?.entity ?: return
        entity.isInvulnerable = settings.invulnerable
        entity.isMovable = settings.pushable
    }
}
