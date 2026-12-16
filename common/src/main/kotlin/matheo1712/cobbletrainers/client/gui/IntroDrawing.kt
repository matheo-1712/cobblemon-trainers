package matheo1712.cobbletrainers.client.gui

import com.mojang.blaze3d.platform.NativeImage
import com.mojang.blaze3d.vertex.PoseStack
import matheo1712.cobbletrainers.CobblemonTrainers
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.resources.ResourceLocation

/** [rgb] with [alpha] on top, the form every `GuiGraphics` colour argument takes. */
internal fun argb(alpha: Float, rgb: Int): Int =
    ((alpha.coerceIn(0f, 1f) * 255f).toInt() shl 24) or rgb

/** A `#RRGGBB` a pack wrote, or [fallback] when it wrote none - or nonsense. */
internal fun rgb(color: String?, fallback: Int): Int {
    val text = color?.trim()?.removePrefix("#") ?: return fallback
    return text.toIntOrNull(16)?.and(0xFFFFFF) ?: fallback
}

/** Draws inside a pushed pose, popped afterwards. */
internal inline fun GuiGraphics.withPose(draw: PoseStack.() -> Unit) {
    val pose = pose()
    pose.pushPose()
    pose.draw()
    pose.popPose()
}

/**
 * Draws with the shader colour set to [rgb] and [alpha], then puts it back to white.
 *
 * `setColor` settles the batch in hand before the colour changes, so the tint lands on what
 * [draw] draws and not on whatever shared its batch. That is also the only way an item fades:
 * `renderItem` has no tint of its own.
 */
internal inline fun GuiGraphics.tinted(rgb: Int, alpha: Float, draw: () -> Unit) {
    setColor(((rgb shr 16) and 0xFF) / 255f, ((rgb shr 8) and 0xFF) / 255f, (rgb and 0xFF) / 255f, alpha)
    draw()
    setColor(1f, 1f, 1f, 1f)
}

/**
 * The size of the images a scene names, read once per screen - a blit has to know what it is
 * cutting out of. A texture that is missing or unreadable is logged once and remembered as such.
 */
internal class IntroTextureSizes(private val introId: String) {

    private val sizes = mutableMapOf<ResourceLocation, Pair<Int, Int>?>()

    /** Not `getOrPut`, which takes a null for "not there yet" and would warn on every frame. */
    operator fun get(texture: ResourceLocation): Pair<Int, Int>? {
        if (texture in sizes) return sizes[texture]
        return read(texture).also { sizes[texture] = it }
    }

    private fun read(texture: ResourceLocation): Pair<Int, Int>? {
        val resource = Minecraft.getInstance().resourceManager.getResource(texture).orElse(null)
        if (resource == null) {
            CobblemonTrainers.LOGGER.warn(
                "Intro {}: no texture {} on this client. It has to ship under assets/, in a pack the client loads.",
                introId, texture
            )
            return null
        }

        return try {
            resource.open().use { stream -> NativeImage.read(stream).use { it.width to it.height } }
        } catch (e: Exception) {
            CobblemonTrainers.LOGGER.warn("Intro {}: unreadable texture {}: {}", introId, texture, e.message)
            null
        }
    }
}
