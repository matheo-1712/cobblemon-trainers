package matheo1712.cobbletrainers.league

import com.cobblemon.mod.common.api.dialogue.DialoguePage
import com.cobblemon.mod.common.entity.npc.NPCEntity
import com.cobblemon.mod.common.util.isInBattle
import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.dialogue.DialogueBox
import matheo1712.cobbletrainers.dialogue.DialogueBox.choice
import matheo1712.cobbletrainers.dialogue.DialogueBox.close
import matheo1712.cobbletrainers.dialogue.DialogueBox.closing
import matheo1712.cobbletrainers.dialogue.DialogueBox.option
import matheo1712.cobbletrainers.dialogue.DialogueBox.page
import matheo1712.cobbletrainers.dialogue.DialogueBox.said
import matheo1712.cobbletrainers.dialogue.DialogueBox.translate
import matheo1712.cobbletrainers.dialogue.DialogueBox.turnTo
import matheo1712.cobbletrainers.trainers.TrainerAspects
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer

/**
 * Everything a league's host says, in the same Cobblemon box a trainer talks in - see
 * [matheo1712.cobbletrainers.dialogue.TrainerDialogue] for why it is built in Kotlin, per
 * player, rather than read from a `dialogues/` file.
 *
 * Three moments: signing up, the pause between two battles, and the congratulations. The rules
 * stay in [LeagueRuns]; this only stages what it has decided.
 */
object LeagueDialogue {

    /** Opens the box a right-click on a host leads to. */
    fun greet(host: NPCEntity, player: ServerPlayer) {
        val league = TrainerAspects.LEAGUE_HOST.read(host.aspects)?.let(TrainerLeagues::get)
        // A host whose league a pack no longer provides has nothing to offer, and says so
        // rather than standing there mute.
        if (league == null) {
            player.sendSystemMessage(CobblemonTrainers.lang("chat.league.unknown").withStyle(ChatFormatting.GRAY))
            return
        }
        // The battle interface is on their screen: a box over it would say nothing useful.
        if (player.isInBattle()) return

        val refusal = LeagueRuns.refusal(player, league)
        if (refusal.isNotEmpty()) return open(host, player, league, said("refusal", refusal))

        val messages = league.definition.host.messages
        val decline = translate(messages.decline)?.let { said("decline", listOf(it)) }
        val greeting = translate(messages.greeting)
            ?: CobblemonTrainers.lang(
                "dialogue.league.greeting",
                Component.translatable(league.displayName),
                league.members.size
            )

        val buttons = choice(
            option("enter", closing { LeagueRuns.start(player, league, host) }),
            option("cancel", decline?.let(::turnTo) ?: close())
        )
        open(host, player, league, page("greeting", listOf(greeting), buttons), decline)
    }

    /**
     * The pause between two battles: where the player stands, who is next, and the one moment
     * they can walk away.
     */
    fun between(
        host: NPCEntity,
        player: ServerPlayer,
        league: LeagueEntry,
        won: Int,
        next: Component,
        onContinue: () -> Unit,
        onForfeit: () -> Unit
    ) {
        val lines = listOfNotNull(
            translate(league.definition.host.messages.between),
            CobblemonTrainers.lang("dialogue.league.between", won, league.members.size, next)
        )
        val buttons = choice(option("continue", closing(onContinue)), option("forfeit", closing(onForfeit)))
        open(host, player, league, page("between", lines, buttons))
    }

    /** The host's word once the last trainer is beaten. */
    fun congratulate(host: NPCEntity, player: ServerPlayer, league: LeagueEntry) {
        val line = translate(league.definition.host.messages.win)
            ?: CobblemonTrainers.lang("dialogue.league.completed", Component.translatable(league.displayName))
        open(host, player, league, said("completed", listOf(line)))
    }

    private fun open(host: NPCEntity, player: ServerPlayer, league: LeagueEntry, vararg pages: DialoguePage?) =
        DialogueBox.open(host, player, league.hostName, pages.filterNotNull())
}
