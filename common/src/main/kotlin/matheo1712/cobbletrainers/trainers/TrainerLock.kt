package matheo1712.cobbletrainers.trainers

import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.util.party
import matheo1712.cobbletrainers.CobblemonTrainers
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.ComponentUtils
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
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
        return unmetMilestones(player, trainerId, requirements) +
            requirements.team?.let { teamRefusals(player, trainerId, it) }.orEmpty()
    }

    /** What is missing besides the rules on the team, which never hide a trainer. */
    private fun unmetMilestones(
        player: ServerPlayer,
        trainerId: ResourceLocation,
        requirements: TrainerRequirements
    ): List<Component> {
        val progress = TrainerProgress.of(player.server)
        val advancement = requirements.advancement?.takeIf { it.isNotBlank() }
        return requirements.defeated.mapNotNull { defeatedRefusal(player, progress, trainerId, it) } +
            listOfNotNull(requirements.victories?.let { victoriesRefusal(player, progress, trainerId, it) }) +
            requirements.items.mapNotNull { itemRefusal(player, trainerId, it) } +
            requirements.party.mapNotNull { partyRefusal(player, trainerId, it) } +
            listOfNotNull(advancement?.let { advancementRefusal(player, trainerId, it) }) +
            requirements.scores.mapNotNull { scoreRefusal(player, trainerId, it) }
    }

    /*
     * One function per kind of requirement, each answering the same question: what the player
     * is shown when they do not meet it, or null when they do. Anything the pack named that
     * does not exist - a trainer ID, an item, a species, an advancement, an objective - closes
     * the trainer rather than opening it: counting a typo as met would open it to everyone.
     */

    private fun defeatedRefusal(
        player: ServerPlayer,
        progress: TrainerProgress,
        trainerId: ResourceLocation,
        raw: String
    ): Component? {
        val required = resolve(raw, trainerId) ?: run {
            warnTrainer(trainerId, "requires an unreadable trainer ID '{}'", raw)
            return null
        }
        if (progress.hasDefeated(required, player.uuid)) return null

        return CobblemonTrainers.lang("requirement.defeated", TrainerRegistry.displayName(required))
    }

    private fun victoriesRefusal(
        player: ServerPlayer,
        progress: TrainerProgress,
        trainerId: ResourceLocation,
        victories: TrainerVictoriesRequirement
    ): Component? {
        val category = victories.category?.let { resolve(it, trainerId) }
        // A champion may ask for every champion: they never count towards themselves.
        val pool = TrainerRegistry.listedIds(victories.pack, category) - trainerId
        val count = victories.count?.takeIf { it.isJsonPrimitive }?.asString
        val required = when {
            count.equals("all", ignoreCase = true) -> pool.size
            count == null -> 1
            (count.toIntOrNull() ?: 0) > 0 -> count.toInt()
            else -> {
                warnTrainer(trainerId, "has invalid victories count '{}' (use a positive number or 'all')", count)
                Int.MAX_VALUE
            }
        }
        val won = pool.count { progress.hasDefeated(it, player.uuid) }
        if (won >= required) return null

        return if (category != null) {
            CobblemonTrainers.lang(
                "requirement.victories_category",
                Component.translatable(TrainerRegistry.categoryName(category)),
                won, required
            )
        } else {
            CobblemonTrainers.lang("requirement.victories", won, required)
        }
    }

    private fun itemRefusal(player: ServerPlayer, trainerId: ResourceLocation, requirement: TrainerItemRequirement): Component? {
        val needed = requirement.count.coerceAtLeast(1)
        val item = ResourceLocation.tryParse(requirement.item)?.let { BuiltInRegistries.ITEM.getOptional(it).orElse(null) }
        if (item == null) {
            warnTrainer(trainerId, "requires an unknown item '{}'", requirement.item)
            return CobblemonTrainers.lang("requirement.item", Component.literal(requirement.item), 0, needed)
        }

        val held = player.inventory.countItem(item)
        if (held >= needed) return null
        return CobblemonTrainers.lang("requirement.item", Component.translatable(item.descriptionId), held, needed)
    }

    private fun partyRefusal(player: ServerPlayer, trainerId: ResourceLocation, requirement: TrainerPartyRequirement): Component? {
        val needed = requirement.count.coerceAtLeast(1)
        // An unreadable requirement shows what the pack asked for, as an unknown item does.
        val query = query(requirement.pokemon, trainerId)
            ?: return CobblemonTrainers.lang("requirement.party", Component.literal(requirement.pokemon), 0, needed)

        val held = player.party().count { query.properties.matches(it) }
        if (held >= needed) return null
        return CobblemonTrainers.lang("requirement.party", query.label, held, needed)
    }

    private fun advancementRefusal(player: ServerPlayer, trainerId: ResourceLocation, raw: String): Component? {
        val holder = ResourceLocation.tryParse(raw)?.let { player.server.advancements.get(it) }
        if (holder == null) {
            warnTrainer(trainerId, "requires an unknown advancement '{}'", raw)
            return CobblemonTrainers.lang("requirement.advancement", Component.literal(raw))
        }
        if (player.advancements.getOrStartProgress(holder).isDone) return null

        val title = holder.value().display.map { it.title }.orElse(Component.literal(raw))
        return CobblemonTrainers.lang("requirement.advancement", title)
    }

    /** A score requirement, as the player reads it. No score at all is not zero. */
    private fun scoreRefusal(
        player: ServerPlayer,
        trainerId: ResourceLocation,
        requirement: TrainerScoreRequirement
    ): Component? {
        val scoreboard = player.server.scoreboard
        val objective = requirement.objective.takeIf { it.isNotBlank() }?.let { scoreboard.getObjective(it) }
        if (objective == null) {
            warnTrainer(trainerId, "requires a score on an unknown objective '{}'", requirement.objective)
        }

        val score = objective?.let { scoreboard.getPlayerScoreInfo(player, it)?.value() }
        if (score != null && requirement.accepts(score)) return null

        val label = requirement.label?.takeIf { it.isNotBlank() }?.let { Component.translatable(it) }
            ?: objective?.displayName
            ?: Component.literal(requirement.objective)
        // The line says so rather than inventing a number.
        val held: Any = score ?: "-"
        val min = requirement.lowest()
        val max = requirement.max
        return when {
            min != null && max != null -> CobblemonTrainers.lang("requirement.score_range", label, held, min, max)
            max != null -> CobblemonTrainers.lang("requirement.score_max", label, held, max)
            else -> CobblemonTrainers.lang("requirement.score", label, held, min ?: 1)
        }
    }

    /**
     * One rule the pack set on the player's party, and who breaks it.
     *
     * @param key End of the translation key of the rule, the same for its refusal and its reminder.
     */
    private class TeamRule(val key: String, val value: Any, val offenders: List<Component>)

    private fun teamRules(player: ServerPlayer, trainerId: ResourceLocation, rules: TrainerTeamRules): List<TeamRule> {
        val party = player.party().toList()
        warnUnknownLabels(trainerId, party, rules)
        fun named(found: List<Pokemon>) = found.map { it.getDisplayName(false) }

        return buildList {
            rules.maxLevel?.let { max ->
                val tooHigh = party.filterNot { rules.acceptsLevel(it.level) }
                add(TeamRule("team_level", max, tooHigh.map { it.getDisplayName(false).append(" (${it.level})") }))
            }
            rules.allowed().takeIf { it.isNotEmpty() }?.let { labels ->
                add(TeamRule("team_allowed", labelNames(labels), named(party.filterNot { rules.hasAllowed(it.form.labels) })))
            }
            rules.banned().takeIf { it.isNotEmpty() }?.let { labels ->
                add(TeamRule("team_banned", labelNames(labels), named(party.filter { rules.hasBanned(it.form.labels) })))
            }
        }
    }

    /** One line per rule the party breaks, naming who has to stay behind. */
    private fun teamRefusals(player: ServerPlayer, trainerId: ResourceLocation, rules: TrainerTeamRules): List<Component> =
        teamRules(player, trainerId, rules).filter { it.offenders.isNotEmpty() }
            .map { CobblemonTrainers.lang("requirement.${it.key}", it.value, joined(it.offenders)) }

    /**
     * The rules the player's team already follows, for a screen that reminds them of it before
     * the fight - [unmet] has the others. Empty when the pack keeps its conditions quiet:
     * `requires.details` covers these too.
     */
    fun metTeamRules(player: ServerPlayer, trainerId: ResourceLocation, definition: TrainerDefinition): List<Component> {
        val rules = definition.requirements()?.takeIf { it.details }?.team ?: return emptyList()
        return teamRules(player, trainerId, rules).filter { it.offenders.isEmpty() }
            .map { CobblemonTrainers.lang("rule.${it.key}", it.value) }
    }

    /**
     * Says so when a label exists on no species. An allowed one that is a typo matches nobody,
     * which closes the trainer like every other typo here; a banned one bans nobody, and the log
     * is then the only place it shows.
     */
    private fun warnUnknownLabels(trainerId: ResourceLocation, party: List<Pokemon>, rules: TrainerTeamRules) {
        fun Collection<String>.names(label: String) = any { it.equals(label, ignoreCase = true) }
        (rules.allowed() + rules.banned()).filter { label ->
            // The party first: it usually answers, and spares going through every species.
            party.none { it.form.labels.names(label) } && PokemonSpecies.species.none { species ->
                species.labels.names(label) || species.forms.any { it.labels.names(label) }
            }
        }.forEach { warnTrainer(trainerId, "requires.team names a label no Pokémon has: '{}'", it) }
    }

    /** Labels as the player reads them. A pack names its own under the same key. */
    private fun labelNames(labels: Collection<String>): Component =
        joined(labels.map { Component.translatableWithFallback("${CobblemonTrainers.MOD_ID}.label.$it", it) })

    private fun joined(parts: List<Component>): Component = ComponentUtils.formatList(parts, Component.literal(", "))

    /** Whether the trainer refuses to battle this player for now. */
    fun isLocked(player: ServerPlayer, trainerId: ResourceLocation, definition: TrainerDefinition): Boolean =
        unmet(player, trainerId, definition).isNotEmpty()

    /** Whether something is still to be achieved, whatever the player's team looks like. */
    fun hasUnmetMilestones(player: ServerPlayer, trainerId: ResourceLocation, definition: TrainerDefinition): Boolean =
        definition.requirements()?.let { unmetMilestones(player, trainerId, it).isNotEmpty() } ?: false

    /**
     * Whether the trainer should be left out of the battle phone for this player: a locked
     * trainer that declares itself hidden is not something the player is supposed to know
     * about yet. Locked by a requirement, that is - the rules on the team never hide anyone.
     */
    fun isHiddenFrom(player: ServerPlayer, trainerId: ResourceLocation, definition: TrainerDefinition): Boolean {
        val requirements = definition.requirements() ?: return false
        return requirements.hidden && unmetMilestones(player, trainerId, requirements).isNotEmpty()
    }

    /**
     * What the trainer says to a player it turns down: the pack's own words if it wrote any,
     * otherwise a line of the mod's, followed either way by what is missing.
     *
     * One line per component, which is what a dialogue box and the phone want: each lays its own
     * lines out, and a `\n` inside one of them would fight it.
     */
    fun refusalLines(definition: TrainerDefinition, missing: List<Component>): List<Component> {
        val (header, items) = refusalParts(definition, missing)
        return listOf(header) + items.map { CobblemonTrainers.lang("requirement.line", it) }
    }

    private fun refusalParts(definition: TrainerDefinition, missing: List<Component>): Pair<Component, List<Component>> {
        val requirements = definition.requirements()
        val header = requirements?.message?.takeIf { it.isNotBlank() }
            ?.let { Component.translatable(it) }
            ?: CobblemonTrainers.lang("chat.locked", Component.translatable(definition.name))

        // With the details hidden and no hint of the pack's, the one line left would only repeat
        // the header's "not yet": the header says it alone.
        if (requirements != null && !requirements.details && requirements.hintLine() == null) {
            return header to emptyList()
        }
        return header to missing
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
            warnTrainer(requiredBy, "has a party requirement with no 'pokemon'")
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
                warnTrainer(requiredBy, "requires an unknown species '{}'", name)
                return null
            }
        }

        // Unknown keys are dropped by Cobblemon's parser without a word, so a requirement that
        // asked for nothing at all is a typo that would otherwise open the trainer to everyone.
        if (properties.asString(" ").isBlank()) {
            warnTrainer(requiredBy, "has a party requirement Cobblemon reads as empty: '{}'", raw)
            return null
        }

        val label = if (species != null && !trimmed.contains(' ')) {
            species.translatedName
        } else {
            Component.literal(raw.trim())
        }
        return PartyQuery(properties, label)
    }
}
