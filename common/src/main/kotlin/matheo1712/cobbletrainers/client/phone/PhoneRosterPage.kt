package matheo1712.cobbletrainers.client.phone

import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.client.cache.TrainerSkinCache
import matheo1712.cobbletrainers.phone.PhoneFilter
import matheo1712.cobbletrainers.phone.PhoneSearch
import matheo1712.cobbletrainers.phone.PhoneStatus
import matheo1712.cobbletrainers.phone.PhoneTrainer
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import org.lwjgl.glfw.GLFW

/**
 * The roster: every trainer the player may know of, by datapack then by category, with a search
 * field and filters over them.
 *
 * The server sent them in reading order, so nothing is sorted here: headings are cut wherever the
 * pack or the category changes.
 */
internal class PhoneRosterPage(phone: BattlePhoneScreen, private val all: List<PhoneTrainer>) : PhonePage(phone) {

    private sealed class Row(val height: Int) {
        class Heading(val label: Component, val primary: Boolean, val beaten: Int, val total: Int) : Row(HEADING_HEIGHT)
        class Entry(val trainer: PhoneTrainer) : Row(ROW_HEIGHT)
    }

    private val memory = PhoneMemory
    private val packs = all.map { it.pack }.distinct()

    /** The pages the arrows turn: everything first, unless a single pack would make it the same list. */
    private val shelves: List<String?> = if (packs.size > 1) listOf(null) + packs else packs
    private var shelf = shelves.indexOf(memory.pack).coerceAtLeast(0)

    private val scroll = PhoneScroll().apply { jump(memory.scroll) }
    private var rows: List<Row> = emptyList()
    private var hovered: PhoneTrainer? = null

    /** The second [rows] was last built in: a cooldown may run out while the phone is open. */
    private var builtAt = -1L

    private val search = EditBox(Minecraft.getInstance().font, SEARCH.x + 4, SEARCH.y + 3, SEARCH.width - 8, 9, SEARCH_LABEL)

    init {
        search.setBordered(false)
        search.setMaxLength(64)
        search.setHint(SEARCH_LABEL)
        search.value = memory.query
        search.setResponder {
            memory.query = it
            changed()
        }
    }

    /** The trainers on show, in order: what the arrow keys walk through from a trainer's page. */
    val shown: List<PhoneTrainer>
        get() {
            refresh()
            return rows.filterIsInstance<Row.Entry>().map { it.trainer }
        }

    override val writing: Boolean get() = search.isFocused

    override fun draw(canvas: PhoneCanvas) {
        refresh()
        hovered = null
        drawShelf(canvas)
        drawSearch(canvas)
        drawFilters(canvas)
        drawRows(canvas)
        memory.scroll = scroll.offset
    }

    /** The trainer under the mouse gets a preview; nobody there, it is the whole world's score. */
    override fun drawTop(canvas: PhoneCanvas, area: Area) =
        hovered?.let { phone.top.trainer(canvas, area, it) } ?: phone.top.overview(canvas, area)

    private fun refresh() {
        val second = phone.elapsed / 1000
        if (second == builtAt) return
        rows = build()
        builtAt = second
    }

    private fun drawShelf(canvas: PhoneCanvas) {
        if (shelves.isEmpty()) return
        if (shelves.size > 1) {
            canvas.arrowButton(PAD, 4, left = true) { turnShelf(-1) }
            canvas.arrowButton(SHELF_RIGHT, 4, left = false) { turnShelf(1) }
        }
        val pack = shelves[shelf]
        canvas.centered(pack?.let(Component::literal) ?: ALL_PACKS, (12 + SHELF_RIGHT) / 2, 5, canvas.theme.text, SHELF_RIGHT - 16)

        val trainers = if (pack == null) all else all.filter { it.pack == pack }
        val score = score(trainers.count { it.defeated }, trainers.size)
        canvas.text(score, SHELF_RIGHT + 13, 5, canvas.theme.dim)
    }

    private fun drawSearch(canvas: PhoneCanvas) {
        val lit = canvas.zone(SEARCH) {
            search.isFocused = true
            search.onClick(canvas.mouseX.toDouble(), canvas.mouseY.toDouble())
        }
        canvas.plate(SEARCH, canvas.theme.well, if (search.isFocused || lit) canvas.theme.accent else canvas.theme.plateEdge)
        search.setTextColor(canvas.theme.text)
        search.render(canvas.graphics, canvas.mouseX, canvas.mouseY, canvas.partialTick)
        if (search.value.isEmpty()) return

        val clear = Area(SEARCH.right - 11, SEARCH.y, 11, SEARCH.height)
        val hovered = canvas.zone(clear) { search.value = "" }
        canvas.fill(clear.x, clear.y + 1, clear.width - 1, clear.height - 2, canvas.theme.well)
        canvas.text(CLEAR, clear.x + 2, clear.y + 2, if (hovered) canvas.theme.title else canvas.theme.dim)
    }

