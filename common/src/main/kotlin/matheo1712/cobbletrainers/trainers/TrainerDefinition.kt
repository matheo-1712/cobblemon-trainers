package matheo1712.cobbletrainers.trainers

import com.google.gson.JsonElement
import com.google.gson.JsonParser
import com.google.gson.JsonSyntaxException
import com.google.gson.TypeAdapter
import com.google.gson.annotations.JsonAdapter
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonWriter
import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.intro.TrainerIntros
import matheo1712.cobbletrainers.battle.TrainerBattleMusic
import matheo1712.cobbletrainers.battle.ai.TrainerGimmicks
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation

/**
 * Properties of a trainer, loaded from a JSON file.
 *
 * The file is read as it is written: what the trainer *is* at the top level, and everything
 * else in the block it belongs to - [battle] for the fight, [messages] for what is said,
 * [progress] for what beating them changes, [requires] for what it takes to challenge them.
 *
 * Every field has a default, so a trainer file holds only what it wants to change.
 *
 * Text fields ([name], the [messages]) are sent to players as translatable components: put a
 * translation key there and add it to your pack's language files, or put plain text and it is
 * displayed as is.
 *
 * Datapacks never declare an NPC class: every trainer uses one of the two shipped by the mod.
 *
 * @param name Display name shown above the trainer.
 * @param skin Skin configuration.
 * @param team Showdown-formatted team, one Pokémon per entry. With [teams], the team past every
 *   tier.
 * @param teams Teams by level tier: the first whose `maxLevel` covers the level of the battle
 *   replaces [team]. See [TrainerTeams].
 * @param battle How the fight goes.
 * @param messages What the trainer says.
 * @param progress What a victory over this trainer is worth, and for how long.
 * @param rewards Items handed to the player on victory, in order.
 * @param loseRewards The same, handed to a player who loses to this trainer - every loss, since
 *   nothing records a defeat. A command is the usual use: a teleport, a score, a story flag.
 * @param requires What a player must have done before this trainer accepts a battle. Null -
 *   the default - is a trainer anyone may challenge.
 * @param notCallable Whether this trainer is hidden from Battle Phone calls. False by default.
 * @param location Optional conditions restricting where the trainer may be called. With no
 *   location conditions, they may be called anywhere.
 * @param cosmetics What the trainer wears and holds. Appearance only - see [TrainerCosmetics].
 * @param entity How the trainer's body takes blows and shoves - see [TrainerEntitySettings].
 */
data class TrainerDefinition(
    val name: String = "Trainer",
    val skin: TrainerSkin = TrainerSkin(),
    val team: List<String> = emptyList(),
    val teams: List<TrainerTeamTier> = emptyList(),
    val battle: TrainerBattleSettings = TrainerBattleSettings(),
    val messages: TrainerMessages = TrainerMessages(),
    val progress: TrainerProgressRules = TrainerProgressRules(),
    val rewards: List<TrainerReward> = emptyList(),
    val loseRewards: List<TrainerReward> = emptyList(),
    val requires: TrainerRequirements? = null,
    val notCallable: Boolean = false,
    val location: TrainerLocation? = null,
    val cosmetics: TrainerCosmetics = TrainerCosmetics(),
    val entity: TrainerEntitySettings = TrainerEntitySettings()
) {

    /** The requirements to challenge this trainer, or null when it declares none that matter. */
    fun requirements(): TrainerRequirements? = requires?.takeIf { !it.isEmpty }

    /**
     * Whether a player may summon this trainer from the battle phone. [location] only restricts
     * where they may be called; [notCallable] is the explicit on/off switch.
     */
    fun callable(): Boolean = !notCallable

    /**
     * Logs the values that are words rather than numbers and were not recognised. Gson has no
     * opinion on them, so an unnoticed typo would silently pick the default - once at load is
     * the moment to say so. Skin images are checked when resolved; model IDs and aspects can
     * already be checked here without accessing client resources.
     */
    fun validate(id: ResourceLocation) {
        skin.validate(id)
        battle.validate(id)
        progress.validate(id)
        location?.validate(id)
        cosmetics.validate(id)
        TrainerTeams.validate(id, this)
        requires?.validate(id)
        if (loseRewards.any { it.firstWinOnly }) {
            CobblemonTrainers.LOGGER.warn(
                "Trainer {}: firstWinOnly means nothing in loseRewards, where every loss pays. Remove it.",
                id
            )
        }
        if (!messages.hit.isNullOrBlank() && !entity.invulnerable) {
            CobblemonTrainers.LOGGER.warn(
                "Trainer {}: messages.hit is only said by an invulnerable trainer. Set entity.invulnerable to true, or remove it.",
                id
            )
        }
        if (!messages.alreadyDefeated.isNullOrBlank() && progress.allowsRematch) {
            CobblemonTrainers.LOGGER.warn(
                "Trainer {}: messages.alreadyDefeated is only said by a trainer who takes no rematch. Set progress.rematch to \"never\", or remove it.",
                id
            )
        }
    }
}

