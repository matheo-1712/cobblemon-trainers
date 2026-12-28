package matheo1712.cobbletrainers.command

import com.mojang.brigadier.Command
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.league.LeagueArenas
import matheo1712.cobbletrainers.league.LeagueEntry
import matheo1712.cobbletrainers.league.TrainerLeagues
import matheo1712.cobbletrainers.trainers.TrainerAspects
import matheo1712.cobbletrainers.trainers.TrainerDefinition
import matheo1712.cobbletrainers.trainers.TrainerSpawner
import net.minecraft.ChatFormatting
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.commands.arguments.ResourceLocationArgument
import net.minecraft.commands.arguments.coordinates.Vec3Argument
import net.minecraft.network.chat.Component
import net.minecraft.world.phys.Vec3

/**
 * `/cobblemontrainers league`, which places the host of a league - the character a player signs
 * up with - and says where its trainers stand.
 *
 * Usage:
 * - `/cobblemontrainers league <league_id>` - the host, at the caller's position, facing the
 *   way they do
 * - `/cobblemontrainers league <league_id> <x> <y> <z>` - the host, at explicit coordinates
 * - `/cobblemontrainers league <league_id> arena set [<x> <y> <z>]` - where the trainers of
 *   that league appear, kept in [LeagueArenas]
 * - `/cobblemontrainers league <league_id> arena clear` - back to appearing beside the player
 *
 * The host is an ordinary persistent NPC: it stays until it is removed, and it is found again
 * after a restart through the aspect naming its league. Permission is checked once on the root,
 * see [TrainerCommands].
 */
object LeagueCommand {

    private const val ARG_ID = "league_id"
    private const val ARG_POS = "pos"

    private val NO_ARENA = failure("command.league.arena.none")
    private val LEAGUE_NOT_FOUND = failure("command.league.unknown_league")
    private val CLOSED = failure("command.league.closed")
    private val SPAWN_FAILED = failure("command.league.spawn_failed")

    fun node(): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal("league")
            .then(
                idArgument(ARG_ID, TrainerLeagues::ids)
                    .then(
                        Commands.argument(ARG_POS, Vec3Argument.vec3())
                            .executes { ctx -> placeHost(ctx, Vec3Argument.getVec3(ctx, ARG_POS)) }
                    )
                    // A literal, so it is tried before the position above and never read as one.
                    .then(
                        Commands.literal("arena")
                            .then(
                                Commands.literal("set")
                                    .then(
                                        Commands.argument(ARG_POS, Vec3Argument.vec3())
                                            .executes { ctx -> setArena(ctx, Vec3Argument.getVec3(ctx, ARG_POS)) }
                                    )
                                    .executes { ctx -> setArena(ctx, ctx.source.position) }
                            )
                            .then(Commands.literal("clear").executes(::clearArena))
                    )
                    .executes { ctx -> placeHost(ctx, ctx.source.position) }
            )

    private fun league(context: CommandContext<CommandSourceStack>): LeagueEntry =
        TrainerLeagues.resolveId(ResourceLocationArgument.getId(context, ARG_ID))?.let(TrainerLeagues::get)
            ?: throw LEAGUE_NOT_FOUND.create()

    /** The league's name, as every feedback line of this command starts with it. */
    private fun LeagueEntry.title(): Component =
        Component.translatable(displayName).withStyle(ChatFormatting.GOLD)

    private fun placeHost(context: CommandContext<CommandSourceStack>, pos: Vec3): Int {
        val source = context.source
        val league = league(context)
        if (TrainerLeagues.isClosed(league)) throw CLOSED.create()
        requireSpawnable(pos)

        // A host is a trainer with no team and another identity: same class, same skin
        // resolution, and the aspect that names a league instead of a trainer - which is what
        // sends its right-click to the league rather than to a battle.
        TrainerSpawner.spawn(
            server = source.server,
            level = source.level,
            position = pos,
            definition = TrainerDefinition(name = league.hostName, skin = league.definition.host.skin),
            trainerId = league.id,
            yRot = source.rotation.y,
            identityAspect = TrainerAspects.LEAGUE_HOST.of(league.id)
        ) ?: throw SPAWN_FAILED.create()

        source.sendSuccess(
            { CobblemonTrainers.lang("command.league.success", league.title(), *coordinates(pos)) },
            true
        )
        return Command.SINGLE_SUCCESS
    }

    /** Sets where the trainers of a league stand, in the dimension the command is run from. */
    private fun setArena(context: CommandContext<CommandSourceStack>, pos: Vec3): Int {
        val source = context.source
        val league = league(context)
        requireSpawnable(pos)

        LeagueArenas.of(source.server).set(league.id, LeagueArenas.Arena(source.level.dimension(), pos))

        source.sendSuccess(
            { CobblemonTrainers.lang("command.league.arena.set", league.title(), *coordinates(pos)) },
            true
        )
        return Command.SINGLE_SUCCESS
    }

    /** Forgets it: the trainers come to the player again. */
    private fun clearArena(context: CommandContext<CommandSourceStack>): Int {
        val source = context.source
        val league = league(context)

        if (!LeagueArenas.of(source.server).clear(league.id)) throw NO_ARENA.create()

        source.sendSuccess({ CobblemonTrainers.lang("command.league.arena.cleared", league.title()) }, true)
        return Command.SINGLE_SUCCESS
    }
}
