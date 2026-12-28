package matheo1712.cobbletrainers.league

import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.DatapackFiles
import matheo1712.cobbletrainers.battle.TrainerBattleFormats
import matheo1712.cobbletrainers.config.ServerConfigFile
import matheo1712.cobbletrainers.trainers.TrainerRegistry
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.packs.resources.ResourceManager

/**
 * In-memory registry of the leagues, filled from datapacks like the trainers and the intros.
 *
 * Any pack may provide `data/<namespace>/cobblemontrainers/leagues/<path>.json`. A league names
 * trainers, so it is read **after** [TrainerRegistry]: one that names a trainer no pack
 * provides is dropped whole, with a word in the log - a league missing a link cannot be
 * finished, and a league nobody can finish is worse than none.
 *
 * Being named by a league changes nothing about a trainer. The league spawns its own copy when
 * that trainer's turn comes; one standing elsewhere in the world is still an ordinary trainer.
 */
object TrainerLeagues {

    /** Directory scanned inside datapacks, under [CobblemonTrainers.DATAPACK_ROOT]. */
    const val DATAPACK_DIRECTORY = "${CobblemonTrainers.DATAPACK_ROOT}/leagues"

    private val leagues = mutableMapOf<ResourceLocation, LeagueEntry>()

    fun reload(manager: ResourceManager) {
        leagues.clear()

        DatapackFiles.load(manager, DATAPACK_DIRECTORY, TrainerLeague::class.java) { id, definition ->
            resolve(id, definition)?.let { leagues[id] = it }
        }

        CobblemonTrainers.LOGGER.info(
            "Loaded {} league(s): {}",
            leagues.size,
            leagues.keys.joinToString(", ")
        )
    }

    /**
     * Turns the names a pack wrote into trainers, or null when the league cannot stand.
     *
     * Everything that would make it unfinishable is refused here, at load, where the pack's
     * author reads their log - never in front of a player three battles in.
     */
    private fun resolve(id: ResourceLocation, definition: TrainerLeague): LeagueEntry? {
        // A bare path is one of the league's own pack.
        val members = definition.trainers.map { declared ->
            val trainerId = DatapackFiles.idOf(declared, id.namespace)
            if (trainerId == null || TrainerRegistry.get(trainerId) == null) {
                CobblemonTrainers.LOGGER.error(
                    "League {} names the trainer '{}', which no datapack provides: the league is ignored",
                    id, declared
                )
                return null
            }
            trainerId
        }

        if (members.isEmpty()) {
            CobblemonTrainers.LOGGER.error("League {} names no trainer: the league is ignored", id)
            return null
        }

        definition.host.skin.validate(id)

        // Such a format battles on healed copies: what happens to them never reaches the real
        // team, so there is nothing to carry into the next battle.
        for (trainerId in members.distinct()) {
            val format = TrainerRegistry.get(trainerId)?.battle?.format ?: continue
            if (TrainerBattleFormats.isLevelAdjusting(format)) {
                CobblemonTrainers.LOGGER.warn(
                    "League {}: {} battles in '{}', which heals both sides - the damage of that battle is not carried over",
                    id, trainerId, format
                )
            }
        }

        return LeagueEntry(id, definition, members)
    }

    fun get(id: ResourceLocation): LeagueEntry? = leagues[id]

    /**
     * Whether the admin closed that league, by disabling its pack or any trainer in it: it could
     * not be finished, the same reason [resolve] drops one missing a trainer.
     */
    fun isClosed(league: LeagueEntry): Boolean =
        league.id.namespace in ServerConfigFile.current.disabled.packs || league.members.any(TrainerRegistry::isDisabled)

    fun ids(): Set<ResourceLocation> = leagues.keys.toSet()

    /**
     * Resolves the ID typed in a command, the way [TrainerRegistry.resolveId] does: Brigadier
     * hands a bare name over under the `minecraft` namespace, so that one is matched on its path.
     */
    fun resolveId(input: ResourceLocation): ResourceLocation? {
        if (input in leagues) return input
        if (input.namespace != ResourceLocation.DEFAULT_NAMESPACE) return null
        return leagues.keys.firstOrNull { it.path == input.path }
    }
}
