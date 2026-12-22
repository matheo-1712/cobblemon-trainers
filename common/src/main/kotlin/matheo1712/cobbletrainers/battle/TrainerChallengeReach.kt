package matheo1712.cobbletrainers.battle

import com.cobblemon.mod.common.entity.npc.NPCEntity
import com.cobblemon.mod.common.util.getBattleState
import matheo1712.cobbletrainers.trainers.TrainerRegistry
import net.minecraft.server.level.ServerPlayer

/**
 * Challenging a trainer from farther than a right-click reaches - `battle.challengeRange`.
 *
 * Cobblemon has nothing for this: its send-out key challenges players and wild Pokémon only,
 * and a right-click on an NPC stops at Minecraft's entity reach, checked again by the server.
 * So the client looks for the trainer itself (`ClientTrainerChallenge`), sends which one it
 * was, and this answers it exactly as the right-click would have been answered.
 *
 * Points worth not rediscovering:
 * - **The client is not trusted.** The range is read from the definition, not from the aspect
 *   the client went by, and the distance and the line of sight are measured here. A small slack
 *   covers the player having moved between their click and its arrival.
 * - **The same door as a click up close.** The NPC's own interaction is called, as
 *   `NPCEntity.mobInteract` does - dialogue, refusals, the healing trip, all of it - rather than
 *   anything of ours, so nothing behaves differently because the player stood farther away.
 *   Not `mobInteract` itself: from afar, an item in hand must not do what it does to a mob - a
 *   name tag renaming the trainer, a lead tying them up.
 */
object TrainerChallengeReach {

    /** Blocks forgiven for a player who moved while their click was on its way. */
    private const val SLACK = 1.0

    fun challenge(player: ServerPlayer, entityId: Int) {
        if (!player.isAlive || player.isSpectator) return
        val npc = player.serverLevel().getEntity(entityId) as? NPCEntity ?: return
        if (!npc.isAlive) return
        val definition = TrainerRegistry.findByAspects(npc.aspects) ?: return

        val reach = definition.battle.challengeReach()
        if (reach <= 0) return
        val limit = reach + SLACK
        if (npc.boundingBox.distanceToSqr(player.eyePosition) > limit * limit) return
        if (!player.hasLineOfSight(npc)) return

        // What mobInteract does before the interaction: nothing for a trainer the player is
        // already fighting.
        if (player.getBattleState()?.first?.getActor(npc) != null) return

        (npc.interaction ?: npc.npc.interaction)?.interact(npc, player)
    }
}
