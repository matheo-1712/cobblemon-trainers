package matheo1712.cobbletrainers.client.phone

import net.minecraft.client.renderer.block.model.BlockModel
import net.minecraft.client.renderer.block.model.ItemTransform
import net.minecraft.client.renderer.block.model.ItemTransforms
import net.minecraft.core.Direction
import java.io.InputStream
import javax.imageio.ImageIO
import kotlin.test.*

/** Reads the item models as the game does: a mistake in one only shows as a purple cube in hand. */
class PhoneModelTest {

    private fun open(path: String): InputStream =
        assertNotNull(javaClass.getResourceAsStream("/assets/cobblemon-trainers/$path"), path)

    private fun model(name: String): BlockModel =
        BlockModel.fromString(open("models/item/$name.json").bufferedReader().use { it.readText() })

    @Test fun `every colour wears its own texture on the shared model`() {
        for (name in listOf("", "_black", "_green", "_pink", "_red", "_white", "_yellow").map { "battle_phone$it" }) {
            val model = model(name)
            assertEquals(listOf("cobblemon-trainers:item/$TEMPLATE"), model.dependencies.map { it.toString() })
            model.resolveParents { model(TEMPLATE) }
            assertEquals("cobblemon-trainers:item/$name", model.getMaterial("phone").texture().toString())
            val image = open("textures/item/$name.png").use(ImageIO::read)
            assertEquals(32 to 32, image.width to image.height, name)
        }
    }

    @Test fun `every face of the shared model is textured, and inside the image`() {
        val elements = model(TEMPLATE).elements
        assertTrue(elements.isNotEmpty())
        for (face in elements.flatMap { it.faces.values }) {
            assertEquals("#phone", face.texture())
            assertTrue(face.uv().uvs.all { it in 0f..16f })
        }
        // The screens look south, which is the side an inventory and the player's eye see.
        assertTrue(elements.any { Direction.SOUTH in it.faces })
    }

    @Test fun `it is posed for the hands, the ground, a frame and the inventory`() {
        val poses: ItemTransforms = model(TEMPLATE).transforms
        listOf(
            poses.firstPersonRightHand, poses.firstPersonLeftHand, poses.thirdPersonRightHand, poses.thirdPersonLeftHand,
            poses.ground, poses.fixed, poses.gui
        ).forEach { assertNotEquals(ItemTransform.NO_TRANSFORM, it) }
    }

    private companion object {
        const val TEMPLATE = "template_battle_phone"
    }
}
