package matheo1712.cobbletrainers.battle

import matheo1712.cobbletrainers.CobblemonTrainers

/**
 * Runs code that is not ours, from places where nothing else would catch what it throws.
 *
 * Opening or stopping a battle runs whatever every installed mod hung on it. Cobblemon does so
 * from its own battle tick, which catches; this mod also does it from the server tick and from an
 * entity's death, which do not: one exception there is an "Exception ticking server", and the
 * server is down for a mistake neither the player nor the trainer made.
 *
 * Nothing is hidden: the error is logged whole, with what the mod was doing at the time.
 */
internal object ForeignCode {

    /**
     * What [block] returns, or null when it threw.
     *
     * [LinkageError] on top of the exceptions: a mod built against another version of Cobblemon
     * fails on a missing method, which is not an [Exception]. Anything worse - out of memory, a
     * stack overflow - is not a mod's mistake to survive, and goes through.
     */
    fun <T : Any> guard(what: String, report: (String, Throwable) -> Unit = ::log, block: () -> T?): T? =
        try {
            block()
        } catch (e: Exception) {
            report(what, e)
            null
        } catch (e: LinkageError) {
            report(what, e)
            null
        }

    /** Wraps every handler of [handlers] in place, so that one throwing no longer skips the next. */
    fun <A> isolate(
        handlers: MutableList<(A) -> Unit>,
        what: String,
        report: (String, Throwable) -> Unit = ::log
    ) {
        handlers.replaceAll { handler -> { argument -> guard(what, report) { handler(argument) } } }
    }

    private fun log(what: String, error: Throwable) =
        CobblemonTrainers.LOGGER.error("Failed to {}. This may come from another mod.", what, error)
}
