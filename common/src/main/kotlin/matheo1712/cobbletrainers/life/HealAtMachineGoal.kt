package matheo1712.cobbletrainers.life

import com.cobblemon.mod.common.block.entity.HealingMachineBlockEntity
import com.cobblemon.mod.common.entity.npc.NPCEntity
import matheo1712.cobbletrainers.trainers.TrainerAspects
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.ai.goal.Goal
import net.minecraft.world.phys.Vec3
import java.util.EnumSet
import kotlin.math.abs

/**
 * Walks a trainer to a healing machine, has them use it, and walks them back to their post.
 *
 * Three legs, each with a deadline, so that no wall, missing machine or busy player can leave a
 * trainer stranded across the room:
 * - **to the machine** - given up after [WALK_TIMEOUT], healing the team anyway when
 *   `healParty` promised it ([TrainerHealing.giveUp]);
 * - **at the machine** - a beat to turn towards it, the press, then the wait while the balls
 *   glow. A machine someone else got to first is queued for, up to [QUEUE_TIMEOUT];
 * - **home** - and if the path home is lost for [RETURN_TIMEOUT], the trainer is put back on
 *   their post, as the spawner block's leash would.
 *
 * Points worth not rediscovering:
 * - **The errand survives a restart.** [TrainerAspects.TRIP] is saved with the entity, and a
 *   trainer loaded with it set resumes at the last leg: walking home. Whatever the team did not
 *   get healed is picked up by the next check, like any other wound.
 * - **A battle stops the goal but not the errand.** Nothing should start one while the trainer
 *   is away - right-clicking them is answered with [matheo1712.cobbletrainers.dialogue.TrainerDialogue.away] -
 *   but if something does, the trip resumes homewards once it is over.
 * - **Checks are throttled.** The machine search scans block entities around the post, so a
 *   trainer at rest asks once every [CHECK_INTERVAL] ticks, not every tick.
 */
internal class HealAtMachineGoal(private val npc: NPCEntity) : Goal() {

    private enum class Leg { TO_MACHINE, AT_MACHINE, HOME }

    private var leg = Leg.HOME
    private var machinePos: BlockPos? = null
    private var legTicks = 0
    private var nextPathAt = 0
    private var pressed = false
    private var finished = false

    /** Game time of the next look around for a machine. */
    private var nextCheck = 0L

    /** Game time the trainer was last busy with someone - see [TrainerHealing.isBusy]. */
    private var lastBusy = Long.MIN_VALUE / 2

    init {
        flags = EnumSet.of(Flag.MOVE, Flag.LOOK)
    }

    override fun requiresUpdateEveryTick() = true

    override fun canUse(): Boolean {
        val level = npc.level() as? ServerLevel ?: return false
        val now = level.gameTime
        if (TrainerHealing.isBusy(npc)) {
            lastBusy = now
            // The first look once they are free comes right after the settle, not a full
            // CHECK_INTERVAL later.
            nextCheck = now + SETTLE_AFTER_BUSY
            return false
        }
        if (now < nextCheck) return false
        nextCheck = now + CHECK_INTERVAL

        if (TrainerHealing.isAway(npc)) {
            begin(Leg.HOME)
            return true
        }
        // A breath between the last word of a battle and walking off.
        if (now - lastBusy < SETTLE_AFTER_BUSY) return false

        machinePos = TrainerHealing.tripTarget(npc, level) ?: return false
        begin(Leg.TO_MACHINE)
        return true
    }

    override fun canContinueToUse(): Boolean = !finished && npc.isAlive && npc.battleIds.isEmpty()

    override fun start() {
        finished = false
        if (leg == Leg.TO_MACHINE) TrainerHealing.leavePost(npc, TrainerHealing.TRIP_HEAL)
    }

    override fun stop() {
        npc.navigation.stop()
    }

    override fun tick() {
        legTicks++
        when (leg) {
            Leg.TO_MACHINE -> walkToMachine()
            Leg.AT_MACHINE -> useMachine()
            Leg.HOME -> walkHome()
        }
    }

    private fun walkToMachine() {
        val pos = machinePos ?: return begin(Leg.HOME)
        val target = Vec3.atBottomCenterOf(pos)
        if (within(target, USE_REACH)) {
            npc.navigation.stop()
            begin(Leg.AT_MACHINE)
            return
        }
        if (legTicks > WALK_TIMEOUT) {
            TrainerHealing.giveUp(npc)
            begin(Leg.HOME)
            return
        }
        pathTo(target)
    }

