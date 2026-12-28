package matheo1712.cobbletrainers.trainers

import com.cobblemon.mod.common.entity.npc.NPCEntity
import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.battle.TrainerBattleIntro
import matheo1712.cobbletrainers.battle.TrainerBattleState
import matheo1712.cobbletrainers.config.ServerConfig
import matheo1712.cobbletrainers.config.ServerConfigFile
import matheo1712.cobbletrainers.dialogue.TrainerDialogue
import matheo1712.cobbletrainers.platform.Platform
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import java.util.UUID

/**
 * Summoning a trainer from the battle phone, and everything that follows from it.
 *
 * The mod never spawns a trainer on its own: one stands where an operator placed it - a
 * command or a trainer spawner block - or it comes because a player asked for it here. That
 * asking is what a [TrainerLocation] block opens up, and a trainer without one is never
 * callable at all.
 *
 * What a call costs a player is being in the right place, nothing else. What it is worth is
 * bounded instead: **one called trainer per player at a time**, and no second copy of the same
 * trainer within [CROWD_RADIUS] of the first.
 *
 * How far they arrive, how far they wait and how long they sulk are the admin's to set, see
 * [ServerConfig.CallSettings].
 *
 * Points worth not rediscovering:
 * - **Every check is redone here**, though the phone greys out the button it knows about. The
 *   request comes from a client, so its word that the trainer is callable, unlocked and listed
 *   is worth nothing.
 * - **The place is checked once, when the button is pressed.** A player who walks out of the
 *   desert while the trainer is arriving keeps them: the condition is on the call, not on the
 *   trainer standing there.
 * - **Nothing here is saved.** A call is a few minutes of a session, so the record lives in
 *   memory and a restart forgets it. What that leaves behind - a trainer standing in a chunk
 *   whose call nobody remembers - is swept up by [orphans].
 * - **A call ends when its caller leaves**, which is what keeps a called trainer out of the
 *   world save: `PlayerList.removeAll` runs before the world is written, so quitting a solo
 *   world takes the trainer along instead of leaving it standing there forever. See [sendHome].
 * - **A trainer in a battle is never taken away** while the caller is still playing. Removing
 *   an actor mid-battle is what [matheo1712.cobbletrainers.battle.TrainerBattleEventHandler]
 *   has to clean up after, and there is no reason to cause it on purpose - but a battle whose
 *   player has gone is not a battle anyone is playing.
 */
object TrainerCalls {

    /**
     * A trainer standing in the world because a player asked for them. The caller is the key
     * of [calls].
     *
     * The entity is held directly rather than by UUID: a lookup by UUID cannot tell a trainer
     * that died from one whose chunk unloaded, and those two want opposite answers.
     */
    private class Call(val entity: NPCEntity) {
        /** Game time the trainer leaves at, set once their battle is over. Null while they wait. */
        var dismissAt: Long? = null

        /**
         * Whether the trainer is in a battle still being played. Not `battleIds` on its own, which
         * keeps a closed battle's id for a few seconds - see [TrainerBattleState].
         */
        fun inBattle(): Boolean = TrainerBattleState.inLiveBattle(entity.battleIds)
    }

    /** One call per player, which is what makes "call someone else" mean "send this one home". */
    private val calls = mutableMapOf<UUID, Call>()

    /** Game time a trainer starts answering that player again, after being killed by someone. */
    private val sulking = mutableMapOf<Pair<UUID, ResourceLocation>, Long>()

    /** Called trainers a restart left standing with no call behind them. */
    private val orphans = OrphanSweeper(TrainerAspects.CALL) { calls[it]?.entity }

    private val settings: ServerConfig.CallSettings get() = ServerConfigFile.current.calls

    /** Whether that trainer ever comes when called: the pack's word, then the admin's. */
    fun answers(definition: TrainerDefinition): Boolean = definition.callable() && settings.enabled

    fun register() {
        Platform.current.onServerTick { server -> tick(server) }
        Platform.current.onLivingDeath { entity, _ -> onDeath(entity) }
        Platform.current.onDisconnect { player -> sendHome(player.uuid) }
        Platform.current.onServerStopped {
            calls.clear()
            sulking.clear()
        }
        orphans.register()
    }

    /**
     * What a call comes to, for the phone to show.
     *
     * @param accepted Whether the trainer is on their way.
     * @param spoken Whether the first of [lines] is the trainer talking, rather than the mod.
     */
    class Answer(val accepted: Boolean, val spoken: Boolean, val lines: List<Component>)

