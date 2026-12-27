package matheo1712.cobbletrainers.client.phone

import matheo1712.cobbletrainers.client.cache.TrainerSkinCache
import matheo1712.cobbletrainers.client.platform.ClientPlatform
import matheo1712.cobbletrainers.phone.CallAnswerPayload
import matheo1712.cobbletrainers.phone.CallTrainerPayload
import matheo1712.cobbletrainers.phone.PhoneTrainer
import net.minecraft.Util
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.network.chat.Component
import net.minecraft.sounds.SoundEvents
import kotlin.math.sqrt

/**
 * A call: it rings, then the trainer answers, or the phone says why they do not.
 *
 * The request leaves at once and the server answers within a tick or two. The ringing only holds
 * the answer back long enough for the call to feel like one.
 */
internal class PhoneCallPage(
    phone: BattlePhoneScreen,
    private val trainer: PhoneTrainer,
    private val from: PhonePage
) : PhonePage(phone) {

    private val startedAt = Util.getMillis()
    private var rings = 0
    private var received: CallAnswerPayload? = null

    /** When the answer was put on screen, null while it rings. */
    private var answeredAt: Long? = null

    private val scroll = PhoneScroll()

    init {
        ClientPlatform.current.send(CallTrainerPayload(trainer.id))
    }

    override fun back() = from

    fun accept(answer: CallAnswerPayload) {
        if (answer.trainerId == trainer.id && answeredAt == null) received = answer
    }

    override fun draw(canvas: PhoneCanvas) {
        val now = Util.getMillis()
        val since = now - startedAt
        if (answeredAt == null) {
            if (since >= SILENCE && received == null) {
                received = CallAnswerPayload(trainer.id, accepted = false, spoken = false, listOf(PhoneText.of("call.silence")))
            }
            if (since >= RINGING && received != null) {
                answeredAt = now
                play(if (received?.accepted == true) 1.6f else 0.6f)
            } else if (since >= rings * RING_EVERY) {
                rings++
                play(1.2f)
            }
        }
        val answer = received?.takeIf { answeredAt != null }
        if (answer?.accepted == true && now - (answeredAt ?: now) >= HANG_UP) return phone.onClose()

        drawCaller(canvas, answer, since)
        if (answer != null) drawAnswer(canvas, answer)

        val label = when {
            answer == null -> PhoneText.of("call.cancel")
            answer.accepted -> PhoneText.of("call.hang_up")
            else -> PhoneText.of("back")
        }
        canvas.button(Area(CENTER - 48, 133, 97, 13), label) {
            // Hanging up on somebody who is coming puts the phone away: they are what to look at.
            if (answer?.accepted == true) phone.onClose() else phone.goBack()
        }
    }

    /** The figure of whoever answers, as a video call would show them. */
    override fun drawTop(canvas: PhoneCanvas, area: Area) {
        val answered = answeredAt
        val seconds = answered?.let { (Util.getMillis() - it) / 1000 }
        phone.top.caller(canvas, area, trainer, seconds, refused = received?.accepted == false)
    }

    private fun drawCaller(canvas: PhoneCanvas, answer: CallAnswerPayload?, since: Long) {
        val theme = canvas.theme
        for (ring in 0 until RINGS) {
            // While it rings they spread outwards; once answered they hold still.
            val spread = if (answer == null) (since % RING_EVERY) * RING_GAP / RING_EVERY.toFloat() else 0f
            disc(canvas, CENTER, FACE_Y, FACE / 2f + 4 + ring * RING_GAP + spread, theme.ring)
        }
        canvas.face(TrainerSkinCache.get(trainer.id), CENTER - FACE / 2, FACE_Y - FACE / 2, FACE)
        canvas.centered(PhoneText.name(trainer), CENTER, 58, theme.title, WIDTH - 20)
        val (state, color) = when {
            answer == null -> PhoneText.of("call.ringing") to theme.dim
            answer.accepted -> PhoneText.of("call.on_line") to PhoneTheme.GOOD
            else -> PhoneText.of("call.refused") to PhoneTheme.BAD
        }
        canvas.centered(state, CENTER, 69, color)
    }

    /** What the trainer says goes in a bubble; what the mod explains is plain text on the screen. */
    private fun drawAnswer(canvas: PhoneCanvas, answer: CallAnswerPayload) {
        val theme = canvas.theme
        val lines = answer.lines.flatMap { canvas.font.split(it, BUBBLE.width - 20) }
        val shown = lines.size.coerceAtMost(BUBBLE_LINES)
        val box = Area(BUBBLE.x, BUBBLE.y, BUBBLE.width, shown * LINE + 9)
        if (answer.spoken) {
            for (row in 0 until 4) canvas.fill(CENTER - row, box.y - 4 + row, row * 2 + 1, 1, theme.bubble)
            canvas.plate(box, theme.bubble, theme.accent)
        } else {
            canvas.plate(box)
        }

        val view = Area(box.x + 6, box.y + 5, box.width - 16, shown * LINE)
        scroll.update(canvas, view, lines.size * LINE)
        canvas.clipped(view) {
            lines.forEachIndexed { index, line ->
                canvas.line(
                    line, view.x, view.y + index * LINE - scroll.offset + 1,
                    if (answer.spoken) theme.ink else theme.text, shadow = !answer.spoken
                )
            }
        }
    }

    /** A filled circle, one row at a time: the interface has no shape rounder than a rectangle. */
    private fun disc(canvas: PhoneCanvas, x: Int, y: Int, radius: Float, color: Int) {
        for (row in -radius.toInt()..radius.toInt()) {
            val half = sqrt(radius * radius - row * row).toInt()
            canvas.fill(x - half, y + row, half * 2, 1, color)
        }
    }

    private fun play(pitch: Float) = Minecraft.getInstance().soundManager
        .play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), pitch, 0.5f))

    override fun wheel(steps: Double) = scroll.wheel(steps)

    override fun drag(mouseY: Int) {
        scroll.drag(mouseY)
    }

    override fun release() = scroll.release()

    private companion object {
        const val CENTER = WIDTH / 2
        const val FACE = 32
        const val FACE_Y = 34
        const val RINGS = 3
        const val RING_GAP = 6
        const val LINE = 11
        const val BUBBLE_LINES = 3
        val BUBBLE = Area(24, 83, 261, 0)

        // Milliseconds.
        const val RINGING = 1200L
        const val RING_EVERY = 600L
        const val SILENCE = 10_000L
        const val HANG_UP = 4000L
    }
}
