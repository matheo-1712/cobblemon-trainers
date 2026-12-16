package matheo1712.cobbletrainers.client.gui

import matheo1712.cobbletrainers.intro.IntroLayer

/**
 * The curves of the versus screen: how far into its entrance a layer is, and how it gets there.
 *
 * Pure arithmetic, kept apart from the screen so that it can be read side by side with
 * `web/js/preview.js`, which transcribes it, and tested without a window. Time is in ticks.
 */
internal object IntroMotion {

    /** Ease-out-back, the standard pair. */
    private const val BACK_C1 = 1.70158f
    private const val BACK_C3 = BACK_C1 + 1f

    /** How far into its entrance a layer is, 0 as it starts and 1 once it has landed. */
    fun entrance(layer: IntroLayer, elapsed: Float): Float {
        val since = elapsed - layer.at
        if (since < 0f) return 0f

        val over = layer.length.coerceAtLeast(1).toFloat()
        return ease(layer.ease, (since / over).coerceIn(0f, 1f))
    }

    /** The curve a pack names: `linear`, `in`, or ease-out for anything else. */
    fun ease(name: String, t: Float): Float = when (name) {
        "linear" -> t
        "in" -> t * t * t
        else -> eased(t)
    }

    /** Ease-out cubic, so everything arrives without stopping dead. Clamped to [0, 1]. */
    fun eased(progress: Float): Float {
        val remaining = 1f - progress.coerceIn(0f, 1f)
        return 1f - remaining * remaining * remaining
    }

    /** Ease-out-back: grows past its size and settles, which is what makes a pop a pop. */
    fun popped(t: Float): Float {
        val back = t - 1f
        return 1f + BACK_C3 * back * back * back + BACK_C1 * back * back
    }

    fun lerp(from: Float, to: Float, t: Float): Float = from + (to - from) * t
}
