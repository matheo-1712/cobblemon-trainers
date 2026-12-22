package matheo1712.cobbletrainers.mixin.client;

import matheo1712.cobbletrainers.client.ClientTrainerChallenge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets a right-click reach a trainer farther away than Minecraft's entity reach - see
 * {@link ClientTrainerChallenge}. Taken at the very start of {@code startUseItem}, before the
 * item in hand gets its turn: the click was aimed at the trainer, not thrown into the air.
 * <p>
 * The delay vanilla sets on every use is set here too, so that holding the button down asks
 * once every few ticks rather than every tick.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftChallengeMixin {

    @Shadow
    private int rightClickDelay;

    @Shadow
    @Nullable
    public MultiPlayerGameMode gameMode;

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void cobblemontrainers$challengeFromAfar(CallbackInfo ci) {
        if (gameMode == null || gameMode.isDestroying()) return;
        if (ClientTrainerChallenge.INSTANCE.tryChallenge((Minecraft) (Object) this)) {
            rightClickDelay = 4;
            ci.cancel();
        }
    }
}
