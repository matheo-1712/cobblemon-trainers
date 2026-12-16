package matheo1712.cobbletrainers.battle.ai

import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import matheo1712.cobbletrainers.CobblemonTrainers
import net.minecraft.ChatFormatting
import net.minecraft.server.level.ServerPlayer
import java.util.UUID

/**
 * The `/cobblemontrainers debugai` switch: sends the reasoning of [TrainerBattleAI] to the
 * players who asked for it, as it happens.
 *
 * Thresholds like `MATCHUP_GAIN_REQUIRED` cannot be tuned by feel - a refused switch and a
 * switch nobody proposed look exactly alike from the other side of the battle. This turns each
 * correction into a chat line naming what was refused and what replaced it, so a bad threshold
 * shows itself in one fight instead of a session.
 *
 * The set is in memory only: a debug switch that survived a restart would keep spamming someone
 * who has long forgotten turning it on.
 */
object TrainerAiDebug {

    private val watchers = mutableSetOf<UUID>()

    /** Flips the switch for [player] and returns its new state. */
    fun toggle(player: ServerPlayer): Boolean =
        if (!watchers.remove(player.uuid)) {
            watchers.add(player.uuid)
            true
        } else {
            false
        }

    /**
     * Logs what the AI did to [pokemon] and why, at debug level, and sends it to the players of
     * [battle] who have the switch on. The chat line is only built when someone is listening:
     * every correction of every battle comes through here.
     */
    fun note(battle: PokemonBattle, pokemon: String, detail: String) {
        CobblemonTrainers.LOGGER.debug("Trainer AI: {}", detail)
        if (watchers.isEmpty()) return

        val line = CobblemonTrainers.lang("chat.ai_debug", "$pokemon: $detail").withStyle(ChatFormatting.DARK_GRAY)
        battle.players.filter { it.uuid in watchers }.forEach { it.sendSystemMessage(line) }
    }
}
