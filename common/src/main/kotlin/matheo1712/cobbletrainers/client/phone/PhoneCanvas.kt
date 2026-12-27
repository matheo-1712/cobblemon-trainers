package matheo1712.cobbletrainers.client.phone

import com.mojang.blaze3d.systems.RenderSystem
import matheo1712.cobbletrainers.client.cache.TrainerSkinCache
import matheo1712.cobbletrainers.client.gui.TrainerSkinRenderer
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.FormattedCharSequence
import net.minecraft.world.item.ItemStack

/** A rectangle of the phone's screen. */
internal class Area(val x: Int, val y: Int, val width: Int, val height: Int) {
    val right get() = x + width
    val bottom get() = y + height
    fun contains(px: Int, py: Int) = px in x until right && py in y until bottom

    /** What is left of this one inside [other], possibly nothing. */
    fun within(other: Area): Area {
        val left = maxOf(x, other.x)
        val top = maxOf(y, other.y)
        return Area(left, top, minOf(right, other.right) - left, minOf(bottom, other.bottom) - top)
    }
}

/**
 * One frame of the phone being drawn, in the pixels of its own screen.
 *
 * Pages draw and declare what can be clicked in the same breath, with [button] and [zone]. The
 * zones are rebuilt every frame and the click is looked up in them, so what lights up under the
 * mouse is always exactly what answers.
 *
 * @param toWindow Turns a point of the phone into one of the window. The scissor needs it: it
 *   does not follow the pose.
 */
internal class PhoneCanvas(
    val graphics: GuiGraphics,
    val font: Font,
    val theme: PhoneTheme,
    val mouseX: Int,
    val mouseY: Int,
    val partialTick: Float,
    private val toWindow: (Int, Int) -> Pair<Int, Int>
) {
    private class Zone(val area: Area, val action: () -> Unit)

    private val zones = mutableListOf<Zone>()
    private var clip: Area? = null

    /** What to show at the cursor once everything is drawn. The last one set wins. */
    var tooltip: List<Component> = emptyList()

    /** Whether the mouse is over [area], and over the part of it a clip leaves visible. */
    fun hovers(area: Area): Boolean = area.contains(mouseX, mouseY) && clip?.contains(mouseX, mouseY) != false

    /** Makes [area] clickable, over whatever was declared before it. Returns whether it is hovered. */
    fun zone(area: Area, action: () -> Unit): Boolean {
        zones += Zone(clip?.let(area::within) ?: area, action)
        return hovers(area)
    }

    /** What a click at that point does, or null where nothing answers. */
    fun actionAt(x: Int, y: Int): (() -> Unit)? = zones.lastOrNull { it.area.contains(x, y) }?.action

    // ------------------------------------------------------------- shapes

    fun fill(x: Int, y: Int, width: Int, height: Int, color: Int) = graphics.fill(x, y, x + width, y + height, color)

    /** A recessed box, its corners knocked off. */
    fun plate(area: Area, fill: Int = theme.plate, edge: Int = theme.plateEdge) = with(area) {
        fill(x + 1, y, width - 2, height, edge)
        fill(x, y + 1, width, height - 2, edge)
        fill(x + 1, y + 1, width - 2, height - 2, fill)
    }

    fun clipped(area: Area, draw: () -> Unit) {
        val (left, top) = toWindow(area.x, area.y)
        val (right, bottom) = toWindow(area.right, area.bottom)
        graphics.enableScissor(left, top, right, bottom)
        clip = area
        draw()
        clip = null
        graphics.disableScissor()
    }

    // ------------------------------------------------------------- textures

    /** Part of a texture, stretched to [area]. Each blit turns blending on: drawing text turns it off. */
    fun blit(texture: ResourceLocation, area: Area, u: Int, v: Int, partWidth: Int, partHeight: Int, sheetWidth: Int, sheetHeight: Int) {
        RenderSystem.enableBlend()
        RenderSystem.defaultBlendFunc()
        graphics.blit(
            texture, area.x, area.y, area.width, area.height,
            u.toFloat(), v.toFloat(), partWidth, partHeight, sheetWidth, sheetHeight
        )
    }

    fun slot(x: Int, y: Int, size: Int) = blit(theme.slot, Area(x, y, size, size), 0, 0, SLOT, SLOT, SLOT, SLOT)

    /** The outline over a slot, bright for the selected one. */
    fun outline(x: Int, y: Int, size: Int, selected: Boolean) =
        blit(theme.slotSelected, Area(x, y, size, size), 0, if (selected) SLOT else 0, SLOT, SLOT, SLOT, SLOT * 2)

    /** The empty ring, or the ticked ball. */
    fun marker(x: Int, y: Int, ticked: Boolean, size: Int = MARKER) =
        blit(theme.marker, Area(x, y, size, size), 0, if (ticked) MARKER else 0, MARKER, MARKER, MARKER, MARKER * 2)

    fun arrow(x: Int, y: Int, left: Boolean, lit: Boolean = false) = blit(
        if (left) theme.arrowLeft else theme.arrowRight, Area(x, y, ARROW_WIDTH, ARROW_HEIGHT),
        0, if (lit) ARROW_HEIGHT else 0, ARROW_WIDTH, ARROW_HEIGHT, ARROW_WIDTH, ARROW_HEIGHT * 2
    )

    /** An arrow to press. Its zone is wider than the image, which is a thin thing to aim at. */
    fun arrowButton(x: Int, y: Int, left: Boolean, action: () -> Unit) =
        arrow(x, y, left, zone(Area(x - 4, y - 3, ARROW_WIDTH + 8, ARROW_HEIGHT + 6), action))

    /** A trainer's face in its slot, or a question mark until there is one to show. */
    fun face(skin: TrainerSkinCache.Skin?, x: Int, y: Int, size: Int) {
        slot(x, y, size)
        val inset = size / 10
        if (skin?.texture != null) TrainerSkinRenderer.drawFace(graphics, skin, x + inset, y + inset, size - 2 * inset)
        else centered(UNKNOWN, x + size / 2, y + (size - 8) / 2, theme.dim)
    }

    /** An item in its slot, with its count. */
    fun item(stack: ItemStack, x: Int, y: Int, size: Int) {
        slot(x, y, size)
        val inset = (size - 16) / 2
        graphics.renderItem(stack, x + inset, y + inset)
        graphics.renderItemDecorations(font, stack, x + inset + 1, y + inset + 1)
    }

    // ------------------------------------------------------------- text

    fun text(text: Component, x: Int, y: Int, color: Int, maxWidth: Int = Int.MAX_VALUE): Int {
        val line = trimmed(text, maxWidth)
        graphics.drawString(font, line, x, y, color)
        return font.width(line)
    }

    fun centered(text: Component, x: Int, y: Int, color: Int, maxWidth: Int = Int.MAX_VALUE) {
        val line = trimmed(text, maxWidth)
        graphics.drawString(font, line, x - font.width(line) / 2, y, color)
    }

    fun rightAligned(text: Component, right: Int, y: Int, color: Int): Int {
        val width = font.width(text)
        graphics.drawString(font, text, right - width, y, color)
        return width
    }

    fun line(line: FormattedCharSequence, x: Int, y: Int, color: Int, shadow: Boolean = true) =
        graphics.drawString(font, line, x, y, color, shadow)

    private fun trimmed(text: Component, maxWidth: Int): FormattedCharSequence {
        if (font.width(text) <= maxWidth) return text.visualOrderText
        val cut = font.plainSubstrByWidth(text.string, maxWidth - font.width(ELLIPSIS))
        return Component.literal(cut + ELLIPSIS).withStyle(text.style).visualOrderText
    }

    // ------------------------------------------------------------- controls

    /**
     * A key to press, lit from above. A disabled one keeps its place and says why in [hint],
     * rather than vanishing and leaving the player to wonder.
     */
    fun button(area: Area, label: Component, enabled: Boolean = true, hint: Component? = null, action: () -> Unit) {
        val hovered = if (enabled) zone(area, action) else hovers(area)
        if (hovered && hint != null) tooltip = listOf(hint)

        plate(area, edge = if (!enabled) theme.plateEdge else if (hovered) theme.title else theme.accent)
        if (enabled) {
            graphics.fillGradient(
                area.x + 1, area.y + 1, area.right - 1, area.bottom - 1,
                if (hovered) theme.keyHover else theme.key,
                if (hovered) theme.keyHoverShade else theme.keyShade
            )
        }
        centered(
            label, area.x + area.width / 2, area.y + (area.height - 7) / 2,
            if (enabled) theme.title else theme.faint, area.width - 4
        )
    }

    companion object {
        const val SLOT = 25
        const val MARKER = 14
        const val ARROW_WIDTH = 7
        const val ARROW_HEIGHT = 10

        private const val ELLIPSIS = "…"
        private val UNKNOWN: Component = Component.literal("?")
    }
}

