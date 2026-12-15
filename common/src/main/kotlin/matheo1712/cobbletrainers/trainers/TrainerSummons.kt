package matheo1712.cobbletrainers.trainers

import com.cobblemon.mod.common.entity.npc.NPCEntity
import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.platform.Platform
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.SectionPos
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * What every trainer brought to a player shares, whoever brought them: [TrainerCalls] for the
 * battle phone, [matheo1712.cobbletrainers.league.LeagueRuns] for a tournament.
 *
 * Each decides *where* to look; this is how a spot is judged, and how the trainer is put there.
 */
object TrainerSummons {

    /**
     * Spawns [trainerId] at [spot], facing [player] so the first thing they see is a trainer
     * looking at them, and marked with [marker] so the entity itself says who it came for.
     * The mark is saved to NBT, which is what lets an [OrphanSweeper] recognise it after a
     * restart.
     */
    fun spawnFor(
        player: ServerPlayer,
        spot: Vec3,
        definition: TrainerDefinition,
        trainerId: ResourceLocation,
        marker: TrainerAspect<UUID>
    ): NPCEntity? = TrainerSpawner.spawn(
        server = player.server,
        level = player.serverLevel(),
        position = spot,
        definition = definition,
        trainerId = trainerId,
        yRot = facing(spot, player.position()),
        extraAspects = listOf(marker.of(player.uuid))
    )

    /** Degrees a trainer turns to look from [from] towards [to]. */
    fun facing(from: Vec3, to: Vec3): Float =
        (Math.toDegrees(atan2(to.z - from.z, to.x - from.x)) - 90.0).toFloat()

    /**
     * Where a trainer would stand [radius] blocks from [origin] at [angle], or null when that
     * column holds nowhere within [maxRise] blocks of the origin's height.
     */
    fun spotAt(level: ServerLevel, origin: BlockPos, radius: Double, angle: Double, maxRise: Int = VERTICAL_SEARCH): Vec3? {
        val x = origin.x + (cos(angle) * radius).roundToInt()
        val z = origin.z + (sin(angle) * radius).roundToInt()
        val standing = standingSpot(level, x, z, origin.y, maxRise) ?: return null
        return Vec3(x + 0.5, standing.y.toDouble(), z + 0.5)
    }

    /**
     * The nearest spot in that column a trainer could stand on, measured from [aroundY] outwards.
     *
     * Not the surface height: a player in a cave would get a trainer waiting on the roof above
     * them, several dozen blocks and a wall away. Searching around the player's own Y answers
     * the cave and the open field with one rule.
     */
    private fun standingSpot(level: ServerLevel, x: Int, z: Int, aroundY: Int, maxRise: Int): BlockPos? {
        // Never generate or load a chunk to answer a button press. Asked in chunk coordinates:
        // both hasChunkAt overloads are deprecated, hasChunk is the one that is not.
        if (!level.hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z))) return null

        for (offset in 0..minOf(maxRise, VERTICAL_SEARCH)) {
            for (y in if (offset == 0) intArrayOf(aroundY) else intArrayOf(aroundY + offset, aroundY - offset)) {
                if (y <= level.minBuildHeight || y >= level.maxBuildHeight - 1) continue
                val pos = BlockPos(x, y, z)
                if (canStand(level, pos)) return pos
            }
        }
        return null
    }

    /**
     * Solid dry ground underfoot, and room for a body above it.
     *
     * **Never in a fluid**, and that takes three tests rather than one. The feet and the head
     * are the obvious two. The third is the ground itself: a waterlogged slab, a stair under the
     * surface, a block of ice sitting in a lake are all sturdy enough to stand on and all put
     * the trainer in the water.
     */
    private fun canStand(level: ServerLevel, pos: BlockPos): Boolean {
        val ground = pos.below()
        val groundState = level.getBlockState(ground)
        if (!groundState.isFaceSturdy(level, ground, Direction.UP)) return false
        if (!groundState.fluidState.isEmpty) return false
        if (!level.getFluidState(pos).isEmpty || !level.getFluidState(pos.above()).isEmpty) return false

        // A collision test rather than an air test: grass, flowers and snow are not obstacles,
        // and demanding air would push the trainer out of every meadow.
        val body = AABB(
            pos.x + 0.5 - BODY_HALF_WIDTH, pos.y.toDouble(), pos.z + 0.5 - BODY_HALF_WIDTH,
            pos.x + 0.5 + BODY_HALF_WIDTH, pos.y + BODY_HEIGHT, pos.z + 0.5 + BODY_HALF_WIDTH
        )
        return level.noCollision(body)
    }

    /** How far above and below the player a column is searched, which is what answers a cave. */
    private const val VERTICAL_SEARCH = 8

    private const val BODY_HALF_WIDTH = 0.4
    private const val BODY_HEIGHT = 1.9
}

/**
 * Takes away the summoned trainers nothing is waiting for any more.
 *
 * A summons lives in memory, an entity on disk: quit a world while the trainer stands in a
 * loaded chunk and the two disagree. The entity carries its player in [marker], so the rule is
 * simply that a marked trainer its owner is not [expecting] is a leftover.
 *
 * Judged a tick after the entity joined rather than from inside the load event: the event fires
 * from inside the entity's own tracking setup - `addFreshEntity` and a chunk coming back both go
 * through it - and taking an entity back out there is delicate. By the next tick a trainer
 * spawned for a live summons has had it written down.
 */
class OrphanSweeper(
    private val marker: TrainerAspect<UUID>,
    private val expecting: (owner: UUID) -> NPCEntity?
) {

    private val pending = mutableListOf<NPCEntity>()

    fun register() {
        Platform.current.onEntityLoad { entity, _ ->
            if (entity is NPCEntity && marker.isIn(entity.aspects)) pending += entity
        }
        Platform.current.onServerTick { sweep() }
        Platform.current.onServerStopped { pending.clear() }
    }

    private fun sweep() {
        if (pending.isEmpty()) return

        for (entity in pending) {
            if (entity.isRemoved) continue
            val owner = marker.read(entity.aspects) ?: continue
            if (expecting(owner) === entity) continue

            CobblemonTrainers.LOGGER.debug("Removing a {} trainer nothing is waiting for: {}", marker.prefix, entity.uuid)
            entity.discard()
        }
        pending.clear()
    }
}
