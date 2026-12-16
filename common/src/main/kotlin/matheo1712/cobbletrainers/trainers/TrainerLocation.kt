package matheo1712.cobbletrainers.trainers

import net.minecraft.resources.ResourceLocation

/**
 * Where a trainer is to be found, and what the battle phone tells the player about it.
 *
 * **Naming a place in this block is what makes a trainer callable.** There is no second switch,
 * so two fields saying the same thing can never contradict each other here. A champion who
 * waits in their own gym names no place and gets no call button - though they may still write
 * a [label], which the battle phone shows without offering to fetch them.
 *
 * Every field is a condition of its own and they add up, exactly like [TrainerRequirements].
 * They are checked once, at the moment the player presses the button - a player who walks out
 * of the desert while the trainer is arriving is not punished for it.
 *
 * @param dimension Dimension the player has to stand in, `minecraft:the_nether`.
 * @param biome Biome ID, or a biome tag when it starts with `#`: `#minecraft:is_desert`.
 * @param structure Structure ID, or a structure tag when it starts with `#`. The player has to
 *   stand on a generated piece of it, not merely inside its bounding box.
 * @param area A box of block coordinates on the horizontal plane, `{"from": [x, z],
 *   "to": [x, z]}`, both corners included. Altitude is [minY] and [maxY], so that one idea is
 *   written in one place.
 * @param minY Lowest altitude that counts, inclusive.
 * @param maxY Highest altitude that counts, inclusive.
 * @param time `day` or `night`.
 * @param weather `clear`, `rain` or `thunder`.
 * @param label What the battle phone shows instead of the description the mod builds from the
 *   fields above. The mod names what it can - a biome has a vanilla translation, a structure
 *   ID does not - so a pack that wants its own words puts them here. A block holding *only* a
 *   label is valid and shown: it says where the trainer is without making them callable, which
 *   is how a champion points at their own gym.
 * @param arrival What the trainer says on arriving, sent to the calling player alone. Their
 *   coordinates are passed as three arguments, so `%s %s %s` reaches them.
 * @param busy What they say when another copy of them is already standing nearby.
 */
data class TrainerLocation(
    val dimension: String? = null,
    val biome: String? = null,
    val structure: String? = null,
    val area: TrainerArea? = null,
    val minY: Int? = null,
    val maxY: Int? = null,
    val time: String? = null,
    val weather: String? = null,
    val label: String? = null,
    val arrival: String? = null,
    val busy: String? = null
) {

    /**
     * True for a block that names no place at all - only text, or nothing.
     *
     * This is what decides callability, not the presence of the block: a pack that wrote just
     * an `arrival` line would otherwise have opened its champion to the whole world.
     *
     * A block holding only a [label] is still worth writing, and still shown by the battle
     * phone: saying where a trainer is and coming when called are two different things.
     */
    val isEmpty: Boolean
        get() = dimension.isNullOrBlank() && biome.isNullOrBlank() && structure.isNullOrBlank() &&
            area == null && minY == null && maxY == null &&
            time.isNullOrBlank() && weather.isNullOrBlank()

    fun validate(id: ResourceLocation) {
        warnUnknownWord(id, "location.time", time, listOf(TIME_DAY, TIME_NIGHT), "ignoring it")
        warnUnknownWord(id, "location.weather", weather, listOf(WEATHER_CLEAR, WEATHER_RAIN, WEATHER_THUNDER), "ignoring it")

        if (area != null && !area.isValid) {
            warnTrainer(
                id, "location.area needs a `from` and a `to` of two numbers each, " +
                    "x and z. Ignoring it."
            )
        }
        if (minY != null && maxY != null && minY > maxY) {
            warnTrainer(
                id, "location.minY ({}) is above location.maxY ({}), so no altitude " +
                    "can ever match.",
                minY, maxY
            )
        }
        if (!isEmpty) return

        // A block naming no place is fine when it is only there to say where the trainer is:
        // the battle phone shows the label, and no button appears. What is not fine is a block
        // that writes what the trainer says on arriving without ever letting them be called.
        if (!arrival.isNullOrBlank() || !busy.isNullOrBlank()) {
            warnTrainer(
                id, "its location block names no place, so the trainer is never called " +
                    "and its arrival and busy lines are never used. Add a dimension, a biome, a " +
                    "structure, an area, an altitude, a time or a weather to it."
            )
            return
        }

        if (label.isNullOrBlank()) {
            warnTrainer(
                id, "its location block is empty, so it does nothing at all. Give it a " +
                    "label to say where the trainer is, or a place to make them callable."
            )
        }
    }

    companion object {
        const val TIME_DAY = "day"
        const val TIME_NIGHT = "night"
        const val WEATHER_CLEAR = "clear"
        const val WEATHER_RAIN = "rain"
        const val WEATHER_THUNDER = "thunder"

        /** Marks a biome or structure field as naming a tag rather than a single entry. */
        const val TAG_PREFIX = '#'
    }
}
