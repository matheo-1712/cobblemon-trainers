package matheo1712.cobbletrainers.dialogue

import com.cobblemon.mod.common.api.dialogue.Dialogue
import com.cobblemon.mod.common.api.dialogue.DialoguePage
import com.cobblemon.mod.common.api.dialogue.ReferenceDialogueFaceProvider
import com.cobblemon.mod.common.api.dialogue.input.DialogueNoInput
import com.cobblemon.mod.common.api.scheduling.afterOnServer
import com.cobblemon.mod.common.entity.npc.NPCEntity
import com.cobblemon.mod.common.util.activeDialogue
import com.cobblemon.mod.common.util.isInBattle
import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.battle.TrainerBattleInteraction
import matheo1712.cobbletrainers.dialogue.DialogueBox.choice
import matheo1712.cobbletrainers.dialogue.DialogueBox.close
import matheo1712.cobbletrainers.dialogue.DialogueBox.closing
import matheo1712.cobbletrainers.dialogue.DialogueBox.option
import matheo1712.cobbletrainers.dialogue.DialogueBox.page
import matheo1712.cobbletrainers.dialogue.DialogueBox.said
import matheo1712.cobbletrainers.dialogue.DialogueBox.translate
import matheo1712.cobbletrainers.dialogue.DialogueBox.turnTo
import matheo1712.cobbletrainers.trainers.TrainerDefinition
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer

/**
 * Everything a trainer says, drawn in Cobblemon's own dialogue box rather than sent to chat.
 *
 * This is the box Cobblemon's `standard` NPC uses through its `npc-example` dialogue: a
 * portrait, a name plate, the line, and a row of choices. The difference is that nothing here
 * is read from a `dialogues/` JSON. A trainer's lines live in its own file, next to its team
 * and its rewards, and the choices depend on server state - whether the trainer takes
 * rematches, whether the player meets its requirements - which the MoLang of a dialogue file
 * cannot ask about. So the [Dialogue] is built in Kotlin, per player, per interaction.
 *
 * That costs nothing on the wire: `DialogueOpenedPacket` carries the page the player is
 * looking at, not a reference to a registered dialogue, so a box assembled here reaches a
 * plain Cobblemon client exactly like one of theirs - and the mod still ships no dialogue
 * asset of its own.
 *
 * Five moments, none of them mandatory for a pack:
 * - the greeting, on right-click, above the Battle / Cancel row;
 * - the refusal, which replaces the greeting when the trainer will not fight - in the pack's
 *   words for a beaten trainer refusing a rematch, `messages.alreadyDefeated`;
 * - `messages.start`, said after accepting and just before the battle opens;
 * - `messages.decline`, said to whoever presses Cancel;
 * - `messages.win` / `messages.lose`, said once the battle is over;
 * - `messages.hit`, said by an invulnerable trainer to whoever strikes them;
 * - `messages.away`, said in place of the greeting while the trainer is off at a healing machine.
 */
object TrainerDialogue {

    private const val PAGE_GREETING = "greeting"
    private const val PAGE_REFUSAL = "refusal"
    private const val PAGE_ACCEPT = "accept"
    private const val PAGE_DECLINE = "decline"
    private const val PAGE_FAREWELL = "farewell"
    private const val PAGE_HIT = "hit"
    private const val PAGE_AWAY = "away"

    /**
     * Seconds between a battle ending and the trainer's closing words.
     *
     * Without it the box opens over the battle interface while it is still showing the result.
     * A called trainer waits this out: [matheo1712.cobbletrainers.trainers.TrainerCalls] gives
     * them several seconds before sending them home, and holds that off again for as long as
     * [isTalking] answers yes.
     */
    private const val FAREWELL_DELAY_SECONDS = 1F

    /**
     * Opens the box a right-click on a trainer leads to.
     *
     * The trainer's answer is decided here rather than after the choice: one who will not fight
     * says so, instead of greeting the player and offering a button that goes nowhere.
     */
    fun greet(
        npc: NPCEntity,
        player: ServerPlayer,
        trainerId: ResourceLocation,
        definition: TrainerDefinition
    ) {
        val refusal = refusal(npc, player, trainerId, definition)
        val pages = if (refusal.isEmpty()) {
            challengePages(npc, player, trainerId, definition)
        } else {
            listOf(said(PAGE_REFUSAL, refusal))
        }

        DialogueBox.open(npc, player, definition.name, pages)
    }

    /** Why this trainer will not fight this player right now, or an empty list when they will. */
    private fun refusal(
        npc: NPCEntity,
        player: ServerPlayer,
        trainerId: ResourceLocation,
        definition: TrainerDefinition
    ): List<Component> =
        // Asked first: whatever the player may lack, a trainer in a battle cannot fight them now.
        TrainerBattleInteraction.busyRefusal(npc, player, definition)?.let { listOf(it) }
            ?: TrainerBattleInteraction.refusal(player, trainerId, definition)

