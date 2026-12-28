package matheo1712.cobbletrainers.command

import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import matheo1712.cobbletrainers.CobblemonTrainers
import net.minecraft.ChatFormatting
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.network.chat.Style

/**
 * `/cobblemontrainers help`, and `/cobblemontrainers` alone: what each verb is for, one line
 * each. A click puts the command in the chat box, up to the first thing left to fill in.
 *
 * Vanilla's `/help cobblemontrainers` lists the spellings Brigadier knows and stops there; this
 * says what they do. [ENTRIES] is written by hand, and a test holds it to the verbs
 * [TrainerCommands] registers.
 *
 * Permission is checked once on the root, see [TrainerCommands].
 */
object HelpCommand {

    /** @param usage What is typed after the root. @param key The line saying what it does. */
    internal class Entry(val usage: String, key: String) {
        val langKey = "command.help.$key"

        /** The words to type as they are, before the first argument or choice. */
        val fixed: String = usage.split(' ').takeWhile { it.first() !in "<[(" }.joinToString(" ")

        /** With a space where something is left to type, so the suggestions open at once. */
        val suggestion: String = "/${TrainerCommands.ROOT} $fixed" + if (fixed == usage) "" else " "
    }

    internal val ENTRIES = listOf(
        Entry("spawn <id> [<x> <y> <z>]", "spawn"),
        Entry("list [<player>]", "list"),
        Entry("defeat <id|all> [<players>] [reset]", "defeat"),
        Entry("league <id> [<x> <y> <z>]", "league"),
        Entry("league <id> arena (set [<x> <y> <z>] | clear)", "league_arena"),
        Entry("disable (trainer <id> | pack <namespace>)", "disable"),
        Entry("disable list", "disable_list"),
        Entry("enable (trainer <id> | pack <namespace>)", "enable"),
        Entry("config reload", "config_reload"),
        Entry("debugai", "debugai"),
        Entry("testintro <intro> [<pokemon_count>] [<level>]", "testintro"),
        Entry("help", "help")
    )

    fun node(): LiteralArgumentBuilder<CommandSourceStack> = Commands.literal("help").executes(::execute)

    /** @return how many commands were listed. */
    fun execute(context: CommandContext<CommandSourceStack>): Int {
        val source = context.source
        source.sendSuccess({ CobblemonTrainers.lang("command.help.header").withStyle(ChatFormatting.GOLD) }, false)
        ENTRIES.forEach { entry -> source.sendSuccess({ line(entry) }, false) }
        return ENTRIES.size
    }

    private fun line(entry: Entry): Component {
        val style = Style.EMPTY
            .withColor(ChatFormatting.YELLOW)
            .withClickEvent(ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, entry.suggestion))
            .withHoverEvent(HoverEvent(HoverEvent.Action.SHOW_TEXT, CobblemonTrainers.lang("command.help.click")))
        return Component.literal("/${TrainerCommands.ROOT} ${entry.usage}").withStyle(style)
            .append(Component.literal(" - ").append(CobblemonTrainers.lang(entry.langKey)).withStyle(ChatFormatting.GRAY))
    }
}
