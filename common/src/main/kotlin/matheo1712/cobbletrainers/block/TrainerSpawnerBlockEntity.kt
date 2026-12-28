package matheo1712.cobbletrainers.block

import com.cobblemon.mod.common.entity.npc.NPCEntity
import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.life.TrainerHealing
import matheo1712.cobbletrainers.trainers.TrainerAspects
import matheo1712.cobbletrainers.trainers.TrainerRegistry
import matheo1712.cobbletrainers.trainers.TrainerSpawner
import net.minecraft.core.BlockPos
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import java.util.UUID

/**
 * What a [TrainerSpawnerBlock] remembers, and the loop that keeps its trainer alive.
 *
 * The trainer is identified by its datapack ID rather than by the entity: the entity is only
 * ever a consequence, respawned whenever it is missing. [spawnedTrainer] holds the UUID of the
 * current one so it can be removed when the block loads and recreates it from today's datapack.
 *
 * The settings ride along into a structure for free - `StructureTemplate` saves and restores
 * block entity NBT - which is what makes a configured spawner reusable as part of a building.
 * What must *not* ride along is the running state, and that is why [spawnedTrainer] is only
 * trusted when the entity it names carries this very block's [spawnerAspect]: a spawner placed
 * from a structure inherits the UUID of the trainer of the block it was copied from, and would
 * otherwise adopt it - dragging someone else's trainer across the world instead of spawning
 * its own.
 */