/**
 * How a battle against this trainer goes.
 *
 * @param level Level of the Pokémon that do not state one themselves - a plain number - or a
 *   level that follows the challenger. See [TrainerLevel].
 * @param format How many Pokémon fight at once: `singles`, `doubles` or `triples`.
 * @param difficulty Battle AI difficulty, from 0 to 5. This is *not* the level, see [level].
 * @param healParty Whether the trainer team is healed to full when a battle starts and again
 *   once it ends. With false, damage carries over between fights.
 * @param music Sound ID played to the players for the duration of the battle. Defaults to the
 *   track shipped by the mod; set it to `null` or `""` for a silent trainer, or to your own
 *   sound ID - provided by a resource pack - for another track.
 * @param gimmicks Battle gimmicks this trainer uses when the fight offers them - `mega`,
 *   `zmove`, `max` and `terastal`. Empty by default: giving a Pokémon a Mega Stone is not on its
 *   own a declaration that the trainer knows what to do with it. Only `terastal` works on a
 *   plain install; the other three need the mod that teaches the simulator about them, and do
 *   nothing without it. See `docs/GIMMICKS.md`.
 * @param intro The screen this trainer is announced with, named as `<namespace>:<name>` - or
 *   bare, which is one of the mod's own, `bw` being the one it ships. Null - the default - is a
 *   trainer whose battle simply starts, which is what every trainer written before this did.
 *   How long it lasts is the intro's own business; see
 *   [matheo1712.cobbletrainers.intro.TrainerIntro].
 */
