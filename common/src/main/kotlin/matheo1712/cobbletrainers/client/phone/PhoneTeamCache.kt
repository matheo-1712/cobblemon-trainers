package matheo1712.cobbletrainers.client.phone

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies
import com.cobblemon.mod.common.client.render.models.blockbench.FloatingState
import com.cobblemon.mod.common.pokemon.RenderablePokemon
import matheo1712.cobbletrainers.client.platform.ClientPlatform
import matheo1712.cobbletrainers.phone.PhoneTeamPayload
import matheo1712.cobbletrainers.phone.RequestPhoneTeamPayload
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation

/**
 * The teams the phone was sent, ready to draw.
 *
 * Asked for like the skins are, one trainer at a time. A species this client does not know - a
 * pack loaded on the server alone - drops out of the team.
 */
internal object PhoneTeamCache {

    class Member(val pokemon: RenderablePokemon, val level: Int, nickname: String) {
        val name: Component = if (nickname.isEmpty()) pokemon.species.translatedName else Component.literal(nickname)

        /** Carries the model's animation from one frame to the next. */
        val state = FloatingState()
    }

    private val teams = mutableMapOf<String, List<Member>>()
    private val pending = mutableSetOf<String>()

    /** The team of that trainer, asking for it the first time. Null while the answer travels. */
    fun get(trainerId: String): List<Member>? {
        teams[trainerId]?.let { return it }
        if (pending.add(trainerId)) ClientPlatform.current.send(RequestPhoneTeamPayload(trainerId))
        return null
    }

    fun accept(payload: PhoneTeamPayload) {
        pending.remove(payload.trainerId)
        teams[payload.trainerId] = payload.members.mapNotNull { member ->
            val species = ResourceLocation.tryParse(member.species)?.let { PokemonSpecies.getByIdentifier(it) }
                ?: return@mapNotNull null
            Member(RenderablePokemon(species, member.aspects.toSet()), member.level, member.nickname)
        }
    }

    /**
     * Drops every team. Done each time the phone is opened, because a win or a new level may
     * have changed the answer, and when a world is left.
     */
    fun clear() {
        teams.clear()
        pending.clear()
    }
}
