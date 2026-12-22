package matheo1712.cobbletrainers.battle.ai

import com.cobblemon.mod.common.battles.ActiveBattlePokemon
import com.cobblemon.mod.common.battles.MoveActionResponse
import com.cobblemon.mod.common.battles.ShowdownActionResponse
import com.cobblemon.mod.common.battles.SwitchActionResponse
import com.cobblemon.mod.common.battles.ai.strongBattleAI.AIUtility
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon
import com.cobblemon.mod.common.pokemon.Pokemon
import java.util.UUID
import kotlin.math.roundToInt

/**
 * The rules of the correction layer: what [TrainerBattleAI] refuses of Cobblemon's choice, and
 * what it plays instead.
 *
 * Every rule reads the turn as a [Situation] and the turns before it from [memory]. None of them
 * knows how a request is answered, cached or sent - that is [TrainerBattleAI]'s half - so a rule
 * only ever returns the response it would rather give, or null to leave Cobblemon's alone.
 *
 * [level] gates the corrections, see [CorrectionLevel]. [difficulty] is kept beside it for the two
 * rules that were asked for at 4 rather than with a whole level: [leadHazard] and [putUpScreen].
 */
internal class BattleCorrections(
    private val level: CorrectionLevel,
    private val difficulty: Int,
    private val memory: BattleMemory
) {

    fun correct(choice: ShowdownActionResponse, s: Situation, forceSwitch: Boolean): ShowdownActionResponse {
        if (!forceSwitch && !memory.openingPlayed) {
            memory.openingPlayed = true
            leadHazard(s)?.let { return it }
        }

        val result = when (choice) {
            is MoveActionResponse -> correctMove(choice, s)
            is SwitchActionResponse -> correctSwitch(choice, s, forceSwitch)
            else -> choice
        }
        memory.remember(result, s)
        return result
    }

    /**
     * Lays an entry hazard on the very first turn, if the lead carries one.
     *
     * This is the one rule that *adds* a decision instead of refusing one: Cobblemon does know
     * about hazards, but nothing makes it open with them, so a lead holding Stealth Rock will
     * often just attack and never get another quiet turn. Setting them turn one is what a
     * prepared trainer does, and it changes the whole battle rather than one exchange.
     *
     * It turns on at difficulty 4 rather than with a whole [CorrectionLevel], because that is
     * where it was asked for: a level 3 trainer plays honestly, a level 4 one has a game plan.
     *
     * No check that the hazard is already down is needed - on turn one nothing has moved yet -
     * and [BattleMemory.openingPlayed] is what keeps two leads in a double battle from laying the
     * same one twice.
     */
    private fun leadHazard(s: Situation): ShowdownActionResponse? {
        if (difficulty < LEAD_HAZARD_DIFFICULTY) return null

        val hazard = hazardPriority
            .firstNotNullOfOrNull { id -> s.moves.firstOrNull { it.move.id == id } }
            ?: return null

        return use(hazard, s, "opening the battle with a hazard")
    }

    /**
     * Refuses a screen that cannot do anything: one already standing, one Aurora Veil covers
     * already, or an Aurora Veil with no snow to hold it up.
     *
     * Cobblemon files screens under `setupMoves` and plays them on a coin flip, without ever
     * asking whether one is up - so a trainer that knows Reflect keeps re-laying it, and Showdown
     * answers "But it failed!" while the player attacks for free. That is the same shape of
     * mistake as a Ground move at a Flying type, so it is refused from difficulty 3 like the
     * other impossible ones, and unlike [putUpScreen] which *adds* a screen and waits for 4.
     *
     * The replacement is the best attack rather than [Situation.best]: the best move overall
     * could easily be another screen, which would fail in exactly the same way.
     */
    private fun redundantScreen(chosen: ScoredMove, s: Situation): ShowdownActionResponse? {
        val id = chosen.move.id
        if (id !in BattleScreens.ALL) return null

        val standing = standingScreens(s)
        val reason = when {
            id in standing -> "$id is already up"
            BattleScreens.AURORA_VEIL in standing -> "Aurora Veil already covers both sides"
            id == BattleScreens.AURORA_VEIL && !BattleScreens.veilWeather(s.battle) ->
                "Aurora Veil needs snow on the field"
            else -> return null
        }

        val replacement = s.bestAttack
            ?: s.moves.filterNot { it.useless || it.move.id in BattleScreens.ALL }.maxByOrNull { it.damage }
            ?: return null

        return use(replacement, s, reason)
    }

    /**
     * Puts up Reflect, Light Screen or Aurora Veil when the Pokémon carries a Light Clay.
     *
     * The second rule that *adds* a decision rather than refusing one, and it is the item that
     * earns it the right to: a Light Clay does nothing at all unless a screen goes up, so a pack
     * that handed one over has already decided this. Cobblemon plays screens as a plain
     * `setupMoves` entry, on a coin flip and with no idea whether one is already standing, so a
     * trainer built around them mostly never gets round to it.
     *
     * Aurora Veil is preferred when the weather allows it - it is both other screens in one turn
     * - and otherwise the choice answers where the damage is coming from, see
     * [BattleScreens.bestAgainst]. A screen already standing is never laid twice: side conditions
     * do not stack, so that turn would be given away.
     *
     * Four situations hand the turn back, because a curtain is worth nothing in any of them: a
     * knockout is available, the Pokémon is being knocked out this turn, Cobblemon wanted to
     * heal (which [correctHeal] judges better than this can), or it was already playing a screen
     * of its own.
     *
     * Difficulty 4 rather than a whole [CorrectionLevel], the same bar as [leadHazard] and for
     * the same reason: this is what a trainer with a game plan does.
     */
    private fun putUpScreen(chosen: ScoredMove, s: Situation): ShowdownActionResponse? {
        if (difficulty < SCREEN_DIFFICULTY) return null
        if (chosen.move.id in BattleScreens.ALL || chosen.recovery) return null
        if (s.facingLethal || s.moves.any { it.kills }) return null
        if (!BattleScreens.holdsLightClay(s.selfBattle)) return null

        val known = s.moves.filter { it.move.id in BattleScreens.ALL }
        if (known.isEmpty()) return null

        val standing = standingScreens(s)
        // Aurora Veil is Reflect and Light Screen at once: once it is up there is nothing left
        // for the other two to add, and the turn is better spent attacking.
        if (BattleScreens.AURORA_VEIL in standing) return null

        val veil = known.firstOrNull { it.move.id == BattleScreens.AURORA_VEIL }
        if (veil != null && BattleScreens.veilWeather(s.battle)) {
            return use(veil, s, "Light Clay in hand and snow on the field, Aurora Veil covers both")
        }

        val preferred = BattleScreens.bestAgainst(s.selfBattle, s.opponents)
        val screen = known.firstOrNull { it.move.id == preferred && it.move.id !in standing }
            ?: known.firstOrNull { it.move.id != BattleScreens.AURORA_VEIL && it.move.id !in standing }
            ?: return null

        return use(screen, s, "Light Clay in hand, ${screen.move.id} holds for eight turns")
    }

    /**
     * The screens that count as up right now: the ones Cobblemon has on the side, plus the ones
     * this trainer played recently enough for a Light Clay to still be holding them.
     *
     * Whichever source says "up" wins, exactly as in [BattleGuards.guardIntact]. The memory is
     * what keeps the rule from looping: a screen that went up without the side context following
     * would otherwise be laid again every turn for the rest of the battle. It is deliberately not
     * cleared when a screen is dispelled - Brick Break and Defog do happen, and a screen re-laid
     * eight turns later is a far smaller mistake than one laid every turn.
     */
    private fun standingScreens(s: Situation): Set<String> {
        val remembered = memory.screensPlayed
            .filterValues { s.battle.turn - it < SCREEN_TURNS }
            .keys
        return BattleScreens.standing(s.active) + remembered
    }

    private fun correctMove(choice: MoveActionResponse, s: Situation): ShowdownActionResponse {
        // An unknown id means a gimmick move or something we cannot judge: leave it alone.
        val chosen = s.moves.firstOrNull { it.move.id == choice.moveName } ?: return choice
        // The foe it is aimed at, and what it is worth there. In a double battle [chosen] speaks
        // for whichever foe suits the move best, which need not be the one about to take it.
        val foe = s.active.foeAt(choice.targetPnx)?.uuid
        val aimed = chosen.against(foe)

        if (chosen.move.id in ENTRY_ONLY_MOVES && !s.freshActive) {
            s.bestAttack
                ?.let { return use(it, s, "${chosen.move.id} only works on the first turn after entering") }
        }
        if (s.freshActive) entryMove(chosen, aimed, s)?.let { entry ->
            // Cobblemon picked it itself, on the turn it works: the rules below would read it as a
            // weak attack with no stated purpose and trade it away.
            if (entry === chosen && !aimed.useless) return choice
            return use(entry, s, "using ${entry.move.id} on the first turn after entering")
        }

        redundantScreen(chosen, s)?.let { return it }
        putUpScreen(chosen, s)?.let { return it }

        if (level == CorrectionLevel.FULL) {
            tactics(chosen, aimed, foe, s)?.let { return it }
            if (chosen.recovery) return choice
        }

        if (chosen.useless) {
            s.best?.let { return use(it, s, "'${choice.moveName}' does nothing to that target") }
            // Nothing in the move set can achieve anything. Leaving is the right call, and it is
            // the one case where a switch needs no matchup gain to justify itself.
            switchAway(s)?.let { return it }
            val fallback = s.moves.maxByOrNull { it.damage } ?: return choice
            return use(fallback, s, "no move does anything and nobody better to send")
        }

        // Breaking a guard with the cheapest move is a purpose, and so is a knockout the stronger
        // move would lose.
        val breaksGuard = aimed.guarded && !aimed.useless
        if (level == CorrectionLevel.FULL && !chosen.purposeful && !breaksGuard) {
            val best = s.best
            if (best != null && best.damage > aimed.damage && !losesKnockout(aimed, best, s)) {
                val reason =
                    if (best === chosen) "it hits the other target harder"
                    else "'${choice.moveName}' is a weaker attack with no stated purpose"
                return use(best, s, reason)
            }
        }

        // Fine against one foe, and aimed at the other: the move is right, the target is not.
        if (aimed.useless) return use(chosen, s, "'${choice.moveName}' does nothing to that target")

        return choice
    }

    /**
     * The Fake Out or First Impression to play on the turn its user came in, or null when that
     * turn is worth more than a small hit: it does nothing to anyone, as Fake Out into a Ghost
     * type, or a knockout is already in hand.
     */
    private fun entryMove(chosen: ScoredMove, aimed: ScoredMove, s: Situation): ScoredMove? {
        val entry = chosen.takeIf { it.move.id in ENTRY_ONLY_MOVES }
            ?: s.moves.filter { it.move.id in ENTRY_ONLY_MOVES && !it.useless }.maxByOrNull { it.damage }
        if (entry == null || entry.useless) return null
        if (entry.kills) return entry

        val knockout = aimed.kills || (level == CorrectionLevel.FULL && winningBlow(s) != null)
        return entry.takeUnless { knockout }
    }

    /** The strongest move that knocks a foe out before anyone answers. */
    private fun winningBlow(s: Situation): ScoredMove? =
        s.moves.filter { it.kills && movesFirst(it, s) }.maxByOrNull { it.damage }

    /** Whether playing [best] over [aimed] gives up a knockout, or one that lands first. */
    private fun losesKnockout(aimed: ScoredMove, best: ScoredMove, s: Situation): Boolean =
        aimed.kills && (!best.kills || (movesFirst(aimed, s) && !movesFirst(best, s)))

    /**
     * The reading a trainer only does at full difficulty: what the opponent survives, what it
     * hits back with, and who moves first.
     *
     * These are the rules that make a champion feel prepared rather than merely correct, which
     * is why they stop at [CorrectionLevel.FULL] - a route trainer that never misjudges a
     * knockout and never wastes a turn is not a route trainer.
     *
     * [aimed] is [chosen] read against [foe], the one it is aimed at. Returns null to leave
     * Cobblemon's choice alone.
     */
    private fun tactics(chosen: ScoredMove, aimed: ScoredMove, foe: UUID?, s: Situation): ShowdownActionResponse? {
        if (chosen.recovery) return correctHeal(chosen, s)

        // Protect twice running is a one-in-three bet in mainline, and the opponent gets a free
        // turn when it fails. Cobblemon plays them on a flat random chance and never looks back.
        if (chosen.protect && memory.lastWasProtect) {
            return s.bestAttack?.let { use(it, s, "protecting twice running rarely holds") }
        }

        // A knockout that lands first ends the exchange, and nothing else this turn is worth that.
        // Asked before the guard: in a double battle it can be the unguarded foe that goes down.
        if (!aimed.kills) {
            winningBlow(s)?.let { return use(it, s, "it knocks out before they answer") }
        }

        // A Disguise or an Ice Face swallows the next hit whole, whatever it was. Breaking it with
        // the cheapest move keeps the real one for the turn after - the rule further down would
        // otherwise feed it the strongest.
        if (aimed.guarded) {
            s.cheapestAttack(foe)
                ?.takeIf { it.move.id != chosen.move.id }
                ?.let { return use(it, s, "a guard eats this hit, breaking it cheaply instead", foe) }
        }

        // About to be knocked out, and answering second: this move never resolves. Only something
        // with priority still lands, and a Pokemon on its last turn should spend it on the biggest
        // hit that will actually happen - a Shadow Sneak under a Swords Dance rather than a Play
        // Rough that arrives after the knockout.
        if (s.facingLethal && !movesFirst(chosen, s)) {
            val resolves = s.moves
                .filter { it.damaging && !it.useless && movesFirst(it, s) }
                .maxByOrNull { it.damage }

            if (resolves != null && resolves.move.id != chosen.move.id) {
                return use(resolves, s, "last turn, only a priority move still lands")
            }

            // Nothing resolves at all. The estimate could still be wrong - a miss, a low roll - so
            // swinging beats setting up for a turn that probably will not come.
            if (!chosen.damaging) {
                return s.bestAttack?.let { use(it, s, "no turn left to spend on setting up") }
            }
        }

        return null
    }

    private fun movesFirst(move: ScoredMove, s: Situation): Boolean =
        BattleSpeed.movesFirst(s.selfBattle, move.priority, s.opponents)

    /**
     * Judges a self-recovery move Cobblemon wants to play.
     *
     * Its rule is `currentHpPercent < 0.5`, and nothing else: not what the opponent hits back
     * for, not whether the move would overflow, not whether a KO was in hand. Three questions
     * are asked here instead, and any of them can send the trainer back to attacking. None of
     * them can make it heal when Cobblemon did not offer to - a wrapper only refuses.
     *
     * Returns null to let the heal through.
     */
    private fun correctHeal(chosen: ScoredMove, s: Situation): ShowdownActionResponse? {
        s.moves.filter { it.kills }.maxByOrNull { it.damage }?.let {
            return use(it, s, "no time to heal, ${it.move.id} is lethal this turn")
        }

        val healed = healAmount(chosen.move.id, s.selfBattle)
        val missing = (s.selfBattle.maxHealth - s.selfBattle.health).toDouble()
        val incoming = BattleDamage.worstIncoming(s.selfBattle, s.opponents)

        // Healing has to buy a turn. When the opponent hits back for at least as much, the
        // trainer ends the turn exactly where it started, one move of PP down.
        if (incoming >= healed) {
            return s.bestAttack?.let {
                use(it, s, "healing gains nothing: takes ${round(incoming)} back, restores ${round(healed)}")
            }
        }

        // The flat 50% ignores what the move actually restores, so most of it can spill over.
        if (missing < healed * MIN_HEAL_USED) {
            return s.bestAttack?.let {
                use(it, s, "healing would overflow: ${round(missing)} missing, restores ${round(healed)}")
            }
        }

        return null
    }

    /**
     * What a recovery move gives back.
     *
     * Half of maximum health covers Recover, Roost, Soft-Boiled, Slack Off, Milk Drink and Shore
     * Up; Rest fills the bar. Moonlight and its weather-dependent siblings are counted at the
     * same half, which under sun is an underestimate and in rain an overestimate - the answer it
     * feeds is "is this turn worth spending", and that survives being a little wrong.
     */
    private fun healAmount(moveId: String, self: BattlePokemon): Double =
        if (moveId == REST) (self.maxHealth - self.health).toDouble() else self.maxHealth * DEFAULT_HEAL_FRACTION

    /**
     * Refuses a switch that buys nothing.
     *
     * The gain test is about types, but only one of Cobblemon's four reasons to switch is:
     * `shouldSwitchOut` also fires under 30% health, at accuracy -3 or worse, and on Truant or
     * Slow Start. Measuring those on a type scale is what stopped the trainer switching at all,
     * so [nonTypeReason] hands them straight back to Cobblemon. What is left - the genuinely
     * type-driven switch - has to gain [MATCHUP_GAIN_REQUIRED], which is the anti-loop rule:
     * fleeing towards someone just as badly off is no longer an option.
     *
     * A refused switch hands back the `willBeSwitchedIn` mark Cobblemon set on its replacement,
     * so that the other slot of the same request may still call that Pokémon in. Safe to do
     * early: anything that falls back to Cobblemon's own choice is marked again on the way out,
     * see [TrainerBattleAI].
     */
    private fun correctSwitch(
        choice: SwitchActionResponse,
        s: Situation,
        forceSwitch: Boolean
    ): ShowdownActionResponse {
        // A forced switch follows a faint: there is no alternative to second-guess.
        if (forceSwitch) return choice
        // Nothing to attack with anyway, so any exit beats staying.
        if (s.moves.all { it.useless }) return choice

        nonTypeReason(s)?.let {
            report(s, "switch kept, $it")
            return choice
        }

        val incoming = s.active.actor.pokemonList
            .firstOrNull { it.uuid == choice.newPokemonId }
            ?.effectedPokemon
            ?: return choice

        val gain = matchup(incoming, s.opponentPokemon) - matchup(s.self, s.opponentPokemon)
        if (gain >= MATCHUP_GAIN_REQUIRED) return choice

        val best = s.best ?: return choice
        s.active.markSwitchIn(choice.newPokemonId, promised = false)
        return use(best, s, "switching in ${incoming.species.name} gains only ${round(gain)}")
    }

    /**
     * Cobblemon's reasons to switch that have nothing to do with types, and that the gain test
     * would therefore always score at zero. A trainer at 20% health is not looking for a better
     * matchup, it is trying to keep a Pokémon alive.
     */
    private fun nonTypeReason(s: Situation): String? {
        if (s.hpFraction < HP_RETREAT) return "health down to ${(s.hpFraction * 100).roundToInt()}%"

        val crushed = s.selfBattle.statChanges.entries.firstOrNull { it.value <= STAT_FLOOR }
        if (crushed != null) return "${crushed.key} down to ${crushed.value}"

        // Everything resisted. Not the same as the total impasse handled in correctMove: here the
        // moves do land, they just do not matter.
        val reach = s.moves.filter { it.damaging && !it.useless }
        if (reach.isNotEmpty() && reach.maxOf { it.multiplier } <= WALLED_MULTIPLIER) {
            return "walled, best effectiveness x${reach.maxOf { it.multiplier }}"
        }

        return null
    }

    /** The best benched Pokémon, when one would genuinely do better than what is out. */
    private fun switchAway(s: Situation): ShowdownActionResponse? {
        if (s.moveset.trapped) return null

        val current = matchup(s.self, s.opponentPokemon)
        val candidate = s.active.actor.pokemonList
            .filter { !it.gone && it.canBeSentOut() }
            .maxByOrNull { matchup(it.effectedPokemon, s.opponentPokemon) }
            ?: return null

        // Strictly better, so that an impasse cannot hand the loop back to us: a replacement
        // that is no better would be switched away from again on the next turn.
        if (matchup(candidate.effectedPokemon, s.opponentPokemon) <= current) return null

        report(s, "switches out, nothing in the move set can do anything")
        return SwitchActionResponse(candidate.uuid)
    }

    /**
     * How good [mon] is against [opponents]: what it can hit them with, less what they can hit
     * it with. Types only - it ranks candidates, it does not predict a battle.
     */
    private fun matchup(mon: Pokemon, opponents: List<Pokemon>): Double {
        val threat = opponents.maxOfOrNull { BattleTypeChart.offence(it, listOf(mon)) } ?: 0.0
        return BattleTypeChart.offence(mon, opponents) - threat
    }

    /**
     * Builds the response for [scored], aimed at [foe] when the rule is about that one, and
     * otherwise at whoever the move does the most to.
     *
     * Cobblemon's own AI draws its target at random. That is how a move judged on the foe it
     * knocks out could be sent into the one it cannot touch.
     */
    private fun use(scored: ScoredMove, s: Situation, reason: String, foe: UUID? = null): MoveActionResponse {
        val move = scored.move
        report(s, "plays ${move.id} instead - $reason")
        if (move.mustBeUsed()) return MoveActionResponse(move.id)

        val targets = move.getTargets(s.active)
        if (targets.isNullOrEmpty()) return MoveActionResponse(move.id)
        val foes = targets.filterNot { it.isAllied(s.active) }
        val byId = foes.filterIsInstance<ActiveBattlePokemon>()
            .mapNotNull { slot -> slot.battlePokemon?.let { it.uuid to slot } }
            .toMap()
        val target = byId[foe]
            ?: byId[scored.hits.bestTarget(byId.keys)]
            ?: foes.randomOrNull()
            ?: targets.random()
        return MoveActionResponse(move.id, target.getPNX())
    }

    private fun report(s: Situation, detail: String) = TrainerAiDebug.note(s.battle, s.self.species.name, detail)

    private fun round(value: Double): Int = value.roundToInt()

    private companion object {

        /**
         * How much better an incoming Pokémon has to be for a type-driven switch to go through,
         * on the scale of [matchup]. Half a step: enough to let a defensive pivot through - one
         * that resists without hitting harder - and still refuse an even trade, which is what
         * the loop was made of.
         */
        const val MATCHUP_GAIN_REQUIRED = 0.5

        /** Cobblemon's own `hpSwitchOutThreshold`: below this, retreating needs no other reason. */
        const val HP_RETREAT = 0.3

        /** Cobblemon's own `accuracySwitchThreshold`, read here as any stat that far down. */
        const val STAT_FLOOR = -3

        /** Everything resisted at this or below counts as being walled. */
        const val WALLED_MULTIPLIER = 0.5

        /** A heal has to put back at least this share of what it offers, or it overflows. */
        const val MIN_HEAL_USED = 0.6

        /** What a recovery move restores, as a share of maximum health. */
        const val DEFAULT_HEAL_FRACTION = 0.5

        const val REST = "rest"

        /** Difficulty from which a lead opens with its entry hazard. */
        const val LEAD_HAZARD_DIFFICULTY = 4

        /** Difficulty from which a Light Clay holder puts its screen up. See [putUpScreen]. */
        const val SCREEN_DIFFICULTY = 4

        /**
         * How long a screen is taken to hold, in turns. Eight is the Light Clay duration, and the
         * rule never fires without one - a screen believed up a turn too long only costs a turn
         * of halved damage, where believing it down costs the trainer its whole battle.
         */
        const val SCREEN_TURNS = 8

        /**
         * Entry hazards, best first. Stealth Rock hits everything that comes in and ignores
         * Flying and Levitate, so it is worth more than a layer of Spikes that half a team walks
         * over. Anything Cobblemon lists and this does not is appended, so a hazard added by a
         * later version is still laid - just last.
         */
        val hazardPriority: List<String> by lazy {
            val preferred = listOf("stealthrock", "spikes", "toxicspikes", "stickyweb")
            preferred + AIUtility.entryHazards.filterNot { it in preferred }
        }
    }
}
