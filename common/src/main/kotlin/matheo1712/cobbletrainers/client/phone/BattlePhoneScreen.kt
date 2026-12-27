package matheo1712.cobbletrainers.client.phone

import com.cobblemon.mod.common.CobblemonItems
import matheo1712.cobbletrainers.phone.CallAnswerPayload
import matheo1712.cobbletrainers.phone.OpenBattlePhonePayload
import matheo1712.cobbletrainers.phone.PhoneTrainer
import net.minecraft.Util
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.network.chat.Component
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.item.ItemStack
import org.lwjgl.glfw.GLFW
import kotlin.math.floor

/**
 * The battle phone, held open: a page on the lower screen, what goes with it on the upper one,
 * and two tabs on the side.
 *
 * One acts below and looks above - see [PhoneTopScreen]. How the phone is cut to fit the window,
 * and how it opens, is [PhoneShape]'s business.
 */
internal class BattlePhoneScreen(payload: OpenBattlePhonePayload) : Screen(PhoneText.of("title")) {

    private val theme = PhoneTheme(payload.color)
    private val openedAt = Util.getMillis()
    private val trainers = payload.trainers.associateBy { it.id }

    /** Milliseconds since the server made the listing, which is when the phone was opened. */
    val elapsed: Long get() = Util.getMillis() - openedAt

    val figure = PhoneFigure()
    val top = PhoneTopScreen(this, payload)
    val roster = PhoneRosterPage(this, payload.trainers)
    private val leagues = PhoneLeaguesPage(this, payload.leagues)

    private var page: PhonePage = firstPage()

    init {
        play(SoundEvents.SPYGLASS_USE)
    }

    /** The last frame drawn: what a click is looked up in. */
    private var canvas: PhoneCanvas? = null

    private var scale = 1f
    private var left = 0f
    private var bodyTop = 0f

    /** How far under its place the phone is, while it comes up or goes away. */
    private var drop = 0f

    /** How open the phone is, 0 to 1. Closing plays the same film backwards from where it was. */
    private var progress = 0f
    private var lastFrame: Long? = null
    private var closing = false

    private fun firstPage(): PhonePage {
        if (PhoneMemory.onLeagues) return leagues
        val trainer = PhoneMemory.trainer?.takeIf { PhoneMemory.onTrainer }?.let(trainers::get)
        return trainer?.let { PhoneTrainerPage(this, it, roster) } ?: roster
    }

    // ------------------------------------------------------------- navigation

    /** The page on show, then each one "back" would lead to, down to the tab it all started from. */
    private fun path(): Sequence<PhonePage> = generateSequence(page) { it.back() }

    fun trainer(id: String): PhoneTrainer? = trainers[id]

    fun show(trainer: PhoneTrainer) {
        // Walking from one trainer to the next keeps "back" where it was.
        val from = page.takeUnless { it is PhoneTrainerPage } ?: page.back() ?: roster
        PhoneMemory.trainer = trainer.id
        open(PhoneTrainerPage(this, trainer, from))
    }

    fun call(trainer: PhoneTrainer) {
        PhoneMemory.trainer = trainer.id
        open(PhoneCallPage(this, trainer, page))
    }

    fun answer(answer: CallAnswerPayload) {
        (page as? PhoneCallPage)?.accept(answer)
    }

    fun goBack() {
        page.back()?.let(::open)
    }

    fun open(next: PhonePage) {
        if (next === page) return
        page.left()
        page = next
        // A call made from a trainer's page counts as being on it: that is where it goes back to.
        val path = path()
        PhoneMemory.onTrainer = path.any { it is PhoneTrainerPage && it.back() === roster }
        PhoneMemory.onLeagues = path.last() === leagues
    }

    override fun removed() {
        page.left()
        figure.release()
        super.removed()
    }

    override fun isPauseScreen() = false

    // ------------------------------------------------------------- drawing

    override fun init() {
        scale = minOf(
            1f,
            (width - MARGIN) / PhoneShape.WIDTH.toFloat(),
            (height - MARGIN) / PhoneShape.HEIGHT.toFloat()
        )
        // On whole pixels, or an unscaled phone would be as blurred as a shrunk one.
        left = floor((width - PhoneShape.WIDTH * scale) / 2)
        bodyTop = floor((height - PhoneShape.HEIGHT * scale) / 2)
    }

