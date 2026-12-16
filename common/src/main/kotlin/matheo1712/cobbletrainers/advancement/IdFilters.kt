package matheo1712.cobbletrainers.advancement

import net.minecraft.resources.ResourceLocation
import java.util.Optional

// The conditions both triggers of the mod read the same way. An absent condition matches.

/** A full ID (`mon_pack:champions/erika`) is the whole ID; a bare path matches it in any pack. */
internal fun Optional<String>.matchesId(id: ResourceLocation): Boolean =
    map { pattern -> if (':' in pattern) pattern == id.toString() else pattern == id.path }.orElse(true)

/** `pack`: the datapack namespace the ID comes from. */
internal fun Optional<String>.matchesPack(id: ResourceLocation): Boolean =
    map { it == id.namespace }.orElse(true)