    /**
     * Answers a player pressing the call button.
     *
     * Every refusal has words, never silence: a button that does nothing is indistinguishable
     * from a broken one. The caller shows them - only the arrival also goes to chat, because its
     * coordinates have to outlive the phone being put away.
     */
    fun call(player: ServerPlayer, trainerId: ResourceLocation): Answer {
        // Callability is the location block naming a *place*, never merely existing: a block
        // holding only a label says where the trainer is without offering to fetch them.
        val definition = TrainerRegistry.get(trainerId)
            ?.takeIf { it.progress.listed && !TrainerRegistry.isDisabled(trainerId) && !TrainerLock.isHiddenFrom(player, trainerId, it) }
            ?: return refused(CobblemonTrainers.lang("chat.call.unknown"))

        val name = Component.translatable(definition.name)

        if (!answers(definition)) return refused(CobblemonTrainers.lang("chat.call.not_callable", name))

        val missing = TrainerLock.unmet(player, trainerId, definition)
        if (missing.isNotEmpty()) {
            // The pack's own words are the trainer speaking; the mod's default is not.
            val spoken = !definition.requirements()?.message.isNullOrBlank()
            return Answer(accepted = false, spoken, TrainerLock.refusalLines(definition, missing))
        }

        if (!definition.progress.allowsRematch &&
            TrainerProgress.of(player.server).hasDefeated(trainerId, player.uuid)
        ) {
            return definition.messages.alreadyDefeatedLine()?.let { said(it) }
                ?: refused(CobblemonTrainers.lang("chat.already_defeated", name))
        }

        TrainerCooldown.remaining(player, trainerId, definition)?.let { left ->
            val lines = TrainerCooldown.refusalLines(definition, left)
            return Answer(accepted = false, spoken = definition.messages.alreadyDefeatedLine() != null, lines)
        }

        // Refused rather than silently orphaning the previous one: dismiss() rightly refuses to
        // remove a trainer mid-battle, so overwriting the record here would leave an entity
        // nothing tracks any more - and it would never be sent home.
        if (calls[player.uuid]?.inBattle() == true) return refused(CobblemonTrainers.lang("chat.call.in_battle"))

        val level = player.serverLevel()
        remainingSulk(player.uuid, trainerId, level)?.let { seconds ->
            return refused(CobblemonTrainers.lang("chat.call.sulking", name, seconds))
        }

        val wrongPlace = TrainerPlace.unmet(level, player.blockPosition(), definition.location)
        if (wrongPlace.isNotEmpty()) {
            // Built like a locked trainer's refusal: the lines are the conditions themselves,
            // so the message never says anything other than what was tested.
            return refused(
                CobblemonTrainers.lang("chat.call.wrong_place", name),
                *wrongPlace.map { CobblemonTrainers.lang("requirement.line", it) }.toTypedArray()
            )
        }

        if (alreadyNearby(level, player, trainerId)) {
            return said(
                definition.location?.busy?.takeIf { it.isNotBlank() }?.let { Component.translatable(it) }
                    ?: CobblemonTrainers.lang("chat.call.busy")
            )
        }

        val spot = findSpot(level, player.blockPosition())
            ?: return refused(CobblemonTrainers.lang("chat.call.no_room", name))

        // Only now: a refused call must leave the trainer already standing there alone.
        dismiss(player.uuid)

        val npc = TrainerSummons.spawnFor(player, spot, definition, trainerId, TrainerAspects.CALL)
            ?: return refused(CobblemonTrainers.lang("chat.call.failed", name))

        calls[player.uuid] = Call(npc)

        val (x, y, z) = Triple(spot.x.toInt(), spot.y.toInt(), spot.z.toInt())
        val arrival = definition.location?.arrival?.takeIf { it.isNotBlank() }
            ?.let { Component.translatable(it, x, y, z) }
            ?: CobblemonTrainers.lang("chat.call.arrival", x, y, z)
        player.sendSystemMessage(CobblemonTrainers.lang("chat.trainer_message", name, arrival))

        CobblemonTrainers.LOGGER.debug("{} called trainer {} to {}, {}, {}", player.gameProfile.name, trainerId, x, y, z)
        return Answer(accepted = true, spoken = true, listOf(arrival))
    }

