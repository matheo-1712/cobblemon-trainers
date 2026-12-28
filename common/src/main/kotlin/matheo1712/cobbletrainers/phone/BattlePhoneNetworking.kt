package matheo1712.cobbletrainers.phone

import matheo1712.cobbletrainers.CobblemonTrainers
import matheo1712.cobbletrainers.network.STRINGS
import matheo1712.cobbletrainers.network.TrainerTeamCodec
import matheo1712.cobbletrainers.network.TrainerTeamMember
import matheo1712.cobbletrainers.platform.Platform
import matheo1712.cobbletrainers.trainers.RewardPreview
import matheo1712.cobbletrainers.trainers.TrainerCalls
import matheo1712.cobbletrainers.trainers.TrainerCosmetics
import matheo1712.cobbletrainers.trainers.TrainerProgress
import matheo1712.cobbletrainers.trainers.TrainerRegistry
import matheo1712.cobbletrainers.trainers.TrainerTeamPreview
import matheo1712.cobbletrainers.trainers.TrainerTrinkets
import net.minecraft.ChatFormatting
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.ComponentSerialization
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack

/**
 * The packets behind the battle phone.
 *
 * The listing goes over whole, once, when the phone is opened. Two things are asked for on top,
 * one trainer at a time: their skin, through the mod's own
 * [matheo1712.cobbletrainers.network.TrainerSkinNetworking], and their team, once beaten.
 *
 * Nothing a client sends is trusted: a key press opens the phone only for a player who carries
 * one, and [TrainerCalls] redoes every check behind the call button.
 */
object BattlePhoneNetworking {

    fun register() {
        val platform = Platform.current
        platform.registerS2C(OpenBattlePhonePayload.TYPE, OpenBattlePhonePayload.CODEC)
        platform.registerS2C(PhoneTeamPayload.TYPE, PhoneTeamPayload.CODEC)
        platform.registerS2C(CallAnswerPayload.TYPE, CallAnswerPayload.CODEC)
        platform.registerC2S(TakeOutPhonePayload.TYPE, TakeOutPhonePayload.CODEC)
        platform.registerC2S(RequestPhoneTeamPayload.TYPE, RequestPhoneTeamPayload.CODEC)
        platform.registerC2S(CallTrainerPayload.TYPE, CallTrainerPayload.CODEC)

        platform.receive(TakeOutPhonePayload.TYPE) { _, player ->
            val phone = BattlePhoneItems.carriedBy(player)
            if (phone != null) open(player, phone.color)
            else player.displayClientMessage(CobblemonTrainers.lang("chat.battle_phone.none"), true)
        }
        platform.receive(RequestPhoneTeamPayload.TYPE) { payload, player -> sendTeam(player, payload.trainerId) }
        platform.receive(CallTrainerPayload.TYPE) { payload, player -> call(player, payload.trainerId) }
    }

    /** Sends the player their own listing, which is what opens the screen on their side. */
    fun open(player: ServerPlayer, color: String) {
        if (!Platform.current.canSend(player, OpenBattlePhonePayload.TYPE)) {
            player.sendSystemMessage(
                CobblemonTrainers.lang("chat.battle_phone.client_required").withStyle(ChatFormatting.RED)
            )
            return
        }
        Platform.current.send(
            player,
            OpenBattlePhonePayload(color, BattlePhoneListing.trainers(player), BattlePhoneListing.leagues(player))
        )
    }

    /**
     * Answers a team request, but only for a trainer this player has beaten: a team is a reward
     * for winning, not a way to scout the next fight. The others get an empty answer rather than
     * none, or the screen would ask again on every frame.
     */
    private fun sendTeam(player: ServerPlayer, rawId: String) {
        val id = ResourceLocation.tryParse(rawId)
        val definition = id?.let { TrainerRegistry.get(it) }?.takeIf { it.progress.listed }
        val members = if (definition != null && TrainerProgress.of(player.server).hasDefeated(id, player.uuid)) {
            TrainerTeamPreview.of(definition, id, player)
        } else {
            emptyList()
        }
        Platform.current.send(player, PhoneTeamPayload(rawId, members))
    }

    private fun call(player: ServerPlayer, rawId: String) {
        val id = ResourceLocation.tryParse(rawId) ?: return
        val answer = TrainerCalls.call(player, id)
        Platform.current.send(player, CallAnswerPayload(rawId, answer.accepted, answer.spoken, answer.lines))
    }
}

/** Client -> server: the phone key was pressed. */
object TakeOutPhonePayload : CustomPacketPayload {

