package matheo1712.cobbletrainers.client.phone

import com.cobblemon.mod.common.CobblemonItems
import com.cobblemon.mod.common.util.math.fromEulerXYZDegrees
import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.battle.TrainerBattleMusic
import matheo1712.cobbletrainers.client.ClientBattleMusic
import matheo1712.cobbletrainers.client.gui.IntroModels
import matheo1712.cobbletrainers.phone.PhoneStatus
import matheo1712.cobbletrainers.phone.PhoneTrainer
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.FormattedCharSequence
import net.minecraft.world.item.ItemStack
import org.joml.Quaternionf
import org.joml.Vector3f

/**
 * Everything the phone knows of one trainer: who they are, what they fight with, what they give,
 * and what stands between the player and the battle.
 *
 * @param from The page this one was opened from, where "back" leads.
 */
internal class PhoneTrainerPage(
    phone: BattlePhoneScreen,
    private val trainer: PhoneTrainer,
    private val from: PhonePage
) : PhonePage(phone) {

    private val scroll = PhoneScroll()
    private var previewing = false

    override fun back() = from

    override fun draw(canvas: PhoneCanvas) {
        titleBar(canvas, PhoneText.name(trainer), PhoneText.level(trainer))

        canvas.plate(FIGURE)
        phone.figure.draw(canvas, trainer, Area(FIGURE.x + 1, FIGURE.y + 1, FIGURE.width - 2, FIGURE.height - 2))
        canvas.marker(PAD, 132, trainer.defeated)
        canvas.text(PhoneText.status(trainer.status(phone.elapsed)), 23, 135, canvas.theme.text, FIGURE.right - 23)

        drawTeam(canvas)
        drawRewards(canvas)
        drawInfo(canvas)
        drawButtons(canvas)
    }

    /** Their team is below, so the player's own goes above: the two are what one compares. */
    override fun drawTop(canvas: PhoneCanvas, area: Area) =
        phone.top.party(canvas, area, against = trainer.level.takeIf { trainer.adjustedLevel == 0 })

    private fun drawTeam(canvas: PhoneCanvas) {
        val theme = canvas.theme
        canvas.text(PhoneText.of("team"), LEFT, 21, theme.accent)
        canvas.rightAligned(PhoneText.of("team.size", trainer.teamSize, PhoneText.of("format.${trainer.slots}")), RIGHT, 21, theme.dim)

        // Nothing is asked for a trainer still to be beaten: a ball for each Pokémon is all there
        // is to know, and the server would not say more.
        val team = if (trainer.defeated) PhoneTeamCache.get(trainer.id) else null
        for (index in 0 until TEAM_SIZE) {
            val area = Area(LEFT + index * TEAM_STEP, 31, TEAM_SLOT, TEAM_SLOT)
            canvas.slot(area.x, area.y, TEAM_SLOT)
            if (index >= trainer.teamSize) continue

            val member = team?.getOrNull(index)
            if (member == null) {
                canvas.graphics.renderItem(BALL, area.x + (TEAM_SLOT - 16) / 2, area.y + (TEAM_SLOT - 16) / 2)
                if (canvas.hovers(area) && !trainer.defeated) canvas.tooltip = listOf(PhoneText.of("team.unknown"))
                continue
            }
            IntroModels.drawPokemon(
                canvas.graphics, member.pokemon, member.state, Quaternionf().fromEulerXYZDegrees(MODEL_ROTATION),
                area.x + TEAM_SLOT / 2f, area.y + TEAM_SLOT / 2f, TEAM_SLOT - 6f, canvas.partialTick
            )
            if (canvas.hovers(area)) canvas.tooltip = listOf(PhoneText.of("pokemon", member.name, member.level))
        }
    }

    private fun drawRewards(canvas: PhoneCanvas) {
        canvas.text(PhoneText.of("rewards"), LEFT, REWARDS_Y + 8, canvas.theme.accent)
        if (trainer.rewards.isEmpty()) canvas.rightAligned(PhoneText.of("rewards.none"), RIGHT, REWARDS_Y + 8, canvas.theme.dim)
        else rewardsRight(canvas, trainer.rewards, REWARDS_Y, REWARD_CELLS)
    }

    private fun drawInfo(canvas: PhoneCanvas) {
        canvas.plate(INFO)
        val view = Area(INFO.x + 5, INFO.y + 2, INFO.width - 14, INFO.height - 4)
        val lines = info(canvas)
        scroll.update(canvas, view, lines.size * LINE)
        canvas.clipped(view) {
            lines.forEachIndexed { index, (line, color) ->
                canvas.line(line, view.x, view.y + index * LINE + 1 - scroll.offset, color)
            }
        }
    }

    /** What matters first comes first: what bars the way, then where to go, then the rest. */
    private fun info(canvas: PhoneCanvas): List<Pair<FormattedCharSequence, Int>> {
        val theme = canvas.theme
        val status = trainer.status(phone.elapsed)
        val told = buildList<Pair<Component, Int>> {
            if (trainer.requirements.isNotEmpty() && status != PhoneStatus.DONE) {
                add(PhoneText.of(if (trainer.locked) "info.locked" else "info.team") to PhoneTheme.BAD)
                trainer.requirements.forEach { add(CobblemonTrainers.lang("requirement.line", it) to theme.text) }
            }
            when (status) {
                PhoneStatus.RESTING -> add(PhoneText.resting(trainer, phone.elapsed) to PhoneTheme.WAIT)
                PhoneStatus.DONE -> add(PhoneText.of("info.done") to theme.dim)
                else -> {}
            }
            trainer.location?.let { add(PhoneText.place(trainer, it, theme)) }
            if (!trainer.callable) add(PhoneText.of("info.not_callable") to theme.dim)
            trainer.rules.forEach { add(it to PhoneTheme.GOOD) }
            if (trainer.adjustedLevel > 0) add(PhoneText.of("info.adjusted", trainer.adjustedLevel) to theme.dim)
            if (trainer.heal.isNotEmpty()) add(PhoneText.of("info.heal.${trainer.heal}") to theme.dim)
        }.ifEmpty { listOf(PhoneText.of("info.none") to theme.dim) }
        return told.flatMap { (text, color) -> canvas.font.split(text, INFO.width - 14).map { it to color } }
    }

    private fun drawButtons(canvas: PhoneCanvas) {
        // A preview ends by itself as much as by the button, or under a battle's own theme.
        if (previewing && !ClientBattleMusic.isPreviewPlaying()) previewing = false
        val track = trainer.music?.let(ResourceLocation::tryParse)
        val busy = ClientBattleMusic.isPlaying() && !ClientBattleMusic.isPreviewPlaying()
        canvas.button(
            Area(LEFT, 133, BUTTON, 13),
            PhoneText.of(if (previewing) "music.stop" else "music.play"),
            enabled = track != null && !busy,
            hint = when {
                !trainer.defeated -> PhoneText.of("music.secret")
                track == null -> PhoneText.of("music.none")
                busy -> PhoneText.of("music.busy")
                else -> null
            }
        ) {
            if (previewing) stopMusic()
            else if (track != null) previewing = ClientBattleMusic.playPreview(track, TrainerBattleMusic.VOLUME, TrainerBattleMusic.PITCH)
        }

        val refusal = whyNoCall()
        canvas.button(Area(RIGHT - BUTTON, 133, BUTTON, 13), PhoneText.of("call"), enabled = refusal == null, hint = refusal) {
            phone.call(trainer)
        }
    }

    /** Why calling would come to nothing, or null when it is worth a try. The server decides anyway. */
    private fun whyNoCall(): Component? = when {
        !trainer.callable -> PhoneText.of("call.never")
        else -> when (trainer.status(phone.elapsed)) {
            PhoneStatus.LOCKED -> PhoneText.of("call.locked")
            PhoneStatus.TEAM_REFUSED -> PhoneText.of("call.team")
            PhoneStatus.RESTING -> PhoneText.resting(trainer, phone.elapsed)
            PhoneStatus.DONE -> PhoneText.of("info.done")
            PhoneStatus.OPEN, PhoneStatus.REMATCH ->
                if (trainer.here) null
                else trainer.location?.let { PhoneText.of("call.elsewhere", it) } ?: PhoneText.of("call.elsewhere.unknown")
        }
    }

    private fun stopMusic() {
        if (previewing) ClientBattleMusic.stopPreview()
        previewing = false
    }

    override fun wheel(steps: Double) = scroll.wheel(steps)

    override fun drag(mouseY: Int) {
        scroll.drag(mouseY)
    }

    override fun release() = scroll.release()

    override fun step(by: Int): (() -> Unit)? {
        // From a league the neighbours would be those of the roster, which is not where one is.
        val shown = phone.roster.takeIf { from === it }?.shown ?: return null
        val index = shown.indexOfFirst { it.id == trainer.id }
        val next = shown.takeIf { index >= 0 }?.getOrNull(index + by) ?: return null
        return { phone.show(next) }
    }

    override fun left() = stopMusic()

    private companion object {
        val FIGURE = Area(PAD, 22, 86, 107)
        val INFO = Area(LEFT, 85, RIGHT - LEFT, 44)
        const val LEFT = 96
        const val BUTTON = 102
        const val REWARDS_Y = 59
        const val LINE = 10

        const val TEAM_SIZE = 6
        const val TEAM_SLOT = 26
        const val TEAM_STEP = (RIGHT - LEFT - TEAM_SLOT) / (TEAM_SIZE - 1)
        const val REWARD_CELLS = 5
        val MODEL_ROTATION = Vector3f(13f, 35f, 0f)
        val BALL: ItemStack by lazy { ItemStack(CobblemonItems.POKE_BALL) }
    }
}
