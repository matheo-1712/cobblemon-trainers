package matheo1712.cobbletrainers.command

import com.mojang.brigadier.Command
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.trainers.TrainerRegistry
import matheo1712.cobbletrainers.trainers.TrainerSpawner
import net.minecraft.ChatFormatting
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.commands.arguments.ResourceLocationArgument
import net.minecraft.commands.arguments.coordinates.Vec3Argument
import net.minecraft.world.phys.Vec3

/**
 * `/cobblemontrainers spawn`, which summons a trainer in game.
 *
 * Usage:
 * - `/cobblemontrainers spawn <trainer_id>` - spawns at the caller's position
 * - `/cobblemontrainers spawn <trainer_id> <x> <y> <z>` - spawns at explicit coordinates
 *
 * The ID accepts either the full `namespace:name` form or the bare name, see
 * [TrainerRegistry.resolveId].
 *
 * Permission is checked once on the root, see [TrainerCommands].
 */
object SpawnTrainerCommand {

    private const val ARG_ID = "trainer_id"
    private const val ARG_POS = "pos"

    private val TRAINER_NOT_FOUND = failure("command.spawn_trainer.unknown_trainer")
    private val DISABLED = failure("command.spawn_trainer.disabled")
    private val SPAWN_FAILED = failure("command.spawn_trainer.spawn_failed")

    fun node(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("spawn")
            .then(
                idArgument(ARG_ID) { TrainerRegistry.allIds().filterNot(TrainerRegistry::isDisabled) }
                    .then(
                        Commands.argument(ARG_POS, Vec3Argument.vec3())
                            .executes { ctx -> execute(ctx, Vec3Argument.getVec3(ctx, ARG_POS)) }
                    )
                    .executes { ctx -> execute(ctx, ctx.source.position) }
            )

    private fun execute(context: CommandContext<CommandSourceStack>, pos: Vec3): Int {
        val source = context.source
        val trainerId = TrainerRegistry.resolveId(ResourceLocationArgument.getId(context, ARG_ID))
            ?: throw TRAINER_NOT_FOUND.create()
        val definition = TrainerRegistry.get(trainerId) ?: throw TRAINER_NOT_FOUND.create()
        if (TrainerRegistry.isDisabled(trainerId)) throw DISABLED.create()
        requireSpawnable(pos)

        TrainerSpawner.spawn(
            server = source.server,
            level = source.level,
            position = pos,
            definition = definition,
            trainerId = trainerId
        ) ?: throw SPAWN_FAILED.create()

        val name = TrainerRegistry.displayName(trainerId).withStyle(ChatFormatting.GOLD)
        source.sendSuccess({ CobblemonTrainers.lang("command.spawn_trainer.success", name, *coordinates(pos)) }, true)
        return Command.SINGLE_SUCCESS
    }
}
