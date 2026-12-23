package matheo1712.cobbletrainers.battle

import com.cobblemon.mod.common.api.Priority
import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import com.cobblemon.mod.common.api.events.CobblemonEvents
import com.cobblemon.mod.common.battles.BattleRegistry
import com.cobblemon.mod.common.entity.npc.NPCBattleActor
import com.cobblemon.mod.common.entity.npc.NPCEntity
import com.cobblemon.mod.common.util.party
import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.advancement.TrainerDefeatedTrigger
import matheo1712.cobbletrainers.dialogue.TrainerDialogue
import matheo1712.cobbletrainers.league.LeagueRuns
import matheo1712.cobbletrainers.platform.Platform
import matheo1712.cobbletrainers.trainers.TrainerAspects
import matheo1712.cobbletrainers.trainers.TrainerCalls
import matheo1712.cobbletrainers.trainers.TrainerDefinition
import matheo1712.cobbletrainers.trainers.TrainerProgress
import matheo1712.cobbletrainers.trainers.TrainerRegistry
import matheo1712.cobbletrainers.trainers.TrainerRewards
import matheo1712.cobbletrainers.trainers.TrainerTeams
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity

/**
 * Drives what surrounds a trainer battle: the battle music, the trainer's closing words, the
 * rewards and the record of who beat whom, and the fate of a battle whose trainer leaves the
 * world - or whose players walk away from it, which is [TrainerBattleRange]'s half.
 *
 * The battle actor of an NPC is an [NPCBattleActor], which exposes the entity directly - no need
 * to look it up by UUID. Note that [NPCBattleActor] does not extend `TrainerBattleActor`; both
 * derive separately from `AIBattleActor`.
 */
object TrainerBattleEventHandler {

    /** Registers the listeners. Called from [matheo1712.cobbletrainers.CobblemonTrainers.onInitialize]. */
    fun register() {
        // First in line: a listener of another mod throwing skips the ones behind it, and the
        // battle it leaves open would have a theme nobody stops and a distance nobody measures.
        CobblemonEvents.BATTLE_STARTED_POST.subscribe(Priority.HIGHEST) { event ->
            handleBattleStart(event.battle)
        }

        CobblemonEvents.BATTLE_VICTORY.subscribe { event ->
            handleBattleVictory(event.battle, event.winners.onlinePlayers().toSet())
        }

        Platform.current.onLivingDeath { entity, _ -> endBattlesOf(entity) }
        Platform.current.onEntityUnload { entity, _ ->
            if (entity.removalReason?.shouldDestroy() == true) endBattlesOf(entity)
        }

        // Registered here rather than from onInitialize so that everything depending on
        // Cobblemon being installed goes through the one try/catch that guards these hooks.
        Platform.current.onServerTick {
            TrainerBattleRange.tick()
            // The other half of a trainer battle's edges: the intro one waits on before it
            // opens, where TrainerBattleRange watches the one already open.
            TrainerBattleIntro.tick()
            LeagueRuns.tick(it)
        }
        // A battle left behind by a world that closed mid-fight would otherwise hold on to its
        // trainer for the lifetime of the game, and so would an intro nothing is going to open.
        Platform.current.onServerStopped {
            TrainerBattleRange.clear()
            TrainerBattleIntro.clear()
            LeagueRuns.clear()
        }
    }

    private fun handleBattleStart(battle: PokemonBattle) {
        val npc = resolveNpc(battle) ?: return
        val definition = TrainerRegistry.findByAspects(npc.aspects) ?: return
        val players = battle.players
        if (players.isEmpty()) return
        val trainerId = TrainerRegistry.idFromAspects(npc.aspects)
        CobblemonTrainers.LOGGER.debug(
            "Trainer battle started: battle {}, trainer {}, actors {}",
            battle.battleId,
            trainerId,
            battle.actors.count()
        )

        // Asked for again even when a versus screen has already started it: the client lets
        // the theme it is already playing run on, so this is the one call for both paths.
        TrainerBattleMusic.start(definition.battle.music, players)
        // Cobblemon only measures how far a player has strayed in a battle against a wild
        // Pokémon, so a trainer battle has to be measured here. See TrainerBattleRange.
        TrainerBattleRange.watch(battle, npc)
        // A tournament waits on the battle that really opened, not on the one it asked for.
        players.forEach { LeagueRuns.battleStarted(it, npc, battle.battleId) }
        // Taken now, before the first turn can Mega Evolve anyone. See TrainerBattleForms.
        val forms = TrainerBattleForms.snapshot(npc)
        // Cobblemon has no "battle over" event - see the class docs - so everything that has to
        // happen whichever way a battle ends hangs off this one handler.
        battle.onEndHandlers.add { ended ->
            CobblemonTrainers.LOGGER.debug(
                "Trainer battle ended: battle {}, trainer {}, ended {}, players {}",
                ended.battleId,
                trainerId,
                ended.ended,
                ended.players.count()
            )
            TrainerBattleRange.forget(ended)
            TrainerBattleMusic.stop(definition.battle.music, ended.players)
            // A trainer who came when called leaves once they are done, win or lose. The delay
            // that grants is also what leaves room for their closing words: `end()` runs these
            // handlers before BATTLE_VICTORY is emitted, so the farewell box does not exist
            // yet - TrainerCalls waits on TrainerDialogue.isTalking rather than on this.
            TrainerCalls.dismissAfterBattle(npc)
            // Won, lost or forfeited. Not in a league, which answers to no `requires`.
            if (definition.teamRules()?.healsAfter == true && !LeagueRuns.isOpponent(npc)) {
                ForeignCode.guard("heal the players of battle ${ended.battleId}") {
                    ended.players.forEach { it.party().heal() }
                }
            }
            // A trainer who won would otherwise keep the form they ended the battle in. Last: it
            // runs other mods' code, and nothing above should ever wait on that.
            TrainerBattleForms.restore(forms)
        }

        // `messages.start` is not broadcast here any more: the trainer says it in their own
        // dialogue box, on the way in. See TrainerDialogue.
    }

