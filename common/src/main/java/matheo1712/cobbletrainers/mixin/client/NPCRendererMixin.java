package matheo1712.cobbletrainers.mixin.client;

import com.cobblemon.mod.common.client.render.npc.NPCRenderer;
import com.cobblemon.mod.common.entity.npc.NPCEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import matheo1712.cobbletrainers.client.cache.TrainerSkinOverrides;
import matheo1712.cobbletrainers.client.render.TrainerMountRenderer;
import matheo1712.cobbletrainers.trainers.TrainerAspects;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

/**
 * Lets a resource pack on this client win over the skin image the server sent.
 * <p>
 * A {@code texture} skin arrives as the bytes of its PNG, pushed through
 * {@code NPC_PLAYER_TEXTURE}, which is what dresses the trainers of a client holding no pack at
 * all. Beside those bytes travels the path the pack declared, and when this client has that
 * same path in its own resource packs, that file is drawn instead - see
 * {@link TrainerSkinOverrides}.
 * <p>
 * This method is the one seam that needs: {@code NPCRenderer.scale} calls it again and puts the
 * answer in the render context, so a single reply covers the whole draw. Returning a plain
 * resource location is enough - the texture manager makes a {@code SimpleTexture} for a path it
 * finds in the resource manager.
 * <p>
 * The target is a Cobblemon method, but its descriptor names {@link ResourceLocation}, which
 * Loom does remap: after a change, check in the built jar that the {@code @Inject} still points
 * at the method of Cobblemon's own jar. Every NPC in the game passes through here, so the
 * trainer aspect is tested before anything else happens.
 * <p>
 * The two ends of {@code render} are where a trainer gets on the Pokémon they ride and off it
 * again: between them, everything drawn is drawn on its back - see {@link TrainerMountRenderer}.
 */
@Mixin(NPCRenderer.class)
public abstract class NPCRendererMixin {

    /** Whether the trainer being drawn was put on a mount, and has to be taken off it. */
    @Unique
    private boolean cobblemontrainers$mounted;

    @Inject(
            method = "render(Lcom/cobblemon/mod/common/entity/npc/NPCEntity;FF"
                    + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("HEAD")
    )
    private void cobblemontrainers$mount(
            NPCEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light,
            CallbackInfo ci
    ) {
        cobblemontrainers$mounted = TrainerMountRenderer.INSTANCE.mount(entity, partialTick, pose, buffer, light);
    }

    @Inject(
            method = "render(Lcom/cobblemon/mod/common/entity/npc/NPCEntity;FF"
                    + "Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("RETURN")
    )
    private void cobblemontrainers$dismount(
            NPCEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light,
            CallbackInfo ci
    ) {
        if (cobblemontrainers$mounted) {
            cobblemontrainers$mounted = false;
            TrainerMountRenderer.INSTANCE.dismount(pose);
        }
    }

    @Inject(
            method = "getTextureLocation(Lcom/cobblemon/mod/common/entity/npc/NPCEntity;)"
                    + "Lnet/minecraft/resources/ResourceLocation;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void cobblemontrainers$overrideSkin(
            NPCEntity entity,
            CallbackInfoReturnable<ResourceLocation> cir
    ) {
        Set<String> aspects = entity.getAspects();
        if (!TrainerAspects.TRAINER.isIn(aspects)) {
            return;
        }
        ResourceLocation override = TrainerSkinOverrides.INSTANCE.overrideFor(aspects);
        if (override != null) {
            cir.setReturnValue(override);
        }
    }
}