/**
 * The position of something taller than its window: wheel, bar and all.
 *
 * It scrolls by the pixel, so a list whose rows differ in height needs no special care.
 */
internal class PhoneScroll {

    var offset = 0
        private set

    private var limit = 0
    private var track: Area? = null
    private var dragging = false

    /** Draws the bar of [view] over a content [height] tall, and keeps the offset inside it. */
    fun update(canvas: PhoneCanvas, view: Area, height: Int) {
        limit = (height - view.height).coerceAtLeast(0)
        offset = offset.coerceIn(0, limit)
        track = null
        if (limit == 0) return

        val bar = Area(view.right + 2, view.y, BAR_WIDTH, view.height)
        track = bar
        val thumb = thumb(bar)
        canvas.fill(bar.x, bar.y, bar.width, bar.height, canvas.theme.well)
        canvas.fill(bar.x, bar.y + (bar.height - thumb) * offset / limit, bar.width, thumb, canvas.theme.accent)
        canvas.zone(Area(bar.x - 2, bar.y, bar.width + 4, bar.height)) {
            dragging = true
            drag(canvas.mouseY)
        }
    }

    fun wheel(steps: Double) = jump(offset - (steps * STEP).toInt())

    /** Puts [y], counted from the top of the content, at the top of the window. */
    fun jump(y: Int) {
        // Not capped at the end yet: a list just rebuilt has not been measured.
        offset = y.coerceAtLeast(0)
    }

    /** @return whether the bar was being held. */
    fun drag(mouseY: Int): Boolean {
        val bar = track?.takeIf { dragging } ?: return false
        val thumb = thumb(bar)
        offset = ((mouseY - bar.y - thumb / 2) * limit / (bar.height - thumb).coerceAtLeast(1)).coerceIn(0, limit)
        return true
    }

    fun release() {
        dragging = false
    }

    private fun thumb(bar: Area) = (bar.height * bar.height / (bar.height + limit)).coerceAtLeast(MIN_THUMB)

    companion object {
        const val BAR_WIDTH = 4
        private const val MIN_THUMB = 12
        private const val STEP = 20
    }
}
