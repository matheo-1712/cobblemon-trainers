package matheo1712.cobbletrainers.trainers

import com.google.gson.JsonParser
import com.google.gson.JsonSyntaxException
import com.google.gson.TypeAdapter
import com.google.gson.annotations.JsonAdapter
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonWriter
import matheo1712.cobbletrainers.battle.TrainerBattleFormats
import net.minecraft.resources.ResourceLocation

/**
 * `battle.level`, written either as a number or as a block.
 *
 * A number is a fixed level, the one every trainer had before: `"level": 50`. The block says the
 * same thing at length - `{"auto": false, "value": 50}` - and is the only way to say the other
 * thing, a team that follows the challenger: with [auto], every Pokémon of the trainer takes the
 * level of the player's strongest, plus [offset], held between [min] and [max]. Computed by
 * [matheo1712.cobbletrainers.battle.TrainerLevelScaling] each time a battle opens.
 *
 * One field rather than a `level` beside an `autoLevel`: two fields deciding the same level would
 * leave one of them silently dead whenever the other is set.
 *
 * An automatic level overrides every `Level:` line of the team as well: a scaled team whose ace
 * kept its written level would be a team scaled by halves.
 *
 * @param auto Whether the team follows the challenger. False is a fixed level.
 * @param value The fixed level, for the Pokémon with no `Level:` line. With [auto], the team
 *   still spawns at it, and keeps it until its first battle.
 * @param offset Levels added to the player's strongest: `5` stays ahead, `-5` stays behind.
 * @param min Lowest level an automatic team ever takes.
 * @param max Highest level an automatic team ever takes.
 */
@JsonAdapter(TrainerLevel.Adapter::class)
data class TrainerLevel(
    val auto: Boolean = false,
    val value: Int = 1,
    val offset: Int = 0,
    val min: Int? = null,
    val max: Int? = null
) {

    fun validate(id: ResourceLocation, format: String) {
        if (!auto) {
            if (offset != 0 || min != null || max != null) {
                warnTrainer(
                    id, "battle.level has an offset, a min or a max but no \"auto\": true, " +
                        "so they are ignored and the team stays at level {}.",
                    value
                )
            }
            return
        }
        if (min != null && max != null && min > max) {
            warnTrainer(
                id, "battle.level.min ({}) is above battle.level.max ({}), so the team " +
                    "always fights at {}.",
                min, max, max
            )
        }
        if (TrainerBattleFormats.isLevelAdjusting(format)) {
            warnTrainer(
                id, "an automatic battle.level does nothing with the format '{}', which " +
                    "sets both teams to level 50.",
                format
            )
        }
    }

    /**
     * Reads both shapes. Anything else - a string, a list - fails the file the way a word in an
     * `Int` field always did, rather than quietly falling back to level 1.
     */
    class Adapter : TypeAdapter<TrainerLevel>() {

        override fun write(out: JsonWriter, level: TrainerLevel?) {
            when {
                level == null -> out.nullValue()
                level == TrainerLevel(value = level.value) -> out.value(level.value)
                else -> {
                    out.beginObject()
                    out.name("auto").value(level.auto)
                    out.name("value").value(level.value)
                    out.name("offset").value(level.offset)
                    level.min?.let { out.name("min").value(it) }
                    level.max?.let { out.name("max").value(it) }
                    out.endObject()
                }
            }
        }

        override fun read(reader: JsonReader): TrainerLevel {
            val json = JsonParser.parseReader(reader)
            return when {
                json.isJsonNull -> TrainerLevel()
                json.isJsonPrimitive && json.asJsonPrimitive.isNumber -> TrainerLevel(value = json.asInt)
                json.isJsonObject -> json.asJsonObject.let { block ->
                    fun int(name: String): Int? = block.get(name)?.takeIf { !it.isJsonNull }?.asInt
                    TrainerLevel(
                        auto = block.get("auto")?.takeIf { !it.isJsonNull }?.asBoolean ?: false,
                        value = int("value") ?: 1,
                        offset = int("offset") ?: 0,
                        min = int("min"),
                        max = int("max")
                    )
                }
                else -> throw JsonSyntaxException(
                    "battle.level must be a number or a block like {\"auto\": true, \"offset\": 5}, got $json"
                )
            }
        }
    }
}