    /** The mod turning a call down, on the trainer's behalf. */
    private fun refused(vararg lines: Component) = Answer(accepted = false, spoken = false, lines.toList())

    /** The trainer turning it down in their own words. */
    private fun said(line: Component) = Answer(accepted = false, spoken = true, listOf(line))

    /**
     * Called when a battle ends, so a trainer who came when called leaves once they are done.
     *
     * A delay rather than a vanishing: the losing and winning lines are sent by the battle
     * handler at that exact moment, and a trainer who disappears while speaking reads as a bug.
     */
    fun dismissAfterBattle(npc: NPCEntity) {
        val call = calls.values.firstOrNull { it.entity === npc } ?: return
        call.dismissAt = npc.level().gameTime + DISMISS_DELAY_TICKS
    }

    /** Sends a player's called trainer home, if they have one and it is not mid-battle. */
    private fun dismiss(playerId: UUID) {
        if (calls[playerId]?.inBattle() == true) return
        sendHome(playerId)
    }

    /**
     * Ends the call of a player who is no longer there, battle or no battle.
     *
     * The rule sparing a trainer mid-battle is about not pulling an actor out from under a
     * player who is playing; a battle whose player has left is not that. The removal is what
     * [matheo1712.cobbletrainers.battle.TrainerBattleEventHandler] turns into a clean stop, on
     * the unload event it already watches.
     *
     * Doing it the moment the player disconnects, rather than leaving it to [tick], is what
     * keeps a called trainer out of the world save: `MinecraftServer.stopServer` removes its
     * players before it writes the worlds, so a solo player quitting - mid-battle included -
     * takes their trainer with them instead of leaving one standing there for good.
     */
    private fun sendHome(playerId: UUID) {
        val call = calls.remove(playerId) ?: return
        if (!call.entity.isRemoved) call.entity.discard()
    }

    /**
     * Whether that trainer is already standing somewhere around, called or placed by a block.
     *
     * Only loaded entities are seen, so a copy sitting in an unloaded chunk far away does not
     * block a call - which is the point: the rule is about two of the same person being visible
     * at once, not about counting them world-wide.
     */
    private fun alreadyNearby(level: ServerLevel, player: ServerPlayer, trainerId: ResourceLocation): Boolean {
        val box = AABB.ofSize(player.position(), CROWD_RADIUS * 2, CROWD_RADIUS * 2, CROWD_RADIUS * 2)
        return level.getEntitiesOfClass(NPCEntity::class.java, box) { npc ->
            TrainerRegistry.idFromAspects(npc.aspects) == trainerId
        }.isNotEmpty()
    }

    /**
     * Somewhere the trainer can stand, a walk away from the player rather than under their nose.
     *
     * Three passes, in the order the result is preferred.
     *
     * 1. Scattered attempts through the ring the trainer is meant to arrive in, at a random
     *    angle and distance each time, so two calls in the same clearing do not put them on the
     *    same rock.
     * 2. **Closer**, ring by ring, when that ring holds nowhere to stand. A player in a
     *    clearing surrounded by water or cliffs has ground right next to them and none at
     *    twenty blocks, and arriving near is better than arriving over the ridge.
     * 3. Further out, as a last resort - down a ravine, on a small island - because refusing
     *    the call is worse than a longer walk.
     */
    private fun findSpot(level: ServerLevel, origin: BlockPos): Vec3? {
        val random = level.random
        val nearest = settings.minDistance
        val furthest = settings.maxDistance

        repeat(SCATTER_ATTEMPTS) {
            val radius = nearest + random.nextInt(furthest - nearest + 1)
            val angle = random.nextDouble() * 2 * Math.PI
            TrainerSummons.spotAt(level, origin, radius.toDouble(), angle)?.let { return it }
        }

        // Inwards first, and nearest last: the closest ring that works wins, but the trainer is
        // never put right on top of the player - CLOSEST_ARRIVAL keeps a couple of blocks.
        var radius = nearest - RING_STEP
        while (radius >= ServerConfig.CLOSEST_ARRIVAL) {
            ringSpot(level, origin, radius)?.let { return it }
            radius -= RING_STEP
        }

        radius = furthest + RING_STEP
        while (radius <= ServerConfig.FURTHEST_ARRIVAL) {
            ringSpot(level, origin, radius)?.let { return it }
            radius += RING_STEP
        }
        return null
    }

