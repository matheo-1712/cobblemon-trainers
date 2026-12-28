package matheo1712.cobbletrainers.client.render

import com.cobblemon.mod.common.client.render.models.blockbench.PosableModel
import com.cobblemon.mod.common.entity.PoseType
import com.cobblemon.mod.common.entity.npc.NPCEntity
import com.google.common.collect.MapMaker
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.math.Axis
import matheo1712.cobbletrainers.trainers.PokemonDescription
import matheo1712.cobbletrainers.trainers.TrainerAspects
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.util.Mth
import net.minecraft.world.entity.Entity
import org.joml.Vector3f
import kotlin.math.max

/**
 * Draws the Pokémon a trainer rides, and seats the trainer on it.
 *
 * **There is no such Pokémon in the world.** A real one would have to be kept from being caught,
 * fought, led away or left behind each time a trainer comes and goes; this one exists where the
 * trainer is drawn, and nowhere else. The trainer's own entity never leaves the ground, so the
 * battle, the walk to a healing machine and the distances all stay what they are on foot.
 *
 * It takes three moments of the trainer's own drawing, each through a mixin:
 *
 * - [mount], before anything of the trainer is drawn: the Pokémon goes down first, because the
 *   seat is only known once it is posed, and because a second model drawn in the middle of the
 *   trainer's would close the buffer Cobblemon is filling. The pose stack is then left on the
 *   seat, which carries along everything drawn after it - body, clothes, name.
 * - [sit], once the trainer is animated and before the model is drawn: the legs are folded.
 * - [dismount], when all is done: the pose stack is given back.
 */
object TrainerMountRenderer {

    /** From a trainer's feet to what they sit on, legs folded, in blocks: the hip, less a thigh. */
    private const val SITTING_HEIGHT = 0.65f

    /** From what a trainer sits on to the top of their head, in blocks. */
    private const val SEATED_HEIGHT = 1.35f

    /** Vanilla's own riding pose, in radians. */
    private const val LEG_LIFT = -1.4137167f
    private const val LEG_SPREAD = 0.31415927f
    private const val LEG_ROLL = 0.07853982f
    private const val ARM_LIFT = -0.62831855f

    /** Walk speed under which a mount is standing still. */
    private const val STILL = 0.05f

    /** The most a mount widens where its trainer can be clicked, in blocks. */
    private const val MAX_PICK_RADIUS = 1.5f

    private class Mount(description: String) {
        val drawn = DrawnPokemon(description)
        val seat = drawn.pokemon?.let(PokemonDescription::seatOf)

        /** Height and width of the species, in blocks. */
        val height = drawn.pokemon?.form?.let { it.hitbox.height() * it.baseScale } ?: 0f
        val width = drawn.pokemon?.form?.let { it.hitbox.width() * it.baseScale } ?: 0f

        /** Height of the seat when last drawn, and a guess until then. */
        var seatHeight = height * 0.7f

        /** Whether the trainer was on it when last drawn, rather than on foot for a battle. */
        var ridden = false

        val total get() = max(height, seatHeight + SEATED_HEIGHT)
    }

    /** Weak and by identity, for the reasons [TrainerShoulderRenderer] gives. */
    private val mounts: MutableMap<NPCEntity, Mount> = MapMaker().weakKeys().makeMap()

    /** The trainer being drawn on a mount right now. */
    private var rider: NPCEntity? = null

    /** Set while a trainer is drawn in a picture made for someone standing. */
    private var onFoot = false

    /** Forgets every model, the resource packs they came from having changed. */
    fun clear() = mounts.clear()

    /** Draws what [picture] draws with every trainer on their own feet. */
    fun onFoot(picture: () -> Unit) {
        val before = onFoot
        onFoot = true
        try {
            picture()
        } finally {
            onFoot = before
        }
    }

    /**
     * Draws the mount and moves [pose] onto its seat.
     *
     * @param pose Where the trainer stands, with the axes of the world.
     * @return false when this trainer is on foot: nothing was drawn nor moved, and [dismount] must
     *   not be called.
     */
    fun mount(npc: NPCEntity, partialTick: Float, pose: PoseStack, buffer: MultiBufferSource, light: Int): Boolean {
        if (onFoot) return false
        val mount = mountOf(npc) ?: return false
        mount.ridden = false
        val seatName = mount.seat ?: return false
        if (npc.deathTime > 0 || mount.drawn.isOnTheField(npc)) return false

        val facing = Axis.YP.rotationDegrees(180f - Mth.rotLerp(partialTick, npc.yBodyRotO, npc.yBodyRot))
        val speed = npc.walkAnimation.speed(partialTick).coerceAtMost(1f)

        pose.pushPose()
        pose.mulPose(facing)
        // Into model space, as LivingEntityRenderer does for the trainer.
        pose.scale(-1f, -1f, 1f)
        mount.drawn.draw(
            npc, if (speed > STILL) PoseType.WALK else PoseType.STAND, pose, buffer, light,
            stride = npc.walkAnimation.position(partialTick), speed = speed
        )
        pose.popPose()

        // A model without the seat its species declares: drawn, but nothing to sit on.
        val seat = mount.drawn.locator(seatName) ?: return false
        val offset = facing.transform(Vector3f(-seat.x, -seat.y, seat.z))
        mount.seatHeight = offset.y
        mount.ridden = true

        // The box the game decides by whether to draw a trainer is that of someone on foot.
        npc.noCulling = true

        pose.pushPose()
        pose.translate(offset.x, offset.y - SITTING_HEIGHT * npc.npc.modelScale, offset.z)
        rider = npc
        return true
    }

    fun dismount(pose: PoseStack) {
        rider = null
        pose.popPose()
    }

    /** Folds the legs of the trainer about to be drawn, if they are the one on a mount. */
    fun sit(model: PosableModel, npc: NPCEntity) {
        if (npc !== rider) return
        val parts = model.relevantPartsByName
        parts["leg_right"]?.setRotation(LEG_LIFT, LEG_SPREAD, LEG_ROLL)
        parts["leg_left"]?.setRotation(LEG_LIFT, -LEG_SPREAD, -LEG_ROLL)
        parts["arm_right"]?.let { it.xRot += ARM_LIFT }
        parts["arm_left"]?.let { it.xRot += ARM_LIFT }
    }

    /**
     * How much farther than their own box a trainer can be clicked, in blocks: enough to reach
     * someone sitting above it, and the Pokémon under them. Null for anyone not on a mount.
     */
    fun pickRadius(entity: Entity): Float? {
        if (entity !is NPCEntity) return null
        val mount = mounts[entity]?.takeIf { it.ridden } ?: return null
        val above = mount.total - entity.bbHeight
        val beside = (mount.width - entity.bbWidth) / 2
        return max(above, beside).coerceIn(0f, MAX_PICK_RADIUS)
    }

    /** Height and width of the trainer with their mount, in blocks, or null when on foot. */
    fun sizeOf(npc: NPCEntity): Pair<Float, Float>? =
        mountOf(npc)?.takeIf { it.seat != null }?.let { it.total to max(it.width, npc.bbWidth) }

    private fun mountOf(npc: NPCEntity): Mount? {
        val aspects = npc.aspects
        if (!TrainerAspects.TRAINER.isIn(aspects)) return null
        val description = TrainerAspects.MOUNT.read(aspects)
        if (description == null) {
            mounts.remove(npc)
            return null
        }
        return mounts[npc]?.takeIf { it.drawn.description == description }
            ?: Mount(description).also { mounts[npc] = it }
    }
}
