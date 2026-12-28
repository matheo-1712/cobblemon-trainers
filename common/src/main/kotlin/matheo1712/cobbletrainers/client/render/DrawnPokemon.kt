package matheo1712.cobbletrainers.client.render

import com.cobblemon.mod.common.client.render.models.blockbench.FloatingState
import com.cobblemon.mod.common.client.render.models.blockbench.repository.RenderContext
import com.cobblemon.mod.common.client.render.models.blockbench.repository.VaryingModelRepository
import com.cobblemon.mod.common.entity.PoseType
import com.cobblemon.mod.common.entity.npc.NPCEntity
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.pokemon.RenderablePokemon
import com.mojang.blaze3d.vertex.PoseStack
import matheo1712.cobbletrainers.trainers.PokemonDescription
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.texture.OverlayTexture
import org.joml.Vector3f

/**
 * A Pokémon that goes with a trainer without being an entity: a model, and its animation from one
 * frame to the next.
 *
 * **It is drawn with a render context of its own, which names no entity.** Cobblemon draws a
 * trainer through the same `PosableModel` as this, and that is what the mod's hooks recognise a
 * trainer by: a Pokémon carrying the trainer's context would be dressed in their clothes.
 */
internal class DrawnPokemon(val description: String) {

    /** Null when the description names nothing this client knows: nothing is drawn then. */
    val pokemon: RenderablePokemon? = PokemonDescription.read(description)

    private val state = FloatingState().also { state -> pokemon?.let { state.currentAspects = it.aspects } }
    private val context = RenderContext().apply { put(RenderContext.RENDER_STATE, RenderContext.RenderState.WORLD) }

    /**
     * Draws the Pokémon standing at the origin of [pose], in model space - y downwards - and at
     * the size of its species.
     *
     * @param yaw Where it looks, in degrees from straight ahead. [pitch] is the same, downwards.
     * @param stride How far along its walk it is, and [speed] how fast, as an entity counts them.
     */
    fun draw(
        npc: NPCEntity,
        poseType: PoseType,
        pose: PoseStack,
        buffer: MultiBufferSource,
        light: Int,
        yaw: Float = 0f,
        pitch: Float = 0f,
        stride: Float = 0f,
        speed: Float = 0f
    ) {
        val pokemon = pokemon ?: return
        val species = pokemon.species.resourceIdentifier
        val model = VaryingModelRepository.getPoser(species, state)
        val timer = Minecraft.getInstance().timer
        val scale = pokemon.form.baseScale

        state.currentModel = model
        state.setPoseToFirstSuitable(poseType)
        state.updatePartialTicks(timer.realtimeDeltaTicks)
        model.context = context
        context.put(RenderContext.SPECIES, species)
        context.put(RenderContext.ASPECTS, pokemon.aspects)
        context.put(RenderContext.POSABLE_STATE, state)

        pose.pushPose()
        pose.scale(scale, scale, scale)
        try {
            val age = npc.tickCount + timer.getGameTimeDeltaPartialTick(true)
            model.applyAnimations(null, state, stride, speed, age, yaw, pitch)
            val skin = buffer.getBuffer(RenderType.entityCutout(VaryingModelRepository.getTexture(species, state)))
            model.withLayerContext(buffer, state, VaryingModelRepository.getLayers(species, state)) {
                model.render(context, pose, skin, light, OverlayTexture.NO_OVERLAY, -1)
            }
        } finally {
            model.setDefault()
            pose.popPose()
        }
    }

    /** Where a locator of the model was when it was last drawn, in the space [draw] was given. */
    fun locator(name: String): Vector3f? {
        val scale = pokemon?.form?.baseScale ?: return null
        return state.locatorStates[name]?.matrix?.getTranslation(Vector3f())?.mul(scale)
    }

    /**
     * Whether the trainer has sent that very Pokémon into battle: it has left their side, and
     * would otherwise be seen in both places. Told by species, which is all the two share.
     */
    fun isOnTheField(npc: NPCEntity): Boolean {
        val species = pokemon?.species?.resourceIdentifier ?: return false
        if (!npc.isInBattle()) return false
        return npc.level().getEntitiesOfClass(PokemonEntity::class.java, npc.boundingBox.inflate(FIELD_RANGE)) {
            it.ownerUUID == npc.uuid && it.exposedSpecies.resourceIdentifier == species
        }.isNotEmpty()
    }

    private companion object {
        /** How far around a battling trainer their Pokémon are looked for, in blocks. */
        const val FIELD_RANGE = 32.0
    }
}