    /** Moves the phone by one frame: open unless it is being put away. */
    private fun advance() {
        val now = Util.getMillis()
        val step = (now - (lastFrame ?: now)).coerceAtMost(PhoneShape.LONGEST_FRAME)
        lastFrame = now
        progress = (progress + if (closing) -step / PhoneShape.CLOSING else step / PhoneShape.OPENING).coerceIn(0f, 1f)
    }

    override fun render(guiGraphics: GuiGraphics, mouseX: Int, mouseY: Int, partialTick: Float) {
        super.render(guiGraphics, mouseX, mouseY, partialTick)

        advance()
        // Held for the frame: the scissor and the mouse have to agree with what is drawn.
        drop = floor(PhoneShape.drop(progress) * (height - bodyTop))
        val canvas = PhoneCanvas(
            guiGraphics, font, theme, localX(mouseX.toDouble()), localY(mouseY.toDouble()), partialTick
        ) { x, y -> Pair(floor(originX + x * scale).toInt(), floor(originY + y * scale).toInt()) }

        val pose = guiGraphics.pose()
        pose.pushPose()
        pose.translate(originX, originY, 0f)
        pose.scale(scale, scale, 1f)
        drawPhone(canvas, PhoneShape.angle(progress), PhoneShape.light(progress))
        pose.popPose()
        this.canvas = canvas

        if (canvas.tooltip.isNotEmpty() && progress >= 1f) {
            guiGraphics.renderComponentTooltip(font, canvas.tooltip, mouseX, mouseY)
        }
    }

    private fun drawPhone(canvas: PhoneCanvas, angle: Float, light: Float) {
        val lower = PhoneShell.LOWER
        canvas.fill(lower.x, lower.y, lower.width, lower.height, theme.screen)
        page.draw(canvas)

        // The upper screen only exists once the lid stands still: text cannot turn with it.
        val upper = PhoneShell.UPPER.takeIf { angle == 0f }
        if (upper != null) {
            canvas.fill(upper.x, upper.y, upper.width, upper.height, theme.screen)
            page.drawTop(canvas, upper)
            PhoneShell.drawLid(canvas, 0f)
        }
        PhoneShell.drawBody(canvas)
        drawTabs(canvas)
        drawSteps(canvas)
        if (light >= 1f) return PhoneShell.drawHinge(canvas)

        // Over the items and the models of the pages, which are drawn well in front of them.
        val pose = canvas.graphics.pose()
        pose.pushPose()
        pose.translate(0f, 0f, 400f)
        val dark = ((1 - light) * 255).toInt() shl 24 or (theme.well and 0xFFFFFF)
        listOfNotNull(lower, upper).forEach { canvas.fill(it.x, it.y, it.width, it.height, dark) }
        if (upper == null) PhoneShell.drawLid(canvas, angle)
        PhoneShell.drawHinge(canvas)
        pose.popPose()
    }

    override fun onClose() {
        // Asked twice, it goes at once: nobody has to wait for an animation.
        if (closing) return super.onClose()
        closing = true
        play(SoundEvents.SPYGLASS_STOP_USING)
    }

    override fun tick() {
        if (closing && progress <= 0f) super.onClose()
    }

    private fun drawTabs(canvas: PhoneCanvas) {
        val current = path().last()
        listOf(
            Triple(roster, ROSTER_ICON, "tab.trainers"),
            Triple(leagues, LEAGUES_ICON, "tab.leagues")
        ).forEachIndexed { index, (tab, icon, label) ->
            val area = Area(TAB_X, TAB_Y + index * TAB_STEP, PhoneCanvas.SLOT, PhoneCanvas.SLOT)
            canvas.item(icon, area.x, area.y, area.width)
            val hovered = canvas.zone(area) { open(tab) }
            if (hovered || tab === current) canvas.outline(area.x, area.y, area.width, selected = tab === current)
            if (hovered) canvas.tooltip = listOf(PhoneText.of(label))
        }
    }

