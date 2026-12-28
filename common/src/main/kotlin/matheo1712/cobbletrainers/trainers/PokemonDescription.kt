package matheo1712.cobbletrainers.trainers

import com.cobblemon.mod.common.api.pokemon.PokemonProperties
import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.pokemon.RenderablePokemon
import com.cobblemon.mod.common.pokemon.properties.StringProperty
import net.minecraft.resources.ResourceLocation
import java.util.Locale

/**
 * Reads a Pokémon that is only ever drawn - on a trainer's shoulder, or under them - out of the
 * text a pack described it with.
 */
object PokemonDescription {

    /** Cobblemon's `aspect=<name>` property, which sets an aspect by its own name. */
    private const val ASPECT_KEY = "aspect"

    /**
     * The Pokémon described the way `/pokespawn` takes it (`mimikyu shiny=true`), or null when it
     * names no species this side knows.
     *
     * Built here rather than by `asRenderablePokemon()`, which answers an unknown species with a
     * **random** one, and leaves `aspect=` out: that property is only applied to a real Pokémon,
     * and there is none here.
     */
    fun read(description: String): RenderablePokemon? {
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

    /** Where a rider sits on that Pokémon, as the name of a locator of its model, or null. */
    fun seatOf(pokemon: RenderablePokemon): String? = pokemon.form.riding.seats.firstOrNull()?.locator
}
