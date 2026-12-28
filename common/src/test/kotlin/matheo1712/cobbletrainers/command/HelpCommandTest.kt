package matheo1712.cobbletrainers.command

import com.google.gson.JsonParser
import com.mojang.brigadier.CommandDispatcher
import net.minecraft.commands.CommandSourceStack
import kotlin.test.*

class HelpCommandTest {

    private val root = CommandDispatcher<CommandSourceStack>().also(TrainerCommands::register)
        .root.getChild(TrainerCommands.ROOT)

    @Test fun `the help names every verb, and no other`() {
        assertEquals(root.children.map { it.name }.toSet(), HelpCommand.ENTRIES.map { it.usage.substringBefore(' ') }.toSet())
        assertNotNull(root.command, "the root alone is the help too")
    }

    @Test fun `what a click types exists`() {
        for (entry in HelpCommand.ENTRIES) {
            val node = entry.fixed.split(' ').fold(root) { node, word -> assertNotNull(node.getChild(word), entry.usage) }
            // Nothing left to type means it runs as it is.
            if (!entry.suggestion.endsWith(' ')) assertNotNull(node.command, entry.usage)
        }
    }

    @Test fun `every line is translated`() {
        val english = javaClass.getResourceAsStream("/assets/cobblemon-trainers/lang/en_us.json")!!.reader()
            .use(JsonParser::parseReader).asJsonObject
        HelpCommand.ENTRIES.forEach { assertTrue(english.has("cobblemon-trainers.${it.langKey}"), it.langKey) }
    }
}
