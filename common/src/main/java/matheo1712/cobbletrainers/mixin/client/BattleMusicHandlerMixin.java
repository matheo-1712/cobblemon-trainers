package matheo1712.cobbletrainers.mixin.client;

import matheo1712.cobbletrainers.client.ClientBattleMusic;
import com.cobblemon.mod.common.client.net.battle.BattleMusicHandler;
import com.cobblemon.mod.common.net.messages.client.battle.BattleMusicPacket;

import net.minecraft.client.Minecraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps a trainer's battle theme playing over Cobblemon's own battle music.
 * <p>
 * Cobblemon 1.8.4 registers {@link BattleMusicPacket} but sends it nowhere, so this only answers
 * whatever else might: a packet that names a track while {@link ClientBattleMusic} holds one is
 * ignored, and one that stops the music goes through.
 * <p>
 * Nothing calls this class: Mixin applies it, from {@code cobblemon-trainers.mixins.json}, and
 * the handler's signature has to match the target's, unused {@code client} included.
 */
@SuppressWarnings("unused")
@Mixin(BattleMusicHandler.class)
public abstract class BattleMusicHandlerMixin {

    @Inject(method = "handle", at = @At("HEAD"), cancellable = true)
    private void cobblemontrainers$prioritizeTrainerMusic(
            BattleMusicPacket packet,
            Minecraft client,
            CallbackInfo ci
    ) {
        if (ClientBattleMusic.isPlaying() && packet.getMusic() != null) {
            ci.cancel();
        }
    }
}