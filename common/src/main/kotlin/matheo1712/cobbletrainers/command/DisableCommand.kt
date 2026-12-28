package matheo1712.cobbletrainers.command

import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.config.DisabledTrainers
import matheo1712.cobbletrainers.config.ServerConfigFile
import matheo1712.cobbletrainers.league.TrainerLeagues
import matheo1712.cobbletrainers.trainers.TrainerRegistry
import net.minecraft.ChatFormatting
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.commands.SharedSuggestionProvider
import net.minecraft.commands.arguments.ResourceLocationArgument
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.resources.ResourceLocation

/**
 * `/cobblemontrainers disable` and `enable`, which turn trainers off and on again without
 * touching the datapack they come from.
 *
 * Usage:
 * - `/cobblemontrainers disable trainer <trainer_id>` - that one
 * - `/cobblemontrainers disable pack <namespace>` - every trainer of a pack, and its leagues
 * - `/cobblemontrainers disable list` - everything that is disabled, and through which switch
 * - `/cobblemontrainers enable trainer|pack <...>` - the opposite; the suggestions are exactly
 *   what is disabled
 *
 * A disabled trainer is not spawned by anything and does not show in the battle phone - see
 * [TrainerRegistry.isDisabled]. What players did against them is kept. The choice is written to
 * the [config file][ServerConfigFile], so it outlives a restart and a modpack can ship it.
 *
 * A trainer and its pack are two separate switches: enabling a trainer whose pack is disabled
 * is not enough, and the command says so instead of claiming a success nobody would see.
 *
 * Permission is checked once on the root, see [TrainerCommands].
 */
object DisableCommand {

    private const val ARG_ID = "trainer_id"
    private const val ARG_PACK = "namespace"

    private val TRAINER_NOT_FOUND = failure("command.spawn_trainer.unknown_trainer")
    private val PACK_NOT_FOUND = failure("command.disable.unknown_pack")
    private val ALREADY_DISABLED = failure("command.disable.already")
    private val NOT_DISABLED = failure("command.enable.not_disabled")
    private val ONLY_ITS_PACK = failure("command.enable.only_its_pack")
    private val NOT_SAVED = failure("command.config.not_saved")

    private val disabled: DisabledTrainers get() = ServerConfigFile.current.disabled

    fun disableNode(): LiteralArgumentBuilder<CommandSourceStack> =
        node("disable", { TrainerRegistry.allIds() - disabled.trainers }, { packs() - disabled.packs }, ::disableTrainer, ::disablePack)
            .then(Commands.literal("list").executes(::list))

    fun enableNode(): LiteralArgumentBuilder<CommandSourceStack> =
        node("enable", { disabled.trainers }, { disabled.packs }, ::enableTrainer, ::enablePack)

    private fun node(
        verb: String,
        trainers: () -> Collection<ResourceLocation>,
        packs: () -> Collection<String>,
        onTrainer: (CommandContext<CommandSourceStack>) -> Int,
        onPack: (CommandContext<CommandSourceStack>) -> Int
    ): LiteralArgumentBuilder<CommandSourceStack> =
        Commands.literal(verb)
            .then(Commands.literal("trainer").then(idArgument(ARG_ID, trainers).executes(onTrainer)))
            .then(
                Commands.literal("pack").then(
                    // A word takes every character a namespace may hold.
                    Commands.argument(ARG_PACK, StringArgumentType.word())
                        .suggests { _, builder -> SharedSuggestionProvider.suggest(packs(), builder) }
                        .executes(onPack)
                )
            )

    /** Every namespace something of ours was loaded from: a pack may hold leagues alone. */
    private fun packs(): Set<String> =
        (TrainerRegistry.allIds() + TrainerLeagues.ids()).mapTo(sortedSetOf()) { it.namespace }

    private fun disableTrainer(context: CommandContext<CommandSourceStack>): Int {
        val id = TrainerRegistry.resolveId(ResourceLocationArgument.getId(context, ARG_ID))
            ?: throw TRAINER_NOT_FOUND.create()
        return apply(context, "command.disable.trainer", nameOf(id), ALREADY_DISABLED::create) {
            it.copy(trainers = it.trainers + id)
        }
    }

    private fun disablePack(context: CommandContext<CommandSourceStack>): Int {
        val pack = StringArgumentType.getString(context, ARG_PACK)
        if (pack !in packs()) throw PACK_NOT_FOUND.create()
        return apply(context, "command.disable.pack", Component.literal(pack), ALREADY_DISABLED::create) {
            it.copy(packs = it.packs + pack)
        }
    }