    /** Walks one ring of candidate angles, starting somewhere random so a ring is not a rut. */
    private fun ringSpot(level: ServerLevel, origin: BlockPos, radius: Int): Vec3? {
        val offset = level.random.nextInt(RING_ANGLES)
        for (step in 0 until RING_ANGLES) {
            val angle = 2 * Math.PI * ((offset + step) % RING_ANGLES) / RING_ANGLES
            TrainerSummons.spotAt(level, origin, radius.toDouble(), angle)?.let { return it }
        }
        return null
    }

    /**
     * Sends home the trainers whose call is over: the caller left, went too far, or the battle
     * they came for has finished. One disabled since they came leaves as well.
     */
    private fun tick(server: MinecraftServer) {
        if (calls.isEmpty()) return

        val time = server.overworld().gameTime
        if (time % CHECK_INTERVAL_TICKS != 0L) return

        calls.entries.removeIf { (playerId, call) ->
            val entity = call.entity
            // Removed covers a chunk unload as well as a discard. Either way the record is
            // stale; a leftover entity is caught by the orphan sweep when its chunk comes back.
            if (entity.isRemoved) return@removeIf true

            // Asked before the battle: a battle only outranks the rest while someone is still
            // playing it. Disconnecting has already gone through sendHome by now, so this is
            // the net under it rather than the rule itself.
            val player = server.playerList.getPlayer(playerId)
            if (player == null) {
                entity.discard()
                return@removeIf true
            }

            // A battle its caller is playing is never interrupted, whatever else they do. Asked
            // before the dismissal: a rematch started before the trainer had left would otherwise
            // be cut short by the departure the previous battle set. Nothing to clear, the end of
            // this battle sets a new one - see [dismissAfterBattle].
            if (call.inBattle()) return@removeIf false

            // The dialogue box draws its portrait from the entity, so a trainer removed while
            // their caller is still reading leaves an empty frame in front of them. A versus
            // screen is the same wait one step later: the battle it announces is about to open.
            // Both only ever postpone: once the box or the screen is gone, with no battle behind
            // it, the trainer leaves on the next pass.
            val dismissAt = call.dismissAt
            val leaving = dismissAt != null && time >= dismissAt
            if (leaving && !TrainerDialogue.isTalking(player, entity) && !TrainerBattleIntro.isPending(player)) {
                entity.discard()
                return@removeIf true
            }

            val leash = settings.leashDistance.toDouble()
            val gone = player.level() !== entity.level() ||
                player.distanceToSqr(entity) > leash * leash ||
                TrainerRegistry.idFromAspects(entity.aspects)?.let(TrainerRegistry::isDisabled) == true
            if (gone) entity.discard()
            gone
        }
    }

    /**
     * A called trainer killed by anything at all costs their caller the call, and holds it
     * against them for [ServerConfig.CallSettings.sulkSeconds].
     *
     * That delay is the only thing standing between the mod and a trainer farmed with a sword
     * rather than fought - and it is short enough that losing one to a creeper is an annoyance,
     * not a punishment.
     */
    private fun onDeath(entity: Entity) {
        if (entity !is NPCEntity) return
        val trainerId = TrainerRegistry.idFromAspects(entity.aspects) ?: return
        val callerId = TrainerAspects.CALL.read(entity.aspects) ?: return

        calls.remove(callerId)
        sulking[callerId to trainerId] = entity.level().gameTime + settings.sulkSeconds * TICKS_PER_SECOND
    }

    /** Seconds left before that trainer answers this player again, or null when they already do. */
    private fun remainingSulk(playerId: UUID, trainerId: ResourceLocation, level: ServerLevel): Int? {
        val until = sulking[playerId to trainerId] ?: return null
        val left = until - level.gameTime
        if (left <= 0) {
            sulking.remove(playerId to trainerId)
            return null
        }
        return ((left + TICKS_PER_SECOND - 1) / TICKS_PER_SECOND).toInt()
    }

    private const val TICKS_PER_SECOND = 20L

    private const val RING_STEP = 2
    private const val RING_ANGLES = 12
    private const val SCATTER_ATTEMPTS = 24

    /** No second copy of one trainer within this many blocks of a call. */
    private const val CROWD_RADIUS = 100.0

    /** Long enough to speak their closing line before leaving. */
    private const val DISMISS_DELAY_TICKS = 5 * TICKS_PER_SECOND

    private const val CHECK_INTERVAL_TICKS = 20L
}
