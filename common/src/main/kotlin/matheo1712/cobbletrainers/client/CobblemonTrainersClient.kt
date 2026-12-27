package matheo1712.cobbletrainers.client

import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.client.cache.TrainerSkinCache
import matheo1712.cobbletrainers.client.cache.TrainerSkinOverrides
import matheo1712.cobbletrainers.client.gui.BattleIntroScreen
import matheo1712.cobbletrainers.client.gui.TrainerSpawnerScreen
import matheo1712.cobbletrainers.client.phone.BattlePhoneClient
import matheo1712.cobbletrainers.client.platform.ClientPlatform
import matheo1712.cobbletrainers.client.render.TrainerOutfitRenderer
import matheo1712.cobbletrainers.network.BattleIntroPayload
import matheo1712.cobbletrainers.network.BattleMusicPayload
import matheo1712.cobbletrainers.network.OpenTrainerSpawnerPayload
import matheo1712.cobbletrainers.network.TrainerSkinPayload
import matheo1712.cobbletrainers.platform.Platform
import net.minecraft.server.packs.PackType

/**
 * Client entrypoint.
 *
 * Trainers come from datapacks and fight on the server; what lives here is what only a client
 * can decide. Three screens - the trainer spawner's, the versus screen and the battle phone, the
 * last looked after by [BattlePhoneClient] - and the skins a screen draws without an entity to
 * read them from. Two reports to the server: the party slot the player has selected, which
 * Cobblemon keeps client-side, and the trainers this client is drawing, which catches the ghosts.
 * And the battle theme, played here so that it can loop.
 *
 * A trainer's clothes are drawn too, by [TrainerOutfitRenderer], but out of a mixin rather than
 * from here - all this owes it is a chance to drop what it baked when the resource packs change.
 */
object CobblemonTrainersClient {

    fun onInitializeClient() {
        ClientPokemonSelection.register()
        ClientTrainerSightings.register()
        BattlePhoneClient.register()

        ClientPlatform.current.receive(OpenTrainerSpawnerPayload.TYPE) { payload, client ->
            client.setScreen(TrainerSpawnerScreen(payload))
        }

        // Skins a screen draws without an entity to read them from: the versus screen and
        // the battle phone - see TrainerSkinNetworking.
        ClientPlatform.current.receive(TrainerSkinPayload.TYPE) { payload, _ ->
            TrainerSkinCache.accept(payload)
        }

        // A screen too, but one nobody opened: the trainer's versus screen, raised by the
        // server a few seconds before the battle it announces.
        ClientPlatform.current.receive(BattleIntroPayload.TYPE) { payload, client ->
            client.setScreen(BattleIntroScreen(payload))
        }

        // Not a screen either: the battle theme, which the client plays itself so that it can
        // loop and so that the world's own music stays out of the way.
        ClientPlatform.current.receive(BattleMusicPayload.TYPE) { payload, _ ->
            val track = payload.track
            if (track == null) ClientBattleMusic.silence()
            else ClientBattleMusic.play(track, payload.volume, payload.pitch)
        }

        // Skins are cached for the world they were sent from: another server may hold other
        // trainers under the same IDs, and the textures are ours to free.
        ClientPlatform.current.onDisconnect {
            TrainerSkinCache.clear()
            ClientBattleMusic.clear()
        }

        // The vanilla armour models the outfit renderer baked come out of the resource packs
        // like any other model, so the ones baked from the old packs are stale once the new
        // ones are in.
        Platform.current.registerReloadListener(PackType.CLIENT_RESOURCES, CobblemonTrainers.id("outfits")) {
            TrainerOutfitRenderer.clear()
        }

        // Which skins this client's own resource packs override changes on a reload, and the
        // skins built on the old answer are stale with it: dropping them has the screens ask the
        // server again, which is the only way a freshly added pack can win a trainer it did not
        // hold a moment ago. See TrainerSkinOverrides.
        Platform.current.registerReloadListener(PackType.CLIENT_RESOURCES, CobblemonTrainers.id("skins")) {
            TrainerSkinOverrides.clear()
            TrainerSkinCache.clear()
        }
    }
}
