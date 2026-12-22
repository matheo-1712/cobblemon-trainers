package matheo1712.cobbletrainers.trainers

import matheo1712.cobbletrainers.CobblemonTrainers
import net.minecraft.core.HolderLookup
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.LongTag
import net.minecraft.nbt.StringTag
import net.minecraft.nbt.Tag
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import net.minecraft.util.datafix.DataFixTypes
import net.minecraft.world.level.saveddata.SavedData
import java.util.UUID

/**
 * Remembers which players have already defeated which trainers, so a trainer can refuse a
 * rematch ([TrainerProgressRules.rematch]) and hand out its rewards only once
 * ([TrainerReward.firstWinOnly]).
 *
 * Trainers are keyed by their **datapack ID**, not by the UUID of the spawned entity: beating
 * `mon_pack:champion` beats that trainer, wherever and however many times it stands in the
 * world. Killing one and spawning it again therefore changes nothing.
 *
 * This is world state rather than datapack state, so it lives in a [net.minecraft.world.level.saveddata.SavedData] file
 * (`data/cobblemon_trainers_progress.dat` of the overworld) instead of the datapack-fed
 * [TrainerRegistry]: `/reload` must not wipe what players have already achieved.
 */
class TrainerProgress : SavedData() {

    /** Trainer ID -> UUIDs of the players who have beaten it. */
    private val defeatedBy = mutableMapOf<ResourceLocation, MutableSet<UUID>>()

    /** League ID -> UUIDs of the players who have finished it. */
    private val completedBy = mutableMapOf<ResourceLocation, MutableSet<UUID>>()

    /**
     * Trainer ID -> when each player last beat it, in epoch milliseconds. Only written for a
     * trainer with a [cooldown][TrainerProgressRules.cooldown], so it is no record of who won:
     * [defeatedBy] is.
     */
    private val lastWins = mutableMapOf<ResourceLocation, MutableMap<UUID, Long>>()

    /**
     * Trainer ID -> the team each player last beat it with, for a trainer that draws from a
     * [TrainerTeamPool]. Kept as the Showdown entries rather than as indices: a `/reload` that
     * reorders the pool must not change what a player remembers facing.
     */
    private val facedTeams = mutableMapOf<ResourceLocation, MutableMap<UUID, List<String>>>()

    fun hasDefeated(trainer: ResourceLocation, player: UUID): Boolean =
        defeatedBy[trainer]?.contains(player) == true

    /**
     * Every trainer that player has beaten, including the ones no datapack declares any more.
     * This is what a counting requirement or advancement criterion is scored on.
     */
    fun defeatedTrainersOf(player: UUID): Set<ResourceLocation> =
        defeatedBy.entries.asSequence().filter { player in it.value }.map { it.key }.toSet()

    /** When that player last beat this trainer, or null when it was never timed. */
    fun lastVictory(trainer: ResourceLocation, player: UUID): Long? = lastWins[trainer]?.get(player)

    /**
     * Records a victory.
     *
     * @param at When it was won, in epoch milliseconds, for a trainer with a cooldown. Null for
     *   the others, whose later wins change nothing and need no saving.
     * @return true when this was the player's first win over that trainer.
     */
    fun recordVictory(trainer: ResourceLocation, player: UUID, at: Long? = null): Boolean {
        val firstWin = defeatedBy.getOrPut(trainer) { mutableSetOf() }.add(player)
        if (at != null) lastWins.getOrPut(trainer) { mutableMapOf() }[player] = at
        if (firstWin || at != null) setDirty()
        return firstWin
    }

    /** Remembers the team that player has just beaten. */
    fun recordTeam(trainer: ResourceLocation, player: UUID, team: List<String>) {
        facedTeams.getOrPut(trainer) { mutableMapOf() }[player] = team.toList()
        setDirty()
    }

    /** The team that player last beat this trainer with, or null when none was recorded. */
    fun facedTeam(trainer: ResourceLocation, player: UUID): List<String>? = facedTeams[trainer]?.get(player)

    /**
     * Takes a victory back, for `/defeattrainer … reset`. A trainer nobody has beaten any more
     * drops out of the map rather than keeping an empty set around.
     *
     * @return true when there was something to forget.
     */
    fun forgetVictory(trainer: ResourceLocation, player: UUID): Boolean {
        val players = defeatedBy[trainer] ?: return false
        if (!players.remove(player)) return false
        if (players.isEmpty()) defeatedBy.remove(trainer)
        lastWins.forget(trainer, player)
        facedTeams.forget(trainer, player)
        setDirty()
        return true
    }

    private fun <V> MutableMap<ResourceLocation, MutableMap<UUID, V>>.forget(trainer: ResourceLocation, player: UUID) {
        val players = this[trainer] ?: return
        players.remove(player)
        if (players.isEmpty()) remove(trainer)
    }

    fun hasCompletedLeague(league: ResourceLocation, player: UUID): Boolean =
        completedBy[league]?.contains(player) == true

