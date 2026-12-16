package matheo1712.cobbletrainers.battle

import com.cobblemon.mod.common.battles.BattleFormat
import java.util.Locale

/**
 * The words a trainer's `battle.format` accepts, and the Cobblemon format each one stands for.
 *
 * Cobblemon's own spellings are kept, plus the plain solo/duo/trio wording. The `_50` family
 * battles on copies set to level 50 - which is why `pvn` is asked to clone the parties for it.
 *
 * Read on every battle, on every Battle Phone row and by every level calculation, so [of] stays
 * silent: an unknown word is warned about once, at load, by
 * [matheo1712.cobbletrainers.trainers.TrainerBattleSettings.validate].
 */
object TrainerBattleFormats {

    private val SINGLES = BattleFormat.GEN_9_SINGLES
    private val DOUBLES = BattleFormat.GEN_9_DOUBLES
    private val TRIPLES = BattleFormat.GEN_9_TRIPLES

    private val FORMATS: Map<String, BattleFormat> = buildMap {
        fun alias(format: BattleFormat, vararg names: String) = names.forEach { put(it, format) }

        alias(SINGLES, "solo", "single", "singles", "single_battle")
        alias(DOUBLES, "duo", "double", "doubles", "double_battle")
        alias(TRIPLES, "trio", "triple", "triples", "triple_battle")
        alias(SINGLES.copy(adjustLevel = 50), "single_50", "singles_50")
        alias(DOUBLES.copy(adjustLevel = 50), "double_50", "doubles_50")
        alias(TRIPLES.copy(adjustLevel = 50), "triple_50", "triples_50")
    }

    /** Every accepted word, for the load-time warning. */
    val NAMES: List<String> = FORMATS.keys.toList()

    /** The format [name] stands for, singles for a blank or unknown one. */
    fun of(name: String?): BattleFormat =
        name?.let { FORMATS[it.trim().lowercase(Locale.ROOT)] } ?: SINGLES

    /** Whether [name] sets both sides to its own level - and battles on healed copies. */
    fun isLevelAdjusting(name: String?): Boolean = of(name).adjustLevel > 0
}
