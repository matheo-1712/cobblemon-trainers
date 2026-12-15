package matheo1712.cobbletrainers.network

import com.cobblemon.mod.common.entity.npc.NPCEntity
import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.platform.Platform
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket
import io.netty.buffer.ByteBuf

/**
 * Takes away the trainers a client still draws but the server no longer has.
 *
 * Such a ghost has been seen after leaving a world in the middle of a battle with a block's
 * trainer: a figure standing there that cannot be talked to, fought or killed, because every
 * interaction names an entity id the server has never heard of and is dropped in silence. The
 * [matheo1712.cobbletrainers.trainers.OrphanSweeper] cannot reach it - it only sees the server's
 * entities, and this one exists on the client alone.
 *
 * So the client lists the trainers it is drawing, and the server answers with vanilla's own
 * removal packet for every id it cannot find in that player's level. Entity ids are never
 * reused within a session, so an id the server does not know is gone for good: removing it is
 * always right, whatever left it behind. A client can only ever clean its own world with this.
 */
object TrainerSightingsNetworking {

    fun register() {
        Platform.current.registerC2S(TrainerSightingsPayload.TYPE, TrainerSightingsPayload.CODEC)

        Platform.current.receive(TrainerSightingsPayload.TYPE) { payload, player ->
            val level = player.serverLevel()
            val ghosts = payload.ids.filter { id ->
                val entity = level.getEntity(id)
                entity !is NPCEntity || entity.isRemoved
            }
            if (ghosts.isEmpty()) return@receive

            CobblemonTrainers.LOGGER.debug("Removing {} trainer(s) only {}'s client still had", ghosts.size, player.scoreboardName)
            player.connection.send(ClientboundRemoveEntitiesPacket(*ghosts.toIntArray()))
        }
    }
}

/** Client -> server: the entity ids of the trainers the client is drawing. */
data class TrainerSightingsPayload(val ids: List<Int>) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<TrainerSightingsPayload> = TYPE

    companion object {
        /** Bounds what one packet makes the server look up. A client never draws this many trainers. */
        const val MAX_IDS = 256

        val TYPE: CustomPacketPayload.Type<TrainerSightingsPayload> =
            CustomPacketPayload.Type(CobblemonTrainers.id("trainer_sightings"))

        val CODEC: StreamCodec<ByteBuf, TrainerSightingsPayload> = StreamCodec.composite(
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(MAX_IDS)), TrainerSightingsPayload::ids,
            ::TrainerSightingsPayload
        )
    }
}
