package matheo1712.cobbletrainers.trainers

import com.google.gson.JsonElement

/**
 * A number of trainers the player must have beaten.
 *
 * The trainer that requires it never counts towards itself, so "beat every champion" may be
 * asked by a champion. Only [TrainerProgressRules.listed] trainers count.
 *
 * @param count How many. The string "all" means every trainer of the pool below; when omitted,
 *   one victory is required.
 * @param pack Restricts the pool to one datapack namespace. Null counts every trainer.
 * @param category Restricts the pool to one category. A bare name is read in the namespace of
 *   the trainer that requires it - see [matheo1712.cobbletrainers.trainers.TrainerCategory].
 */
data class TrainerVictoriesRequirement(
    val count: JsonElement? = null,
    val pack: String? = null,
    val category: String? = null
) {
    /** A present but blank JSON object is the same as no victories condition. */
    val isEmpty: Boolean
        get() = count == null && pack.isNullOrBlank() && category.isNullOrBlank()
}
