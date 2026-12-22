package matheo1712.cobbletrainers.trainers

import com.cobblemon.mod.common.api.npc.NPCClasses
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
 * - **`battle.challengeRange` rides along**, as an aspect: it is the one setting the client
 *   needs, and the entity is how it gets there.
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
        val definition = TrainerRegistry.findByAspects(entity.aspects) ?: return
        val settings = definition.entity
        entity.isInvulnerable = settings.invulnerable
        entity.isMovable = settings.pushable
        reconcileClass(entity, definition)
        syncChallengeReach(entity, definition)
    }

    /**
     * Puts `battle.challengeRange` where the client can read it - see [TrainerAspects.CHALLENGE].
     * Rewritten on every load, like the rest: a pack that lowers the range or removes it must
     * not leave the old one on trainers already standing.
     */
    private fun syncChallengeReach(npc: NPCEntity, definition: TrainerDefinition) {
        val reach = definition.battle.challengeReach()
        val current = TrainerAspects.CHALLENGE.read(npc.appliedAspects)
        if (current == reach || (current == null && reach == 0)) return

        if (reach == 0) npc.appliedAspects.removeIf(TrainerAspects.CHALLENGE::matches)
        else TrainerAspects.CHALLENGE.set(npc.appliedAspects, reach)
        npc.updateAspects()
    }

    /**
     * Moves a trainer onto the NPC class its definition asks for today - see
     * [TrainerSpawner.npcClassFor]. The class is saved with the entity, so without this a
     * trainer placed before `entity.healAtMachine` existed, or before a pack changed
     * `battle.healParty`, would keep healing the old way until respawned.
     *
     * The class setter draws a random name from the class: the trainer's own is put back.
     */
    private fun reconcileClass(npc: NPCEntity, definition: TrainerDefinition) {
        val wanted = TrainerSpawner.npcClassFor(definition)
        if (npc.npc.id == wanted) return
        val npcClass = NPCClasses.getByIdentifier(wanted) ?: return

        val name = npc.customName
        npc.npc = npcClass
        npc.customName = name
    }
}
