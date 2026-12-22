package matheo1712.cobbletrainers.network

import io.netty.buffer.ByteBuf
import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.battle.TrainerChallengeReach
import matheo1712.cobbletrainers.platform.Platform
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload

/**
 * The right-click a player aimed at a trainer standing beyond Minecraft's reach - see
 * [TrainerChallengeReach]. Only the entity travels: whether it is a trainer, how far it may be
 * challenged from and whether the player can see it are all decided again on the server.
 */
object TrainerChallengeNetworking {

    fun register() {
        Platform.current.registerC2S(ChallengeTrainerPayload.TYPE, ChallengeTrainerPayload.CODEC)

        Platform.current.receive(ChallengeTrainerPayload.TYPE) { payload, player ->
            TrainerChallengeReach.challenge(player, payload.entityId)
        }
    }
}

/** Client -> server: the player right-clicked this trainer from afar. */
data class ChallengeTrainerPayload(val entityId: Int) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<ChallengeTrainerPayload> = TYPE

    companion object {
        val TYPE: CustomPacketPayload.Type<ChallengeTrainerPayload> =
            CustomPacketPayload.Type(CobblemonTrainers.id("challenge_trainer"))

        val CODEC: StreamCodec<ByteBuf, ChallengeTrainerPayload> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ChallengeTrainerPayload::entityId,
            ::ChallengeTrainerPayload
        )
    }
}