    private fun useMachine() {
        val pos = machinePos ?: return begin(Leg.HOME)
        npc.lookControl.setLookAt(Vec3.atCenterOf(pos))
        val machine = npc.level().getBlockEntity(pos) as? HealingMachineBlockEntity

        if (!pressed) {
            val party = npc.party
            if (machine == null || party == null) return begin(Leg.HOME)
            if (machine.isInUse || !machine.canHeal(party)) {
                // Someone got there first, or the charge ran out under us: wait our turn.
                if (legTicks > QUEUE_TIMEOUT) {
                    TrainerHealing.giveUp(npc)
                    begin(Leg.HOME)
                }
                return
            }
            if (legTicks < TURN_TICKS) return

            machine.activate(npc.uuid, party)
            // The press Cobblemon's own NPCs make on a machine.
            npc.playAnimation("punch_right", emptyList())
            pressed = true
            legTicks = 0
            return
        }

        val healing = machine != null && machine.currentUser == npc.uuid
        if (healing && legTicks < HEAL_TIMEOUT) return
        // The tray empties with a last chime: stand there for it rather than turn on our heels.
        if (legTicks < HEAL_MIN_TICKS) return
        begin(Leg.HOME)
    }

    private fun walkHome() {
        val post = TrainerAspects.POST.read(npc.appliedAspects)
        if (post == null) return arrive()

        val home = post.position
        if (within(home, STEP_REACH)) {
            // The path ends on the centre of a block; the post may sit anywhere inside it.
            npc.navigation.stop()
            npc.moveControl.setWantedPosition(home.x, home.y, home.z, WALK_SPEED * 0.6)
            if (within(home, ARRIVAL_REACH) || legTicks > RETURN_TIMEOUT) arrive()
            return
        }
        if (legTicks > RETURN_TIMEOUT) {
            npc.navigation.stop()
            npc.teleportTo(home.x, home.y, home.z)
            return arrive()
        }
        pathTo(home)
    }

    /**
     * Back on the post: the errand is over, and the trainer faces the room again. Head and body
     * are set along with the rotation, as the spawner block does after its leash: a standing mob
     * never turns its body on its own, so they would otherwise keep facing the way they walked in.
     */
    private fun arrive() {
        TrainerAspects.POST.read(npc.appliedAspects)?.let {
            npc.yRot = it.yaw
            npc.yHeadRot = it.yaw
            npc.yBodyRot = it.yaw
        }
        TrainerHealing.backAtPost(npc)
        finished = true
    }

    private fun begin(next: Leg) {
        leg = next
        legTicks = 0
        nextPathAt = 0
        pressed = false
    }

    /** Asks for a path when the last one is used up, no more than once every [REPATH_TICKS]. */
    private fun pathTo(target: Vec3) {
        if (!npc.navigation.isDone || legTicks < nextPathAt) return
        npc.navigation.moveTo(target.x, target.y, target.z, WALK_SPEED)
        nextPathAt = legTicks + REPATH_TICKS
    }

    private fun within(target: Vec3, reach: Double): Boolean {
        val dx = npc.x - target.x
        val dz = npc.z - target.z
        return dx * dx + dz * dz <= reach * reach && abs(npc.y - target.y) <= VERTICAL_USE_REACH
    }

    private companion object {
        /** What Cobblemon's own NPCs walk to a machine at. */
        const val WALK_SPEED = 0.35

        const val CHECK_INTERVAL = 40L
        /** Half a second between the last word of a battle and walking off. */
        const val SETTLE_AFTER_BUSY = 10L
        const val REPATH_TICKS = 20

        /** How close the trainer stands to press the machine: arm's length, as for a player. */
        const val USE_REACH = 2.0
        const val VERTICAL_USE_REACH = 2.0
        const val STEP_REACH = 1.0
        const val ARRIVAL_REACH = 0.15

        const val TURN_TICKS = 10
        const val HEAL_MIN_TICKS = 40
        const val HEAL_TIMEOUT = 200
        const val QUEUE_TIMEOUT = 300
        const val WALK_TIMEOUT = 400
        const val RETURN_TIMEOUT = 600
    }
}
