package matheo1712.cobbletrainers.client.phone

import kotlin.math.abs
import kotlin.math.cos

/** Draws the phone around its two screens, from the parts of the frame image. */
internal object PhoneShell {

    /** The middle column of both screens, and of the phone. */
    private const val CENTER = PhonePage.WIDTH / 2

    val LOWER = Area(0, 0, PhonePage.WIDTH, PhonePage.HEIGHT)

    /** Right above the lower screen, and in the same pixels. */
    val UPPER = Area(
        0, PhoneShape.HINGE_Y - PhoneShape.LID_BELOW - PhoneShape.TOP_SCREEN, PhonePage.WIDTH, PhoneShape.TOP_SCREEN
    )

    /** The halves go over their screens, so that their edges are what cuts them. */
    fun drawBody(canvas: PhoneCanvas) = part(canvas, PhoneShape.HINGE_Y, PhoneShape.BODY_V, PhoneShape.BODY_HEIGHT)

    /** The round hinge goes over both halves: it is what they turn on. */
    fun drawHinge(canvas: PhoneCanvas) = part(canvas, -PhoneShape.HINGE_HEIGHT, PhoneShape.HINGE_V, PhoneShape.HINGE_HEIGHT)

    /** The lid at [angle], 0 once open. */
    fun drawLid(canvas: PhoneCanvas, angle: Float) {
        if (angle == 0f) return part(canvas, PhoneShape.HINGE_Y - PhoneShape.LID_HEIGHT, PhoneShape.LID_V, PhoneShape.LID_HEIGHT)

        val open = cos(angle) >= 0
        val side = if (open) PhoneShape.LID_V else PhoneShape.BACK_V
        // Darker as it turns away from the light, which is what makes it look like it turns.
        val shade = 0.6f + 0.4f * abs(cos(angle))
        canvas.graphics.setColor(shade, shade, shade, 1f)
        PhoneShape.fold(angle).forEach { row ->
            val v = PhoneShape.LID_HEIGHT - 1 - row.fromHinge
            if (open && PhoneShape.HINGE_Y - PhoneShape.LID_HEIGHT + v in UPPER.y until UPPER.bottom) {
                // Under the edge of the frame, or rounding would let the world through.
                val half = (CENTER * row.scale).toInt() + 2
                canvas.fill(CENTER - half, row.y, half * 2 + 1, 1, canvas.theme.well)
            }
            part(canvas, row.y, side + v, 1, row.scale)
        }
        canvas.graphics.setColor(1f, 1f, 1f, 1f)
    }

    /** [height] rows of the sheet from [v] down, drawn from [y] down. */
    private fun part(canvas: PhoneCanvas, y: Int, v: Int, height: Int, scale: Float = 1f) {
        val half = ((CENTER + PhoneShape.SIDE) * scale).toInt()
        canvas.blit(
            canvas.theme.frame, Area(CENTER - half, y, half * 2 + 1, height),
            0, v, PhoneShape.WIDTH, height, PhoneShape.WIDTH, PhoneShape.SHEET_HEIGHT
        )
    }
}
