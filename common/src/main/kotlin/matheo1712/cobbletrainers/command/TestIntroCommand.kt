package matheo1712.cobbletrainers.command

import com.cobblemon.mod.common.util.isInBattle
import com.mojang.brigadier.Command
import com.mojang.brigadier.arguments.IntegerArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import matheo1712.cobbletrainers.battle.TrainerBattleIntro
import matheo1712.cobbletrainers.intro.TrainerIntros
import matheo1712.cobbletrainers.network.BattleIntroNetworking
import matheo1712.cobbletrainers.network.BattleIntroPayload
import matheo1712.cobbletrainers.platform.Platform
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.commands.arguments.ResourceLocationArgument
import net.minecraft.resources.ResourceLocation

/**
 * `/cobblemontrainers testintro <intro> [<pokemon_count>] [<level>]`, which plays a versus
 * screen on the caller's client with no trainer and no battle behind it - the caller stands in
 * for the trainer. What a pack author needs to see a scene without fighting for it.
 *
 * A bare name is one of the mod's intros, like a trainer's `battle.intro`. The count and the
 * level only fill what a `text` layer can name; no team is sent.
 *
 * Permission is checked once on the root, see [TrainerCommands].
 */
object TestIntroCommand {

    private const val ARG_ID = "intro"
    private const val ARG_COUNT = "pokemon_count"
    private const val ARG_LEVEL = "level"

    private val UNKNOWN = failure("command.testintro.unknown")
    private val BUSY = failure("command.testintro.busy")
    private val CLIENT_REQUIRED = failure("command.testintro.client_required")

    fun node(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("testintro")
            .then(
                idArgument(ARG_ID, TrainerIntros::ids)
                    .executes { execute(it) }
                    .then(
                        Commands.argument(ARG_COUNT, IntegerArgumentType.integer(0, 6))
                            .executes { execute(it, IntegerArgumentType.getInteger(it, ARG_COUNT)) }
                            .then(
                                Commands.argument(ARG_LEVEL, IntegerArgumentType.integer(1, 100))
                                    .executes {
                                        execute(
                                            it,
                                            IntegerArgumentType.getInteger(it, ARG_COUNT),
                                            IntegerArgumentType.getInteger(it, ARG_LEVEL)
                                        )
                                    }
                            )
                    )
            )

    private fun execute(context: CommandContext<CommandSourceStack>, count: Int = -1, level: Int = 50): Int {
        val player = context.source.playerOrException
        val id = resolve(ResourceLocationArgument.getId(context, ARG_ID))
        val scene = id?.let(TrainerIntros::get) ?: throw UNKNOWN.create()
        if (player.isInBattle() || TrainerBattleIntro.isPending(player)) throw BUSY.create()
        if (!BattleIntroNetworking.canOpen(player)) throw CLIENT_REQUIRED.create()

        Platform.current.send(
            player,
            BattleIntroPayload(
                introId = id.toString(), trainerId = "", trainerName = player.gameProfile.name,
                category = "", level = level, teamSize = count, npcId = player.id,
                scene = scene, team = emptyList(), preview = true
            )
        )
        return Command.SINGLE_SUCCESS
    }

    /** Brigadier hands a bare name over under `minecraft`, which for an intro means ours. */
    private fun resolve(input: ResourceLocation): ResourceLocation? =
        if (input.namespace == ResourceLocation.DEFAULT_NAMESPACE) TrainerIntros.idOf(input.path) else input
}
