package matheo1712.cobbletrainers.battle.ai

import com.cobblemon.mod.common.battles.ActiveBattlePokemon
import com.cobblemon.mod.common.battles.MoveActionResponse
import com.cobblemon.mod.common.battles.ShowdownActionResponse
import java.util.UUID

/**
 * What one trainer's AI remembers from one decision to the next.
 *
 * Several rules cannot be answered from what Cobblemon says about the battle alone: a broken
 * Disguise and a standing screen are both recorded there, but not always in time. Each of them
 * is therefore read from two sources - the battle, and this note of what the trainer did itself -
 * and whichever says "done" wins. The note is always there, so its worst case is being a turn late.
 */
internal class BattleMemory {

    /**
     * Opponents this trainer has already aimed a damaging move at.
     *
     * The only reliable way to know a Disguise or an Ice Face has been broken: the form aspect
     * says so too, but only if Cobblemon mirrors the Showdown form change back onto the Pokémon.
     * Keyed by battle UUID, so a Pokémon that switches out and back is still remembered - which
     * is right, a broken Disguise does not come back.
     */
    val struck = mutableSetOf<UUID>()

    /** Whether the previous decision was a Protect, which is what makes a second one a bad bet. */
    var lastWasProtect = false

    /**
     * The first turn each screen this trainer played is down again, by move id.
     *
     * The same two-source trick as [struck], and for the same reason: Cobblemon does record a
     * standing screen in the side's `BattleContext` bucket, but a rule that can only see that
     * bucket has no answer at all when the entry does not arrive - and the answer it gives then
     * is "no screen is up", every turn, which is a trainer that does nothing but hang curtains.
     *
     * The end is written down rather than the start because it is settled when the screen goes up,
     * by the item of the Pokémon that laid it - and that one may have left the field since.
     */
    private val screensDownAt = mutableMapOf<String, Int>()

    /** Writes down [screen], played on [turn] by a Pokémon holding a [lightClay] or not. */
    fun screenPlayed(screen: String, turn: Int, lightClay: Boolean) {
        screensDownAt[screen] = turn + BattleScreens.duration(lightClay)
    }

    /** The screens this trainer played that should still be up on [turn]. */
    fun screensUp(turn: Int): Set<String> = screensDownAt.filterValues { turn < it }.keys

    /**
     * Whether the opening move has already been spent. One flag for the whole actor, so that in
     * a double battle the second lead does not lay a second helping of the same hazard.
     */
    var openingPlayed = false

    private var snapshotBattle: UUID? = null
    private var knownActive = emptySet<UUID>()
    private val entryEligible = mutableSetOf<UUID>()

    /**
     * Whether [active] has come onto the field since it last acted - the one turn Fake Out and
     * First Impression work on. Every lead counts as having just come in on a battle's first turn.
     */
    fun justEntered(battleId: UUID, turn: Int, active: ActiveBattlePokemon): Boolean {
        val current = active.getAllActivePokemon()
            .mapNotNull { it.battlePokemon?.uuid }
            .toSet()

        if (battleId != snapshotBattle) {
            snapshotBattle = battleId
            entryEligible.clear()
            if (turn <= 1) entryEligible.addAll(current)
        } else {
            entryEligible.addAll(current - knownActive)
        }
        knownActive = current

        val uuid = active.battlePokemon?.uuid ?: return false
        return entryEligible.remove(uuid)
    }

    /** Notes what was played, for the rules that need to know what happened before. */
    fun remember(response: ShowdownActionResponse, s: Situation) {
        val move = response as? MoveActionResponse
        val played = move?.let { s.moves.firstOrNull { scored -> scored.move.id == it.moveName } }

        lastWasProtect = played?.protect == true
        if (played?.damaging == true) {
            // Only who it was aimed at: in a double battle, hitting one foe breaks nothing on the
            // other. No target means a spread move, which reaches them all. An immune foe is left
            // out either way, since a hit that does nothing breaks no Disguise.
            val aimedAt = s.active.foeAt(move.targetPnx)?.let { listOf(it) } ?: s.opponents
            aimedAt.filterNot { played.against(it.uuid).useless }.forEach { struck.add(it.uuid) }
        }

        // Screens are noted wherever they came from, ours and Cobblemon's alike: what matters to
        // the next turn is that one went up, not who decided it.
        played?.move?.id?.takeIf { it in BattleScreens.ALL }
            ?.let { screenPlayed(it, s.battle.turn, BattleScreens.holdsLightClay(s.selfBattle)) }
    }
}