data class TrainerBattleSettings(
    val level: TrainerLevel = TrainerLevel(),
    val format: String = "singles",
    val difficulty: Int = 5,
    val healParty: Boolean = true,
    val music: String? = TrainerBattleMusic.DEFAULT_TRACK,
    val gimmicks: List<String> = emptyList(),
    val intro: String? = null
) {

    /**
     * Logs the gimmick names that mean nothing here. A pack writing `ultra` today has asked for
     * something the mod does not do yet, which is worth saying plainly: silence would read as a
     * trainer who simply never gets the chance to use it.
     *
     * The intro is checked the same way, and for the same reason: a trainer naming one nobody
     * provides simply fights without a screen, which is silence exactly where a pack author
     * would want a word.
     */
    fun validate(id: ResourceLocation) {
        validateIntro(id)
        level.validate(id, format)

        for (name in gimmicks) {
            if (TrainerGimmicks.isSupported(name)) continue

            if (TrainerGimmicks.isKnownToCobblemon(name)) {
                CobblemonTrainers.LOGGER.warn(
                    "Trainer {}: battle.gimmicks lists '{}', which this mod does not support yet. " +
                        "Only '{}' are used.",
                    id, name, TrainerGimmicks.SUPPORTED.joinToString("', '")
                )
            } else {
                CobblemonTrainers.LOGGER.warn(
                    "Trainer {}: unknown battle gimmick '{}'. Expected one of: {}",
                    id, name, TrainerGimmicks.SUPPORTED.joinToString(", ")
                )
            }
        }
    }

    /**
     * Says so when `battle.intro` names an intro no pack loaded. Checked here rather than at the
     * battle because this is the moment a pack author is reading the log - and because by then
     * the only honest answer is to open the battle without a screen.
     */
    private fun validateIntro(id: ResourceLocation) {
        val declared = intro?.trim()?.takeIf { it.isNotEmpty() } ?: return

        val introId = TrainerIntros.idOf(declared)
        if (introId == null) {
            CobblemonTrainers.LOGGER.warn(
                "Trainer {}: battle.intro '{}' is not a valid id. Expected <namespace>:<name>.",
                id, declared
            )
            return
        }

        if (TrainerIntros.get(introId) == null) {
            CobblemonTrainers.LOGGER.warn(
                "Trainer {}: battle.intro names {}, which no pack provides. Loaded intros: {}",
                id, introId, TrainerIntros.ids().joinToString(", ").ifEmpty { "none" }
            )
        }
    }
}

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
                CobblemonTrainers.LOGGER.warn(
                    "Trainer {}: battle.level has an offset, a min or a max but no \"auto\": true, " +
                        "so they are ignored and the team stays at level {}.",
                    id, value
                )
            }
            return
        }
        if (min != null && max != null && min > max) {
            CobblemonTrainers.LOGGER.warn(
                "Trainer {}: battle.level.min ({}) is above battle.level.max ({}), so the team " +
                    "always fights at {}.",
                id, min, max, max
            )
        }
        if (format.trim().endsWith("_50")) {
            CobblemonTrainers.LOGGER.warn(
                "Trainer {}: an automatic battle.level does nothing with the format '{}', which " +
                    "sets both teams to level 50.",
                id, format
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

/**
 * What beating this trainer is worth, and for how long.
 *
 * Victories are remembered per trainer ID, so every NPC spawned from one definition shares the
 * same record - see [TrainerProgress].
 *
 * @param rematch `unlimited` (the default) or `never`. With `never` the trainer is a one-shot
 *   encounter: it turns down every later challenge from the same player.
 * @param listed Whether the trainer belongs in a progress listing - the battle phone and
 *   `/listtrainers`. Set it to false for a trainer nobody is meant to hunt down: a demo
 *   shipped with a mod, a trainer that never spawns. This is about what is shown, not what is
 *   stored: victories are recorded either way, so [rematch] and the rewards keep working on an
 *   unlisted trainer.
 */
data class TrainerProgressRules(
    val rematch: String = REMATCH_UNLIMITED,
    val listed: Boolean = true,
    /** Hide from a player's Battle Phone after their victory; keep progress and rematch rules. */
    val hideAfterDefeat: Boolean = false
) {

    /** False only for the exact word `never`; an unknown value keeps the permissive default. */
    val allowsRematch: Boolean
        get() = !rematch.equals(REMATCH_NEVER, ignoreCase = true)

    fun validate(id: ResourceLocation) {
        warnUnknown(id, "progress.rematch", rematch, REMATCH_UNLIMITED, REMATCH_NEVER)
    }

    companion object {
        const val REMATCH_UNLIMITED = "unlimited"
        const val REMATCH_NEVER = "never"

        private fun warnUnknown(
            id: ResourceLocation,
            field: String,
            value: String,
            vararg accepted: String
        ) {
            if (accepted.any { it.equals(value, ignoreCase = true) }) return
            CobblemonTrainers.LOGGER.warn(
                "Trainer {}: unknown {} '{}', falling back to '{}'. Expected one of: {}",
                id, field, value, accepted.first(), accepted.joinToString(", ")
            )
        }
    }
}

/**
 * What a player must have done before this trainer accepts a battle.
 *
 * Every requirement declared here has to be met - they add up, they are never alternatives.
 * A trainer whose requirements are not met turns the player down with [message], and is left
 * out of the battle phone entirely while [hidden] is true.
 *
 * Nothing here is ever consumed: an item requirement is a key the player keeps, which is what
 * makes a rematch possible without farming it again.
 *
 * @param defeated Trainer IDs the player must have beaten. A bare name (`champion`) is read in
 *   the namespace of the trainer that requires it.
 * @param victories A number of trainers beaten, rather than named ones.
 * @param items Items the player must be carrying.
 * @param party Pokémon the player must have with them.
 * @param advancement An advancement the player must have completed. Any ID works, vanilla or
 *   from a pack, which is how a requirement the mod knows nothing about gets expressed.
 * @param scores Scoreboard values the player must hold - see [TrainerScoreRequirement].
 * @param hidden Whether the trainer is left out of the battle phone while locked. True by
 *   default: a locked trainer is a secret until it is not. Set it to false for a league whose
 *   road you want players to see ahead of time.
 * @param message What the trainer says when it turns a player down. The mod provides a default
 *   that lists what is missing, so this is only for giving them their own words.
 * @param details Whether what is missing is spelled out - in the refusal and in the battle
 *   phone. True by default. False keeps the conditions themselves secret: a quest whose
 *   scoreboard objective is an implementation detail, or a riddle the player has to solve.
 * @param hint Shown in place of the details when [details] is false - the pack's own clue.
 *   Left out, the mod says only that the trainer is not ready yet.
 */
data class TrainerRequirements(
    val defeated: List<String> = emptyList(),
    val victories: TrainerVictoriesRequirement? = null,
    val items: List<TrainerItemRequirement> = emptyList(),
    val party: List<TrainerPartyRequirement> = emptyList(),
    val advancement: String? = null,
    val scores: List<TrainerScoreRequirement> = emptyList(),
    val hidden: Boolean = true,
    val message: String? = null,
    val details: Boolean = true,
    val hint: String? = null
) {

    /** A block holding only presentation fields locks nothing. */
    val isEmpty: Boolean
        get() = defeated.isEmpty() && victories?.isEmpty != false && items.isEmpty() && party.isEmpty() &&
            advancement.isNullOrBlank() && scores.isEmpty()

    /** The pack's [hint] as a component, or null when it wrote none. */
    fun hintLine(): Component? = hint?.takeIf { it.isNotBlank() }?.let { Component.translatable(it) }

    /** Logs what Gson accepted and the pack cannot have meant. */
    fun validate(id: ResourceLocation) {
        scores.forEach { it.validate(id) }
        if (!hint.isNullOrBlank() && details) {
            CobblemonTrainers.LOGGER.warn(
                "Trainer {}: requires.hint is only shown when requires.details is false. Set it, or remove the hint.",
                id
            )
        }
    }
}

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
 * @param head Worn on the head.
 * @param chest Worn on the body.
 * @param legs Worn on the legs.
 * @param feet Worn on the feet.
 * @param mainHand Held in the main hand - a Poké Ball, most of the time.
 * @param offHand Held in the off hand.
 * @param trinkets What hangs on the body, place by place.
 */
data class TrainerCosmetics(
    val head: String? = null,
    val chest: String? = null,
    val legs: String? = null,
    val feet: String? = null,
    val mainHand: String? = null,
    val offHand: String? = null,
    val trinkets: TrainerTrinkets = TrainerTrinkets()
) {

    /** True for a block that dresses nothing at all, which is the default. */
    val isEmpty: Boolean
        get() = listOf(head, chest, legs, feet, mainHand, offHand).all { it.isNullOrBlank() } &&
            trinkets.isEmpty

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

/**
 * How the trainer's body reacts to the world around it, outside of battle.
 *
 * Both map onto per-entity overrides Cobblemon already has on `NPCEntity` - `isInvulnerable`
 * and `isMovable` - which are why vanilla's own `Invulnerable` tag does nothing on a trainer:
 * `NPCEntity.isInvulnerableTo` reads its own flag and never the vanilla one. They are applied
 * by [TrainerEntityRules], never on the shared NPC class.
 *
 * Neither touches the battle or the right click: a battle never goes through the entity's
 * health, and talking to a trainer is an interaction, not an attack.
 *
 * @param invulnerable Whether players, mobs and the world stop hurting the trainer. Damage that
 *   bypasses invulnerability - `/kill`, the void - still goes through, so an operator keeps a
 *   way to remove one. No damage also means no knockback.
 * @param pushable Whether other entities can push the trainer around by walking into them.
 */
data class TrainerEntitySettings(
    val invulnerable: Boolean = false,
    val pushable: Boolean = true
)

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
        warn(id, "location.time", time, TIME_DAY, TIME_NIGHT)
        warn(id, "location.weather", weather, WEATHER_CLEAR, WEATHER_RAIN, WEATHER_THUNDER)

        if (area != null && !area.isValid) {
            CobblemonTrainers.LOGGER.warn(
                "Trainer {}: location.area needs a `from` and a `to` of two numbers each, " +
                    "x and z. Ignoring it.",
                id
            )
        }
        if (minY != null && maxY != null && minY > maxY) {
            CobblemonTrainers.LOGGER.warn(
                "Trainer {}: location.minY ({}) is above location.maxY ({}), so no altitude " +
                    "can ever match.",
                id, minY, maxY
            )
        }
        if (!isEmpty) return

        // A block naming no place is fine when it is only there to say where the trainer is:
        // the battle phone shows the label, and no button appears. What is not fine is a block
        // that writes what the trainer says on arriving without ever letting them be called.
        if (!arrival.isNullOrBlank() || !busy.isNullOrBlank()) {
            CobblemonTrainers.LOGGER.warn(
                "Trainer {}: its location block names no place, so the trainer is never called " +
                    "and its arrival and busy lines are never used. Add a dimension, a biome, a " +
                    "structure, an area, an altitude, a time or a weather to it.",
                id
            )
            return
        }

        if (label.isNullOrBlank()) {
            CobblemonTrainers.LOGGER.warn(
                "Trainer {}: its location block is empty, so it does nothing at all. Give it a " +
                    "label to say where the trainer is, or a place to make them callable.",
                id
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

        private fun warn(id: ResourceLocation, field: String, value: String?, vararg accepted: String) {
            if (value.isNullOrBlank()) return
            if (accepted.any { it.equals(value, ignoreCase = true) }) return
            CobblemonTrainers.LOGGER.warn(
                "Trainer {}: unknown {} '{}'. Ignoring it. Expected one of: {}",
                id, field, value, accepted.joinToString(", ")
            )
        }
    }
}
