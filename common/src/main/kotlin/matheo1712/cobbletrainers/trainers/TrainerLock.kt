package matheo1712.cobbletrainers.trainers

import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.util.party
import matheo1712.cobbletrainers.CobblemonTrainers
import net.minecraft.ChatFormatting
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.Item
import java.util.Locale

/**
 * Decides whether a player may challenge a trainer, and says what is missing when they may not.
 *
 * A [TrainerRequirements] block is answered as a list of what is *not* met yet: empty means the
 * trainer is open, and anything else is both the reason the battle is refused and the hint the
 * battle phone shows. Building it once as a list of components rather than as a sentence is
 * what lets the same answer travel to the screen - a translatable component is resolved on the
 * client, so a player reads it in their own language either way.
 *
 * Requirements add up: every one of them has to be met.
 *
 * Nothing is ever taken from the player. An item requirement is a key they keep, which is what
 * keeps a rematch possible without farming it again.
 */
object TrainerLock {

    /**
     * What the player is told they are still missing before [trainerId] accepts a battle. An
     * empty list is an open trainer.
     *
     * This is [unmetDetails] as the player may read it: with `requires.details` off, the list is
     * a single line - the pack's `hint`, or the mod's "not yet" - so the refusal and the battle
     * phone both keep the conditions secret without either of them knowing the option exists.
     * It is never emptied by the redaction: an empty list means open, and the trainer is not.
     */
    fun unmet(
        player: ServerPlayer,
        trainerId: ResourceLocation,
        definition: TrainerDefinition
    ): List<Component> {
        val missing = unmetDetails(player, trainerId, definition)
        val requirements = definition.requirements()
        if (missing.isEmpty() || requirements == null || requirements.details) return missing
        return listOf(requirements.hintLine() ?: CobblemonTrainers.lang("requirement.hidden"))
    }

    /**
     * Everything the player is still missing, in the order the requirements are declared,
     * whatever `requires.details` says. The operator's view - `/cobblemontrainers list` - and
     * nothing a player is shown.
     */
    fun unmetDetails(
        player: ServerPlayer,
        trainerId: ResourceLocation,
        definition: TrainerDefinition
    ): List<Component> {
        val requirements = definition.requirements() ?: return emptyList()
        val progress = TrainerProgress.of(player.server)
        val missing = mutableListOf<Component>()

        requirements.defeated.forEach { raw ->
            val required = resolve(raw, trainerId) ?: run {
                CobblemonTrainers.LOGGER.warn(
                    "Trainer {} requires an unreadable trainer ID '{}'", trainerId, raw
                )
                return@forEach
            }
            if (progress.hasDefeated(required, player.uuid)) return@forEach

            val name = TrainerRegistry.get(required)?.name?.let { Component.translatable(it) }
                ?: Component.literal(required.toString())
            missing += CobblemonTrainers.lang("requirement.defeated", name)
        }

        requirements.victories?.let { victories ->
            val category = victories.category?.let { resolve(it, trainerId) }
            // A champion may ask for every champion: they never count towards themselves.
            val pool = TrainerRegistry.listedIds(victories.pack, category) - trainerId
            val count = victories.count?.takeIf { it.isJsonPrimitive }?.asString
            val required = when {
                count.equals("all", ignoreCase = true) -> pool.size
                count == null -> 1
                count.toIntOrNull() != null && count.toInt() > 0 -> count.toInt()
                else -> {
                    CobblemonTrainers.LOGGER.warn(
                        "Trainer {} has invalid victories count '{}' (use a positive number or 'all')",
                        trainerId, count
                    )
                    Int.MAX_VALUE
                }
            }
            val won = pool.count { progress.hasDefeated(it, player.uuid) }

            if (won < required) {
                missing += if (category != null) {
                    CobblemonTrainers.lang(
                        "requirement.victories_category",
                        Component.translatable(TrainerRegistry.categoryName(category)),
                        won, required
                    )
                } else {
                    CobblemonTrainers.lang("requirement.victories", won, required)
                }
            }
        }

        requirements.items.forEach { requirement ->
            val itemId = ResourceLocation.tryParse(requirement.item)
            val item = itemId?.let { BuiltInRegistries.ITEM.getOptional(it).orElse(null) }
            if (item == null) {
                // Counting it as met would open the trainer to everyone, which is the wrong way
                // to fail: an item that does not exist is a typo in the pack.
                CobblemonTrainers.LOGGER.warn(
                    "Trainer {} requires an unknown item '{}'", trainerId, requirement.item
                )
                missing += CobblemonTrainers.lang(
                    "requirement.item",
                    Component.literal(requirement.item),
                    0, requirement.count.coerceAtLeast(1)
                )
                return@forEach
            }

            val needed = requirement.count.coerceAtLeast(1)
            val held = countInInventory(player, item)
            if (held < needed) {
                missing += CobblemonTrainers.lang(
                    "requirement.item",
                    Component.translatable(item.descriptionId),
                    held, needed
                )
            }
        }

        requirements.party.forEach { requirement ->
            val needed = requirement.count.coerceAtLeast(1)
            val query = query(requirement.pokemon, trainerId)
            if (query == null) {
                // Same failure as an unknown item: a typo closes the trainer rather than
                // opening it, and the player is told what the pack asked for.
                missing += CobblemonTrainers.lang(
                    "requirement.party",
                    Component.literal(requirement.pokemon),
                    0, needed
                )
                return@forEach
            }

            val held = player.party().count { query.properties.matches(it) }
            if (held < needed) {
                missing += CobblemonTrainers.lang("requirement.party", query.label, held, needed)
            }
        }

        requirements.advancement?.takeIf { it.isNotBlank() }?.let { raw ->
            val id = ResourceLocation.tryParse(raw)
            val holder = id?.let { player.server.advancements.get(it) }
            if (holder == null) {
                CobblemonTrainers.LOGGER.warn(
                    "Trainer {} requires an unknown advancement '{}'", trainerId, raw
                )
                missing += CobblemonTrainers.lang("requirement.advancement", Component.literal(raw))
                return@let
            }
            if (player.advancements.getOrStartProgress(holder).isDone) return@let

            val title = holder.value().display.map { it.title }.orElse(Component.literal(raw))
            missing += CobblemonTrainers.lang("requirement.advancement", title)
        }

        requirements.scores.forEach { requirement ->
            scoreRefusal(player, trainerId, requirement)?.let { missing += it }
        }

        return missing
    }

