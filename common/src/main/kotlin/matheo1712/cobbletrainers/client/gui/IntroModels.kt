package matheo1712.cobbletrainers.client.gui

import com.cobblemon.mod.common.client.gui.ProfileTransformType
import com.cobblemon.mod.common.client.gui.drawProfilePokemon
import com.cobblemon.mod.common.client.render.models.blockbench.FloatingState
import com.cobblemon.mod.common.client.render.models.blockbench.repository.RenderContext
import com.cobblemon.mod.common.client.render.models.blockbench.repository.VaryingModelRepository
import com.cobblemon.mod.common.entity.PoseType
import com.cobblemon.mod.common.pokemon.RenderablePokemon
import com.mojang.blaze3d.vertex.PoseStack
import matheo1712.cobbletrainers.client.render.TrainerMountRenderer
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.inventory.InventoryScreen
import net.minecraft.world.entity.LivingEntity
import org.joml.Quaternionf
import org.joml.Vector3f

/** The two 3D models a versus screen poses: a living entity, and a Pokémon of a team. */
internal object IntroModels {

    /** The yaw at which a model faces the player. */
    private const val FACING = 180f

    /** Smallest height an entity is scaled against, so a flat hitbox cannot blow the scale up. */
    private const val MIN_HEIGHT = 0.1f

    /**
     * Poses a living entity in the screen, then puts it back the way it was.
     *
     * This is vanilla's own inventory rendering, minus the mouse: the rotations belong to the
     * entity, so they are written onto it for the length of one call. The name tag goes with
     * them - a trainer's floating name would otherwise land in the middle of the screen.
     *
     * Last tick's rotations are written too: whatever is drawn between two ticks reads both, and
     * an entity no level ticks still holds the ones it was made with. The Pokémon on a trainer's
     * shoulder shook its head from one frame to the next for that.
     *
     * A trainer who rides a Pokémon is drawn on foot, these pictures being framed on a standing
     * figure - unless [height] says the frame was made for the two of them.
     *
     * @param tall Screen height of the figure. [yaw] and [tilt] are in degrees.
     * @param height What [tall] is the height of, in blocks, when it is not the entity alone.
     */
    fun drawEntity(
        guiGraphics: GuiGraphics,
        entity: LivingEntity,
        x: Float,
        y: Float,
        tall: Float,
        yaw: Float,
        tilt: Float,
        height: Float? = null
    ) {
        val framed = height ?: entity.bbHeight
        val scale = tall / framed.coerceAtLeast(MIN_HEIGHT)

        val camera = Quaternionf().rotateX(Math.toRadians(tilt.toDouble()).toFloat())
        val rotation = Quaternionf().rotateZ(Math.PI.toFloat()).mul(camera)

        val bodyRot = entity.yBodyRot
        val bodyRotO = entity.yBodyRotO
        val yRot = entity.yRot
        val xRot = entity.xRot
        val xRotO = entity.xRotO
        val headRot = entity.yHeadRot
        val headRotO = entity.yHeadRotO
        val named = entity.isCustomNameVisible

        entity.yBodyRot = FACING + yaw
        entity.yBodyRotO = entity.yBodyRot
        entity.yRot = FACING + yaw
        entity.xRot = 0f
        entity.xRotO = 0f
        entity.yHeadRot = entity.yRot
        entity.yHeadRotO = entity.yRot
        entity.isCustomNameVisible = false

        val draw = {
            InventoryScreen.renderEntityInInventory(
                guiGraphics, x, y, scale, Vector3f(0f, framed / 2f, 0f), rotation, camera, entity
            )
        }
        if (height == null) TrainerMountRenderer.onFoot(draw) else draw()

        entity.yBodyRot = bodyRot
        entity.yBodyRotO = bodyRotO
        entity.yRot = yRot
        entity.xRot = xRot
        entity.xRotO = xRotO
        entity.yHeadRot = headRot
        entity.yHeadRotO = headRotO
        entity.isCustomNameVisible = named
    }

    /**
     * Draws [member] the way the battle phone draws it, fitted into a square [tall] pixels wide
     * centred on [x], [y] - the same square the web editor shows.
     *
     * The rotated geometry is measured first, through [IntroPokemonBounds], and scaled to fit,
     * so a model fills the box the layer asks for whatever the size of the species.
     *
     * @param state One per layer, kept by the caller: it carries the animation between frames.
     */
    fun drawPokemon(
        guiGraphics: GuiGraphics,
        member: RenderablePokemon,
        state: FloatingState,
        rotation: Quaternionf,
        x: Float,
        y: Float,
        tall: Float,
        partialTick: Float
    ) {
        val model = VaryingModelRepository.getPoser(member.species.resourceIdentifier, state)
        state.currentModel = model
        state.setPoseToFirstSuitable(PoseType.PROFILE)
        state.updatePartialTicks(partialTick)

        val bounds = IntroPokemonBounds()
        val measuringPose = PoseStack()
        measuringPose.scale(1f, 1f, -1f)
        measuringPose.mulPose(rotation)
        val context = RenderContext()
        context.put(RenderContext.RENDER_STATE, RenderContext.RenderState.PROFILE)
        context.put(RenderContext.POSABLE_STATE, state)
        context.put(RenderContext.DO_QUIRKS, false)
        model.context = context
        try {
            model.applyAnimations(null, state, 0f, 0f, 0f, 0f, 0f)
            model.rootPart.render(context, measuringPose, bounds, 0, 0, -1)
        } finally {
            model.setDefault()
        }
        if (!bounds.extent.isFinite() || bounds.extent <= 0f) return
        val modelScale = tall / bounds.extent

        guiGraphics.withPose {
            translate(x - bounds.centerX * modelScale, y - bounds.centerY * modelScale, 0f)
            drawProfilePokemon(
                renderablePokemon = member,
                matrixStack = this,
                rotation = rotation,
                state = state,
                partialTicks = partialTick,
                scale = modelScale,
                profileTransformType = ProfileTransformType.NONE
            )
        }
    }
}
