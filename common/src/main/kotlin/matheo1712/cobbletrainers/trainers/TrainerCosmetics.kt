package matheo1712.cobbletrainers.trainers

import net.minecraft.resources.ResourceLocation

/**
 * What a trainer wears and holds. Appearance only: nothing here is armour a trainer fights
 * with, nothing is ever dropped, and no field changes a battle in any way.
 *
 * The six fields are the six equipment slots of a Minecraft mob, and that is deliberate:
 * vanilla already sends those to every client that can see the trainer, so a trainer dressed
 * here needs no packet of its own and looks the same to a player who walks up ten minutes
 * later. The mod never gives a trainer anything it was not asked to.
 *
 * Every field is a full item ID, namespace included, and every one is optional. An ID nothing
 * provides is logged once at load and left off the trainer - a pack that dresses its champion
 * in an item from a mod the server does not have still loads.
 *
 * **[trinkets] is everything that is worn rather than held or equipped** - a bracelet, a pair
 * of glasses, a pendant, an anklet. Those have no vanilla slot, so they get one of their own,
 * named after the place on the body rather than after what the item is for. See
 * `docs/COSMETICS.md`.
 *
 * **The two shoulders take a Pokémon, not an item**, written as `/pokespawn` takes it:
 * `mimikyu`, or `mimikyu shiny=true`. It is there to be seen - the team is written elsewhere, and
 * a Pokémon may sit on a shoulder without being in it. **[mount] is the same, under the trainer**:
 * the Pokémon they are seen riding.
 *
 * @param head Worn on the head.
 * @param chest Worn on the body.
 * @param legs Worn on the legs.
 * @param feet Worn on the feet.
 * @param mainHand Held in the main hand - a Poké Ball, most of the time.
 * @param offHand Held in the off hand.
 * @param trinkets What hangs on the body, place by place.
 * @param leftShoulder The Pokémon sitting on the left shoulder.
 * @param rightShoulder The Pokémon sitting on the right shoulder.
 * @param mount The Pokémon the trainer rides. It has to be one Cobblemon gave a seat.
 */
data class TrainerCosmetics(
    val head: String? = null,
    val chest: String? = null,
    val legs: String? = null,
    val feet: String? = null,
    val mainHand: String? = null,
    val offHand: String? = null,
    val trinkets: TrainerTrinkets = TrainerTrinkets(),
    val leftShoulder: String? = null,
    val rightShoulder: String? = null,
    val mount: String? = null
) {

    /** True for a block that dresses nothing at all, which is the default. */
    val isEmpty: Boolean
        get() = listOf(head, chest, legs, feet, mainHand, offHand, leftShoulder, rightShoulder, mount)
            .all { it.isNullOrBlank() } && trinkets.isEmpty

    /**
     * Names the item IDs that resolve to nothing, once, at load.
     *
     * Said here rather than at the spawn for the same reason as everywhere else in this file:
     * this is the moment a pack author is reading the log, and by the time a trainer is being
     * dressed the only honest answer is to leave the slot empty.
     */
    fun validate(id: ResourceLocation) {
        TrainerOutfit.validate(id, this)
    }
}