    private fun drawFilters(canvas: PhoneCanvas) {
        val theme = canvas.theme
        val labels = PhoneFilter.entries.map { PhoneText.of("filter.${it.key}") }
        // They share the whole width of the screen, whatever the language makes of them.
        val spare = RIGHT - PAD - labels.sumOf { canvas.font.width(it) } - FILTER_GAP * (labels.size - 1)
        var x = PAD
        PhoneFilter.entries.forEachIndexed { index, filter ->
            val label = labels[index]
            val end = if (index == labels.lastIndex) RIGHT else x + canvas.font.width(label) + spare / labels.size
            val area = Area(x, 18, end - x, 13)
            val active = filter == memory.filter
            val hovered = canvas.zone(area) {
                // A second press takes the filter off again.
                memory.filter = if (active) PhoneFilter.ALL else filter
                changed()
            }
            canvas.plate(area, if (active) theme.key else theme.plate, if (hovered) theme.accent else theme.plateEdge)
            canvas.centered(label, x + area.width / 2, 21, if (active) theme.title else if (hovered) theme.text else theme.dim)
            x += area.width + FILTER_GAP
        }
    }

    private fun drawRows(canvas: PhoneCanvas) {
        if (rows.isEmpty()) {
            canvas.centered(if (all.isEmpty()) EMPTY else NO_MATCH, WIDTH / 2, LIST.y + LIST.height / 2 - 4, canvas.theme.dim, WIDTH - 10)
            return
        }

        scroll.update(canvas, LIST, rows.sumOf { it.height })
        canvas.clipped(LIST) {
            var y = LIST.y - scroll.offset
            for (row in rows) {
                if (y >= LIST.bottom) break
                if (y + row.height > LIST.y) when (row) {
                    is Row.Heading -> drawHeading(canvas, row, y)
                    is Row.Entry -> drawEntry(canvas, row.trainer, y)
                }
                y += row.height
            }
        }
    }

    /** A pack in full colour, a category a step in and quieter: two levels when both are there. */
    private fun drawHeading(canvas: PhoneCanvas, heading: Row.Heading, y: Int) {
        val theme = canvas.theme
        val x = LIST.x + if (heading.primary) 0 else 4
        val textY = y + HEADING_HEIGHT - 10
        val scoreLeft = LIST.right - 4 - canvas.rightAligned(score(heading.beaten, heading.total), LIST.right - 2, textY, theme.dim)
        val ruleX = x + 4 + canvas.text(heading.label, x, textY, if (heading.primary) theme.accent else theme.heading, scoreLeft - x - 10)
        if (ruleX < scoreLeft - 4) canvas.fill(ruleX, textY + 4, scoreLeft - 4 - ruleX, 1, theme.rule)
    }

    private fun drawEntry(canvas: PhoneCanvas, trainer: PhoneTrainer, y: Int) {
        val theme = canvas.theme
        val area = Area(LIST.x, y, LIST.width, ROW_HEIGHT - 1)
        val pointed = canvas.zone(area) { phone.show(trainer) }
        if (pointed) hovered = trainer
        val status = trainer.status(phone.elapsed)
        val shut = status == PhoneStatus.LOCKED

        if (pointed) canvas.fill(area.x, area.y, area.width, area.height, theme.hover)
        canvas.face(TrainerSkinCache.get(trainer.id), area.x + 2, y + 1, FACE_SIZE)
        if (shut) canvas.fill(area.x + 4, y + 3, FACE_SIZE - 4, FACE_SIZE - 4, theme.veil)
        if (pointed || trainer.id == memory.trainer) canvas.outline(area.x + 2, y + 1, FACE_SIZE, selected = trainer.id == memory.trainer)

        var right = area.right - PhoneCanvas.MARKER - 3
        canvas.marker(right, y + 4, trainer.defeated)
        // Only where pressing it would work: anywhere else the line below says where to go.
        if (trainer.here && trainer.answers(phone.elapsed)) {
            val width = canvas.font.width(CALL) + 10
            right -= width + 5
            canvas.button(Area(right, y + 5, width, 13), CALL) { phone.call(trainer) }
        }

        val x = area.x + FACE_SIZE + 7
        val level = PhoneText.level(trainer)
        val room = right - 5 - x
        val nameWidth = canvas.text(
            PhoneText.name(trainer), x, y + 2, if (shut) theme.faint else theme.title, room - canvas.font.width(level) - 6
        )
        canvas.text(level, x + nameWidth + 6, y + 2, if (shut) theme.faint else theme.dim)
        val (summary, color) = PhoneText.summary(trainer, phone.elapsed, theme)
        canvas.text(summary, x, y + 12, color, room)
    }

