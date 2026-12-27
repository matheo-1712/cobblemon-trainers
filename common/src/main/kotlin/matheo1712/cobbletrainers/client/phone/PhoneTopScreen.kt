package matheo1712.cobbletrainers.client.phone

import com.cobblemon.mod.common.CobblemonItems
import com.cobblemon.mod.common.client.CobblemonClient
import com.cobblemon.mod.common.client.render.models.blockbench.FloatingState
import com.cobblemon.mod.common.pokemon.Pokemon
import com.cobblemon.mod.common.pokemon.RenderablePokemon
import com.cobblemon.mod.common.util.math.fromEulerXYZDegrees
import matheo1712.cobbletrainers.client.cache.TrainerSkinCache
import matheo1712.cobbletrainers.client.gui.IntroModels
import matheo1712.cobbletrainers.phone.OpenBattlePhonePayload
import matheo1712.cobbletrainers.phone.PhoneLeague
import matheo1712.cobbletrainers.phone.PhoneStatus
import matheo1712.cobbletrainers.phone.PhoneTrainer
import matheo1712.cobbletrainers.trainers.TrainerCooldown
import net.minecraft.Util
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import org.joml.Quaternionf
import org.joml.Vector3f
import java.util.UUID

/**
 * What the upper screen can show. The rule between the two: one acts on the lower screen and
 * looks at the upper one, so nothing here is ever clicked.
 *
 * It is three lines tall, the price of a phone that does not fill the window.
 */
internal class PhoneTopScreen(private val phone: BattlePhoneScreen, private val payload: OpenBattlePhonePayload) {

    /** Carries the player's own Pokémon from one frame to the next. */
    private val states = mutableMapOf<UUID, FloatingState>()

    /** Where [height] pixels start to be centred in this area. */
    private fun Area.middle(height: Int) = y + (this.height - height) / 2

    // ------------------------------------------------------------- overview

    /** Where the player stands in this world on the left, what they could do right now on the right. */
    fun overview(canvas: PhoneCanvas, area: Area) {
        val theme = canvas.theme
        val middle = area.width / 2
        canvas.fill(middle, area.y + 6, 1, area.height - 12, theme.plateEdge)

        val leagues = payload.leagues.takeIf { it.isNotEmpty() }
        val left = area.x + PAD
        val right = middle - COLUMN_GAP
        var y = area.middle(if (leagues == null) 19 else 32)
        score(canvas, PhoneText.of("top.progress"), payload.trainers.count { it.defeated }, payload.trainers.size, left, right, y)
        y += 11
        canvas.plate(Area(left, y, right - left, 8), theme.well)
        if (payload.trainers.isNotEmpty()) {
            val done = (right - left - 2) * payload.trainers.count { it.defeated } / payload.trainers.size
            canvas.fill(left + 1, y + 1, done, 6, theme.accent)
        }
        if (leagues != null) score(canvas, PhoneText.of("tab.leagues"), leagues.count { it.completed }, leagues.size, left, right, y + 13)

        val lines = news()
        val top = area.middle(lines.size * LINE - 3)
        val x = middle + 1 + COLUMN_GAP
        lines.forEachIndexed { index, (text, color) ->
            canvas.text(text, x, top + index * LINE, color ?: theme.dim, area.right - PAD - x)
        }
    }

    private fun score(canvas: PhoneCanvas, label: Component, done: Int, total: Int, left: Int, right: Int, y: Int) {
        canvas.text(label, left, y, canvas.theme.accent)
        canvas.rightAligned(Component.literal("$done/$total"), right, y, canvas.theme.title)
    }

    /** What is worth knowing, most useful first. */
    private fun news(): List<Pair<Component, Int?>> = buildList {
        val elapsed = phone.elapsed
        val callable = payload.trainers.count { it.here && it.answers(elapsed) }
        val biome = biome()
        add(
            (if (biome == null) PhoneText.of("top.callable", callable) else PhoneText.of("top.callable_in", callable, biome)) to
                PhoneTheme.GOOD.takeIf { callable > 0 }
        )

        val ready = payload.trainers.count { it.status(elapsed) == PhoneStatus.REMATCH }
        val next = payload.trainers.filter { it.status(elapsed) == PhoneStatus.RESTING }.minOfOrNull { it.cooldownLeft(elapsed) }
        if (ready > 0) add(PhoneText.of("top.rematches", ready) to null)
        if (next != null) add(PhoneText.of("top.next_rematch", TrainerCooldown.describe(next)) to PhoneTheme.WAIT)
    }