    /**
     * Records a league seen through to its last trainer. Kept beside the victories rather than
     * derived from them: beating every member one by one, healed in between, is not finishing
     * the league.
     *
     * @return true when this was the player's first time through that league.
     */
    fun recordLeague(league: ResourceLocation, player: UUID): Boolean {
        val first = completedBy.getOrPut(league) { mutableSetOf() }.add(player)
        if (first) setDirty()
        return first
    }

    override fun save(tag: CompoundTag, registries: HolderLookup.Provider): CompoundTag {
        tag.put(DEFEATED_KEY, write(defeatedBy))
        tag.put(LEAGUES_KEY, write(completedBy))
        tag.put(LAST_WINS_KEY, writePerPlayer(lastWins, LongTag::valueOf))
        tag.put(TEAMS_KEY, writePerPlayer(facedTeams) { team ->
            ListTag().apply { team.forEach { add(StringTag.valueOf(it)) } }
        })
        return tag
    }

    private fun <V> writePerPlayer(records: Map<ResourceLocation, Map<UUID, V>>, write: (V) -> Tag): CompoundTag {
        val entries = CompoundTag()
        records.forEach { (id, values) ->
            val players = CompoundTag()
            values.forEach { (player, value) -> players.put(player.toString(), write(value)) }
            if (!players.isEmpty) entries.put(id.toString(), players)
        }
        return entries
    }

    private fun write(records: Map<ResourceLocation, Set<UUID>>): CompoundTag {
        val entries = CompoundTag()
        records.forEach { (id, players) ->
            if (players.isEmpty()) return@forEach
            val list = ListTag()
            players.forEach { list.add(StringTag.valueOf(it.toString())) }
            entries.put(id.toString(), list)
        }
        return entries
    }

    companion object {
        /** Name of the file under the overworld's `data/` directory. */
        private const val FILE_NAME = "cobblemon_trainers_progress"

        private const val DEFEATED_KEY = "defeated"
        private const val LEAGUES_KEY = "leagues"
        private const val LAST_WINS_KEY = "last_wins"
        private const val TEAMS_KEY = "faced_teams"

        /**
         * The data fixer type is only consulted when the saved version is older than the
         * current one, so any non-null value is a no-op here - but null is not allowed, the
         * loader dereferences it as soon as the file exists.
         */
        private val FACTORY = SavedData.Factory(
            { TrainerProgress() },
            { tag, _ -> load(tag) },
            DataFixTypes.LEVEL
        )

        fun of(server: MinecraftServer): TrainerProgress =
            server.overworld().dataStorage.computeIfAbsent(FACTORY, FILE_NAME)

        internal fun load(tag: CompoundTag): TrainerProgress {
            val progress = TrainerProgress()
            read(tag.getCompound(DEFEATED_KEY), progress.defeatedBy)
            // Absent from a file written before leagues existed, which reads as an empty one.
            read(tag.getCompound(LEAGUES_KEY), progress.completedBy)
            readPerPlayer(tag.getCompound(LAST_WINS_KEY), progress.lastWins) { players, key -> players.getLong(key) }
            readPerPlayer(tag.getCompound(TEAMS_KEY), progress.facedTeams) { players, key ->
                players.getList(key, Tag.TAG_STRING.toInt()).map { it.asString }
            }
            return progress
        }

        private fun read(entries: CompoundTag, into: MutableMap<ResourceLocation, MutableSet<UUID>>) {
            for (key in entries.allKeys) {
                // A trainer that no longer exists in any datapack keeps its entry: the pack may
                // simply be disabled for now, and dropping it would silently reset every player.
                val id = parseId(key) ?: continue

                val players = entries.getList(key, Tag.TAG_STRING.toInt())
                    .mapNotNull { parseUuid(it.asString) }
                if (players.isNotEmpty()) into[id] = players.toMutableSet()
            }
        }

        private fun <V> readPerPlayer(
            entries: CompoundTag,
            into: MutableMap<ResourceLocation, MutableMap<UUID, V>>,
            read: (CompoundTag, String) -> V
        ) {
            for (key in entries.allKeys) {
                val id = parseId(key) ?: continue
                val players = entries.getCompound(key)
                val values = players.allKeys
                    .mapNotNull { raw -> parseUuid(raw)?.let { it to read(players, raw) } }
                if (values.isNotEmpty()) into[id] = values.toMap(mutableMapOf())
            }
        }

        private fun parseId(raw: String): ResourceLocation? =
            ResourceLocation.tryParse(raw).also {
                if (it == null) CobblemonTrainers.LOGGER.warn("Ignoring invalid ID in progress data: {}", raw)
            }

        /** A UUID that no longer parses means a corrupted file: skip it rather than fail the load. */
        private fun parseUuid(raw: String): UUID? =
            try {
                UUID.fromString(raw)
            } catch (e: IllegalArgumentException) {
                CobblemonTrainers.LOGGER.warn("Ignoring invalid UUID in trainer progress: {}", raw)
                null
            }
    }
}