class TrainerSpawnerBlockEntity(pos: BlockPos, state: BlockState) :
    BlockEntity(TrainerBlocks.TRAINER_SPAWNER_ENTITY, pos, state) {

    var trainerId: ResourceLocation? = null
        private set

    /** How far the trainer may drift from the block before it is brought back, in blocks. */
    var leashRadius: Int = DEFAULT_LEASH_RADIUS
        private set

    /** How long the block waits before putting a killed trainer back, in seconds. */
    var respawnDelaySeconds: Int = DEFAULT_RESPAWN_DELAY_SECONDS
        private set

    /**
     * Yaw the trainer is spawned with, read from the block's own facing rather than stored
     * here. That is what lets a structure turn it: `StructureTemplate` rotates block states
     * through [TrainerSpawnerBlock.rotate] and would have left a number in this NBT untouched.
     */
    private val facing: Float
        get() = blockState.getValue(TrainerSpawnerBlock.FACING).toYRot()

    private var spawnedTrainer: UUID? = null

    /** A saved block or a structure copy always rebuilds from today's datapack definition. */
    private var refreshAfterLoad = false
    private var structureCopyCleanupUntil = 0L

    /**
     * Game time at which the next spawn is due, or 0 when nothing is pending. Not saved: most of
     * what it holds is a few seconds of grace. The one wait worth keeping is [deathWaitUntil].
     */
    private var respawnAt: Long = 0L

    /**
     * Game time a killed trainer may come back at, or 0 when none is waited for.
     *
     * Saved, unlike [respawnAt]: a chunk that unloads and comes back, or a restart, would
     * otherwise put a trainer with a day-long delay back after [RELOAD_GRACE_TICKS]. Walking away
     * and returning was enough. Game time goes on while the chunk is unloaded, so the wait does too.
     */
    private var deathWaitUntil: Long = 0L

    /**
     * Whether this block has seen its trainer alive since the level loaded. It tells a trainer
     * that died - wait the full delay - from one that is merely not there yet, which is what a
     * block looks like right after its chunk loads or straight out of a structure.
     */
    private var seenAlive = false

    /** Keeps a trainer that no datapack provides from filling the log, once per block. */
    private var warnedUnknownTrainer = false

    /** Applies what the configuration screen sent back. */
    fun configure(trainerId: ResourceLocation?, leashRadius: Int, respawnDelaySeconds: Int) {
        val trainerChanged = trainerId != this.trainerId

        this.trainerId = trainerId
        this.leashRadius = leashRadius.coerceIn(MIN_LEASH_RADIUS, MAX_LEASH_RADIUS)
        this.respawnDelaySeconds = respawnDelaySeconds.coerceIn(0, MAX_RESPAWN_DELAY_SECONDS)

        // A block that now points somewhere else should not keep the trainer it used to hold:
        // clearing it makes the next tick spawn the new one, with no delay.
        if (trainerChanged) {
            warnedUnknownTrainer = false
            despawnTrainer()
            respawnAt = 0L
            deathWaitUntil = 0L
        }
        setChanged()
    }

    /**
     * Removes the trainer this block is responsible for, if it is loaded.
     *
     * The sweep on top of the UUID lookup catches a trainer whose block entity lost track of
     * it - a world copied without its entities, a chunk that unloaded at the wrong moment.
     */
    fun despawnTrainer() {
        val level = this.level as? ServerLevel ?: return
        spawnedTrainer?.let { uuid ->
            (level.getEntity(uuid) as? NPCEntity)?.takeIf { spawnerAspect() in it.aspects }?.discard()
        }
        sweepOrphans(level)
        spawnedTrainer = null
    }

    /** Recreate the NPC from the current definition, without touching the block settings. */
    fun respawnNow(): Boolean {
        val level = this.level as? ServerLevel ?: return false
        val id = trainerId ?: return false
        despawnTrainer()
        refreshAfterLoad = false
        respawnAt = 0L
        endDeathWait()
        seenAlive = false
        spawn(level, id)
        return spawnedTrainer != null
    }

    fun serverTick(level: ServerLevel) {
        // Once a second is plenty: nothing here reacts to a single tick, and the entity lookup
        // and distance check would otherwise run on every spawner in every loaded chunk.
        if (level.gameTime % CHECK_INTERVAL_TICKS != 0L) return

        val id = trainerId ?: return
        val tracked = spawnedTrainer?.let { level.getEntity(it) as? NPCEntity }

        // The block keeps its settings and waits: enabled again, the trainer comes back. One not
        // loaded yet stays tracked, so that it is taken away when it is.
        if (TrainerRegistry.isDisabled(id)) {
            if (tracked != null && tracked.battleIds.isEmpty()) {
                despawnTrainer()
                setChanged()
            }
            return
        }

        if (refreshAfterLoad) {
            if (respawnAt == 0L) {
                respawnAt = level.gameTime + RELOAD_GRACE_TICKS
                structureCopyCleanupUntil = level.gameTime + STRUCTURE_COPY_CLEANUP_TICKS
                // Never longer than the delay set on the block, which is also what bounds a game
                // time that comes from another world.
                deathWaitUntil = deathWaitUntil.coerceAtMost(level.gameTime + respawnDelaySeconds * 20L)
            }
            if (level.gameTime < respawnAt) return
            // A structure may carry an old entity as well as the block. Give entities time
            // to load, then discard the old one and build from the current trainer JSON.
            if (tracked?.battleIds?.isNotEmpty() == true) return
            // Killed before the block was saved: the rest of the wait is still owed. Asked after
            // the grace, because a trainer that had only strayed out of reach may turn up in it.
            if (tracked?.isAlive != true && level.gameTime < deathWaitUntil) return
            refreshAfterLoad = false
            respawnNow()
            return
        }

        if (tracked != null && tracked.isAlive && spawnerAspect() in tracked.aspects) {
            // Found again - a pending respawn was a false alarm, most likely a chunk that had
            // not finished loading its entities.
            seenAlive = true
            respawnAt = 0L
            endDeathWait()
            if (level.gameTime <= structureCopyCleanupUntil) sweepOrphans(level, tracked.uuid)
            keepNear(tracked)
            return
        }

        // A trainer that is loaded but marked for another position belongs to the block this
        // one was copied from. Disown it and spawn our own, without waiting. The aspect has to
        // be what decides, not `isAlive`: our own trainer stays resolvable for the length of
        // its death animation, and disowning it there would skip the respawn delay.
        if (tracked != null && spawnerAspect() !in tracked.aspects) {
            spawnedTrainer = null
            respawnAt = 0L
            deathWaitUntil = 0L
            setChanged()
        }

        if (respawnAt == 0L && spawnedTrainer != null) {
            respawnAt = level.gameTime + if (seenAlive) respawnDelaySeconds * 20L else RELOAD_GRACE_TICKS
            if (seenAlive) {
                deathWaitUntil = respawnAt
                setChanged()
            }
            return
        }
        if (level.gameTime < respawnAt) return

        spawn(level, id)
    }

    private fun spawn(level: ServerLevel, id: ResourceLocation) {
        if (TrainerRegistry.isDisabled(id)) return
        val definition = TrainerRegistry.get(id)
        if (definition == null) {
            if (!warnedUnknownTrainer) {
                CobblemonTrainers.LOGGER.warn(
                    "Trainer spawner at {} points at unknown trainer {} - is its datapack loaded?",
                    worldPosition,
                    id
                )
                warnedUnknownTrainer = true
            }
            respawnAt = level.gameTime + RETRY_INTERVAL_TICKS
            return
        }
        warnedUnknownTrainer = false

        sweepOrphans(level)

        val npc = TrainerSpawner.spawn(
            server = level.server,
            level = level,
            position = spawnPosition(),
            definition = definition,
            trainerId = id,
            yRot = facing,
            extraAspects = setOf(spawnerAspect())
        )
        if (npc == null) {
            respawnAt = level.gameTime + RETRY_INTERVAL_TICKS
            return
        }

        spawnedTrainer = npc.uuid
        respawnAt = 0L
        deathWaitUntil = 0L
        seenAlive = true
        setChanged()
    }

    /** Nothing is waited for any more, and the save has to forget it too. */
    private fun endDeathWait() {
        if (deathWaitUntil == 0L) return
        deathWaitUntil = 0L
        setChanged()
    }

    /**
     * Brings a trainer that has drifted too far back onto its block.
     *
     * A teleport rather than a fresh spawn: the trainer keeps its identity and its UUID, so
     * nothing else has to be rebuilt. Its health is restored on the way, since a respawned one
     * would have arrived at full - but only the entity's own health. The Pokémon team is left
     * exactly as it was: whether damage carries over is the trainer's `battle.healParty` to decide,
     * and healing here would quietly override it.
     *
     * A trainer in a battle is left alone: yanking it away mid-fight is worse than letting it
     * stand where it is until the battle ends.
     */
    private fun keepNear(npc: NPCEntity) {
        if (npc.battleIds.isNotEmpty()) return
        // Out to a healing machine, which may stand past the leash: the errand brings them back
        // itself, and puts them on their post if the way home is lost.
        if (TrainerHealing.isAway(npc)) return

        val home = spawnPosition()
        if (npc.position().distanceToSqr(home) <= leashRadius.toDouble() * leashRadius) return

        // Dropping the path matters as much as the teleport: the NPC would otherwise resume
        // walking to wherever it was heading, and be dragged back again a second later.
        npc.navigation.stop()
        npc.teleportTo(home.x, home.y, home.z)
        npc.yRot = facing
        npc.yHeadRot = facing
        npc.yBodyRot = facing

        npc.health = npc.maxHealth
    }

    /**
     * Discards superseded trainers around this block. Also runs while one is tracked, because
     * an entity chunk can arrive later than its replacement.
     *
     * The aspect is written at spawn time and saved to NBT, so this also catches a trainer the
     * block lost track of: one that wandered into a chunk which unloaded while the spawner kept
     * ticking, and came back after its replacement was already standing there.
     */
    private fun sweepOrphans(level: ServerLevel, keep: UUID? = null) {
        val aspect = spawnerAspect()
        val reach = leashRadius.toDouble() * 2 + 2
        val home = spawnPosition()
        // A structure saved with entities may place an old NPC beside a copy of the block. Its
        // spawner aspect still names the source block's position, so it is told by the trainer
        // it plays and by standing exactly where ours would - only while the copy is fresh.
        val copied = trainerId?.takeIf { level.gameTime <= structureCopyCleanupUntil }?.let(TrainerAspects.TRAINER::of)
        level.getEntitiesOfClass(NPCEntity::class.java, AABB.ofSize(home, reach, reach, reach)) { npc ->
            npc.uuid != keep && (
                aspect in npc.aspects ||
                    copied != null && copied in npc.aspects && TrainerAspects.SPAWNER.isIn(npc.aspects) &&
                    npc.position().distanceToSqr(home) < STRUCTURE_COPY_DISTANCE_SQR
                )
        }.forEach { it.discard() }
    }

    /** Bottom centre of the block: the trainer stands on whatever the block itself sits on. */
    private fun spawnPosition(): Vec3 =
        Vec3(worldPosition.x + 0.5, worldPosition.y.toDouble(), worldPosition.z + 0.5)

    private fun spawnerAspect(): String =
        TrainerAspects.SPAWNER.of(worldPosition.asLong())

    override fun loadAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.loadAdditional(tag, registries)

        trainerId = tag.getString(TRAINER_KEY).takeIf { it.isNotEmpty() }?.let { raw ->
            ResourceLocation.tryParse(raw) ?: run {
                CobblemonTrainers.LOGGER.warn("Invalid trainer ID {} on the spawner at {}", raw, worldPosition)
                null
            }
        }
        // A missing key means a block saved before the setting existed, not a zero.
        leashRadius = tag.intOr(LEASH_KEY, DEFAULT_LEASH_RADIUS).coerceIn(MIN_LEASH_RADIUS, MAX_LEASH_RADIUS)
        respawnDelaySeconds = tag.intOr(DELAY_KEY, DEFAULT_RESPAWN_DELAY_SECONDS).coerceIn(0, MAX_RESPAWN_DELAY_SECONDS)
        spawnedTrainer = if (tag.hasUUID(SPAWNED_KEY)) tag.getUUID(SPAWNED_KEY) else null
        seenAlive = false
        respawnAt = 0L
        // Only at the position it was saved at: a building saved while its trainer was dead would
        // otherwise hand the wait to every copy of it.
        deathWaitUntil = if (tag.getLong(DEATH_WAIT_POS_KEY) == worldPosition.asLong()) tag.getLong(DEATH_WAIT_KEY) else 0L
        refreshAfterLoad = trainerId != null
    }

    /**
     * Everything above the line is the configuration, and it is what a structure carries: save
     * a building with a configured spawner in it and every copy comes out configured the same.
     * Below it is the running state, saved so a restart does not duplicate the trainer - and
     * deliberately harmless to copy, since a UUID that names another block's trainer is thrown
     * away on the first tick, and a wait saved with another position is not read.
     */
    override fun saveAdditional(tag: CompoundTag, registries: HolderLookup.Provider) {
        super.saveAdditional(tag, registries)

        tag.putString(TRAINER_KEY, trainerId?.toString() ?: "")
        tag.putInt(LEASH_KEY, leashRadius)
        tag.putInt(DELAY_KEY, respawnDelaySeconds)

        spawnedTrainer?.let { tag.putUUID(SPAWNED_KEY, it) }
        if (deathWaitUntil > 0L) {
            tag.putLong(DEATH_WAIT_KEY, deathWaitUntil)
            tag.putLong(DEATH_WAIT_POS_KEY, worldPosition.asLong())
        }
    }

    private fun CompoundTag.intOr(key: String, default: Int): Int = if (contains(key)) getInt(key) else default

    companion object {
        const val DEFAULT_LEASH_RADIUS = 12
        const val MIN_LEASH_RADIUS = 1
        const val MAX_LEASH_RADIUS = 64

        const val DEFAULT_RESPAWN_DELAY_SECONDS = 30
        const val MAX_RESPAWN_DELAY_SECONDS = 86400

        private const val CHECK_INTERVAL_TICKS = 20L

        /** Backs off after a failed spawn, so a broken trainer is not retried every second. */
        private const val RETRY_INTERVAL_TICKS = 200L

        /**
         * How long a freshly loaded block waits for the old entity before replacing it. A
         * neighbouring chunk can finish loading after the block, including in a structure.
         */
        private const val RELOAD_GRACE_TICKS = 60L
        private const val STRUCTURE_COPY_DISTANCE_SQR = 0.5
        private const val STRUCTURE_COPY_CLEANUP_TICKS = 200L

        private const val TRAINER_KEY = "Trainer"
        private const val LEASH_KEY = "LeashRadius"
        private const val DELAY_KEY = "RespawnDelay"
        private const val SPAWNED_KEY = "SpawnedTrainer"
        private const val DEATH_WAIT_KEY = "RespawnAt"
        private const val DEATH_WAIT_POS_KEY = "RespawnPos"
    }
}
