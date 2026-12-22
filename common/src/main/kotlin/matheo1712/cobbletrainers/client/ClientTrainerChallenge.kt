package matheo1712.cobbletrainers.client

import com.cobblemon.mod.common.entity.npc.NPCEntity
import matheo1712.cobbletrainers.client.platform.ClientPlatform
import matheo1712.cobbletrainers.network.ChallengeTrainerPayload
import matheo1712.cobbletrainers.trainers.TrainerAspects
import matheo1712.cobbletrainers.trainers.TrainerBattleSettings
import net.minecraft.client.Minecraft
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.projectile.ProjectileUtil
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.HitResult

/**
 * The client's half of `battle.challengeRange`: tells a right-click aimed at a far trainer from
 * one aimed at nothing. Called by `client.MinecraftChallengeMixin` as the use key is pressed;
 * the server's half is [matheo1712.cobbletrainers.battle.TrainerChallengeReach].
 *
 * Vanilla keeps the first word: whatever it already targets within reach - an entity, or a block
 * in front of the trainer - is used as usual. A trainer only wins the click when nothing nearer
 * does, nothing stands in the way, and they are within the range their aspect announces.
 */
object ClientTrainerChallenge {

    /** Sends the challenge and returns true when the click was meant for a far trainer. */
    fun tryChallenge(minecraft: Minecraft): Boolean {
        val player = minecraft.player ?: return false
        val level = minecraft.level ?: return false
        if (player.isSpectator || player.isHandsBusy) return false

        val vanilla = minecraft.hitResult
        if (vanilla != null && vanilla.type == HitResult.Type.ENTITY) return false
        if (!ClientPlatform.current.canSend(ChallengeTrainerPayload.TYPE)) return false

        val max = TrainerBattleSettings.MAX_CHALLENGE_RANGE.toDouble()
        val eye = player.getEyePosition(1f)
        val look = player.getViewVector(1f).scale(max)
        val hit = ProjectileUtil.getEntityHitResult(
            player, eye, eye.add(look),
            player.boundingBox.expandTowards(look).inflate(1.0),
            { !it.isSpectator && it.isPickable },
            max * max
        ) ?: return false

        // The first thing in line, whatever it is: a Pokémon in front of the trainer is not
        // seen through.
        val npc = hit.entity as? NPCEntity ?: return false
        val reach = TrainerAspects.CHALLENGE.read(npc.aspects) ?: return false
        val distanceSqr = eye.distanceToSqr(hit.location)
        if (distanceSqr > reach.toDouble() * reach) return false

        // A block vanilla is aiming at, nearer than the trainer, is what the click was for.
        if (vanilla != null && vanilla.type == HitResult.Type.BLOCK &&
            eye.distanceToSqr(vanilla.location) < distanceSqr
        ) return false
        // And past vanilla's reach, a wall still hides them.
        val wall = level.clip(ClipContext(eye, hit.location, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))
        if (wall.type != HitResult.Type.MISS) return false

        ClientPlatform.current.send(ChallengeTrainerPayload(npc.id))
        player.swing(InteractionHand.MAIN_HAND)
        return true
    }
}