    val TYPE = CustomPacketPayload.Type<TakeOutPhonePayload>(CobblemonTrainers.id("take_out_battle_phone"))
    val CODEC: StreamCodec<RegistryFriendlyByteBuf, TakeOutPhonePayload> = StreamCodec.unit(TakeOutPhonePayload)

    override fun type(): CustomPacketPayload.Type<TakeOutPhonePayload> = TYPE
}

/** Server -> client: everything the phone shows, in display order. Receiving it opens the screen. */
data class OpenBattlePhonePayload(
    val color: String,
    val trainers: List<PhoneTrainer>,
    val leagues: List<PhoneLeague>
) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<OpenBattlePhonePayload> = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<OpenBattlePhonePayload>(CobblemonTrainers.id("open_battle_phone"))

        val CODEC: StreamCodec<RegistryFriendlyByteBuf, OpenBattlePhonePayload> = CustomPacketPayload.codec(
            { payload, buf ->
                buf.writeUtf(payload.color)
                buf.writeAll(payload.trainers) { writeTrainer(it) }
                buf.writeAll(payload.leagues) { writeLeague(it) }
            },
            { buf -> OpenBattlePhonePayload(buf.readUtf(), buf.readAll { readTrainer() }, buf.readAll { readLeague() }) }
        )
    }
}

/** Client -> server: "show me that trainer's team". */
data class RequestPhoneTeamPayload(val trainerId: String) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<RequestPhoneTeamPayload> = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<RequestPhoneTeamPayload>(CobblemonTrainers.id("request_phone_team"))

        val CODEC: StreamCodec<RegistryFriendlyByteBuf, RequestPhoneTeamPayload> = CustomPacketPayload.codec(
            { payload, buf -> buf.writeUtf(payload.trainerId) },
            { buf -> RequestPhoneTeamPayload(buf.readUtf()) }
        )
    }
}

/** Server -> client: the team of one trainer, empty for one this player has not beaten. */
data class PhoneTeamPayload(val trainerId: String, val members: List<TrainerTeamMember>) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<PhoneTeamPayload> = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<PhoneTeamPayload>(CobblemonTrainers.id("phone_team"))

        val CODEC: StreamCodec<RegistryFriendlyByteBuf, PhoneTeamPayload> = CustomPacketPayload.codec(
            { payload, buf ->
                buf.writeUtf(payload.trainerId)
                TrainerTeamCodec.encode(buf, payload.members)
            },
            { buf -> PhoneTeamPayload(buf.readUtf(), TrainerTeamCodec.decode(buf)) }
        )
    }
}

/** Client -> server: "have that trainer come to me". Always answered by a [CallAnswerPayload]. */
data class CallTrainerPayload(val trainerId: String) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<CallTrainerPayload> = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<CallTrainerPayload>(CobblemonTrainers.id("call_trainer"))

        val CODEC: StreamCodec<RegistryFriendlyByteBuf, CallTrainerPayload> = CustomPacketPayload.codec(
            { payload, buf -> buf.writeUtf(payload.trainerId) },
            { buf -> CallTrainerPayload(buf.readUtf()) }
        )
    }
}

/** Server -> client: how a call went, as [TrainerCalls.Answer] words it. */
data class CallAnswerPayload(
    val trainerId: String,
    val accepted: Boolean,
    val spoken: Boolean,
    val lines: List<Component>
) : CustomPacketPayload {

    override fun type(): CustomPacketPayload.Type<CallAnswerPayload> = TYPE

    companion object {
        val TYPE = CustomPacketPayload.Type<CallAnswerPayload>(CobblemonTrainers.id("call_answer"))

        val CODEC: StreamCodec<RegistryFriendlyByteBuf, CallAnswerPayload> = CustomPacketPayload.codec(
            { payload, buf ->
                buf.writeUtf(payload.trainerId)
                buf.writeBoolean(payload.accepted)
                buf.writeBoolean(payload.spoken)
                buf.writeAll(payload.lines) { writeText(it) }
            },
            { buf -> CallAnswerPayload(buf.readUtf(), buf.readBoolean(), buf.readBoolean(), buf.readAll { readText() }) }
        )
    }
}

/*
 * The listing, field by field. Written by hand because a trainer has far more fields than
 * `StreamCodec.composite` takes: each `write` below has its `read` in the same order.
 */

