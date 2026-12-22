package matheo1712.cobbletrainers.trainers

import matheo1712.cobbletrainers.CobblemonTrainers
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer

/**
 * How long a beaten trainer waits before taking a rematch - `progress.cooldown`.
 *
 * The delay is counted in **real time**, not in game ticks: "once a day" is a promise made to a
 * player, who neither sleeps through it nor keeps the server running to see it pass.
 *
 * What is saved is the moment of the win rather than the moment the wait ends - see
 * [TrainerProgress] - so a pack that changes the delay changes it for everyone, on `/reload`.
 */
object TrainerCooldown {

    private val PART = Regex("(\\d+)\\s*([dhms])")
    private val WHOLE = Regex("(?:\\d+\\s*[dhms]\\s*)+")

    /** Milliseconds in one of each unit, longest first: the order a duration is read out in. */
    /** d = day, h = hour, m = minute, s = second **/
    private val UNITS = linkedMapOf(
        "d" to 86_400_000L,
        "h" to 3_600_000L,
        "m" to 60_000L,
        "s" to 1_000L
    )

    /** Far past any real use, and what keeps a silly number from overflowing. */
    private const val MAX_AMOUNT = 36_500L

    /**
     * Reads `24h`, `30m`, `7d` or a sum of those, `1d12h`, as milliseconds. Null when it is not
     * one: a bare number names no unit, and guessing between seconds and hours would be wrong
     * for somebody.
     */
    fun parse(raw: String?): Long? {
        val text = raw?.trim()?.lowercase() ?: return null
        if (!WHOLE.matches(text)) return null
        val total = PART.findAll(text).sumOf { part ->
            val (amount, unit) = part.destructured
            (amount.toLongOrNull() ?: MAX_AMOUNT).coerceAtMost(MAX_AMOUNT) * UNITS.getValue(unit)
        }
        return total.takeIf { it > 0 }
    }

    /**
     * What is left to wait at [now] after a win at [wonAt], or null when the wait is over. Never
     * more than the cooldown itself, which is what a server clock set back would otherwise give.
     */
    fun remaining(wonAt: Long?, cooldown: Long?, now: Long): Long? {
        if (wonAt == null || cooldown == null) return null
        return (wonAt + cooldown - now).coerceAtMost(cooldown).takeIf { it > 0 }
    }

    /** What this player still has to wait before that trainer takes a rematch, or null. */
    fun remaining(player: ServerPlayer, trainerId: ResourceLocation, definition: TrainerDefinition): Long? {
        val cooldown = definition.progress.cooldownMillis ?: return null
        return remaining(
            TrainerProgress.of(player.server).lastVictory(trainerId, player.uuid), cooldown, System.currentTimeMillis()
        )
    }

    /**
     * A wait cut down to its two largest units, as `amount to unit`: nobody plans around the
     * seconds of a day. Rounded up in the smallest one kept, so a player told "1 min" and coming
     * back a minute later is never turned down again.
     */
    internal fun split(millis: Long): List<Pair<Long, String>> {
        val units = UNITS.entries.toList()
        val first = units.indexOfFirst { millis >= it.value }.takeIf { it >= 0 } ?: units.lastIndex
        val smallest = units[minOf(first + 1, units.lastIndex)].value
        var left = (millis + smallest - 1) / smallest * smallest

        val parts = mutableListOf<Pair<Long, String>>()
        for ((unit, size) in units) {
            if (size < smallest) break
            if (left >= size) parts += left / size to unit
            left %= size
        }
        return parts
    }

    /** [split] as a player reads it, in their own language. */
    fun describe(millis: Long): MutableComponent {
        val text = Component.empty()
        split(millis).forEachIndexed { index, (amount, unit) ->
            if (index > 0) text.append(" ")
            text.append(CobblemonTrainers.lang("duration.$unit", amount))
        }
        return text
    }

    /**
     * What a player who comes back too soon is told: the pack's `messages.alreadyDefeated` when
     * it wrote one, with the wait under it - or a line of the mod's that says both.
     */
    fun refusalLines(definition: TrainerDefinition, remaining: Long): List<Component> {
        val wait = describe(remaining)
        val own = definition.messages.alreadyDefeatedLine()
            ?: return listOf(CobblemonTrainers.lang("chat.cooldown", Component.translatable(definition.name), wait))
        return listOf(own, CobblemonTrainers.lang("chat.cooldown_left", wait))
    }
}
