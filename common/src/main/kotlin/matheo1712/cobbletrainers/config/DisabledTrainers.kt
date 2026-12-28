package matheo1712.cobbletrainers.config

import net.minecraft.resources.ResourceLocation

/**
 * The trainers the admin turned off, one by one or a whole pack at a time.
 *
 * A pack is a **namespace**, which is what the mod calls a pack everywhere else: the first half
 * of a trainer's ID, and the page they are on in the battle phone.
 *
 * An ID nobody provides is kept rather than cleaned up. A pack taken out for an evening would
 * otherwise come back with everything switched on again.
 */
data class DisabledTrainers(
    val trainers: Set<ResourceLocation> = emptySet(),
    val packs: Set<String> = emptySet()
) {
    operator fun contains(id: ResourceLocation): Boolean = id.namespace in packs || id in trainers
}
