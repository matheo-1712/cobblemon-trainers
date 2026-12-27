package matheo1712.cobbletrainers.client.phone

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * The measures of the phone, and how it moves. Plain numbers and nothing drawn, so that they can
 * be tested.
 *
 * It is drawn pixel for pixel, since shrinking it blurs every line. A window has at least 240
 * pixels of height, 270 on a full HD screen, and the phone should not fill them: hence a short
 * upper screen, thin borders, and one size for every window.
 *
 * Everything is symmetrical around the middle of the screens: both halves are as wide, both
 * screens too and one right above the other, with a column on either side.
 */
internal object PhoneShape {

    const val WIDTH = 385

    /** The columns beside the screens. */
    const val SIDE = 38

    const val TOP_SCREEN = 36
    private const val LID_ABOVE = 7
    const val LID_BELOW = 5
    const val LID_HEIGHT = LID_ABOVE + TOP_SCREEN + LID_BELOW

    private const val BODY_ABOVE = 12
    private const val BODY_BELOW = 8
    const val BODY_HEIGHT = BODY_ABOVE + PhonePage.HEIGHT + BODY_BELOW

    const val HEIGHT = LID_HEIGHT + BODY_HEIGHT

    /** The hinge covers all there is between the two screens. */
    const val HINGE_HEIGHT = LID_BELOW + BODY_ABOVE

    /** Where the lid turns, counted from the corner of the lower screen. */
    const val HINGE_Y = -BODY_ABOVE

    /** First row of each part in the frame image, which is a sheet of them and not a picture. */
    const val LID_V = 0
    const val BACK_V = LID_V + LID_HEIGHT
    const val BODY_V = BACK_V + LID_HEIGHT
    const val HINGE_V = BODY_V + BODY_HEIGHT
    const val SHEET_HEIGHT = HINGE_V + HINGE_HEIGHT

    /** How far the eye is from the phone, in its pixels. Less makes the turning lid swell more. */
    private const val EYE = 800f

    /** One row of the turning lid: where it lands, how wide it looks, and what part of it it is. */
    class FoldedRow(val y: Int, val scale: Float, val fromHinge: Int)

    /**
     * The lid seen turning around its hinge, row by row.
     *
     * @param angle 0 when open, standing over the hinge; pi when closed, lying on the body.
     */
    fun fold(angle: Float): List<FoldedRow> {
        val length = LID_HEIGHT
        val up = cos(angle)
        val near = sin(angle)
        val reach = abs(length * up / (1 - length * near / EYE)).toInt()
        return List(reach) { index ->
            // Back from where a row is seen to where it is on the lid, then to how close it is.
            val seen = (index + 0.5f) * if (up >= 0) 1 else -1
            val distance = seen / (up + seen * near / EYE)
            FoldedRow(
                y = if (up >= 0) HINGE_Y - 1 - index else HINGE_Y + index,
                scale = 1 / (1 - distance * near / EYE),
                fromHinge = distance.toInt().coerceIn(0, length - 1)
            )
        }
    }

    // ------------------------------------------------------------- movement

    /** Milliseconds. Closing is the same film backwards, and shorter: it stands in the way. */
    const val OPENING = 480f
    const val CLOSING = 220f

    /** The most one frame may move it. The first frames load models and textures, and a film told
     *  by the clock alone would be over by the time they are done. */
    const val LONGEST_FRAME = 50L

    /** What is left of the way up from under the window, 1 to 0. */
    fun drop(progress: Float): Float = part(progress, 0f, 0.45f).let { (1 - it) * (1 - it) * (1 - it) }

    /** The angle of the lid. It goes a little too far and settles, like a real one clicking open. */
    fun angle(progress: Float): Float {
        val t = part(progress, 0.25f, LID_SETTLED)
        if (t >= 1f) return 0f
        val back = t - 1
        return PI.toFloat() * -(back * back * ((OVERSHOOT + 1) * back + OVERSHOOT))
    }

    /** How lit the screens are, 0 to 1. Both at once, which takes a lid that stands still. */
    fun light(progress: Float): Float = part(progress, LID_SETTLED, 1f)

    private const val LID_SETTLED = 0.78f
    private const val OVERSHOOT = 1.1f

    private fun part(progress: Float, from: Float, to: Float) = ((progress - from) / (to - from)).coerceIn(0f, 1f)
}
