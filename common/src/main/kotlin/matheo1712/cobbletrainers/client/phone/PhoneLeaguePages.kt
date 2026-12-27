package matheo1712.cobbletrainers.client.phone

import matheo1712.cobbletrainers.client.cache.TrainerSkinCache
import matheo1712.cobbletrainers.network.TrainerSkinNetworking
import matheo1712.cobbletrainers.phone.PhoneLeague
import matheo1712.cobbletrainers.phone.PhoneLeagueMember
import net.minecraft.network.chat.Component

/** The second tab: every league of the world, and whether it has been won. */
internal class PhoneLeaguesPage(phone: BattlePhoneScreen, private val leagues: List<PhoneLeague>) : PhonePage(phone) {

    private val scroll = PhoneScroll()
    private var hovered: PhoneLeague? = null

    override fun draw(canvas: PhoneCanvas) {
        val theme = canvas.theme
        hovered = null
        canvas.fill(0, 0, WIDTH, BAR_HEIGHT, theme.bar)
        canvas.centered(PhoneText.of("tab.leagues"), WIDTH / 2, 5, theme.title)
        if (leagues.isEmpty()) {
            canvas.centered(PhoneText.of("leagues.empty"), WIDTH / 2, HEIGHT / 2, theme.dim, WIDTH - 10)
            return
        }

        canvas.rightAligned(Component.literal("${leagues.count { it.completed }}/${leagues.size}"), RIGHT, 5, theme.dim)
        scroll.update(canvas, LIST, leagues.size * ROW)
        canvas.clipped(LIST) {
            leagues.forEachIndexed { index, league ->
                val y = LIST.y + index * ROW - scroll.offset
                if (y + ROW > LIST.y && y < LIST.bottom) drawRow(canvas, league, y)
            }
        }
    }

    override fun drawTop(canvas: PhoneCanvas, area: Area) =
        hovered?.let { phone.top.league(canvas, area, it) } ?: phone.top.overview(canvas, area)

    private fun drawRow(canvas: PhoneCanvas, league: PhoneLeague, y: Int) {
        val theme = canvas.theme
        val area = Area(LIST.x, y, LIST.width, ROW - 1)
        if (canvas.zone(area) { phone.open(PhoneLeaguePage(phone, league, this)) }) {
            hovered = league
            canvas.fill(area.x, area.y, area.width, area.height, theme.hover)
            canvas.outline(area.x + 2, y + 2, FACE, selected = false)
        }
        canvas.face(hostSkin(league), area.x + 2, y + 2, FACE)
        val x = area.x + FACE + 8
        val markerX = area.right - PhoneCanvas.MARKER - 3
        canvas.marker(markerX, y + (ROW - PhoneCanvas.MARKER) / 2, league.completed)
        canvas.text(Component.translatable(league.name), x, y + 5, theme.title, markerX - x - 5)
        canvas.text(
            PhoneText.of("league.summary", league.members.size, Component.translatable(league.host)),
            x, y + 16, theme.dim, markerX - x - 5
        )
    }

    override fun wheel(steps: Double) = scroll.wheel(steps)

    override fun drag(mouseY: Int) {
        scroll.drag(mouseY)
    }

    override fun release() = scroll.release()

    companion object {
        private const val ROW = 31
        private const val FACE = 26
        private val LIST = Area(PAD, 22, RIGHT - PAD - 2 - PhoneScroll.BAR_WIDTH, HEIGHT - 26)

        fun hostSkin(league: PhoneLeague): TrainerSkinCache.Skin? =
            TrainerSkinCache.get(TrainerSkinNetworking.LEAGUE_HOST + league.id)
    }
}

/** One league: who to see, who to beat and in what order, and what it is worth. */
internal class PhoneLeaguePage(
    phone: BattlePhoneScreen,
    private val league: PhoneLeague,
    private val from: PhonePage
) : PhonePage(phone) {

    /** The first member on show, for a league longer than the screen is wide. */
    private var first = 0
    private val step = (RIGHT - PAD) / league.members.size.coerceIn(3, MEMBERS)
    private val visible = league.members.size.coerceAtMost(MEMBERS)

    override fun back() = from

    override fun draw(canvas: PhoneCanvas) {
        val theme = canvas.theme
        titleBar(
            canvas, Component.translatable(league.name),
            PhoneText.of(if (league.completed) "league.won" else "league.not_won")
        )

        canvas.plate(HOST)
        canvas.face(PhoneLeaguesPage.hostSkin(league), HOST.x + 4, HOST.y + 3, 22)
        val room = HOST.width - 38
        canvas.text(PhoneText.of("league.host", Component.translatable(league.host)), HOST.x + 32, HOST.y + 4, theme.title, room)
        canvas.text(PhoneText.of("league.how"), HOST.x + 32, HOST.y + 15, theme.dim, room)

        val left = (WIDTH - visible * step) / 2
        for (index in 0 until visible) {
            val number = first + index
            drawMember(canvas, league.members[number], number + 1, Area(left + index * step, 54, step, 55))
        }
        if (first > 0) canvas.arrowButton(PAD, 65, left = true) { turn(-1) }
        if (first + visible < league.members.size) canvas.arrowButton(RIGHT - PhoneCanvas.ARROW_WIDTH, 65, left = false) { turn(1) }

        canvas.plate(REWARDS)
        canvas.text(PhoneText.of("rewards"), REWARDS.x + 5, REWARDS.y + 11, theme.accent)
        if (league.rewards.isEmpty()) canvas.rightAligned(PhoneText.of("rewards.none"), REWARDS.right - 5, REWARDS.y + 11, theme.dim)
        else rewardsRight(canvas, league.rewards, REWARDS.y + 3, cells = 8, right = REWARDS.right - 3)
    }

    /** Nobody heals the team between two battles of a league, so this is when to look at it. */
    override fun drawTop(canvas: PhoneCanvas, area: Area) = phone.top.party(canvas, area, against = null)

    private fun drawMember(canvas: PhoneCanvas, member: PhoneLeagueMember, number: Int, area: Area) {
        val theme = canvas.theme
        val center = area.x + area.width / 2
        val x = center - FACE / 2
        canvas.face(member.id.takeIf { member.known }?.let(TrainerSkinCache::get), x, area.y, FACE)
        if (member.defeated) canvas.marker(x + FACE - 9, area.y - 3, ticked = true, size = 12)

        val trainer = member.id.takeIf { member.known }?.let(phone::trainer)
        if (trainer != null && canvas.zone(area) { phone.show(trainer) }) canvas.outline(x, area.y, FACE, selected = false)
        if (!member.known && canvas.hovers(area)) canvas.tooltip = listOf(PhoneText.of("league.unknown"))

        val name = if (member.known) Component.translatable(member.name) else Component.literal("???")
        canvas.centered(PhoneText.of("league.member", number, name), center, area.y + FACE + 4, theme.title, area.width - 2)
        if (member.known) canvas.centered(PhoneText.level(member.level), center, area.y + FACE + 15, theme.dim)
    }

    private fun turn(by: Int) {
        first = (first + by).coerceIn(0, league.members.size - visible)
    }

    override fun wheel(steps: Double) = turn(if (steps > 0) -1 else 1)

    override fun step(by: Int): (() -> Unit)? =
        if (first + by in 0..league.members.size - visible) ({ turn(by) }) else null

    private companion object {
        /** As many as fit side by side with a name that can still be read. */
        const val MEMBERS = 4
        const val FACE = 32
        val HOST = Area(PAD, 22, RIGHT - PAD, 28)
        val REWARDS = Area(PAD, 115, RIGHT - PAD, 30)
    }
}
