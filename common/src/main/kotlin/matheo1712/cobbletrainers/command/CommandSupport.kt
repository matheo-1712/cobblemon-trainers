package matheo1712.cobbletrainers.command

import com.mojang.brigadier.builder.RequiredArgumentBuilder
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType
import matheo1712.cobbletrainers.CobblemonTrainers
import net.minecraft.ChatFormatting
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.commands.SharedSuggestionProvider
import net.minecraft.commands.arguments.ResourceLocationArgument
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.Level
import net.minecraft.world.phys.Vec3

// What the verbs of [TrainerCommands] share, so each of them only says what it does.

/** A command error whose message is one of the mod's lines. */
internal fun failure(key: String) = SimpleCommandExceptionType(CobblemonTrainers.lang(key))

/**
 * An argument naming something loaded from a datapack, suggesting [ids].
 *
 * [ResourceLocationArgument] rather than a string: Brigadier rejects colons in an unquoted word,
 * which breaks `namespace:name`. Suggestions are always the full `namespace:name` - the namespace
 * *is* the pack, the only thing that tells apart two packs shipping the same file name - and
 * `suggestResource` matches the path as well, so typing `jac` still finds `mon_pack:jacinthe`.
 */
internal fun idArgument(
    name: String,
    ids: () -> Collection<ResourceLocation>
): RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> =
    Commands.argument(name, ResourceLocationArgument.id())
        .suggests { _, builder -> SharedSuggestionProvider.suggestResource(ids(), builder) }

private val INVALID_POSITION = failure("command.spawn_trainer.invalid_position")

/** Refuses a position no entity can be spawned at, the bound `/summon` uses. */
internal fun requireSpawnable(pos: Vec3) {
    if (!Level.isInSpawnableBounds(BlockPos.containing(pos))) throw INVALID_POSITION.create()
}

/** The block coordinates of [pos], for the `%s %s %s` of a feedback line. */
internal fun coordinates(pos: Vec3): Array<Component> =
    arrayOf(pos.x, pos.y, pos.z)
        .map { Component.literal(it.toInt().toString()).withStyle(ChatFormatting.GREEN) }
        .toTypedArray()
