package matheo1712.cobbletrainers.battle.ai

/**
 * How much of the correction layer a trainer gets, from its `battle.difficulty`.
 *
 * The scale keeps its meaning: a low-difficulty trainer is *supposed* to misplay, and taking
 * that away would leave every trainer on a route playing like a champion.
 */
enum class CorrectionLevel {

    /** Cobblemon untouched, misplays included. */
    NONE,

    /** Refuses what cannot work: type immunities, and switches that gain nothing. */
    PARTIAL,

    /** Also refuses ability immunities, hopeless status moves, aimless attacks and bad heals. */
    FULL;

    companion object {
        fun of(difficulty: Int): CorrectionLevel = when {
            difficulty <= 2 -> NONE
            difficulty <= 4 -> PARTIAL
            else -> FULL
        }
    }
}