    /**
     * The player said yes. Everything is asked again: the box stays open for as long as they
     * like, and a key item dropped or a Pokémon swapped out meanwhile would otherwise carry them
     * past a requirement they no longer meet.
     *
     * Refused, they get the very box a right-click would now open. Not for a trainer who is
     * gone, though: the portrait is drawn from the entity, so that one is said in chat by
     * [TrainerBattleInteraction.startBattle].
     */
    private fun accepted(
        npc: NPCEntity,
        player: ServerPlayer,
        trainerId: ResourceLocation,
        definition: TrainerDefinition
    ) {
        if (!TrainerBattleInteraction.isGone(npc, player)) {
            val refusal = refusal(npc, player, trainerId, definition)
            if (refusal.isNotEmpty()) {
                DialogueBox.open(npc, player, definition.name, listOf(said(PAGE_REFUSAL, refusal)))
                return
            }
        }

        TrainerBattleInteraction.startBattle(npc, player, definition)
    }

    /**
     * Opens the box holding the trainer's last word, once their battle is over.
     *
     * Nothing happens for a pack that wrote neither line, and nothing happens either when the
     * player has moved on in the meantime - into another battle, into another conversation, or
     * out of the game entirely.
     */
    fun farewell(npc: NPCEntity, player: ServerPlayer, definition: TrainerDefinition, won: Boolean) {
        val message = translate(if (won) definition.messages.win else definition.messages.lose) ?: return

        afterOnServer(FAREWELL_DELAY_SECONDS) {
            if (npc.isRemoved || player.hasDisconnected() || !player.isAlive) return@afterOnServer
            if (player.isInBattle() || player.activeDialogue != null) return@afterOnServer

            DialogueBox.open(npc, player, definition.name, listOf(said(PAGE_FAREWELL, listOf(message))))
        }
    }

    /**
     * Opens the box an invulnerable trainer answers a blow with - `messages.hit`.
     *
     * Nothing happens for a pack that wrote no line, nor for a player already in a battle or a
     * conversation: a box over the battle interface would hide it, and one over another box
     * would replace what the player was reading. Repeated blows need no cooldown - once the
     * box is open, the player is in it and cannot swing again until they close it.
     */
    fun hit(npc: NPCEntity, player: ServerPlayer, definition: TrainerDefinition) {
        val message = translate(definition.messages.hit) ?: return
        if (player.isInBattle() || player.activeDialogue != null) return

        DialogueBox.open(npc, player, definition.name, listOf(said(PAGE_HIT, listOf(message))))
    }

    /**
     * Opens the box a trainer answers with while they are off healing their team - see
     * [matheo1712.cobbletrainers.life.TrainerHealing]. No Battle button: the challenge waits for
     * them to be back on their post.
     */
    fun away(npc: NPCEntity, player: ServerPlayer, definition: TrainerDefinition) {
        val message = translate(definition.messages.away) ?: CobblemonTrainers.lang("dialogue.away")
        DialogueBox.open(npc, player, definition.name, listOf(said(PAGE_AWAY, listOf(message))))
    }

    /**
     * Whether this player currently has a box open on this trainer's face.
     *
     * The portrait is drawn from the entity - see [ReferenceDialogueFaceProvider] - so a
     * trainer removed while the box is open leaves an empty frame behind. This is what
     * [matheo1712.cobbletrainers.trainers.TrainerCalls] asks before sending a called trainer
     * home. A player who closes the box, or who leaves, stops answering yes on the next check,
     * so nothing here can strand a trainer in the world.
     */
    fun isTalking(player: ServerPlayer, npc: NPCEntity): Boolean =
        player.activeDialogue?.npc === npc

    /**
     * The greeting, plus the pages the pack's `messages.start` and `messages.decline` get when
     * it wrote them. Either one missing simply takes its button straight to what it leads to -
     * the battle, or a closed box.
     */
    private fun challengePages(
        npc: NPCEntity,
        player: ServerPlayer,
        trainerId: ResourceLocation,
        definition: TrainerDefinition
    ): List<DialoguePage> {
        val battle = closing { accepted(npc, player, trainerId, definition) }

        // Escaping out of this page is not a way back out of a challenge already accepted, so
        // it starts the battle like the continue button does.
        val start = translate(definition.messages.start)
        val accept = start?.let { page(PAGE_ACCEPT, listOf(it), DialogueNoInput(battle), escape = battle) }

        // The parting line answers the Cancel *button*, not the escape key: pressing escape is
        // asking to be out of the box, and holding someone there to be talked at is the one
        // thing it must not do. The default escape action of the greeting page closes, so
        // nothing has to be written here for that.
        val decline = translate(definition.messages.decline)?.let { said(PAGE_DECLINE, listOf(it)) }

        val greeting = translate(definition.messages.greeting) ?: CobblemonTrainers.lang("dialogue.greeting")
        val buttons = choice(
            option("battle", accept?.let(::turnTo) ?: battle),
            option("cancel", decline?.let(::turnTo) ?: close())
        )

        return listOfNotNull(page(PAGE_GREETING, listOf(greeting), buttons), accept, decline)
    }
}
