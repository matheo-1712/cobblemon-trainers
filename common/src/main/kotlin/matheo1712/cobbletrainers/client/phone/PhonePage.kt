package matheo1712.cobbletrainers.client.phone

import matheo1712.cobbletrainers.trainers.RewardPreview
import net.minecraft.network.chat.Component

/** One page of the battle phone, drawn in the 309 x 150 pixels of its lower screen. */
internal abstract class PhonePage(protected val phone: BattlePhoneScreen) {

    abstract fun draw(canvas: PhoneCanvas)

    /**
     * What goes with this page on the upper screen, drawn after it. Something to look at, never
     * to click: the hand stays below.
     */
    abstract fun drawTop(canvas: PhoneCanvas, area: Area)

    /**
     * What the two keys on the right of the phone do here, and the left and right arrows of the
     * keyboard: go to the previous thing (-1) or the next (1). Null where there is none.
     */
    open fun step(by: Int): (() -> Unit)? = null

    /** Where "back" leads, or null on a page that is already the first. */
    open fun back(): PhonePage? = null

    open fun wheel(steps: Double) {}

    open fun drag(mouseY: Int) {}

    open fun release() {}

    /** @return whether the key meant something here. */
    open fun key(keyCode: Int, modifiers: Int): Boolean = false

    open fun typed(char: Char, modifiers: Int): Boolean = false

    /** Whether the player is writing, in which case a letter is a letter and not a shortcut. */
    open val writing: Boolean get() = false

    /** Called before a click is looked up: clicking anywhere else than a field leaves it. */
    open fun unfocus() {}

    /** The page is left, for another one or with the phone. */
    open fun left() {}

    /** The bar of a page reached from another: back, its title, and a word on the right. */
    protected fun titleBar(canvas: PhoneCanvas, title: Component, aside: Component) {
        val theme = canvas.theme
        canvas.fill(0, 0, WIDTH, BAR_HEIGHT, theme.bar)

        val label = PhoneText.of("back")
        val area = Area(0, 0, 20 + canvas.font.width(label), BAR_HEIGHT)
        val lit = canvas.zone(area) { phone.goBack() }
        canvas.arrow(PAD, 4, left = true, lit = lit)
        canvas.text(label, 16, 5, if (lit) theme.title else theme.dim)

        val asideWidth = canvas.rightAligned(aside, RIGHT, 5, theme.dim)
        // Centred on the screen, and cut short by whichever side takes more room.
        canvas.centered(title, WIDTH / 2, 5, theme.title, WIDTH - 2 * maxOf(area.width, asideWidth + 10))
    }

    /** The row of [rewards] that ends at the right edge of the screen, its title being on the left. */
    protected fun rewardsRight(canvas: PhoneCanvas, rewards: List<RewardPreview>, y: Int, cells: Int, right: Int = RIGHT) {
        val shown = rewards.size.coerceAtMost(cells)
        rewards(canvas, rewards, right - shown * REWARD_STEP + REWARD_STEP - REWARD_SIZE, y, cells)
    }

    /**
     * A row of rewards, one to a slot. A one-time one carries the marker of the roster - the ring
     * while it is owed, the tick once claimed - and is veiled when it will not drop again.
     *
     * The row never grows: past [cells], the last one counts the rest and names it on hover.
     */
    private fun rewards(canvas: PhoneCanvas, rewards: List<RewardPreview>, x: Int, y: Int, cells: Int) {
        val overflows = rewards.size > cells
        val shown = if (overflows) rewards.take(cells - 1) else rewards
        shown.forEachIndexed { index, reward ->
            val area = Area(x + index * REWARD_STEP, y, REWARD_SIZE, REWARD_SIZE)
            canvas.item(reward.stack, area.x, area.y, REWARD_SIZE)
            if (reward.once) canvas.graphics.pose().run {
                pushPose()
                // Items are drawn well in front of the screen; the veil has to be further still.
                translate(0f, 0f, ABOVE_ITEMS)
                if (!reward.due) canvas.fill(area.x + 1, area.y + 1, area.width - 2, area.height - 2, canvas.theme.veil)
                canvas.marker(area.right - 7, area.y - 1, ticked = !reward.due, size = 8)
                popPose()
            }
            if (canvas.hovers(area)) canvas.tooltip = PhoneText.reward(reward)
        }
        if (!overflows) return

        val rest = rewards.drop(shown.size)
        val area = Area(x + shown.size * REWARD_STEP, y, REWARD_SIZE, REWARD_SIZE)
        canvas.slot(area.x, area.y, REWARD_SIZE)
        canvas.centered(Component.literal("+${rest.size}"), area.x + REWARD_SIZE / 2, y + 8, canvas.theme.text)
        if (canvas.hovers(area)) {
            canvas.tooltip = rest.take(TOOLTIP_LINES).map { PhoneText.reward(it).first() } +
                listOfNotNull((rest.size - TOOLTIP_LINES).takeIf { it > 0 }?.let { PhoneText.of("reward.more", it) })
        }
    }

    companion object {
        /** The transparent hole of the body of the phone. */
        const val WIDTH = 309
        const val HEIGHT = 150

        /** What is left empty on either side of the screens. */
        const val PAD = 5
        const val RIGHT = WIDTH - PAD

        const val BAR_HEIGHT = 18
        const val REWARD_SIZE = 24
        const val REWARD_STEP = 26

        private const val ABOVE_ITEMS = 300f
        private const val TOOLTIP_LINES = 8
    }
}