private fun RegistryFriendlyByteBuf.writeTrainer(trainer: PhoneTrainer) {
    writeUtf(trainer.id)
    writeUtf(trainer.name)
    writeVarInt(trainer.level)
    writeVarInt(trainer.teamSize)
    writeVarInt(trainer.slots)
    writeVarInt(trainer.adjustedLevel)
    writeBoolean(trainer.defeated)
    writeBoolean(trainer.rematch)
    writeVarLong(trainer.cooldown)
    writeAll(trainer.requirements) { writeText(it) }
    writeBoolean(trainer.locked)
    writeAll(trainer.rules) { writeText(it) }
    writeUtf(trainer.heal)
    writeUtf(trainer.category)
    writeUtf(trainer.categoryName)
    writeMaybe(trainer.location) { writeText(it) }
    writeBoolean(trainer.here)
    writeBoolean(trainer.anywhere)
    writeBoolean(trainer.callable)
    writeMaybe(trainer.music) { writeUtf(it) }
    writeAll(trainer.rewards) { writeReward(it) }
    STRINGS.encode(this, with(trainer.cosmetics) {
        listOf(
            head, chest, legs, feet, mainHand, offHand, trinkets.face, trinkets.chest, trinkets.wrist,
            trinkets.forearm, trinkets.hand, trinkets.belt, trinkets.ankle, leftShoulder, rightShoulder, mount
        ).map { it.orEmpty() }
    })
}

private fun RegistryFriendlyByteBuf.readTrainer() = PhoneTrainer(
    id = readUtf(),
    name = readUtf(),
    level = readVarInt(),
    teamSize = readVarInt(),
    slots = readVarInt(),
    adjustedLevel = readVarInt(),
    defeated = readBoolean(),
    rematch = readBoolean(),
    cooldown = readVarLong(),
    requirements = readAll { readText() },
    locked = readBoolean(),
    rules = readAll { readText() },
    heal = readUtf(),
    category = readUtf(),
    categoryName = readUtf(),
    location = readMaybe { readText() },
    here = readBoolean(),
    anywhere = readBoolean(),
    callable = readBoolean(),
    music = readMaybe { readUtf() },
    rewards = readAll { readReward() },
    cosmetics = STRINGS.decode(this).map { it.ifEmpty { null } }.let { worn ->
        TrainerCosmetics(
            worn[0], worn[1], worn[2], worn[3], worn[4], worn[5],
            TrainerTrinkets(worn[6], worn[7], worn[8], worn[9], worn[10], worn[11], worn[12]),
            worn[13], worn[14], worn[15]
        )
    }
)

private fun RegistryFriendlyByteBuf.writeLeague(league: PhoneLeague) {
    writeUtf(league.id)
    writeUtf(league.name)
    writeUtf(league.host)
    writeBoolean(league.completed)
    writeAll(league.members) { member ->
        writeUtf(member.id)
        writeUtf(member.name)
        writeVarInt(member.level)
        writeBoolean(member.defeated)
    }
    writeAll(league.rewards) { writeReward(it) }
}

private fun RegistryFriendlyByteBuf.readLeague() = PhoneLeague(
    id = readUtf(),
    name = readUtf(),
    host = readUtf(),
    completed = readBoolean(),
    members = readAll { PhoneLeagueMember(readUtf(), readUtf(), readVarInt(), readBoolean()) },
    rewards = readAll { readReward() }
)

private fun RegistryFriendlyByteBuf.writeReward(reward: RewardPreview) {
    ItemStack.OPTIONAL_STREAM_CODEC.encode(this, reward.stack)
    writeBoolean(reward.once)
    writeBoolean(reward.due)
}

private fun RegistryFriendlyByteBuf.readReward() =
    RewardPreview(ItemStack.OPTIONAL_STREAM_CODEC.decode(this), once = readBoolean(), due = readBoolean())

private fun RegistryFriendlyByteBuf.writeText(text: Component) = ComponentSerialization.STREAM_CODEC.encode(this, text)

private fun RegistryFriendlyByteBuf.readText(): Component = ComponentSerialization.STREAM_CODEC.decode(this)

private inline fun <T> RegistryFriendlyByteBuf.writeAll(items: List<T>, write: RegistryFriendlyByteBuf.(T) -> Unit) {
    writeVarInt(items.size)
    items.forEach { write(it) }
}

private inline fun <T> RegistryFriendlyByteBuf.readAll(read: RegistryFriendlyByteBuf.() -> T): List<T> =
    List(readVarInt()) { read() }

private inline fun <T : Any> RegistryFriendlyByteBuf.writeMaybe(value: T?, write: RegistryFriendlyByteBuf.(T) -> Unit) {
    writeBoolean(value != null)
    if (value != null) write(value)
}

private inline fun <T : Any> RegistryFriendlyByteBuf.readMaybe(read: RegistryFriendlyByteBuf.() -> T): T? =
    if (readBoolean()) read() else null
