package matheo1712.cobbletrainers.battle

import com.cobblemon.mod.common.api.npc.configuration.NPCInteractConfiguration
import com.cobblemon.mod.common.battles.BattleBuilder
import com.cobblemon.mod.common.battles.BattleFormat
import com.cobblemon.mod.common.battles.SuccessfulBattleStart
import com.cobblemon.mod.common.entity.npc.NPCEntity
import com.cobblemon.mod.common.util.isInBattle
import com.cobblemon.mod.common.util.party
import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.dialogue.TrainerDialogue
import matheo1712.cobbletrainers.league.LeagueDialogue
import matheo1712.cobbletrainers.league.LeagueRuns
import matheo1712.cobbletrainers.life.TrainerHealing
import matheo1712.cobbletrainers.trainers.TrainerAspects
import matheo1712.cobbletrainers.trainers.TrainerCooldown
import matheo1712.cobbletrainers.trainers.TrainerDefinition
import matheo1712.cobbletrainers.trainers.TrainerRegistry
import matheo1712.cobbletrainers.trainers.TrainerSpawner
import matheo1712.cobbletrainers.trainers.TrainerLock
import matheo1712.cobbletrainers.trainers.TrainerProgress
import net.minecraft.ChatFormatting
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer

/**
 * NPC interaction that opens a trainer's dialogue on right-click, and the rules deciding
 * whether the battle behind it happens at all.
 *
 * Cobblemon already provides `q.npc.start_battle(...)` in MoLang, but that function swallows
 * errors: if the player has no Pokémon, is already battling, or the trainer has no team,
 * nothing happens and nothing is shown. Going through Kotlin lets us forward Cobblemon's own
 * error messages to the player, already localised by Cobblemon's language files.
 *
 * A single instance is shared by every trainer, so the battle format is read from the trainer
 * definition at interaction time rather than baked into the configuration.
 *
 * The right-click no longer opens the battle itself: it opens the box
 * [matheo1712.cobbletrainers.dialogue.TrainerDialogue] builds, and [startBattle] is what the
 * player choosing to fight comes back to. Both halves stay here, because both are about the
 * same question - the box only ever shows what [refusal] already decided.
 */
class TrainerBattleInteraction : NPCInteractConfiguration {

    override val type: String = TYPE

    override fun interact(npc: NPCEntity, player: ServerPlayer): Boolean {
        // A league's host wears this interaction too, without being a trainer: it has no
        // battle of its own, only a tournament to offer.
        if (TrainerAspects.LEAGUE_HOST.read(npc.aspects) != null) {
            LeagueDialogue.greet(npc, player)
            return true
        }
        // A trainer a tournament spawned is started by its run, never by a click: not by the
        // player it came for, whose battle is already on its way, and not by a passer-by.
        if (LeagueRuns.isOpponent(npc)) return true

        val trainerId = TrainerRegistry.idFromAspects(npc.aspects)
        val definition = trainerId?.let { TrainerRegistry.get(it) }

        // An NPC wearing this interaction without a definition behind it has nothing to say,
        // and no rules of ours to answer to: a pack that removed it mid-session, or a class
        // borrowed by another mod. Cobblemon's own errors are all that is left to show.
        //
        // A player already in a battle gets the same treatment for the opposite reason: the
        // battle interface is on their screen, so a dialogue box over it would say nothing that
        // Cobblemon's refusal does not say better.
        if (trainerId == null || definition == null || player.isInBattle()) {
            startBattle(npc, player, definition)
            return true
        }

        // Off at the healing machine: they say so, and the challenge waits until they are back.
        if (TrainerHealing.isAway(npc)) {
            TrainerDialogue.away(npc, player, definition)
            return true
        }

        TrainerDialogue.greet(npc, player, trainerId, definition)
        return true
    }

    // Nothing to sync: the interaction has no parameters.
    override fun encode(buffer: RegistryFriendlyByteBuf) = Unit
    override fun decode(buffer: RegistryFriendlyByteBuf) = Unit
    override fun writeToNBT(compoundTag: CompoundTag) = Unit
    override fun readFromNBT(compoundTag: CompoundTag) = Unit

    override fun isDifferentTo(other: NPCInteractConfiguration): Boolean = other !is TrainerBattleInteraction

