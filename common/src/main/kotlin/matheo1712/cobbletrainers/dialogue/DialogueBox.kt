package matheo1712.cobbletrainers.dialogue

import com.cobblemon.mod.common.api.dialogue.ActiveDialogue
import com.cobblemon.mod.common.api.dialogue.Dialogue
import com.cobblemon.mod.common.api.dialogue.DialogueAction
import com.cobblemon.mod.common.api.dialogue.DialogueManager
import com.cobblemon.mod.common.api.dialogue.DialoguePage
import com.cobblemon.mod.common.api.dialogue.DialogueSpeaker
import com.cobblemon.mod.common.api.dialogue.DialogueText
import com.cobblemon.mod.common.api.dialogue.FunctionDialogueAction
import com.cobblemon.mod.common.api.dialogue.ReferenceDialogueFaceProvider
import com.cobblemon.mod.common.api.dialogue.WrappedDialogueText
import com.cobblemon.mod.common.api.dialogue.input.DialogueInput
import com.cobblemon.mod.common.api.dialogue.input.DialogueNoInput
import com.cobblemon.mod.common.api.dialogue.input.DialogueOption
import com.cobblemon.mod.common.api.dialogue.input.DialogueOptionSetInput
import com.cobblemon.mod.common.entity.npc.NPCEntity
import matheo1712.cobbletrainers.CobblemonTrainers
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer

/**
 * The pieces of a Cobblemon dialogue box, as [TrainerDialogue] and
 * [matheo1712.cobbletrainers.league.LeagueDialogue] both assemble it: one speaker - the NPC whose
 * face it shows -, pages of lines, and a row of buttons whose labels are the mod's.
 */
internal object DialogueBox {

    /**
     * The one speaker key of every page. Only the NPC ever talks: a page spoken by the player
     * would be words the mod puts in their mouth.
     */
    private const val SPEAKER = "npc"

    /** Opens [pages] on [player], spoken by [npc] under [name] - a pack's name, so translatable. */
    fun open(npc: NPCEntity, player: ServerPlayer, name: String, pages: List<DialoguePage>) {
        val speaker = DialogueSpeaker(
            name = WrappedDialogueText(Component.translatable(name)),
            // The portrait Cobblemon draws for `q.npc.face(...)`: the entity itself, so the
            // skin the mod applied to it is the one the player sees in the box.
            face = ReferenceDialogueFaceProvider(npc.id, true)
        )
        DialogueManager.startDialogue(player, npc, Dialogue(pages = pages, speakers = mapOf(SPEAKER to speaker)))
    }

    fun page(id: String, lines: List<Component>, input: DialogueInput, escape: DialogueAction? = null): DialoguePage =
        DialoguePage(
            id = id,
            speaker = SPEAKER,
            lines = lines.mapTo(mutableListOf<DialogueText>()) { WrappedDialogueText(it.copy()) },
            input = input
        ).also { page -> escape?.let { page.escapeAction = it } }

    /** A page with nothing to answer: its one way on closes the box. */
    fun said(id: String, lines: List<Component>): DialoguePage = page(id, lines, DialogueNoInput(close()))

    /** A row of buttons, side by side. */
    fun choice(vararg options: DialogueOption): DialogueOptionSetInput =
        DialogueOptionSetInput(options = options.toMutableList(), vertical = false)

    /** One button. Its label is the mod's, never a pack's: a renamed button is one nobody can guess the effect of. */
    fun option(value: String, action: DialogueAction): DialogueOption = DialogueOption(
        text = WrappedDialogueText(CobblemonTrainers.lang("dialogue.option.$value")),
        value = value,
        action = action
    )

    fun close(): DialogueAction = action { it.close() }

    /**
     * Closes the box, then does [then]. Closing first is what Cobblemon's own NPC dialogue does:
     * the box is gone before whatever comes next - a battle interface, another box - takes over.
     */
    fun closing(then: () -> Unit): DialogueAction = action { active ->
        active.close()
        then()
    }

    /** Leads to another page of the same box. */
    fun turnTo(page: DialoguePage): DialogueAction = action { it.setPage(page) }

    fun action(block: (ActiveDialogue) -> Unit): DialogueAction =
        FunctionDialogueAction { active, _ -> block(active) }

    /**
     * A pack's line as a component, or null when it wrote none.
     *
     * Like the trainer name and the requirement messages, the value is a translation key:
     * Minecraft shows an untranslated key as it is written, so plain text keeps working.
     */
    fun translate(message: String?): Component? =
        message?.takeIf { it.isNotBlank() }?.let { Component.translatable(it) }
}
