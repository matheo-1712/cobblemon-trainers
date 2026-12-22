package matheo1712.cobbletrainers.battle.ai

/**
 * What the gimmicks came to for each Pokémon asked about on the current turn.
 *
 * Cobblemon asks for a whole side twice a turn, every active Pokémon each time, and only the last
 * answer is played. So the first one has to be given again, for each Pokémon and not only for the
 * last one asked: in a double battle, a single remembered request was always the partner's by the
 * time the second pass came back to the first Pokémon, and the gimmick it had been given was lost.
 *
 * Only the current turn is kept. A side gets one of each gimmick per battle, but that is
 * Showdown's to count - a gimmick that went out stops being offered. One that did not, its Pokémon
 * flinching or asleep, is still offered on the next turn, and may be tried again.
 */
internal class GimmickLedger {

    /** The gimmick settled on, null for "not this turn", and the move it was weighed for. */
    class Decision(val move: String, val gimmick: String?)

    private val decisions = mutableMapOf<DecisionKey, Decision>()

    /**
     * The decision already made for [request], or null when it has to be weighed. A different
     * [move] is a different question: a Z-Crystal, for one, only answers for its own type.
     */
    fun recall(request: DecisionKey, move: String): Decision? = decisions[request]?.takeIf { it.move == move }

    /** Whether another Pokémon of the side is already spending [gimmick] on this turn. */
    fun isTaken(gimmick: String, request: DecisionKey): Boolean =
        decisions.any { (other, decision) ->
            other != request && other.isSameTurnAs(request) && decision.gimmick == gimmick
        }

    /** Writes down what [request] came to, and drops the turns before it. */
    fun settle(request: DecisionKey, move: String, gimmick: String?) {
        decisions.keys.removeIf { !it.isSameTurnAs(request) }
        decisions[request] = Decision(move, gimmick)
    }

    private fun DecisionKey.isSameTurnAs(other: DecisionKey): Boolean = battle == other.battle && turn == other.turn
}