    companion object {
        /** Value of the `type` field in the NPC class JSON. */
        const val TYPE = "cobblemon-trainers:battle"

        /**
         * Call this on mod initialization: the type must be known before datapacks are read,
         * otherwise deserializing the NPC class fails.
         */
        fun register() {
            NPCInteractConfiguration.register(
                type = TYPE,
                displayName = CobblemonTrainers.lang("npc.interaction.battle"),
                clazz = TrainerBattleInteraction::class.java
            )
        }

        /**
         * What this trainer would turn the player down with, line by line, or an empty list
         * when they will fight.
         *
         * Asked before anything starts rather than anywhere nearer the battle, so that a
         * refusal costs nothing: no healed party, no music, no battle to close again. The
         * dialogue box shows these lines in place of the greeting - see
         * [matheo1712.cobbletrainers.dialogue.TrainerDialogue.greet].
         */
        fun refusal(
            player: ServerPlayer,
            trainerId: ResourceLocation,
            definition: TrainerDefinition
        ): List<Component> {
            // Still standing where they were when an admin disabled them.
            if (TrainerRegistry.isDisabled(trainerId)) {
                return listOf(CobblemonTrainers.lang("chat.trainer_disabled", Component.translatable(definition.name)))
            }

            if (!definition.progress.allowsRematch &&
                TrainerProgress.of(player.server).hasDefeated(trainerId, player.uuid)
            ) {
                return listOf(
                    definition.messages.alreadyDefeatedLine()
                        ?: CobblemonTrainers.lang("chat.already_defeated", Component.translatable(definition.name))
                )
            }

            TrainerCooldown.remaining(player, trainerId, definition)?.let {
                return TrainerCooldown.refusalLines(definition, it)
            }

            val missing = TrainerLock.unmet(player, trainerId, definition)
            if (missing.isNotEmpty()) return TrainerLock.refusalLines(definition, missing)

            val healed = definition.teamRules()?.healsBefore == true
            partyRefusal(player, TrainerBattleFormats.of(definition.battle.format), healed)?.let { return listOf(it) }

            return emptyList()
        }

        /**
         * What the player's party alone is turned down with, or null when it can open the
         * battle.
         *
         * Cobblemon 1.8 asks the same question inside `pvn`, which now refuses a side whose
         * Pokémon still standing number fewer than the format's slots - so this is no longer the
         * only thing between a wiped party and a locked battle. It is still worth asking here,
         * and earlier: asked before anything starts, a refusal costs nothing - no healed party,
         * no music, no battle to close again - and the dialogue box shows it in place of the
         * greeting rather than dropping a chat error on a player who has just said yes.
         *
         * Two rules, and the same count answers both. Counting rather than inspecting the
         * opening slots is deliberate: sorting is what Cobblemon changed in 1.8, counting is
         * what it decides on, and a count cannot drift when the order moves again.
         *
         * The wiped party is the first, and it has no exception - not even a level-adjusting
         * format, which heals the copies it battles with and would hand a wiped player a full
         * team for free. That divergence from Cobblemon is the point, and it has been written
         * and removed once already.
         *
         * Too few standing for a doubles or triples line-up is the second, and there our rule
         * and Cobblemon's agree exactly. The empty party, and any party shorter than the slots
         * it has to fill, is left to Cobblemon: it refuses those too and names the count.
         *
         * Neither is asked of a party about to be [healed] by `requires.team.heal`: there the pack
         * chose to hand out that full team, and a wiped player is who it is for.
         */
        private fun partyRefusal(player: ServerPlayer, format: BattleFormat, healed: Boolean): MutableComponent? {
            val party = player.party()
            if (!party.any()) return CobblemonTrainers.lang("chat.no_pokemon")
            if (healed) return null

            val standing = party.count { !it.isFainted() }
            if (standing == 0) return CobblemonTrainers.lang("chat.no_healthy_pokemon")

            val slots = format.battleType.slotsPerActor
            // A level-adjusting format heals what it battles with before Cobblemon counts it, so
            // nothing is fainted by the time either of us asks.
            if (slots < 2 || format.adjustLevel > 0) return null

            if (standing >= slots || party.count() < slots) return null

            return CobblemonTrainers.lang("chat.fainted_in_lead", slots)
        }

        /**
         * What a player is told when this trainer is already taken, or null when they are free:
         * in a battle that is still open, or held back by another player's versus screen.
         *
         * Cobblemon does not ask. `pvn` refuses a *player* who is already battling, never an NPC,
         * and `getPartyForChallenge` hands every challenger the same `npc.party` - so a second
         * battle would be fought with the very Pokémon the first one is using, and break it.
         *
         * Kept apart from [refusal], which is about what the player lacks: this one is about the
         * trainer, passes on its own, and has to be asked again in [startBattle], two players
         * being able to read the same greeting at once.
         */
        fun busyRefusal(npc: NPCEntity, player: ServerPlayer, definition: TrainerDefinition?): MutableComponent? {
            val taken = TrainerBattleState.inLiveBattle(npc.battleIds) ||
                TrainerBattleIntro.isHeldForAnother(npc, player)
            if (!taken) return null

            return CobblemonTrainers.lang(
                "chat.trainer_busy",
                definition?.let { Component.translatable(it.name) } ?: npc.name
            )
        }

        /**
         * Whether the trainer is no longer there to be fought: dead, removed from the world, or
         * farther from the player than a battle is allowed to stretch.
         *
         * A dialogue box outlives the trainer it was opened on, and `pvn` does not look: it would
         * open a battle against an entity that has left the world.
         */
        fun isGone(npc: NPCEntity, player: ServerPlayer): Boolean =
            !npc.isAlive || !TrainerBattleRange.inReach(player, npc)

        /**
         * Starts the battle, once the player has said yes in the dialogue box.
         *
         * What is asked here holds for every path in: the trainer still being there ([isGone])
         * and free ([busyRefusal]), and the player's party ([partyRefusal]). The rest of [refusal]
         * is not, because a league goes through this door too and answers to no requirement of the
         * trainer's: the box asks it again itself, in
         * [matheo1712.cobbletrainers.dialogue.TrainerDialogue]. Everything else that can still go
         * wrong, a trainer with no team for one, is Cobblemon's own answer to give.
         *
         * A trainer who declares one shows their versus screen first, and the battle opens on
         * its way out - which is why [openBattle] is a step of its own. Nothing is asked again
         * on the other side of that wait: the player spends it in a screen, so nothing of
         * theirs can change, and what can - the trainer leaving, the player with it - is what
         * [TrainerBattleIntro] watches for.
         */
        fun startBattle(npc: NPCEntity, player: ServerPlayer, definition: TrainerDefinition?) {
            val gone = if (isGone(npc, player)) CobblemonTrainers.lang("chat.intro.trainer_gone") else null
            val refusal = gone
                ?: busyRefusal(npc, player, definition)
                ?: partyRefusal(player, TrainerBattleFormats.of(definition?.battle?.format), healsBefore(npc, definition))
            refusal?.let { refused ->
                player.sendSystemMessage(refused.withStyle(ChatFormatting.GRAY))
                return
            }

            val trainerId = TrainerRegistry.idFromAspects(npc.aspects)
            // Not for a player already battling, whom Cobblemon is about to turn down, nor under
            // the versus screen this very player is watching: it shows the team already drawn.
            if (definition != null && trainerId != null &&
                !player.isInBattle() && !TrainerBattleIntro.isPendingFor(npc)
            ) {
                TrainerSpawner.redraw(npc, definition, trainerId, TrainerLevelScaling.battleLevel(player, definition))
            }
            if (definition != null && trainerId != null &&
                TrainerBattleIntro.begin(npc, player, trainerId, definition)
            ) {
                return
            }

            openBattle(npc, player, definition)
        }

        /**
         * The battle itself, with nothing left to decide. Also what an intro ends on.
         *
         * An intro and a league both end here from the server tick, and opening a battle runs what
         * every other mod does when one starts: whatever that throws stops here. See [ForeignCode].
         *
         * @return false when no battle was opened, the player already told why.
         */
        fun openBattle(npc: NPCEntity, player: ServerPlayer, definition: TrainerDefinition?): Boolean {
            val opened = ForeignCode.guard("open the battle of ${player.gameProfile.name}") {
                requestBattle(npc, player, definition)
            }
            if (opened != null) return opened
            // Thrown by something that ran once the battle was already open: it goes on.
            if (player.isInBattle()) return true

            player.sendSystemMessage(CobblemonTrainers.lang("chat.battle_failed").withStyle(ChatFormatting.GRAY))
            return false
        }

        /**
         * Whether the player's party is healed on the way in. Not in a league, which answers to no
         * `requires` and runs its battles back to back on the same party.
         */
        private fun healsBefore(npc: NPCEntity, definition: TrainerDefinition?): Boolean =
            definition?.teamRules()?.healsBefore == true && !LeagueRuns.isOpponent(npc)

        /** Asks Cobblemon for the battle, and passes its refusal on to the player. */
        private fun requestBattle(npc: NPCEntity, player: ServerPlayer, definition: TrainerDefinition?): Boolean {
            val format = TrainerBattleFormats.of(definition?.battle?.format)

            // Asked here, at the last moment, so the level follows the party the player battles
            // with - not the one they had when the dialogue or the intro opened. The level tier of
            // `teams` is picked first, on that same level: the team is rebuilt only when it moves.
            if (definition != null) {
                val trainerId = TrainerRegistry.idFromAspects(npc.aspects)
                // A trainer already fighting someone else keeps the party that battle runs on.
                if (trainerId != null && !TrainerBattleState.inLiveBattle(npc.battleIds)) {
                    val level = TrainerLevelScaling.battleLevel(player, definition)
                    TrainerSpawner.ensureTeam(npc, definition, trainerId, level)
                    // A `healParty` trainer challenged before reaching the machine still fights
                    // at full strength. See TrainerHealing.
                    TrainerHealing.beforeBattle(npc, definition)
                }
                TrainerLevelScaling.apply(npc, player, definition)
            }

            // Only for a battle that can open: `pvn` turns the others down, and a refusal must
            // not be a free heal. Before the lead is picked, which skips the fainted.
            val party = player.party()
            if (healsBefore(npc, definition) && !player.isInBattle() && npc.party?.any() == true &&
                party.count() >= format.battleType.slotsPerActor && TrainerHealing.isHurt(party)
            ) {
                party.heal()
            }

            val result = BattleBuilder.pvn(
                player = player,
                npcEntity = npc,
                battleFormat = format,
                // Whoever the player has selected opens the battle: Cobblemon sorts the fainted
                // out of the way but has no idea which Pokémon the player meant. See TrainerLead.
                leadingPokemon = TrainerLead.leadFor(player, format),
                // A level-adjusting format must battle on copies. See TrainerBattleFormats.
                cloneParties = format.adjustLevel > 0
            )
            result.ifErrored { errors -> errors.sendTo(player) }
            return result is SuccessfulBattleStart
        }
    }
}