    /**
     * What a score requirement is shown as when the player does not meet it, or null when they
     * do. An objective that does not exist closes the trainer, like an unknown item.
     */
    private fun scoreRefusal(
        player: ServerPlayer,
        trainerId: ResourceLocation,
        requirement: TrainerScoreRequirement
    ): Component? {
        val scoreboard = player.server.scoreboard
        val objective = requirement.objective.takeIf { it.isNotBlank() }?.let { scoreboard.getObjective(it) }
        if (objective == null) {
            CobblemonTrainers.LOGGER.warn(
                "Trainer {} requires a score on an unknown objective '{}'", trainerId, requirement.objective
            )
        }

        val score = objective?.let { scoreboard.getPlayerScoreInfo(player, it)?.value() }
        if (score != null && requirement.accepts(score)) return null

        val label = requirement.label?.takeIf { it.isNotBlank() }?.let { Component.translatable(it) }
            ?: objective?.displayName
            ?: Component.literal(requirement.objective)
        // No score at all is not zero, and the line says so rather than inventing a number.
        val held: Any = score ?: "-"
        val min = requirement.lowest()
        val max = requirement.max
        return when {
            min != null && max != null -> CobblemonTrainers.lang("requirement.score_range", label, held, min, max)
            max != null -> CobblemonTrainers.lang("requirement.score_max", label, held, max)
            else -> CobblemonTrainers.lang("requirement.score", label, held, min ?: 1)
        }
    }

    /** Whether the trainer refuses to battle this player for now. */
    fun isLocked(player: ServerPlayer, trainerId: ResourceLocation, definition: TrainerDefinition): Boolean =
        unmet(player, trainerId, definition).isNotEmpty()

    /**
     * Whether the trainer should be left out of the battle phone for this player: a locked
     * trainer that declares itself hidden is not something the player is supposed to know
     * about yet.
     */
    fun isHiddenFrom(player: ServerPlayer, trainerId: ResourceLocation, definition: TrainerDefinition): Boolean {
        val requirements = definition.requirements() ?: return false
        return requirements.hidden && isLocked(player, trainerId, definition)
    }

