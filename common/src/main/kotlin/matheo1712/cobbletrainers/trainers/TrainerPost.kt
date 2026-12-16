package matheo1712.cobbletrainers.trainers

import net.minecraft.world.entity.Entity
import net.minecraft.world.phys.Vec3
import java.util.Locale

/**
 * The spot a trainer keeps, and the way they face on it.
 *
 * Written once, the first time a trainer of the mod is loaded, from wherever they stand and
 * whichever way their body faces then - which for a fresh spawn is exactly what the command or
 * the spawner block asked for. The position moves with the trainer each time they leave on an
 * errand, so an operator who `/tp`s one somewhere new gets them back *there*, not at the spot
 * they were first put down.
 */
data class TrainerPost(val x: Double, val y: Double, val z: Double, val yaw: Float) {

    val position: Vec3 get() = Vec3(x, y, z)

    fun movedTo(position: Vec3) = copy(x = position.x, y = position.y, z = position.z)

    companion object {
        private const val SEPARATOR = ";"

        /**
         * Where [entity] stands now. The yaw is the entity's own rotation, not its body's: a
         * trainer standing still only turns head and body to look at people, while `yRot` -
         * what the world saves - keeps the way they were put down facing.
         */
        fun of(entity: Entity) = TrainerPost(entity.x, entity.y, entity.z, entity.yRot)

        fun encode(post: TrainerPost): String =
            listOf(post.x, post.y, post.z, post.yaw.toDouble())
                .joinToString(SEPARATOR) { String.format(Locale.ROOT, "%.2f", it) }

        fun decode(text: String): TrainerPost? {
            val parts = text.split(SEPARATOR).map { it.toDoubleOrNull() ?: return null }
            if (parts.size != 4) return null
            return TrainerPost(parts[0], parts[1], parts[2], parts[3].toFloat())
        }
    }
}
