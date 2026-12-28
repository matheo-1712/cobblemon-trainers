package matheo1712.cobbletrainers.mixin.client;

import matheo1712.cobbletrainers.client.render.TrainerMountRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets a trainer be clicked where they are seen when they ride a Pokémon.
 * <p>
 * The mount is only drawn, so the trainer's box stays that of someone on foot, somewhere inside
 * the Pokémon and under the rider. The pick radius is the one thing vanilla lets an entity widen
 * for the crosshair alone: the real box, which decides what walls hurt and who bumps into whom,
 * is left as it is - see {@link TrainerMountRenderer}.
 */
@Mixin(Entity.class)
public abstract class EntityPickMixin {

    @Inject(method = "getPickRadius", at = @At("RETURN"), cancellable = true)
    private void cobblemontrainers$reachTheRider(CallbackInfoReturnable<Float> cir) {
        Float radius = TrainerMountRenderer.INSTANCE.pickRadius((Entity) (Object) this);
        if (radius != null && radius > cir.getReturnValueF()) {
            cir.setReturnValue(radius);
        }
    }
}
