package matheo1712.cobbletrainers.trainers

import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.pokemon.RenderablePokemon
import com.cobblemon.mod.common.pokemon.properties.StringProperty
import net.minecraft.resources.ResourceLocation
import java.util.Locale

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

        /** Cobblemon's `aspect=<name>` property, which sets an aspect by its own name. */
        private const val ASPECT_KEY = "aspect"

        fun of(id: String): TrainerShoulder? = entries.firstOrNull { it.id == id }

        /**
         * The Pokémon a pack described the way `/pokespawn` takes it (`mimikyu shiny=true`), or
         * null when it names no species this side knows.
         *
         * Built here rather than by `asRenderablePokemon()`, which answers an unknown species
         * with a **random** one, and leaves `aspect=` out: that property is only applied to a
         * real Pokémon, and there is none here.
         */
        fun pokemon(description: String): RenderablePokemon? {
            val written = description.trim().lowercase(Locale.ROOT)
            if (written.isEmpty()) return null

            val properties = PokemonProperties.parse(written)
            val name = properties.species ?: return null
            val id = ResourceLocation.tryParse(if (name.contains(':')) name else "cobblemon:$name") ?: return null
            val species = PokemonSpecies.getByIdentifier(id) ?: return null

            val named = properties.customProperties.filterIsInstance<StringProperty>()
                .filter { it.key == ASPECT_KEY }.map { it.value }
            return RenderablePokemon(species, properties.aspects + named)
        }
    }
}
