package matheo1712.cobbletrainers.battle

import com.cobblemon.mod.common.api.battles.model.PokemonBattle
import com.cobblemon.mod.common.api.battles.model.actor.BattleActor
import com.cobblemon.mod.common.battles.BattleRegistry
import com.cobblemon.mod.common.battles.actor.PlayerBattleActor
import matheo1712.cobbletrainers.CobblemonTrainers
import net.minecraft.ChatFormatting
import net.minecraft.server.level.ServerPlayer
import java.util.UUID

/**
 * Whether a trainer is really in a battle.
 *
 * `NPCEntity.battleIds` is not the answer on its own: Cobblemon leaves a closed battle's id there
 * for a few seconds after `PokemonBattle.end()`. A guard that read it alone refused to rebuild
 * the team of a trainer challenged again right away - the level tier stayed the previous one.
 * The registry drops a battle the moment it closes, so an id it no longer holds is no battle.
 */
object TrainerBattleState {

    fun inLiveBattle(
        battleIds: Collection<UUID>,
        isLive: (UUID) -> Boolean = { BattleRegistry.getBattle(it) != null }
    ): Boolean = battleIds.any(isLive)
}

/**
 * The players among these actors who are still in the world.
 *
 * Read from the actors rather than from `battle.players`: that list is a snapshot taken when the
 * battle was built, so it keeps the `ServerPlayer` a reconnection has since replaced, where
 * `PlayerBattleActor.entity` looks the player up by UUID every time. A disconnected player is
 * left out - nothing can be said or given to them.
 */
internal fun Iterable<BattleActor>.onlinePlayers(): List<ServerPlayer> =
    filterIsInstance<PlayerBattleActor>().mapNotNull { it.entity }

/** Stops a trainer battle that cannot go on, telling its players why first. */
internal fun PokemonBattle.stopWith(reasonKey: String) {
    val notice = CobblemonTrainers.lang(reasonKey).withStyle(ChatFormatting.GRAY)
    actors.onlinePlayers().forEach { it.sendSystemMessage(notice) }
    stop()
}
