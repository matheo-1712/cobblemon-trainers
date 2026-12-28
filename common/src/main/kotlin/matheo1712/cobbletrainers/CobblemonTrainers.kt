package matheo1712.cobbletrainers

import matheo1712.cobbletrainers.advancement.LeagueCompletedTrigger
import matheo1712.cobbletrainers.advancement.TrainerDefeatedTrigger
import matheo1712.cobbletrainers.battle.TrainerBattleEventHandler
import matheo1712.cobbletrainers.battle.TrainerBattleInteraction
import matheo1712.cobbletrainers.block.TrainerBlocks
import matheo1712.cobbletrainers.command.TrainerCommands
import matheo1712.cobbletrainers.config.ServerConfigFile
import matheo1712.cobbletrainers.intro.TrainerIntros
import matheo1712.cobbletrainers.league.LeagueRuns
import matheo1712.cobbletrainers.league.TrainerLeagues
import matheo1712.cobbletrainers.life.TrainerLife
import matheo1712.cobbletrainers.network.BattleIntroNetworking
import matheo1712.cobbletrainers.network.BattleLeadNetworking
import matheo1712.cobbletrainers.network.BattleMusicNetworking
import matheo1712.cobbletrainers.network.TrainerChallengeNetworking
import matheo1712.cobbletrainers.network.TrainerSightingsNetworking
import matheo1712.cobbletrainers.network.TrainerSkinNetworking
import matheo1712.cobbletrainers.network.TrainerSpawnerNetworking
import matheo1712.cobbletrainers.phone.BattlePhoneItems
import matheo1712.cobbletrainers.phone.BattlePhoneNetworking
import matheo1712.cobbletrainers.platform.Platform
import matheo1712.cobbletrainers.trainers.TrainerCalls
import matheo1712.cobbletrainers.trainers.TrainerEntityRules
import matheo1712.cobbletrainers.trainers.TrainerGaze
import matheo1712.cobbletrainers.trainers.TrainerRegistry
import matheo1712.cobbletrainers.trainers.TrainerSkins
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.packs.PackType
import net.minecraft.server.packs.resources.ResourceManager
import org.slf4j.Logger
import org.slf4j.LoggerFactory

/**
 * Main entrypoint of the Cobblemon Trainers mod.
 *
 * The mod adds configurable Pokémon trainers to Cobblemon. Trainers are declared in
 * datapacks, at `data/<namespace>/cobblemontrainers/trainers/<path>.json`, where the folder a
 * file sits in is its category.
 *
 * Features:
 * - Showdown-formatted teams
 * - Skins: a Minecraft player (by username or UUID), or an image shipped in a pack
 * - Dialogue on right-click, in Cobblemon's own box: a greeting, the choice to battle, and
 *   the trainer's word once it is over
 * - Battle music, and a versus screen before the battle for a trainer that asks for one
 * - Item rewards on victory, and one-shot trainers that turn down a rematch
 * - Requirements to challenge a trainer, and an advancement trigger fired by beating one
 * - `/cobblemontrainers spawn <id>` to summon a trainer
 * - `/cobblemontrainers list [player]` to review who has been beaten
 * - `/cobblemontrainers defeat <id|all> [players] [reset]` to record a victory without a battle
 * - `/cobblemontrainers disable` and `enable` to turn off a trainer or a whole pack
 * - A trainer spawner block, which keeps one trainer standing where it is placed
 * - The Battle Phone, an item for every player: who there is to beat, what they give, the
 *   leagues, and a button to call a trainer over
 * - Leagues: a host a player signs up with, then trainers one after the other with no healing
 */
object CobblemonTrainers {

    const val MOD_ID: String = "cobblemon-trainers"

    /**
     * The one folder the mod reads from a datapack, one level under `data/<namespace>/`.
     *
     * Everything a pack declares sits in it, one sub-folder per kind:
     * [trainers][TrainerRegistry.DATAPACK_DIRECTORY],
     * [intros][TrainerIntros.DATAPACK_DIRECTORY] and
     * [leagues][TrainerLeagues.DATAPACK_DIRECTORY]. A pack therefore has one folder to move,
     * and a kind added later costs no new top-level name.
     */
    const val DATAPACK_ROOT = "cobblemontrainers"

