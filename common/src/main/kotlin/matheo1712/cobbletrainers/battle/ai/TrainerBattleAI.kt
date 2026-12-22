package matheo1712.cobbletrainers.battle.ai

import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import com.cobblemon.mod.common.api.battles.model.ai.BattleAI
import com.cobblemon.mod.common.battles.ActiveBattlePokemon
import com.cobblemon.mod.common.battles.BattleSide
import com.cobblemon.mod.common.battles.MoveActionResponse
import com.cobblemon.mod.common.battles.ShowdownActionResponse
import com.cobblemon.mod.common.battles.ShowdownMoveset
import com.cobblemon.mod.common.battles.SwitchActionResponse
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon
import com.cobblemon.mod.common.net.messages.client.battle.BattleHealthChangePacket
import matheo1712.cobbletrainers.CobblemonTrainers.LOGGER
import java.util.UUID

/**
 * A correction layer over Cobblemon's `StrongBattleAI`, applied to the trainers of this mod.
 *
 * Every decision is still Cobblemon's; this only refuses the ones that cannot be right and says
 * what to do instead. What it covers, each observed in play at skill 5:
 *
 * 1. **Moves that cannot do anything.** `findAndUseMostDamagingMove` takes the `maxByOrNull` of
 *    its damage estimates with no floor, so when every option lands on zero the *first* entry
 *    wins - a Ground move at an immune target. And `choose` ends on a plain
 *    `availableMoves.randomOrNull()` whenever no branch decided, immunities included.
 * 2. **Immunities granted by an ability or an item**, which the damage estimate never consults.
 *    See [BattleTypeChart].
 * 3. **Switch loops.** `checkSwitchOutSkill` obeys `shouldSwitchOut` with probability
 *    `0, 0, 0, 0.2, 0.6, 1.0` for skill 0 to 5 - so at skill 5 it obeys *always*, and
 *    `shouldSwitchOut` has no memory of having just switched. A bad matchup therefore switches
 *    to another bad matchup, every turn, while the player attacks for free.
 * 4. **Healing on a flat rule.** Cobblemon plays the first self-recovery move it finds as soon
 *    as health is under half, without ever asking what the opponent hits back for, or whether
 *    a KO was available this turn.
 *
 * A trainer's `battle.difficulty` doses all of this, see [CorrectionLevel]. A wrapper cannot
 * make Cobblemon's AI know *less* - its tracker reads the real `Pokemon` objects and we have no
 * hold on that - so difficulty grades the quality of the decisions rather than the information
 * behind them. It also cannot make the AI act where Cobblemon proposed nothing: the layer can
 * refuse a heal, never add one.
 *
 * This class is the mechanics of answering a request, and only that: asking Cobblemon, keeping
 * the answer for the repeat of the same request, and marking the Pokémon a switch calls in. What
 * is refused and why lives in [BattleCorrections], read from a [Situation] and a [BattleMemory];
 * the battle gimmicks a trainer declares, which are not a correction at all, in
 * [BattleGimmickPlay].
 */
