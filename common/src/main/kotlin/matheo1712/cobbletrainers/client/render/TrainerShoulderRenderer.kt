package matheo1712.cobbletrainers.client.render

import com.cobblemon.mod.common.client.render.models.blockbench.FloatingState
import com.cobblemon.mod.common.client.render.models.blockbench.repository.RenderContext
import com.cobblemon.mod.common.client.render.models.blockbench.repository.VaryingModelRepository
import com.cobblemon.mod.common.entity.PoseType
import com.cobblemon.mod.common.entity.npc.NPCEntity
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity
import com.cobblemon.mod.common.pokemon.RenderablePokemon
import com.google.common.collect.MapMaker
import com.mojang.blaze3d.vertex.PoseStack
import matheo1712.cobbletrainers.trainers.TrainerShoulder
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.util.Mth
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.item.ArmorItem

/**
 * Draws the Pokémon sitting on a trainer's shoulder.
 *
 * Cobblemon does this for players in `PokemonOnShoulderRenderer`, a render layer written against
 * `PlayerModel` that reads the Pokémon out of the player's own NBT: neither exists on an NPC. The
 * placement and the poses below are the ones it uses, so that a Pokémon sits on a trainer the way
 * it sits on a player.
 *
 * Called by [TrainerOutfitRenderer] once [TrainerRig] is posed. **The Pokémon is itself a
 * `PosableModel`**, so drawing it goes back through the mixin that got us here; what stops it
 * there is that its render context is its own and names no entity.
 */
internal object TrainerShoulderRenderer {

    /** How far a Pokémon is lifted to clear a chestplate, in blocks. */
    private const val ARMOUR_LIFT = 0.0625f

    /** From the middle of the neck to where a Pokémon of no width would sit, in blocks. */
    private const val SHOULDER_REACH = 0.7f

    /** How far around a battling trainer their Pokémon are looked for, in blocks. */
    private const val FIELD_RANGE = 32.0

    /** One Pokémon on one shoulder, and its animation from one frame to the next. */
    private class Passenger(val description: String, val pokemon: RenderablePokemon?) {
        val state = FloatingState()
        val context = RenderContext().apply { put(RenderContext.RENDER_STATE, RenderContext.RenderState.WORLD) }
    }

    /**
     * Who sits where. Weak, so that a trainer who unloads takes their passengers along, and
     * compared by identity: two entities are *equal* as soon as their network IDs are, and the
     * figure standing in the battle phone picked its own.
     */
    private val passengers: MutableMap<NPCEntity, MutableMap<TrainerShoulder, Passenger>> =
        MapMaker().weakKeys().makeMap()

    /** Forgets every model, the resource packs they came from having changed. */
    fun clear() = passengers.clear()

    fun render(
        npc: NPCEntity,
        shoulder: TrainerShoulder,
        description: String,
        pose: PoseStack,
        buffer: MultiBufferSource,
        light: Int
    ) {
        val passenger = passenger(npc, shoulder, description)
        val pokemon = passenger.pokemon ?: return
        if (isOnTheField(npc, pokemon)) return

        val species = pokemon.species.resourceIdentifier
        val state = passenger.state
        val context = passenger.context
        val model = VaryingModelRepository.getPoser(species, state)
        val left = shoulder == TrainerShoulder.LEFT

        state.currentModel = model
        state.setPoseToFirstSuitable(if (left) PoseType.SHOULDER_LEFT else PoseType.SHOULDER_RIGHT)
        state.updatePartialTicks(Minecraft.getInstance().timer.realtimeDeltaTicks)
        model.context = context
        context.put(RenderContext.SPECIES, species)
        context.put(RenderContext.ASPECTS, pokemon.aspects)
        context.put(RenderContext.POSABLE_STATE, state)

        val scale = pokemon.form.baseScale
        val reach = SHOULDER_REACH - pokemon.form.hitbox.width() / 2
        val lift = if (npc.getItemBySlot(EquipmentSlot.CHEST).item is ArmorItem) ARMOUR_LIFT else 0f

        pose.pushPose()
        // The rig's body turns around the neck, which is the height of the shoulders, and a
        // Pokémon's own origin is under its feet: only the way sideways is left to go.
        TrainerRig.parent.model.body.translateAndRotate(pose)
        pose.translate(if (left) reach else -reach, -lift, 0f)
        pose.scale(scale, scale, scale)
        try {
            val partial = Minecraft.getInstance().timer.getGameTimeDeltaPartialTick(true)
            val body = Mth.rotLerp(partial, npc.yBodyRotO, npc.yBodyRot)
            model.applyAnimations(
                null, state, 0f, 0f, npc.tickCount + partial,
                Mth.wrapDegrees(npc.getViewYRot(partial) - body), npc.getViewXRot(partial)
            )
            val skin = buffer.getBuffer(RenderType.entityCutout(VaryingModelRepository.getTexture(species, state)))
            model.withLayerContext(buffer, state, VaryingModelRepository.getLayers(species, state)) {
                model.render(context, pose, skin, light, OverlayTexture.NO_OVERLAY, -1)
            }
        } finally {
            model.setDefault()
            pose.popPose()
        }
    }

    private fun passenger(npc: NPCEntity, shoulder: TrainerShoulder, description: String): Passenger {
        val seats = passengers.getOrPut(npc) { HashMap(2) }
        seats[shoulder]?.takeIf { it.description == description }?.let { return it }

        val pokemon = TrainerShoulder.pokemon(description)
        return Passenger(description, pokemon).also {
            if (pokemon != null) it.state.currentAspects = pokemon.aspects
            seats[shoulder] = it
        }
    }

    /**
     * Whether the trainer has sent that very Pokémon into battle: it has left the shoulder, and
     * would otherwise be seen in both places. Told by species, which is all the two share.
     */
    private fun isOnTheField(npc: NPCEntity, pokemon: RenderablePokemon): Boolean {
        if (!npc.isInBattle()) return false
        return npc.level().getEntitiesOfClass(PokemonEntity::class.java, npc.boundingBox.inflate(FIELD_RANGE)) {
            it.ownerUUID == npc.uuid && it.exposedSpecies.resourceIdentifier == pokemon.species.resourceIdentifier
        }.isNotEmpty()
    }
}
