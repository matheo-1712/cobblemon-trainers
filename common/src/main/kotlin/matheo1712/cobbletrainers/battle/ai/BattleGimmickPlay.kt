package matheo1712.cobbletrainers.battle.ai

import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import com.cobblemon.mod.common.battles.ActiveBattlePokemon
import com.cobblemon.mod.common.battles.MoveActionResponse
import com.cobblemon.mod.common.battles.ShowdownActionResponse
import com.cobblemon.mod.common.battles.ShowdownMoveset
import com.cobblemon.mod.common.battles.pokemon.BattlePokemon
import matheo1712.cobbletrainers.CobblemonTrainers.LOGGER
import java.util.UUID

/**
 * When a trainer spends the battle gimmicks it declares - Mega Evolution, Z-Power, Dynamax and
 * Terastallization - attached to whatever move [TrainerBattleAI] came out with.
 *
 * Deliberately not one of [BattleCorrections]: a gimmick is the pack's decision - it gave the stone
 * or the Tera type and wrote the word - not a matter of how well the trainer plays, so it must
 * not sit behind the [CorrectionLevel] gate that lets a low-difficulty trainer past untouched.
 *
 * The supported gimmicks want different things of the moment, which is why [reasonFor] answers
 * per gimmick rather than once for all of them:
 *
 * - **Mega Evolution needs no judging.** It costs no turn and is offered exactly while it is
 *   legal, so the first chance is as good as any later one - which is also what a trainer does
 *   in the games.
 * - **The other three do.** Each is one use that decides a whole battle, and spending it on
 *   turn one because it was offered is how that battle is lost. See [BattleZMove],
 *   [BattleDynamax] and [BattleTera].
 *
 * A response carries one `gimmickID`, so a turn that offers several spends the first one
 * [TrainerGimmicks.SUPPORTED] lists and leaves the rest for later.
 */
internal class BattleGimmickPlay(gimmicks: List<String>) {

    /**
     * The gimmicks this trainer uses when the battle offers them - its `battle.gimmicks`, kept in
     * the order of [TrainerGimmicks.SUPPORTED] rather than the order the pack wrote them in, so
     * that the turn where two are offered at once always resolves the same way. Read once: the
     * definition cannot change mid-battle, and a `/reload` would not reach a fight already under
     * way.
     */
    private val declaredGimmicks =
        TrainerGimmicks.SUPPORTED
            .filter { TrainerGimmicks.uses(gimmicks, it) }
            .takeIf { TrainerGimmicks.available() }
            .orEmpty()

    /** What was settled this turn, for the second time Cobblemon asks. */
    private val ledger = GimmickLedger()

    /**
     * [response] with a gimmick attached, if the trainer has one to spend and this is the turn.
     *
     * @param struck The opponents already hit **before** [response] was decided. Deciding notes
     *   its own targets in [BattleMemory.struck], so read afterwards, a Disguise this very move is
     *   about to break would look broken already, and a Z-Move would be spent into it.
     */
    fun withGimmick(
        response: ShowdownActionResponse,
        active: ActiveBattlePokemon,
        battle: PokemonBattle,
        moveset: ShowdownMoveset?,
        request: DecisionKey,
        forceSwitch: Boolean,
        opponents: List<BattlePokemon>,
        struck: Set<UUID>
    ): ShowdownActionResponse {
        val self = active.battlePokemon
        if (declaredGimmicks.isEmpty() || moveset == null || response !is MoveActionResponse || forceSwitch ||
            self == null || self.health <= 0 || opponents.isEmpty()
        ) {
            return response
        }

        // The same question asked twice gets the same answer, gimmick included.
        ledger.recall(request, response.moveName)?.let { return response.copy(gimmickID = it.gimmick) }

        // A knockout is only secured on the foe the move is aimed at. No target is a spread move.
        val targets = active.foeAt(response.targetPnx)?.let { listOf(it) } ?: opponents

        for (gimmick in declaredGimmicks) {
            // A side gets one of each, so the other active Pokémon of a double battle, asked on
            // the same turn, is turned down.
            if (ledger.isTaken(gimmick, request)) continue
            if (!TrainerGimmicks.offered(moveset, gimmick)) continue
            // The team's `Gimmicks:` line, read off the trainer's real Pokémon rather than the
            // clone a `_50` format battles with. See [PokemonGimmicks].
            if (!PokemonGimmicks.allows(self.originalPokemon, gimmick)) continue
            val reason = reasonFor(gimmick, response.moveName, self, moveset, targets, opponents, struck) ?: continue

            // A gimmick can change what the move asks for: in a double battle Earthquake names no
            // target, the Max Move it becomes needs one. Cobblemon throws such an answer back,
            // and the whole side loses its turn with it.
            val lifted = response.copy(gimmickID = gimmick)
            if (!lifted.isValid(active, moveset, false)) {
                LOGGER.debug("Trainer AI keeps {} in hand: {} is not valid with it", gimmick, response)
                continue
            }

            ledger.settle(request, response.moveName, gimmick)
            TrainerAiDebug.note(
                battle,
                self.effectedPokemon.species.name,
                "$gimmick, playing ${response.moveName} - $reason"
            )
            return lifted
        }

        ledger.settle(request, response.moveName, null)
        return response
    }

    /**
     * Why [gimmick] is worth spending on this turn, or null to keep it in hand.
     *
     * A battle waits on the decision this is attached to, so a gimmick that cannot be judged is
     * never allowed to cost the answer: anything thrown here is logged and read as "not now".
     */
    private fun reasonFor(
        gimmick: String,
        move: String,
        self: BattlePokemon,
        moveset: ShowdownMoveset,
        targets: List<BattlePokemon>,
        opponents: List<BattlePokemon>,
        struck: Set<UUID>
    ): String? = try {
        when (gimmick) {
            TrainerGimmicks.MEGA -> "no reason to wait"

            // Unlike the other three this one can be offered to the side and still have nothing
            // for the move that was chosen: a crystal only answers its own type.
            TrainerGimmicks.Z_POWER -> TrainerGimmicks.gimmickMove(moveset, gimmick, move)
                ?.let { BattleZMove.reason(it.move, move, self, targets, struck) }

            TrainerGimmicks.DYNAMAX -> {
                val maxMove = TrainerGimmicks.gimmickMove(moveset, gimmick, move)?.move
                BattleDynamax.reason(maxMove, move, self, targets, opponents, struck)
            }

            TrainerGimmicks.TERASTAL -> TrainerGimmicks.teraType(moveset)
                ?.let { BattleTera.reason(it, move, self, targets, opponents, struck) }

            else -> null
        }
    } catch (exception: Exception) {
        LOGGER.error("Trainer AI could not judge the {} gimmick, keeping it in hand", gimmick, exception)
        null
    }
}