class TrainerBattleAI(
    private val delegate: BattleAI,
    difficulty: Int,
    gimmicks: List<String> = emptyList()
) : BattleAI {

    private val level = CorrectionLevel.of(difficulty)
    private val memory = BattleMemory()
    private val corrections = BattleCorrections(level, difficulty, memory)
    private val gimmickPlay = BattleGimmickPlay(gimmicks)

    /**
     * The decision already given for the request being answered, and what it was answering.
     *
     * Cobblemon asks an AI actor **more than once per turn**: `RequestInstruction` and
     * `TurnInstruction` each send a `BattleMakeChoicePacket`, and `AIBattleActor.sendUpdate`
     * turns every one of them into an `onChoiceRequested`. It overwrites its own answer each
     * time, so nothing showed - until this layer started keeping notes between turns and
     * printing them.
     *
     * Answering the repeat from memory is not only about the chat. The second pass would read a
     * [BattleMemory.struck] set the first pass had already filled, so an unbroken Disguise would
     * look broken and the trainer would spend its best move on it after all.
     */
    private val responses = mutableMapOf<DecisionKey, ShowdownActionResponse>()

    override fun onHealthChange(packet: BattleHealthChangePacket) = delegate.onHealthChange(packet)

    override fun choose(
        activePokemon: ActiveBattlePokemon,
        battle: PokemonBattle,
        aiSide: BattleSide,
        moveset: ShowdownMoveset?,
        forceSwitch: Boolean
    ): ShowdownActionResponse {
        val request = DecisionKey(battle.battleId, battle.turn, activePokemon.battlePokemon?.uuid, forceSwitch)
        val freshActive = memory.justEntered(battle.battleId, battle.turn, activePokemon)
        val opponents = activePokemon.livingOpponents()
        // Copied before deciding, which adds this move's own targets. See [BattleGimmickPlay].
        val struck = memory.struck.toSet()
        LOGGER.debug(
            "Trainer AI choice request: {}, health {}, active opponents {}",
            request, activePokemon.battlePokemon?.health, opponents.size
        )

        // Every answer leaves the same way: its gimmick attached, the Pokémon it calls in marked.
        fun answer(response: ShowdownActionResponse) = reserve(
            gimmickPlay.withGimmick(response, activePokemon, battle, moveset, request, forceSwitch, opponents, struck),
            activePokemon
        )

        // Only a corrected decision is worth remembering: Cobblemon's own is not judged twice.
        val cacheable = moveset?.takeIf { level != CorrectionLevel.NONE }
        if (cacheable != null) {
            responses[request]?.let { cached ->
                if (cached.isValid(activePokemon, cacheable, forceSwitch) &&
                    cached.isCompatibleWithBattleState(activePokemon, forceSwitch, opponents)
                ) {
                    return answer(cached)
                }
                LOGGER.debug("Trainer AI discarded stale cached response for {}: {}", request, cached)
                responses.remove(request)
            }
        }

        val decision = decide(activePokemon, battle, aiSide, moveset, forceSwitch, request, freshActive)
            .let { safeguard(it, activePokemon, battle, forceSwitch, opponents) }
        if (cacheable != null) responses[request] = decision
        return answer(decision)
    }

    /** The move or the switch, before any gimmick is attached to it. */
    private fun decide(
        activePokemon: ActiveBattlePokemon,
        battle: PokemonBattle,
        aiSide: BattleSide,
        moveset: ShowdownMoveset?,
        forceSwitch: Boolean,
        request: DecisionKey,
        freshActive: Boolean
    ): ShowdownActionResponse {
        // Outside the try on purpose: what Cobblemon throws is its own answer to the request, to
        // be treated as if this layer were not there.
        val choice = delegate.choose(activePokemon, battle, aiSide, moveset, forceSwitch)
        if (level == CorrectionLevel.NONE || moveset == null) return choice

        // A battle waits on this answer: anything thrown here would leave the player stuck in a
        // fight nobody can act in. Cobblemon's own choice is always a valid fallback.
        return try {
            val corrected = Situation.read(activePokemon, battle, moveset, freshActive, level, memory)
                ?.let { corrections.correct(choice, it, forceSwitch) }
                ?: choice
            if (corrected.isValid(activePokemon, moveset, forceSwitch)) {
                corrected
            } else {
                LOGGER.warn("Trainer AI produced an invalid response for {}; using Cobblemon's own", request)
                choice
            }
        } catch (exception: Exception) {
            LOGGER.error("Trainer AI correction failed, keeping Cobblemon's choice", exception)
            choice
        }
    }

    /**
     * The decision checked against the request it answers. A forced switch that is not a switch
     * is replaced by a legal one when the bench has one; an attack with nobody to aim at is only
     * logged.
     */
    private fun safeguard(
        decision: ShowdownActionResponse,
        activePokemon: ActiveBattlePokemon,
        battle: PokemonBattle,
        forceSwitch: Boolean,
        opponents: List<BattlePokemon>
    ): ShowdownActionResponse {
        if (forceSwitch && decision !is SwitchActionResponse) {
            val replacement = availableSwitch(activePokemon)
            if (replacement == null) {
                LOGGER.warn("Trainer AI got a forced switch with no valid replacement; keeping {}", decision)
                return decision
            }
            LOGGER.warn("Trainer AI got a forced switch but Cobblemon chose {}; switching to {}", decision, replacement)
            return replacement
        }
        if (!forceSwitch && decision is MoveActionResponse && opponents.isEmpty()) {
            LOGGER.warn(
                "Trainer AI produced an attack with no active opponent in battle {}, turn {}; keeping {}",
                battle.battleId, battle.turn, decision
            )
        }
        return decision
    }

    /**
     * A benched Pokémon that can legally come in.
     *
     * `canBeSentOut` is Cobblemon's own predicate, and the only thing that reads
     * `willBeSwitchedIn` - the mark saying a replacement has already been promised to another
     * slot of this very request. It also answers the revival case, where the one that can come
     * in is the fainted one. See [reserve].
     */
    private fun availableSwitch(activePokemon: ActiveBattlePokemon): SwitchActionResponse? =
        activePokemon.actor.pokemonList
            .firstOrNull { !it.gone && it.canBeSentOut() }
            ?.let { SwitchActionResponse(it.uuid) }

    /**
     * Marks the Pokémon a switch names as promised, the way Cobblemon marks its own.
     *
     * `AIBattleActor.onChoiceRequested` asks for one decision per active slot and only clears
     * every `willBeSwitchedIn` once the whole request has been answered. That mark is therefore
     * what keeps the second slot of a double battle from calling in the Pokémon the first slot
     * already took - and a bench Pokémon can fill exactly one empty slot. Cobblemon sets it
     * inside `considerSwitching`, so every switch that comes out of this layer instead has to
     * set it too, cached answers included: the flags are cleared between the two passes
     * Cobblemon makes each turn, so the second pass starts from a clean slate.
     *
     * Skipping this is what caused the soft lock: both freshly emptied slots of a double battle
     * were handed the same replacement, Showdown answered
     * `Can't switch: The Pokémon in slot N can only switch in once`, and that error reaches
     * nobody - the side it came from simply cannot play any more.
     */
    private fun reserve(response: ShowdownActionResponse, activePokemon: ActiveBattlePokemon): ShowdownActionResponse {
        if (response is SwitchActionResponse) activePokemon.markSwitchIn(response.newPokemonId, promised = true)
        return response
    }

    private fun ShowdownActionResponse.isCompatibleWithBattleState(
        activePokemon: ActiveBattlePokemon,
        forceSwitch: Boolean,
        opponents: List<BattlePokemon>
    ): Boolean {
        if (forceSwitch && this !is SwitchActionResponse) return false
        if (!forceSwitch && this is MoveActionResponse && opponents.isEmpty()) return false
        return activePokemon.battlePokemon?.health?.let { it > 0 } ?: false
    }
}

/** What a request is, for the purpose of recognising the same one twice. */
internal data class DecisionKey(
    val battle: UUID,
    val turn: Int,
    val pokemon: UUID?,
    val forceSwitch: Boolean
)

/** Sets or clears Cobblemon's `willBeSwitchedIn` on the benched Pokémon [uuid] of this side. */
internal fun ActiveBattlePokemon.markSwitchIn(uuid: UUID, promised: Boolean) {
    actor.pokemonList.firstOrNull { it.uuid == uuid }?.willBeSwitchedIn = promised
}
