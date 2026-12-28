package matheo1712.cobbletrainers.phone

import matheo1712.cobbletrainers.battle.TrainerBattleFormats
import matheo1712.cobbletrainers.battle.TrainerLevelScaling
import matheo1712.cobbletrainers.league.LeagueEntry
import matheo1712.cobbletrainers.league.TrainerLeagues
import matheo1712.cobbletrainers.trainers.TrainerCalls
import matheo1712.cobbletrainers.trainers.TrainerCooldown
import matheo1712.cobbletrainers.trainers.TrainerDefinition
import matheo1712.cobbletrainers.trainers.TrainerLock
import matheo1712.cobbletrainers.trainers.TrainerPlace
import matheo1712.cobbletrainers.trainers.TrainerProgress
import matheo1712.cobbletrainers.trainers.TrainerRegistry
import matheo1712.cobbletrainers.trainers.TrainerRewards
import matheo1712.cobbletrainers.trainers.TrainerTeams
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer

/**
 * What the battle phone tells one player, put together server-side: the client has neither the
 * trainers nor the progress.
 *
 * What a player is not supposed to know is left out here rather than sent and hidden by the
 * screen. The listing is the only thing that would give a hidden trainer away.
 */
object BattlePhoneListing {

    fun trainers(player: ServerPlayer): List<PhoneTrainer> =
        TrainerRegistry.listed().mapNotNull { (id, definition) ->
            if (TrainerLock.isHiddenFrom(player, id, definition)) return@mapNotNull null
            val defeated = TrainerProgress.of(player.server).hasDefeated(id, player.uuid)
            if (defeated && definition.progress.hideAfterDefeat) return@mapNotNull null
            trainer(player, id, definition, defeated)
        }

    private fun trainer(
        player: ServerPlayer,
        id: ResourceLocation,
        definition: TrainerDefinition,
        defeated: Boolean
    ): PhoneTrainer {
        val category = TrainerRegistry.categoryOf(id)
        val format = TrainerBattleFormats.of(definition.battle.format)
        val location = definition.location
        val callable = TrainerCalls.answers(definition)
        val level = TrainerLevelScaling.battleLevel(player, definition)
        return PhoneTrainer(
            id = id.toString(),
            name = definition.name,
            level = level,
            teamSize = TrainerTeams.sizeFor(definition, level),
            slots = format.battleType.slotsPerActor,
            adjustedLevel = format.adjustLevel.coerceAtLeast(0),
            defeated = defeated,
            rematch = definition.progress.allowsRematch,
            cooldown = TrainerCooldown.remaining(player, id, definition) ?: 0,
            requirements = TrainerLock.unmet(player, id, definition),
            locked = TrainerLock.hasUnmetMilestones(player, id, definition),
            rules = TrainerLock.metTeamRules(player, id, definition),
            heal = definition.teamRules()?.let { rules ->
                when {
                    rules.healsBefore && rules.healsAfter -> "both"
                    rules.healsBefore -> "before"
                    rules.healsAfter -> "after"
                    else -> null
                }
            }.orEmpty(),
            category = category?.toString().orEmpty(),
            categoryName = category?.let { TrainerRegistry.categoryName(it) }.orEmpty(),
            // Nothing is said of a trainer who neither comes nor tells: "anywhere" would be wrong.
            location = if (callable || location != null) TrainerPlace.describe(location) else null,
            here = TrainerPlace.unmet(player.serverLevel(), player.blockPosition(), location).isEmpty(),
            anywhere = location == null || location.isEmpty,
            callable = callable,
            music = definition.battle.music?.takeIf { defeated && ResourceLocation.tryParse(it) != null },
            // The resolution that hands them over, so the phone never advertises a reward the
            // player would not receive.
            rewards = TrainerRewards.preview(definition.rewards, player.registryAccess(), firstWin = !defeated),
            cosmetics = definition.cosmetics
        )
    }

    fun leagues(player: ServerPlayer): List<PhoneLeague> =
        TrainerLeagues.ids().mapNotNull(TrainerLeagues::get).filterNot(TrainerLeagues::isClosed).sortedBy { it.id }.map { league(player, it) }

    private fun league(player: ServerPlayer, league: LeagueEntry): PhoneLeague {
        val progress = TrainerProgress.of(player.server)
        val completed = progress.hasCompletedLeague(league.id, player.uuid)
        return PhoneLeague(
            id = league.id.toString(),
            name = league.displayName,
            host = league.hostName,
            completed = completed,
            members = league.members.map { id ->
                val definition = TrainerRegistry.get(id)
                if (definition != null && isKnownTo(player, id, definition)) {
                    PhoneLeagueMember(
                        id.toString(), definition.name, TrainerLevelScaling.battleLevel(player, definition),
                        progress.hasDefeated(id, player.uuid)
                    )
                } else {
                    PhoneLeagueMember("", "", 0, defeated = false)
                }
            },
            rewards = TrainerRewards.preview(league.definition.rewards, player.registryAccess(), firstWin = !completed)
        )
    }

    /**
     * Whether [player] may be told who this trainer is: one the roster lists for them, or one
     * they have already beaten, however well hidden it was.
     */
    fun isKnownTo(player: ServerPlayer, id: ResourceLocation, definition: TrainerDefinition): Boolean =
        (definition.progress.listed && !TrainerLock.isHiddenFrom(player, id, definition)) ||
            TrainerProgress.of(player.server).hasDefeated(id, player.uuid)
}
