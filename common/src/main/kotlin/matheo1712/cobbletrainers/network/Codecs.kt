package matheo1712.cobbletrainers.network

import io.netty.buffer.ByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec
import java.util.Optional

/** A list of strings, as `writeCollection` / `readList` of `writeUtf` would write it. */
internal val STRINGS: StreamCodec<ByteBuf, List<String>> = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list())

/** A presence flag, then the value when there is one: the same bytes as a hand-written `writeBoolean`. */
internal fun <B : ByteBuf, V : Any> StreamCodec<B, V>.nullable(): StreamCodec<B, V?> =
    ByteBufCodecs.optional(this).map<V?>({ it.orElse(null) }, { Optional.ofNullable(it) })