    @JvmField
    val LOGGER: Logger = LoggerFactory.getLogger(MOD_ID)

    fun onInitialize() {
        // Before anything that reads a setting.
        ServerConfigFile.reload()

        Platform.current.registerCommands(TrainerCommands::register)

        // Register blocks, items, network and the advancement trigger. The trigger has to be
        // known before datapacks are read, or an advancement using it fails to parse.
        TrainerDefeatedTrigger.register()
        LeagueCompletedTrigger.register()
        TrainerBlocks.register()
        BattlePhoneItems.register()
        BattlePhoneNetworking.register()
        TrainerSpawnerNetworking.register()
        TrainerSkinNetworking.register()
        BattleLeadNetworking.register()
        BattleMusicNetworking.register()
        BattleIntroNetworking.register()
        TrainerSightingsNetworking.register()
        TrainerChallengeNetworking.register()
        TrainerCalls.register()

        Platform.current.registerReloadListener(
            PackType.SERVER_DATA,
            id(DATAPACK_ROOT),
            TrainerReloadListener::onResourceManagerReload
        )

        try {
            TrainerBattleInteraction.register()
            TrainerBattleEventHandler.register()
            // Grouped with the Cobblemon-dependent hooks: it reads NPCEntity like they do.
            TrainerGaze.register()
            TrainerEntityRules.register()
            // After the entity rules: they may move a trainer onto another NPC class on load.
            TrainerLife.register()
            LeagueRuns.register()
        } catch (e: Exception) {
            LOGGER.error("Failed to register battle hooks. Is Cobblemon installed?", e)
        }

        LOGGER.info("Cobblemon Trainers initialized")
    }

    fun id(path: String): ResourceLocation =
        ResourceLocation.fromNamespaceAndPath(MOD_ID, path)

    fun lang(key: String, vararg args: Any): MutableComponent =
        Component.translatable("$MOD_ID.$key", *args)

    /** How many misfiled files [TrainerReloadListener] names before it just counts them. */
    private const val MISFILED_SAMPLE = 5

    private object TrainerReloadListener {

        fun onResourceManagerReload(manager: ResourceManager) {
            // Intros first: a trainer naming one that does not exist is worth a word, and that
            // word can only be said once the intros are in.
            TrainerIntros.reload(manager)
            TrainerRegistry.reload(manager)
            // Leagues last: they name trainers, and one naming a trainer nobody provides is
            // dropped rather than left unfinishable.
            TrainerLeagues.reload(manager)
            warnAboutMisfiledJson(manager)
            // A pack may have changed the image behind a skin name we already resolved.
            TrainerSkins.clearCache()
        }

        /**
         * Names the JSON files of a pack that no registry above could have read.
         *
         * Each kind lives in its own folder of [DATAPACK_ROOT]; a file dropped anywhere else there,
         * or left in the [old intro folder][TrainerIntros.LEGACY_DIRECTORY], is simply never
         * listed. Nothing else would say so - the reload logs a count, and a count of zero
         * looks exactly like a pack that is not installed.
         *
         * Only the first few are named. A whole league filed the old way is hundreds of
         * files, and a warning that long buries the sentence explaining it: the count says
         * how big the problem is, the samples say which pack to go and move.
         */
        private fun warnAboutMisfiledJson(manager: ResourceManager) {
            val json = { location: ResourceLocation -> location.path.endsWith(".json") }
            val read = listOf(
                TrainerRegistry.DATAPACK_DIRECTORY,
                TrainerIntros.DATAPACK_DIRECTORY,
                TrainerLeagues.DATAPACK_DIRECTORY
            ).map { "$it/" }

            val misfiled = manager.listResources(DATAPACK_ROOT, json).keys
                .filterNot { file -> read.any { file.path.startsWith(it) } } +
                manager.listResources(TrainerIntros.LEGACY_DIRECTORY, json).keys

            if (misfiled.isEmpty()) return

            val rest = misfiled.size - MISFILED_SAMPLE
            LOGGER.warn(
                "Ignoring {} file(s) filed outside {}, which is where trainers, intros and leagues are read from: {}{}",
                misfiled.size,
                read.joinToString(", "),
                misfiled.take(MISFILED_SAMPLE).joinToString(", "),
                if (rest > 0) " and $rest more" else ""
            )
        }
    }
}
