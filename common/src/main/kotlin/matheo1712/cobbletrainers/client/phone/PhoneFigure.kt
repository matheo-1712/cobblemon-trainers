package matheo1712.cobbletrainers.client.phone

import com.cobblemon.mod.common.api.npc.NPCClasses
import com.cobblemon.mod.common.entity.npc.NPCEntity
import com.cobblemon.mod.common.entity.npc.NPCPlayerModelType
import com.cobblemon.mod.common.entity.npc.NPCPlayerTexture
import matheo1712.cobbletrainers.client.cache.TrainerSkinCache
import matheo1712.cobbletrainers.client.gui.IntroModels
import matheo1712.cobbletrainers.client.render.TrainerMountRenderer
import matheo1712.cobbletrainers.phone.PhoneTrainer
import matheo1712.cobbletrainers.trainers.TrainerAspects
import matheo1712.cobbletrainers.trainers.TrainerOutfit
import matheo1712.cobbletrainers.trainers.TrainerSpawner
import net.minecraft.client.Minecraft
import net.minecraft.resources.ResourceLocation
import kotlin.math.max

/**
 * The trainer standing on their own page: a Cobblemon NPC that is in no world, dressed like the
 * one that would answer the call. Built once per trainer, then drawn every frame.
 */
internal class PhoneFigure {

    private var owner: String? = null
    private var skin: TrainerSkinCache.Skin? = null
    private var entity: NPCEntity? = null

    fun draw(canvas: PhoneCanvas, trainer: PhoneTrainer, area: Area) {
        val figure = TrainerSkinCache.get(trainer.id)?.let { of(trainer, it) }
        if (figure == null) {
            canvas.centered(PhoneText.of("no_picture"), area.x + area.width / 2, area.y + area.height / 2 - 4, canvas.theme.dim, area.width - 6)
            return
        }
        // With a mount, whichever of its height and its width is the longer for the plate.
        val height = TrainerMountRenderer.sizeOf(figure)?.let { (height, width) ->
            max(height, width * LENGTHWAYS * area.height / area.width)
        }
        canvas.clipped(area) {
            IntroModels.drawEntity(
                canvas.graphics, figure, area.x + area.width / 2f, area.y + area.height / 2f + 4f,
                area.height * FILL, if (height == null) YAW else MOUNTED_YAW, 0f, height
            )
        }
    }

    /** Head and shoulders, filling [area]. */
    fun drawCloseUp(canvas: PhoneCanvas, trainer: PhoneTrainer, area: Area) {
        val figure = TrainerSkinCache.get(trainer.id)?.let { of(trainer, it) } ?: return
        val tall = area.height * CLOSE_UP
        canvas.clipped(area) {
            IntroModels.drawEntity(
                canvas.graphics, figure, area.x + area.width / 2f, area.y + tall / 2 + area.height * HEADROOM, tall, YAW, 0f
            )
        }
    }

    private fun of(trainer: PhoneTrainer, skin: TrainerSkinCache.Skin): NPCEntity? {
        if (skin.bytes == null && skin.modelResource == null) return null
        if (owner == trainer.id && this.skin === skin) return entity

        release()
        val level = Minecraft.getInstance().level ?: return null
        val npcClass = NPCClasses.getByIdentifier(TrainerSpawner.NPC_CLASS_HEALING) ?: return null
        val npc = NPCEntity(level)
        npc.npc = npcClass
        // Setting the class picks the model on the server only. Here it has to be named, or the
        // figure keeps the first model an NPC is constructed with.
        npc.forcedResourceIdentifier = skin.modelResource ?: npcClass.resourceIdentifier
        npc.hideNameTag = true
        npc.entityData.set(NPCEntity.LEVEL, trainer.level)
        ResourceLocation.tryParse(trainer.id)?.let { TrainerAspects.TRAINER.set(npc.appliedAspects, it) }
        npc.appliedAspects.removeIf { it == "model-default" || it == "model-slim" }
        if (skin.modelResource != null) npc.appliedAspects.addAll(skin.aspects)
        else npc.appliedAspects.add(if (skin.slim) "model-slim" else "model-default")
        TrainerOutfit.dress(npc, trainer.cosmetics)
        npc.updateAspects()
        skin.bytes?.let { bytes ->
            npc.entityData.set(
                NPCEntity.NPC_PLAYER_TEXTURE,
                NPCPlayerTexture(bytes.copyOf(), if (skin.slim) NPCPlayerModelType.SLIM else NPCPlayerModelType.DEFAULT)
            )
        }

        owner = trainer.id
        this.skin = skin
        entity = npc
        return npc
    }

    /** Lets go of the figure, and of the texture Cobblemon registered under its UUID. */
    fun release() {
        entity?.let { npc ->
            ResourceLocation.tryBuild("cobblemon", npc.uuid.toString())
                ?.let(Minecraft.getInstance().textureManager::release)
        }
        owner = null
        skin = null
        entity = null
    }

    private companion object {
        /** Share of the plate's height the figure stands in, the rest being for a hat. */
        const val FILL = 0.84f
        const val YAW = -12f

        /** Turned further on a mount, whose head would hide the trainer from the front. */
        const val MOUNTED_YAW = -50f

        /** How much longer than wide a mount turned that way looks. */
        const val LENGTHWAYS = 1.6f

        /** Height of the whole figure for one of its close-up, and what is left over its head. */
        const val CLOSE_UP = 2.2f
        const val HEADROOM = 0.1f
    }
}
