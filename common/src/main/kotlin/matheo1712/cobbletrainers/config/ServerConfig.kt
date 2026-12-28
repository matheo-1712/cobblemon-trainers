package matheo1712.cobbletrainers.config

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import net.minecraft.resources.ResourceLocation

/**
 * What a server admin sets for the whole server, as opposed to what a pack declares for one
 * trainer. The defaults here are the mod's behaviour when nobody touches the file.
 *
 * Read by hand rather than bound by Gson: Gson gives up on the whole file at the first value of
 * the wrong type, and takes a number out of bounds without a word. Here a value that cannot be
 * used costs that value alone, see [parse].
 */
data class ServerConfig(
    val calls: CallSettings = CallSettings(),
    val disabled: DisabledTrainers = DisabledTrainers()
) {

    /**
     * Calling a trainer from the battle phone.
     *
     * @param enabled Whether trainers come when called at all.
     * @param minDistance Closest a called trainer aims to arrive, in blocks.
     * @param maxDistance Furthest a called trainer aims to arrive, in blocks.
     * @param leashDistance How far the caller may go before the trainer stops waiting, in blocks.
     * @param sulkSeconds How long a trainer refuses their caller after being killed.
     */
    data class CallSettings(
        val enabled: Boolean = true,
        val minDistance: Int = 10,
        val maxDistance: Int = 20,
        val leashDistance: Int = 128,
        val sulkSeconds: Int = 300
    )

    /** What a file came to, with one line for each value that was not taken from it. */
    class Parsed(val config: ServerConfig, val problems: List<String>)

    /** The whole file, every setting spelled out so an admin has nothing to look up. */
    fun toJson(): JsonObject = JsonObject().apply {
        add("calls", JsonObject().apply {
            addProperty("enabled", calls.enabled)
            addProperty("minDistance", calls.minDistance)
            addProperty("maxDistance", calls.maxDistance)
            addProperty("leashDistance", calls.leashDistance)
            addProperty("sulkSeconds", calls.sulkSeconds)
        })
        add(DISABLED, toJson(disabled))
    }

    companion object {
        /** The one section the mod writes to, see [ServerConfigFile.editDisabled]. */
        const val DISABLED = "disabled"

        /**
         * Bounds of the arrival distances, and of the search once the ring between the two set
         * ones holds nowhere to stand. Not zero: a trainer materialising inside the player is
         * worse than one standing three blocks away.
         */
        const val CLOSEST_ARRIVAL = 3
        const val FURTHEST_ARRIVAL = 64

        /**
         * A leash shorter than the furthest spot a trainer can be given - [FURTHEST_ARRIVAL] away
         * and a few blocks up or down - would send them home the second they arrive.
         */
        private val LEASH_RANGE = 72..512
        private val ARRIVAL_RANGE = CLOSEST_ARRIVAL..FURTHEST_ARRIVAL
        private val SULK_RANGE = 0..86_400

        /** Sorted, so that a file kept under version control only moves where it changed. */
        fun toJson(disabled: DisabledTrainers): JsonObject = JsonObject().apply {
            add("trainers", array(disabled.trainers.map { it.toString() }))
            add("packs", array(disabled.packs))
        }

        private fun array(values: Collection<String>) = JsonArray().apply { values.sorted().forEach(::add) }

        /**
         * Reads [json], keeping the default of every value that is missing, of the wrong type or
         * out of bounds. A missing one is not a problem: files outlive the version that wrote them.
         *
         * @throws JsonParseException when the text is not a JSON object at all.
         */
        fun parse(json: String): Parsed {
            val root = JsonParser.parseString(json) as? JsonObject
                ?: throw JsonParseException("expected a JSON object")
            val problems = mutableListOf<String>()

            val section = Section("", root, problems)
            val config = ServerConfig(
                calls = calls(section.section("calls")),
                disabled = disabled(section.section(DISABLED))
            )
            section.reportUnknown()
            return Parsed(config, problems)
        }

        private fun disabled(section: Section): DisabledTrainers {
            val read = DisabledTrainers(
                trainers = section.names("trainers", "a trainer ID like my_pack:erika") {
                    // Without its pack a name would silently mean `minecraft:erika`.
                    if (':' in it) ResourceLocation.tryParse(it) else null
                },
                packs = section.names("packs", "a pack namespace") {
                    it.takeIf(ResourceLocation::isValidNamespace)
                }
            )
            section.reportUnknown()
            return read
        }

        private fun calls(section: Section): CallSettings {
            val default = CallSettings()
            val read = CallSettings(
                enabled = section.boolean("enabled", default.enabled),
                minDistance = section.int("minDistance", default.minDistance, ARRIVAL_RANGE),
                maxDistance = section.int("maxDistance", default.maxDistance, ARRIVAL_RANGE),
                leashDistance = section.int("leashDistance", default.leashDistance, LEASH_RANGE),
                sulkSeconds = section.int("sulkSeconds", default.sulkSeconds, SULK_RANGE)
            )
            section.reportUnknown()
            if (read.minDistance <= read.maxDistance) return read

            // Both, because nothing says which of the two was the mistake.
            section.problem(
                "minDistance",
                "${read.minDistance} is more than maxDistance ${read.maxDistance}, " +
                    "using ${default.minDistance} and ${default.maxDistance}"
            )
            return read.copy(minDistance = default.minDistance, maxDistance = default.maxDistance)
        }
    }

    /** One object of the file, remembering what was asked of it to name the keys nobody reads. */
    private class Section(
        private val path: String,
        private val json: JsonObject,
        private val problems: MutableList<String>
    ) {
        private val known = mutableSetOf<String>()

        fun problem(key: String, message: String) {
            problems += "$path$key: $message"
        }

        private fun get(key: String): JsonElement? {
            known += key
            return json.get(key)
        }

        fun section(key: String): Section {
            val value = get(key)
            if (value != null && value !is JsonObject) problem(key, "expected an object, using the defaults")
            return Section("$path$key.", value as? JsonObject ?: JsonObject(), problems)
        }

        fun boolean(key: String, default: Boolean): Boolean {
            val value = get(key) ?: return default
            if (value.isJsonPrimitive && value.asJsonPrimitive.isBoolean) return value.asBoolean
            problem(key, "$value is not true or false, using $default")
            return default
        }

        fun int(key: String, default: Int, range: IntRange): Int {
            val value = get(key) ?: return default
            val number = value.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }
                ?.asString?.toIntOrNull()
            if (number != null && number in range) return number
            problem(key, "$value is not a whole number from ${range.first} to ${range.last}, using $default")
            return default
        }

        /** A list of names, each one that [read] turns down being left out on its own. */
        fun <T : Any> names(key: String, expected: String, read: (String) -> T?): Set<T> {
            val value = get(key) ?: return emptySet()
            if (value !is JsonArray) {
                problem(key, "expected a list, using none")
                return emptySet()
            }
            return value.mapNotNullTo(LinkedHashSet()) { entry ->
                val name = entry.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString?.trim()
                name?.takeIf { it.isNotEmpty() }?.let(read)
                    ?: null.also { problem(key, "$entry is not $expected, ignored") }
            }
        }

        fun reportUnknown() = (json.keySet() - known).forEach { problem(it, "unknown setting, ignored") }
    }
}
