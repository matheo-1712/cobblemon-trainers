package matheo1712.cobbletrainers.trainers

import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.battle.TrainerLevelScaling
import matheo1712.cobbletrainers.network.TrainerTeamMember
import matheo1712.cobbletrainers.parser.ShowdownTeamParser
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer

/**
 * A trainer's team as a screen draws it: species, final aspects, level and nickname.
 *
 * Whether a player may see it is the caller's decision - the battle phone shows it only once the
 * trainer is beaten, an intro only when one of its layers draws a Pokémon. This only builds it.
 */
object TrainerTeamPreview {

    /**
     * Builds the team the way [TrainerSpawner] does. That detour is the only way to know the
     * aspects a Pokémon ends up with: the parser puts a form in the property string, and only
     * `create()` turns it into the aspect set the client needs to draw the right model. One
     * bad entry costs its slot, not the whole team.
     *
     * A trainer whose `battle.level` is automatic is shown at the level it would fight [player] at,
     * over every `Level:` line, exactly as [TrainerLevelScaling] sets it in battle - and with the
     * level tier of `teams` the battle would pick, see [TrainerTeams].
     *
     * One with a `teamPool` is shown with the team this player last beat: the next draw is not
     * made yet. A victory with no team on record - from before the pool, or written by a command -
     * shows the head of the pool.
     */
    fun of(definition: TrainerDefinition, trainerId: ResourceLocation, player: ServerPlayer): List<TrainerTeamMember> {
        val level = TrainerLevelScaling.battleLevel(player, definition)
        val team = if (TrainerTeams.draws(definition, level)) {
            TrainerProgress.of(player.server).facedTeam(trainerId, player.uuid)
                ?: TrainerTeams.sampleFor(definition, level)
        } else {
            TrainerTeams.teamFor(definition, level)
        }
        return of(definition, trainerId, player, team)
    }

    /** [team] - Showdown entries - at the levels this trainer would fight [player] at. */
    fun of(
        definition: TrainerDefinition,
        trainerId: ResourceLocation,
        player: ServerPlayer,
        team: List<String>
    ): List<TrainerTeamMember> {
        val scaled = TrainerLevelScaling.levelFor(player, definition)
        return ShowdownTeamParser.parse(team).mapNotNull { properties ->
            if (scaled != null) properties.level = scaled
            else if (properties.level == null) properties.level = definition.battle.level.value
            try {
                val pokemon = ShowdownTeamParser.createPokemon(properties)
                TrainerTeamMember(
                    species = pokemon.species.resourceIdentifier.toString(),
                    aspects = pokemon.aspects.toList(),
                    level = pokemon.level,
                    nickname = pokemon.nickname?.string.orEmpty()
                )
            } catch (e: Exception) {
                CobblemonTrainers.LOGGER.warn(
                    "Skipping a Pokémon of trainer {} in a team preview: {}",
                    trainerId,
                    e.message
                )
                null
            }
        }
    }
}