    /** The twin of the tabs, on the other side: the previous and the next of whatever is on show. */
    private fun drawSteps(canvas: PhoneCanvas) {
        listOf(-1, 1).forEachIndexed { index, by ->
            val area = Area(STEP_X, TAB_Y + index * TAB_STEP, PhoneCanvas.SLOT, PhoneCanvas.SLOT)
            val step = page.step(by)
            val hovered = step != null && canvas.zone(area, step)
            canvas.slot(area.x, area.y, area.width)
            canvas.arrow(
                area.x + (area.width - PhoneCanvas.ARROW_WIDTH) / 2, area.y + (area.height - PhoneCanvas.ARROW_HEIGHT) / 2,
                left = by < 0, lit = hovered
            )
            if (step == null) canvas.fill(area.x + 1, area.y + 1, area.width - 2, area.height - 2, theme.veil)
            if (!hovered) return@forEachIndexed
            canvas.outline(area.x, area.y, area.width, selected = false)
            canvas.tooltip = listOf(PhoneText.of(if (by < 0) "previous" else "next"))
        }
    }

    private val originX get() = left + PhoneShape.SIDE * scale
    /** The corner of the lower screen, in the window. */
    private val originY get() = bodyTop + drop + (PhoneShape.LID_HEIGHT - PhoneShape.HINGE_Y) * scale
    private fun localX(x: Double) = floor((x - originX) / scale).toInt()
    private fun localY(y: Double) = floor((y - originY) / scale).toInt()

    // ------------------------------------------------------------- input

    override fun mouseClicked(mouseX: Double, mouseY: Double, button: Int): Boolean {
        if (closing) return true
        when (button) {
            GLFW.GLFW_MOUSE_BUTTON_LEFT -> {
                page.unfocus()
                val action = canvas?.actionAt(localX(mouseX), localY(mouseY)) ?: return false
                click()
                action()
            }
            GLFW.GLFW_MOUSE_BUTTON_RIGHT, MOUSE_BACK -> {
                if (page.back() != null) click()
                goBack()
            }
            else -> return false
        }
        return true
    }

    override fun mouseDragged(mouseX: Double, mouseY: Double, button: Int, dragX: Double, dragY: Double): Boolean {
        page.drag(localY(mouseY))
        return true
    }

    override fun mouseReleased(mouseX: Double, mouseY: Double, button: Int): Boolean {
        page.release()
        return true
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        page.wheel(scrollY)
        return true
    }

    override fun keyPressed(keyCode: Int, scanCode: Int, modifiers: Int): Boolean {
        // While the player writes, every key but Escape is a letter of what they write.
        if (keyCode != GLFW.GLFW_KEY_ESCAPE && !closing) {
            if (page.key(keyCode, modifiers) || page.writing) return true
            val step = when (keyCode) {
                GLFW.GLFW_KEY_LEFT -> -1
                GLFW.GLFW_KEY_RIGHT -> 1
                else -> 0
            }
            if (step != 0) return true.also { page.step(step)?.invoke() }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) return true.also { goBack() }
            val closes = listOfNotNull(minecraft?.options?.keyInventory, BattlePhoneClient.openKey)
            if (closes.any { it.matches(keyCode, scanCode) }) return true.also { onClose() }
        }
        return super.keyPressed(keyCode, scanCode, modifiers)
    }

    override fun charTyped(codePoint: Char, modifiers: Int): Boolean = page.typed(codePoint, modifiers)

    private fun click() = play(SoundEvents.UI_BUTTON_CLICK.value())

    private fun play(sound: SoundEvent) {
        Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(sound, 1f))
    }

    private companion object {
        /** The keys in the two dark columns: the tabs on the left, previous and next on the right. */
        const val TAB_X = -32
        const val STEP_X = PhonePage.WIDTH + 7
        const val TAB_Y = 46
        const val TAB_STEP = 32

        const val MARGIN = 8
        const val MOUSE_BACK = 3

        val ROSTER_ICON: ItemStack by lazy { ItemStack(CobblemonItems.POKE_BALL) }
        val LEAGUES_ICON: ItemStack by lazy { ItemStack(CobblemonItems.MASTER_BALL) }
    }
}
