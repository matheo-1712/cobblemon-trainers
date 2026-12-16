package matheo1712.cobbletrainers.client

import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.client.resources.sounds.SoundInstance
import net.minecraft.resources.ResourceLocation
import net.minecraft.sounds.SoundSource

/**
 * A sound that sits on the listener rather than somewhere in the world: `relative`, with no
 * attenuation, like every music vanilla plays. Where the player stands changes nothing, and a
 * mono file is not spatialised.
 *
 * The full constructor takes a [ResourceLocation] rather than a `SoundEvent`, which is what
 * keeps a track no registry knows about playable - the battle theme and an intro's stingers are
 * both named by a pack.
 */
internal fun listenerSound(
    location: ResourceLocation,
    source: SoundSource,
    volume: Float,
    pitch: Float,
    looping: Boolean
): SimpleSoundInstance = SimpleSoundInstance(
    location,
    source,
    volume,
    pitch,
    SoundInstance.createUnseededRandom(),
    looping,
    0,
    SoundInstance.Attenuation.NONE,
    0.0,
    0.0,
    0.0,
    true
)
