package matheo1712.cobbletrainers.trainers

/**
 * One of a trainer's two shoulders, and the Pokémon that may sit on it.
 *
 * The Pokémon is a picture, not a team member: it is described in the pack, carried by the
 * entity as an aspect, and only ever drawn. Nothing about it reaches the party or the battle.
 */
enum class TrainerShoulder(val id: String) {

    LEFT("left"),
    RIGHT("right");

    companion object {
        fun of(id: String): TrainerShoulder? = entries.firstOrNull { it.id == id }
    }
}
