package matheo1712.cobbletrainers.battle

import matheo1712.cobbletrainers.network.BattleMusicNetworking
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer

/**
 * Plays and stops the battle music of a trainer.
 *
 * The server only ever names the track: nothing goes through `BuiltInRegistries.SOUND_EVENT`,
 * so a datapack may name any track without the mod knowing about it beforehand. Resolving the
 * name is the client's job, exactly as for a sound packet - which means the track has to be
 * provided by a resource pack (the mod jar is one, hence [DEFAULT_TRACK] working out of the
 * box).
 *
 * The music is sent to the players of the battle only, and never persisted: nothing here
 * tracks what is playing, [stop] simply tells the client to drop whatever theme it has. Which
 * is also why a track edited through `/reload` mid-battle keeps playing until the battle ends.
 *
 * The client owns the playback - see [BattleMusicNetworking] for the two reasons why, both of
 * them things a `ClientboundSoundPacket` cannot decide: the track loops until the battle is
 * over, and the world's own music stays quiet for its whole length.
 */
object TrainerBattleMusic {

    /** The track every trainer plays unless its `battle.music` says otherwise. */
    const val DEFAULT_TRACK: String = "cobblemon-trainers:battle_music.default"

    /**
     * Well below 1: a battle theme plays for minutes over everything else, and at full volume it
     * drowns the battle it goes with. The player's *Music* slider applies on top.
     */
    // i lost my ear
    const val VOLUME = 0.3f

    /** Playback speed, not loudness - anything but 1 transposes the whole track. */
    const val PITCH = 1.0f

    /**
     * Starts the music for every player of the battle, alone: whatever else was playing in the
     * music category is stopped client-side just before the theme starts.
     */
    fun start(track: String?, players: List<ServerPlayer>) {
        val sound = parse(track) ?: return
        players.forEach { BattleMusicNetworking.play(it, sound, VOLUME, PITCH) }
    }

    /**
     * Stops the music. Harmless when the track never started - but only sent for a trainer that
     * named one, so that a silent trainer never takes the world's music away on its way out.
     */
    fun stop(track: String?, players: List<ServerPlayer>) {
        parse(track) ?: return

        players.forEach { BattleMusicNetworking.silence(it) }
    }

    /**
     * Null for a trainer without music, or for a name that is not a valid sound ID - which
     * [matheo1712.cobbletrainers.trainers.TrainerBattleSettings.validate] warned about at load.
     */
    private fun parse(track: String?): ResourceLocation? =
        track?.takeIf { it.isNotBlank() }?.let(ResourceLocation::tryParse)
}