    private fun build(): List<Row> {
        val pack = shelves.getOrNull(shelf)
        val onShelf = if (pack == null) all else all.filter { it.pack == pack }
        val kept = onShelf.filter {
            memory.filter.accepts(it, phone.elapsed) &&
                PhoneSearch.matches(memory.query, PhoneText.name(it).string, categoryLabel(it).string)
        }

        val rows = mutableListOf<Row>()
        var previous: PhoneTrainer? = null
        for (trainer in kept) {
            val samePack = previous?.pack == trainer.pack
            if (pack == null && !samePack) {
                rows += heading(Component.literal(trainer.pack), primary = true) { it.pack == trainer.pack }
            }
            // A pack that files everything at its root gets no heading: it would name the only
            // group there is.
            val filed = all.any { it.pack == trainer.pack && it.category.isNotEmpty() }
            if (filed && !(samePack && previous.category == trainer.category)) {
                rows += heading(categoryLabel(trainer), primary = false) {
                    it.pack == trainer.pack && it.category == trainer.category
                }
            }
            rows += Row.Entry(trainer)
            previous = trainer
        }
        return rows
    }

    /** Counts the whole group, whatever the filters leave of it: it is a score, not a result count. */
    private fun heading(label: Component, primary: Boolean, inGroup: (PhoneTrainer) -> Boolean): Row {
        val group = all.filter(inGroup)
        return Row.Heading(label, primary, group.count { it.defeated }, group.size)
    }

    private fun categoryLabel(trainer: PhoneTrainer): Component =
        if (trainer.category.isEmpty()) UNCATEGORIZED else Component.translatable(trainer.categoryName)

    private fun score(beaten: Int, total: Int): Component = Component.literal("$beaten/$total")

    private fun turnShelf(step: Int) {
        shelf = Math.floorMod(shelf + step, shelves.size)
        memory.pack = shelves[shelf]
        changed()
    }

    private fun changed() {
        builtAt = -1
        scroll.jump(0)
    }

    override fun wheel(steps: Double) = scroll.wheel(steps)

    override fun drag(mouseY: Int) {
        scroll.drag(mouseY)
    }

    override fun release() = scroll.release()

    override fun unfocus() {
        search.isFocused = false
    }

    override fun key(keyCode: Int, modifiers: Int): Boolean {
        if (keyCode == GLFW.GLFW_KEY_F && Screen.hasControlDown()) {
            search.isFocused = true
            return true
        }
        if (search.isFocused) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                // The obvious thing to want after typing a name.
                shown.singleOrNull()?.let(phone::show)
                unfocus()
                return true
            }
            return search.keyPressed(keyCode, 0, modifiers)
        }
        return false
    }

    override fun step(by: Int): (() -> Unit)? = if (shelves.size > 1) ({ turnShelf(by) }) else null

    override fun typed(char: Char, modifiers: Int): Boolean = search.isFocused && search.charTyped(char, modifiers)

    override fun left() = unfocus()

    private companion object {
        const val HEADING_HEIGHT = 14
        const val ROW_HEIGHT = 24
        const val FACE_SIZE = 20
        const val FILTER_GAP = 3

        /** Where the arrow that turns to the next pack sits. */
        const val SHELF_RIGHT = 135

        val SEARCH = Area(RIGHT - 109, 2, 109, 13)
        /** With the two pixels and the width of its scroll bar, up to [RIGHT]. */
        val LIST = Area(PAD, 34, RIGHT - PAD - 2 - PhoneScroll.BAR_WIDTH, HEIGHT - 38)

        val CALL: Component = PhoneText.of("call")
        val ALL_PACKS: Component = PhoneText.of("all_packs")
        val EMPTY: Component = PhoneText.of("empty")
        val NO_MATCH: Component = PhoneText.of("no_match")
        val SEARCH_LABEL: Component = PhoneText.of("search")
        val CLEAR: Component = Component.literal("x")
        val UNCATEGORIZED: Component = CobblemonTrainers.lang("category.uncategorized")
    }
}