    /**
     * What the trainer says to a player it turns down: the pack's own words if it wrote any,
     * otherwise a line of the mod's, followed either way by what is missing.
     *
     * One line per component, which is what a dialogue box wants - the box lays its own lines
     * out and a `\n` inside one of them would fight it. [refusal] is the same thing joined up
     * for chat, so the two can never end up wording a refusal differently.
     */
    fun refusalLines(definition: TrainerDefinition, missing: List<Component>): List<Component> {
        val requirements = definition.requirements()
        val header = requirements?.message?.takeIf { it.isNotBlank() }
            ?.let { Component.translatable(it) }
            ?: CobblemonTrainers.lang("chat.locked", Component.translatable(definition.name))

        // With the details hidden and no hint of the pack's, the one line left would only repeat
        // the header's "not yet": the header says it alone.
        if (requirements != null && !requirements.details && requirements.hintLine() == null) {
            return listOf(header)
        }
        return listOf(header) + missing.map { CobblemonTrainers.lang("requirement.line", it) }
    }

    /** [refusalLines] as the single greyed component chat takes. */
    fun refusal(definition: TrainerDefinition, missing: List<Component>): Component {
        val lines = refusalLines(definition, missing)

        val message: MutableComponent = lines.first().copy().withStyle(ChatFormatting.GRAY)
        lines.drop(1).forEach { line ->
            message.append(Component.literal("\n"))
            message.append(line.copy().withStyle(ChatFormatting.DARK_GRAY))
        }
        return message
    }

    /**
     * Reads an ID written in a pack, where the namespace may be left out to mean "mine": a
     * trainer of `mon_pack` asking for `champion` means `mon_pack:champion`.
     */
    private fun resolve(raw: String, requiredBy: ResourceLocation): ResourceLocation? =
        if (raw.contains(':')) ResourceLocation.tryParse(raw)
        else ResourceLocation.tryBuild(requiredBy.namespace, raw)

    /**
     * A party requirement as it is asked and as it is shown: the properties a party member has
     * to match, and the name the player reads.
     *
     * The two are built together for the same reason a [TrainerPlace] check carries its own
     * label - a screen that names something other than what is tested is worse than a screen
     * that names nothing.
     */
    private class PartyQuery(val properties: PokemonProperties, val label: Component)

    /**
     * Reads a party requirement, or null when the pack wrote something Cobblemon cannot answer.
     *
     * The string is lowercased before parsing because every Cobblemon identifier is - species,
     * aspects, feature values - so `Staraptor` and `staraptor` ask the same thing, which is what
     * a pack author writing a species by hand expects.
     *
     * The label is the **translated species name** when the requirement is a bare species, and
     * the raw string otherwise: `staraptor shiny=true` has no name of its own, and inventing one
     * would risk promising less than what is tested.
     */
    private fun query(raw: String, requiredBy: ResourceLocation): PartyQuery? {
        val trimmed = raw.trim().lowercase(Locale.ROOT)
        if (trimmed.isEmpty()) {
            CobblemonTrainers.LOGGER.warn("Trainer {} has a party requirement with no 'pokemon'", requiredBy)
            return null
        }

        val properties = PokemonProperties.parse(trimmed)
        val species = properties.species?.let { name ->
            // Resolved the way `matches` resolves it - by identifier, `cobblemon:` implied -
            // rather than by display name, so that anything accepted here is something the
            // match itself can find. A species written as it reads (`farfetch'd`) is not an
            // identifier and is turned down here, where the log can say so.
            val id = ResourceLocation.tryParse(if (name.contains(':')) name else "cobblemon:$name")
            id?.let { PokemonSpecies.getByIdentifier(it) } ?: run {
                CobblemonTrainers.LOGGER.warn(
                    "Trainer {} requires an unknown species '{}'", requiredBy, name
                )
                return null
            }
        }

        // Unknown keys are dropped by Cobblemon's parser without a word, so a requirement that
        // asked for nothing at all is a typo that would otherwise open the trainer to everyone.
        if (properties.asString(" ").isBlank()) {
            CobblemonTrainers.LOGGER.warn(
                "Trainer {} has a party requirement Cobblemon reads as empty: '{}'", requiredBy, raw
            )
            return null
        }

        val label = if (species != null && !trimmed.contains(' ')) {
            species.translatedName
        } else {
            Component.literal(raw.trim())
        }
        return PartyQuery(properties, label)
    }

    /** How many of an item the player is carrying, across every slot and every stack. */
    private fun countInInventory(player: ServerPlayer, item: Item): Int {
        var total = 0
        val inventory = player.inventory
        for (slot in 0 until inventory.containerSize) {
            val stack = inventory.getItem(slot)
            if (stack.item == item) total += stack.count
        }
        return total
    }
}
