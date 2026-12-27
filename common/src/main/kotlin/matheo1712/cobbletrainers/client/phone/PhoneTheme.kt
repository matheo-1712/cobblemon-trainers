package matheo1712.cobbletrainers.client.phone

import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.phone.BattlePhoneItems
import net.minecraft.resources.ResourceLocation
import java.awt.Color

/**
 * What a phone of one colour looks like: its textures, and the palette of its screen.
 *
 * The palette is written once, in the blue of the default phone. The others keep its brightness
 * and contrast and only change hue, so a phone added later costs a hue and its textures.
 */
internal class PhoneTheme(color: String) {

    private val color = color.takeIf { it in BattlePhoneItems.COLORS } ?: BattlePhoneItems.DEFAULT_COLOR

    val frame = texture("frame")
    val slot = texture("slot")
    val marker = texture("marker")
    val arrowLeft = texture("arrow_left")
    val arrowRight = texture("arrow_right")

    /** One image for every colour: it is only ever white. */
    val slotSelected: ResourceLocation = CobblemonTrainers.id("$FOLDER/slot_selected.png")

    val screen = tint(0xFF16344B)
    val bar = tint(0xFF102A3E)
    val well = tint(0xFF0C2033)
    val plate = tint(0xFF102A3E)
    val plateEdge = tint(0xFF27567A)
    val accent = tint(0xFF5AAAEB)
    val heading = tint(0xFF7FC4E8)
    val rule = tint(0x665AAAEB)
    val hover = tint(0x335AAAEB)
    val veil = tint(0xAA102A3E)
    val ring = tint(0x285AAAEB)
    val title = tint(0xFFFFFFFF)
    val text = tint(0xFFE6F4FF)
    val dim = tint(0xFF8FB6D0)
    val faint = tint(0xFF6A8AA3)
    val key = tint(0xFF2A7BB4)
    val keyShade = tint(0xFF17527C)
    val keyHover = tint(0xFF43A0DC)
    val keyHoverShade = tint(0xFF2270A4)
    val bubble = tint(0xFFE6F4FF)
    val ink = tint(0xFF16344B)

    private fun texture(name: String): ResourceLocation = CobblemonTrainers.id(
        if (color == BattlePhoneItems.DEFAULT_COLOR) "$FOLDER/$name.png" else "$FOLDER/$color/$name.png"
    )

    private fun tint(argb: Long): Int {
        val blue = argb.toInt()
        val shade = SHADES[color] ?: return blue
        val hsb = Color.RGBtoHSB(blue ushr 16 and 0xFF, blue ushr 8 and 0xFF, blue and 0xFF, null)
        val rgb = Color.HSBtoRGB(
            shade.hue ?: 0f,
            if (shade.hue == null) 0f else hsb[1],
            (hsb[2] * shade.brightness).coerceAtMost(1f)
        )
        return (blue and 0xFF000000.toInt()) or (rgb and 0xFFFFFF)
    }

    /** @param hue Null for a phone with no hue at all, black or white. */
    private class Shade(val hue: Float?, val brightness: Float = 1f)

    companion object {
        private const val FOLDER = "textures/gui/battle_phone"

        private val SHADES = mapOf(
            "black" to Shade(null, 0.75f),
            "green" to Shade(0.38f),
            "pink" to Shade(0.90f),
            "red" to Shade(0f),
            "white" to Shade(null, 1.10f),
            "yellow" to Shade(0.13f)
        )

        // These three mean something, so they are the same on every phone.
        const val GOOD = 0xFF6ED28C.toInt()
        const val WAIT = 0xFFF0BE5A.toInt()
        const val BAD = 0xFFF0786E.toInt()
    }
}
