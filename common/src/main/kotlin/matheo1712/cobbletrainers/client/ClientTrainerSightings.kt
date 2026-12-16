package matheo1712.cobbletrainers.client

import com.cobblemon.mod.common.entity.npc.NPCEntity
import matheo1712.cobbletrainers.client.platform.ClientPlatform
import matheo1712.cobbletrainers.network.TrainerSightingsPayload
import matheo1712.cobbletrainers.trainers.TrainerAspects

/**
 * Tells the server, every few seconds, which trainers this client is drawing, so it can take
 * back the ones it no longer has (see `TrainerSightingsNetworking`).
 *
 * Every trainer is listed each time, not only new ones: a ghost is a trainer that *was* real
 * when it arrived, so one checked once and remembered as fine would never be caught.
 */
object ClientTrainerSightings {

    private const val INTERVAL_TICKS = 100

    private var ticks = 0

    fun register() {
        ClientPlatform.current.onClientTick { client ->
            if (++ticks < INTERVAL_TICKS) return@onClientTick
            ticks = 0

            val level = client.level ?: return@onClientTick
            val ids = level.entitiesForRendering()
                .filter { it is NPCEntity && TrainerAspects.TRAINER.isIn(it.aspects) }
                .take(TrainerSightingsPayload.MAX_IDS)
                .map { it.id }
            if (ids.isEmpty() || !ClientPlatform.current.canSend(TrainerSightingsPayload.TYPE)) return@onClientTick

            ClientPlatform.current.send(TrainerSightingsPayload(ids))
        }
    }
}