    private fun handleBattleVictory(battle: PokemonBattle, winningPlayers: Set<ServerPlayer>) {
        val npc = resolveNpc(battle) ?: return
        val trainerId = TrainerRegistry.idFromAspects(npc.aspects) ?: return
        val definition = TrainerRegistry.get(trainerId) ?: return
        val players = battle.players
        if (players.isEmpty()) return

        // Said to each player rather than broadcast: a box belongs to whoever is looking at it,
        // so in a battle with more than one player on the losing side nobody is congratulated
        // for someone else's win.
        players.forEach { player ->
            TrainerDialogue.farewell(npc, player, definition, won = player in winningPlayers)
        }

        recordVictory(npc, trainerId, definition, winningPlayers)

        // Every loss pays, so there is nothing to record and no first time to tell apart: the
        // `firstWin` passed is what makes each entry due, `firstWinOnly` included (warned at load).
        if (definition.loseRewards.isNotEmpty()) {
            players.filter { it !in winningPlayers }.forEach { player ->
                TrainerRewards.grant(player, definition.loseRewards, firstWin = true)
            }
        }

        // After the trainer's own record and rewards, so a league's come last in the chat.
        players.forEach { player ->
            if (player in winningPlayers) {
                LeagueRuns.battleWon(player, battle.battleId)
            } else {
                LeagueRuns.battleLost(player, battle.battleId)
            }
        }
    }

    /**
     * Marks the trainer as beaten by every winning player, and hands out its rewards. A winner who
     * disconnected is not among [winners]: nothing is given nor recorded, so the trainer still
     * waits for them.
     *
     * With a `teamPool`, the team they faced is recorded too: it is what the battle phone shows,
     * and the trainer will have drawn another one by the time they look.
     */
    private fun recordVictory(
        npc: NPCEntity,
        trainerId: ResourceLocation,
        definition: TrainerDefinition,
        winners: Set<ServerPlayer>
    ) {
        val progress = TrainerProgress.of(winners.firstOrNull()?.server ?: return)
        val at = definition.progress.cooldownMillis?.let { System.currentTimeMillis() }
        val faced = if (TrainerAspects.DRAW.isIn(npc.appliedAspects)) TrainerTeams.heldBy(npc, definition) else null
        winners.forEach { player ->
            val firstWin = progress.recordVictory(trainerId, player.uuid, at)
            faced?.let { progress.recordTeam(trainerId, player.uuid, it) }
            // After the record, never before: a `count` condition scores itself on it.
            TrainerDefeatedTrigger.trigger(player, trainerId)

            // Which rewards that covers is each reward's own business now - see
            // TrainerReward.firstWinOnly - so the whole list goes through either way.
            TrainerRewards.grant(player, definition.rewards, firstWin)
        }
    }

    /**
     * Ends the battles an entity was taking part in, when that entity is one of our trainers -
     * through `stop()`, as Cobblemon's own `/stopbattle` does. Dying and being removed both land
     * here for one trainer; the second finds the battle already closed.
     */
    private fun endBattlesOf(entity: Entity) {
        if (entity !is NPCEntity) return
        if (TrainerRegistry.findByAspects(entity.aspects) == null) return

        entity.battleIds.toList().forEach { battleId ->
            val battle = BattleRegistry.getBattle(battleId) ?: return@forEach
            if (!battle.ended) battle.stopWith("chat.trainer_gone")
        }
    }

    /** The NPC entity fighting in a battle, whether or not it is one of our trainers. */
    private fun resolveNpc(battle: PokemonBattle): NPCEntity? =
        battle.actors.filterIsInstance<NPCBattleActor>().firstOrNull()?.npc
}