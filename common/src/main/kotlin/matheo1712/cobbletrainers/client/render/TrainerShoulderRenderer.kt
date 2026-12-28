package matheo1712.cobbletrainers.client.render

import com.cobblemon.mod.common.entity.PoseType
import com.cobblemon.mod.common.entity.npc.NPCEntity
import com.google.common.collect.MapMaker
import com.mojang.blaze3d.vertex.PoseStack
import matheo1712.cobbletrainers.trainers.TrainerShoulder
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.MultiBufferSource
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
 * Called by [TrainerOutfitRenderer] once [TrainerRig] is posed.
 */
internal object TrainerShoulderRenderer {

    /** How far a Pokémon is lifted to clear a chestplate, in blocks. */
    private const val ARMOUR_LIFT = 0.0625f

    /** From the middle of the neck to where a Pokémon of no width would sit, in blocks. */
    private const val SHOULDER_REACH = 0.7f

    /**
     * Who sits where. Weak, so that a trainer who unloads takes their passengers along, and
     * compared by identity: two entities are *equal* as soon as their network IDs are, and the
     * figure standing in the battle phone picked its own.
     */
    private val passengers: MutableMap<NPCEntity, MutableMap<TrainerShoulder, DrawnPokemon>> =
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
        val seats = passengers.getOrPut(npc) { HashMap(2) }
        val passenger = seats[shoulder]?.takeIf { it.description == description }
            ?: DrawnPokemon(description).also { seats[shoulder] = it }
        val pokemon = passenger.pokemon ?: return
        if (passenger.isOnTheField(npc)) return

        val left = shoulder == TrainerShoulder.LEFT
        val reach = SHOULDER_REACH - pokemon.form.hitbox.width() / 2
        val lift = if (npc.getItemBySlot(EquipmentSlot.CHEST).item is ArmorItem) ARMOUR_LIFT else 0f
        val partial = Minecraft.getInstance().timer.getGameTimeDeltaPartialTick(true)
        val body = Mth.rotLerp(partial, npc.yBodyRotO, npc.yBodyRot)

        pose.pushPose()
        // The rig's body turns around the neck, which is the height of the shoulders, and a
        // Pokémon's own origin is under its feet: only the way sideways is left to go.
        TrainerRig.parent.model.body.translateAndRotate(pose)
        pose.translate(if (left) reach else -reach, -lift, 0f)
        passenger.draw(
            npc, if (left) PoseType.SHOULDER_LEFT else PoseType.SHOULDER_RIGHT, pose, buffer, light,
            yaw = Mth.wrapDegrees(npc.getViewYRot(partial) - body), pitch = npc.getViewXRot(partial)
        )
        pose.popPose()
    }
}