    private fun biome(): Component? {
        val player = Minecraft.getInstance().player ?: return null
        val id = player.level().getBiome(player.blockPosition()).unwrapKey().orElse(null)?.location() ?: return null
        return Component.translatable(Util.makeDescriptionId("biome", id))
    }

    // ------------------------------------------------------------- previews

    /** The trainer under the mouse: enough of their page not to have to open it. */
    fun trainer(canvas: PhoneCanvas, area: Area, trainer: PhoneTrainer) {
        val theme = canvas.theme
        val face = area.height - 6
        canvas.face(TrainerSkinCache.get(trainer.id), area.x + PAD, area.middle(face), face)

        val x = area.x + PAD + face + 7
        val cells = trainer.rewards.size.coerceAtMost(REWARDS)
        val rewardsX = area.right - PAD - cells * REWARD
        trainer.rewards.take(cells).forEachIndexed { index, reward ->
            canvas.item(reward.stack, rewardsX + index * REWARD, area.middle(REWARD), REWARD)
        }

        val right = rewardsX - 6
        val y = area.middle(28)
        val name = canvas.text(PhoneText.name(trainer), x, y, theme.title, right - x - 36)
        canvas.text(PhoneText.level(trainer), x + name + 6, y, theme.dim)

        val team = if (trainer.defeated) PhoneTeamCache.get(trainer.id) else null
        for (index in 0 until trainer.teamSize) {
            val cell = Area(x + index * TEAM_STEP, y + 11, TEAM_STEP, TEAM_STEP)
            val member = team?.getOrNull(index)
            if (member == null) canvas.graphics.renderItem(BALL, cell.x, cell.y)
            else model(canvas, member.pokemon, member.state, cell, 16f)
        }
        val first = trainer.requirements.firstOrNull()
        val (line, color) = if (first != null && !trainer.locked) first to PhoneTheme.BAD else PhoneText.of("format.${trainer.slots}") to theme.dim
        val lineX = x + trainer.teamSize * TEAM_STEP + 6
        canvas.text(line, lineX, y + 15, color, right - lineX)
    }

    /** The league under the mouse: who is in it, and how far the player got. */
    fun league(canvas: PhoneCanvas, area: Area, league: PhoneLeague) {
        val theme = canvas.theme
        val title = Component.translatable(league.name)
        val left = area.x + PAD
        val y = area.middle(32)
        val beaten = league.members.count { it.defeated }
        val score = canvas.rightAligned(PhoneText.of("top.beaten", beaten, league.members.size), area.right - PAD, y, theme.dim)
        canvas.text(title, left, y, theme.title, area.right - PAD - score - 8 - left)
        league.members.take((area.right - PAD - left) / (FACE + 2)).forEachIndexed { index, member ->
            val x = left + index * (FACE + 2)
            canvas.face(member.id.takeIf { member.known }?.let(TrainerSkinCache::get), x, y + 10, FACE)
            if (member.defeated) canvas.marker(x + FACE - 8, y + 9, ticked = true, size = 9)
        }
    }

    // ------------------------------------------------------------- the player's own team

    /**
     * The player's party, to weigh against what the lower screen says of an opponent. Health and
     * levels are live: a team healed while the phone is open shows it.
     *
     * @param against Level they would face, null when there is no single one to compare to.
     */
    fun party(canvas: PhoneCanvas, area: Area, against: Int?) {
        val theme = canvas.theme
        val party = ownParty()
        val size = area.height - 6
        val step = size + 4
        val left = area.right - PAD + (step - size) - PARTY * step

        val y = area.middle(30)
        val room = left - area.x - PAD - 6
        canvas.text(PhoneText.of("top.party"), area.x + PAD, y, theme.accent, room)
        val best = party.maxOfOrNull { it.level }
        val fainted = party.count { it.isFainted() }
        val told = listOfNotNull(
            if (best == null) PhoneText.of("top.party.empty") to theme.dim
            else PhoneText.of("top.party.level", best) to if (against != null && best < against) PhoneTheme.WAIT else theme.text,
            (PhoneText.of("top.party.fainted", fainted) to PhoneTheme.BAD).takeIf { fainted > 0 }
        )
        told.forEachIndexed { index, (text, color) ->
            canvas.text(text, area.x + PAD, y + 11 + index * LINE, color, room)
        }

        for (index in 0 until PARTY) {
            val cell = Area(left + index * step, area.y + (area.height - size) / 2, size, size)
            canvas.slot(cell.x, cell.y, size)
            party.getOrNull(index)?.let { member(canvas, it, cell, against) }
        }
    }

