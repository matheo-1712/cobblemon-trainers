package matheo1712.cobbletrainers.network

import io.netty.buffer.ByteBuf
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.codec.ByteBufCodecs
import net.minecraft.network.codec.StreamCodec

/**
 * One Pokémon of a revealed team.
 *
 * @param species Full species ID, `cobblemon:pikachu`, so the client looks it up in its own
 *   synced registry rather than guessing from a name.
 * @param aspects What the Pokémon ended up with once built - this is what picks the model, a
 *   regional form and a shiny included.
 * @param nickname Empty when the Pokémon has none.
 */
data class TrainerTeamMember(
    val species: String,
    val aspects: List<String>,
    val level: Int,
    val nickname: String
)

/** Shared wire format for teams revealed by the phone and by intro layers. */
object TrainerTeamCodec : StreamCodec<FriendlyByteBuf, List<TrainerTeamMember>> {

    private val MEMBER: StreamCodec<ByteBuf, TrainerTeamMember> = StreamCodec.composite(
        ByteBufCodecs.STRING_UTF8, TrainerTeamMember::species,
        STRINGS, TrainerTeamMember::aspects,
        ByteBufCodecs.VAR_INT, TrainerTeamMember::level,
        ByteBufCodecs.STRING_UTF8, TrainerTeamMember::nickname,
        ::TrainerTeamMember
    )

    private val LIST: StreamCodec<ByteBuf, List<TrainerTeamMember>> = MEMBER.apply(ByteBufCodecs.list())

    override fun encode(buf: FriendlyByteBuf, members: List<TrainerTeamMember>) = LIST.encode(buf, members)

    override fun decode(buf: FriendlyByteBuf): List<TrainerTeamMember> = LIST.decode(buf)
}
