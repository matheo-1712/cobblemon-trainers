package matheo1712.cobbletrainers.battle.ai

import java.util.UUID

/**
 * What one move is expected to do to one foe.
 *
 * A double battle is why this exists apart from [ScoredMove]: a move has one value per foe there,
 * and "its best" says nothing about the foe it was actually aimed at. The natural order is what a
 * move should be aimed by, see [compareTo].
 */
internal data class ExpectedHit(
    /** Expected damage in hit points, accuracy folded in. Ranking only. */
    val damage: Double = 0.0,
    /** Type multiplier against this foe, zero when the move cannot touch it. */
    val multiplier: Double = 0.0,
    /** The foe goes down if the move hits. */
    val kills: Boolean = false,
    /** An unbroken Disguise or Ice Face will swallow the hit whole. */
    val guarded: Boolean = false,
    /** The move achieves nothing at all against this foe. */
    val useless: Boolean = false
) : Comparable<ExpectedHit> {

    /**
     * Something over nothing, then a knockout, then a foe that will really take the hit, then raw
     * damage. The guard comes before the damage because the damage is not dealt: the hardest hit
     * of the turn is worth nothing into a Disguise standing next to an open foe.
     */
    override fun compareTo(other: ExpectedHit): Int = ORDER.compare(this, other)

    private companion object {
        val ORDER: Comparator<ExpectedHit> = compareBy({ !it.useless }, { it.kills }, { !it.guarded }, { it.damage })
    }
}

/**
 * The foe this move is best aimed at among [foes], or null when none of them was judged. Equal
 * foes are drawn at random, so that a trainer does not always pick the same side of the field.
 */
internal fun Map<UUID, ExpectedHit>.bestTarget(foes: Collection<UUID> = keys): UUID? =
    foes.filter { it in this }.shuffled().maxByOrNull { getValue(it) }
