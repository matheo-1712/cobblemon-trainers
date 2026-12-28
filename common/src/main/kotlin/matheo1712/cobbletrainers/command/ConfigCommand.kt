package matheo1712.cobbletrainers.command

import com.mojang.brigadier.Command
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.config.ServerConfigFile
import net.minecraft.ChatFormatting
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands

/**
 * `/cobblemontrainers config reload`, which reads [ServerConfigFile] again without a restart.
 *
 * Its own verb rather than a part of `/reload`: that one reads datapacks, and an admin changing
 * a distance has no reason to reload every pack of the server.
 *
 * A file that is not valid JSON fails the command and changes nothing. A value that is not
 * usable falls back to its default, and the feedback counts them - the log names each one.
 *
 * Permission is checked once on the root, see [TrainerCommands].
 */
object ConfigCommand {

    private val UNREADABLE = failure("command.config.unreadable")

    fun node(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("config")
            .then(Commands.literal("reload").executes(::reload))

    private fun reload(context: CommandContext<CommandSourceStack>): Int {
        val ignored = ServerConfigFile.reload() ?: throw UNREADABLE.create()
        context.source.sendSuccess(
            {
                if (ignored == 0) CobblemonTrainers.lang("command.config.reloaded")
                else CobblemonTrainers.lang("command.config.reloaded_partly", ignored).withStyle(ChatFormatting.YELLOW)
            },
            true
        )
        return Command.SINGLE_SUCCESS
    }
}