    private fun member(canvas: PhoneCanvas, pokemon: Pokemon, cell: Area, against: Int?) {
        val theme = canvas.theme
        model(canvas, pokemon.asRenderablePokemon(), states.getOrPut(pokemon.uuid) { FloatingState() }, cell, cell.width - 6f)

        val pose = canvas.graphics.pose()
        pose.pushPose()
        // The model stands in front of the slot it is drawn in.
        pose.translate(0f, 0f, 300f)
        val health = if (pokemon.maxHealth > 0) pokemon.currentHealth.toFloat() / pokemon.maxHealth else 0f
        if (pokemon.isFainted()) canvas.fill(cell.x + 1, cell.y + 1, cell.width - 2, cell.height - 2, theme.veil)
        val bar = cell.width - 4
        canvas.fill(cell.x + 2, cell.bottom - 3, bar, 2, theme.well)
        canvas.fill(
            cell.x + 2, cell.bottom - 3, (bar * health).toInt(), 2,
            if (health > 0.5f) PhoneTheme.GOOD else if (health > 0.2f) PhoneTheme.WAIT else PhoneTheme.BAD
        )
        canvas.rightAligned(
            Component.literal(pokemon.level.toString()), cell.right - 1, cell.bottom - 11,
            if (against != null && pokemon.level < against) PhoneTheme.WAIT else theme.title
        )
        pose.popPose()

        if (canvas.hovers(cell)) canvas.tooltip = listOf(
            PhoneText.of("pokemon", pokemon.getDisplayName(false), pokemon.level),
            PhoneText.of("top.party.health", pokemon.currentHealth, pokemon.maxHealth)
        )
    }

    /** Cobblemon calls the party non-null, yet it is not there while a world loads. */
    private fun ownParty(): List<Pokemon> = runCatching { CobblemonClient.storage.party.filterNotNull() }.getOrDefault(emptyList())

    // ------------------------------------------------------------- calls

    /**
     * The trainer on the line, close up - or three dots waiting for them.
     *
     * @param seconds Since they answered, null while it rings.
     * @param refused They answered to say no: the picture stays, the line is dead.
     */
    fun caller(canvas: PhoneCanvas, area: Area, trainer: PhoneTrainer, seconds: Long?, refused: Boolean) {
        val theme = canvas.theme
        val centerX = area.x + area.width / 2
        if (seconds == null) {
            val lit = Util.getMillis() / 300 % 3
            for (dot in 0L..2L) {
                canvas.fill(centerX - 13 + dot.toInt() * 10, area.y + area.height / 2 - 3, 6, 6, if (dot == lit) theme.accent else theme.well)
            }
            return
        }
        val picture = Area(centerX - PICTURE / 2, area.y, PICTURE + 1, area.height)
        canvas.fill(picture.x, picture.y, picture.width, picture.height, theme.ring)
        phone.figure.drawCloseUp(canvas, trainer, picture)
        if (refused) return
        // In the middle of what is left on either side.
        val side = (picture.x - area.x) / 2
        canvas.centered(PhoneText.of("top.live"), area.x + side, area.middle(8), PhoneTheme.GOOD, 2 * side - 2 * PAD)
        canvas.centered(Component.literal("%d:%02d".format(seconds / 60, seconds % 60)), area.right - side, area.middle(8), theme.dim)
    }

    private fun model(canvas: PhoneCanvas, pokemon: RenderablePokemon, state: FloatingState, cell: Area, tall: Float) =
        IntroModels.drawPokemon(
            canvas.graphics, pokemon, state, Quaternionf().fromEulerXYZDegrees(MODEL_ROTATION),
            cell.x + cell.width / 2f, cell.y + cell.height / 2f, tall, canvas.partialTick
        )

    private companion object {
        const val LINE = 11
        const val FACE = 22
        const val REWARD = 22
        const val PAD = PhonePage.PAD
        const val COLUMN_GAP = 9
        const val PICTURE = 120
        const val REWARDS = 4
        const val TEAM_STEP = 18
        const val PARTY = 6
        val MODEL_ROTATION = Vector3f(13f, 35f, 0f)
        val BALL: ItemStack by lazy { ItemStack(CobblemonItems.POKE_BALL) }
    }
}