    private fun enableTrainer(context: CommandContext<CommandSourceStack>): Int {
        val input = ResourceLocationArgument.getId(context, ARG_ID)
        // As typed first: a disabled trainer may belong to a pack that is not loaded any more.
        val id = input.takeIf { it in disabled.trainers } ?: TrainerRegistry.resolveId(input) ?: throw NOT_DISABLED.create()
        val packDisabled = id.namespace in disabled.packs

        val result = apply(
            context, "command.enable.trainer", nameOf(id),
            { (if (packDisabled) ONLY_ITS_PACK else NOT_DISABLED).create() }
        ) { it.copy(trainers = it.trainers - id) }

        if (packDisabled) {
            context.source.sendSuccess(
                { CobblemonTrainers.lang("command.enable.pack_still_disabled", id.namespace).withStyle(ChatFormatting.YELLOW) },
                false
            )
        }
        return result
    }

    private fun enablePack(context: CommandContext<CommandSourceStack>): Int {
        val pack = StringArgumentType.getString(context, ARG_PACK)
        return apply(context, "command.enable.pack", Component.literal(pack), NOT_DISABLED::create) {
            it.copy(packs = it.packs - pack)
        }
    }

    /**
     * Lists the packs that are off with their trainers, then the trainers turned off one by one.
     *
     * One that is off both ways is in both places: they are two switches, and enabling the pack
     * would not bring that one back. The total counts it once.
     *
     * @return how many trainers are disabled, for `execute store`.
     */
    private fun list(context: CommandContext<CommandSourceStack>): Int {
        val source = context.source
        val off = disabled
        val loaded = TrainerRegistry.allIds()
        val total = (loaded.filter(off::contains) + off.trainers).distinct().size

        if (off.packs.isEmpty() && off.trainers.isEmpty()) {
            source.sendSuccess({ CobblemonTrainers.lang("command.disable.list.empty") }, false)
            return 0
        }

        source.sendSuccess({ CobblemonTrainers.lang("command.disable.list.header", total).withStyle(ChatFormatting.GOLD) }, false)
        off.packs.sorted().forEach { pack ->
            val trainers = loaded.filter { it.namespace == pack }
            source.sendSuccess(
                { CobblemonTrainers.lang("command.disable.list.pack", pack, trainers.size).withStyle(ChatFormatting.YELLOW) },
                false
            )
            listTrainers(source, trainers)
        }
        if (off.trainers.isNotEmpty()) {
            source.sendSuccess(
                { CobblemonTrainers.lang("command.disable.list.trainers", off.trainers.size).withStyle(ChatFormatting.YELLOW) },
                false
            )
            listTrainers(source, off.trainers)
        }
        return total
    }

    private fun listTrainers(source: CommandSourceStack, ids: Collection<ResourceLocation>) =
        ids.sortedBy { it.toString() }.forEach { id ->
            val line = if (TrainerRegistry.get(id) != null) {
                CobblemonTrainers.lang("command.list_trainers.entry.pending", id.toString(), nameOf(id))
            } else {
                CobblemonTrainers.lang("command.disable.list.not_loaded", id.toString())
            }
            source.sendSuccess({ line.withStyle(ChatFormatting.GRAY) }, false)
        }

    private fun nameOf(id: ResourceLocation): MutableComponent = TrainerRegistry.displayName(id)

    /**
     * Writes [edit] to the config file and says what came of it, the leagues it closed or opened
     * included: one trainer is enough to close a league, which nobody would think to look for.
     *
     * @return how many trainers changed hands, for `execute store`.
     */
    private fun apply(
        context: CommandContext<CommandSourceStack>,
        key: String,
        name: MutableComponent,
        unchanged: () -> Exception,
        edit: (DisabledTrainers) -> DisabledTrainers
    ): Int {
        val trainersBefore = TrainerRegistry.allIds().filterTo(HashSet(), TrainerRegistry::isDisabled)
        val leaguesBefore = closedLeagues()

        if (!(ServerConfigFile.editDisabled(edit) ?: throw NOT_SAVED.create())) throw unchanged()

        val trainersAfter = TrainerRegistry.allIds().filterTo(HashSet(), TrainerRegistry::isDisabled)
        val leaguesAfter = closedLeagues()
        val changed = (trainersAfter - trainersBefore).size + (trainersBefore - trainersAfter).size

        val source = context.source
        source.sendSuccess({ CobblemonTrainers.lang(key, name.withStyle(ChatFormatting.GOLD), changed) }, true)
        reportLeagues(source, "command.disable.leagues", leaguesAfter - leaguesBefore)
        reportLeagues(source, "command.enable.leagues", leaguesBefore - leaguesAfter)
        return changed
    }

    private fun closedLeagues(): Set<ResourceLocation> =
        TrainerLeagues.ids().filterTo(HashSet()) { id -> TrainerLeagues.get(id)?.let(TrainerLeagues::isClosed) == true }

    private fun reportLeagues(source: CommandSourceStack, key: String, leagues: Set<ResourceLocation>) {
        if (leagues.isEmpty()) return
        val names = leagues.map { it.toString() }.sorted().joinToString(", ")
        source.sendSuccess({ CobblemonTrainers.lang(key, names).withStyle(ChatFormatting.GRAY) }, false)
    }
}
