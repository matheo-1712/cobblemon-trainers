package matheo1712.cobbletrainers.command

import com.mojang.brigadier.CommandDispatcher
import net.minecraft.commands.CommandSourceStack
import kotlin.test.*

class DisableCommandTest {

    private val dispatcher = CommandDispatcher<CommandSourceStack?>().apply {
        @Suppress("UNCHECKED_CAST")
        val typed = this as CommandDispatcher<CommandSourceStack>
        listOf(DisableCommand.disableNode(), DisableCommand.enableNode(), ConfigCommand.node()).forEach(typed::register)
    }

    /** Read to the end, with something to run there. */
    private fun runs(command: String): Boolean {
        val parsed = dispatcher.parse(command, null)
        return !parsed.reader.canRead() && parsed.context.command != null
    }

    @Test fun `trainers and packs are typed without quotes`() {
        for (verb in listOf("disable", "enable")) {
            for (rest in listOf("trainer pack:champions/erika", "trainer erika", "pack cobblemon-trainers", "pack my_pack.v2")) {
                assertTrue(runs("$verb $rest"), "$verb $rest")
            }
            for (rest in listOf("", " trainer", " pack", " erika", " pack a b")) assertFalse(runs("$verb$rest"), "$verb$rest")
        }
        assertTrue(runs("disable list"))
        assertFalse(runs("enable list"))
        assertTrue(runs("config reload"))
        assertFalse(runs("config"))
    }
}
