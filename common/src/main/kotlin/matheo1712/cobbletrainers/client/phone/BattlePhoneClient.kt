package matheo1712.cobbletrainers.client.phone

import com.mojang.blaze3d.platform.InputConstants
import matheo1712.cobbletrainers.client.platform.ClientPlatform
import matheo1712.cobbletrainers.phone.BattlePhoneItems
import matheo1712.cobbletrainers.phone.CallAnswerPayload
import matheo1712.cobbletrainers.phone.OpenBattlePhonePayload
import matheo1712.cobbletrainers.phone.PhoneTeamPayload
import matheo1712.cobbletrainers.phone.TakeOutPhonePayload
import net.minecraft.client.KeyMapping
import org.lwjgl.glfw.GLFW

/** The client half of the battle phone: its key, its screen, and what the screen is sent. */
internal object BattlePhoneClient {

    /** Takes the phone out from wherever it is carried. Unused by vanilla and by Cobblemon. */
    val openKey = KeyMapping(
        BattlePhoneItems.OPEN_KEY, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, "key.categories.cobblemon-trainers"
    )

    fun register() {
        val platform = ClientPlatform.current
        platform.registerKeyMapping(openKey)
        platform.onClientTick { client ->
            // Every press is consumed, or those made with a screen open would come out later.
            var pressed = false
            while (openKey.consumeClick()) pressed = true
            // The server knows what the player carries, and says so when it is no phone.
            if (pressed && client.screen == null && platform.canSend(TakeOutPhonePayload.TYPE)) {
                platform.send(TakeOutPhonePayload)
            }
        }

        platform.receive(OpenBattlePhonePayload.TYPE) { payload, client ->
            PhoneTeamCache.clear()
            client.setScreen(BattlePhoneScreen(payload))
        }
        platform.receive(PhoneTeamPayload.TYPE) { payload, _ -> PhoneTeamCache.accept(payload) }
        platform.receive(CallAnswerPayload.TYPE) { payload, client ->
            (client.screen as? BattlePhoneScreen)?.answer(payload)
        }

        platform.onDisconnect {
            PhoneTeamCache.clear()
            PhoneMemory.clear()
        }
    }
}
