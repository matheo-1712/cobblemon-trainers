package matheo1712.cobbletrainers.phone

import io.netty.buffer.Unpooled
import matheo1712.cobbletrainers.network.TrainerTeamMember
import matheo1712.cobbletrainers.trainers.TrainerCosmetics
import matheo1712.cobbletrainers.trainers.TrainerTrinkets
import net.minecraft.SharedConstants
import net.minecraft.core.RegistryAccess
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.chat.Component
import net.minecraft.network.codec.StreamCodec
import net.minecraft.server.Bootstrap
import org.junit.BeforeClass
import kotlin.test.*

class PhoneListingTest {

    companion object {
        /** Text components reach the item registry through their hover events. */
        @BeforeClass
        @JvmStatic
        fun bootstrap() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private fun trainer(
        defeated: Boolean = false,
        rematch: Boolean = true,
        cooldown: Long = 0,
        missing: List<String> = emptyList(),
        locked: Boolean = false,
        here: Boolean = true,
        callable: Boolean = true
    ) = PhoneTrainer(
        id = "pack:erika", name = "trainer.erika", level = 50, teamSize = 6, slots = 2, adjustedLevel = 50,
        defeated = defeated, rematch = rematch, cooldown = cooldown,
        requirements = missing.map(Component::literal), locked = locked,
        rules = listOf(Component.translatable("rule", 80)), heal = "both",
        category = "pack:champions", categoryName = "category.pack.champions",
        location = Component.literal("plains"), here = here, anywhere = false, callable = callable,
        music = "pack:theme", rewards = emptyList(),
        cosmetics = TrainerCosmetics(head = "a:hat", offHand = "a:shield", trinkets = TrainerTrinkets(face = "a:mask", ankle = "a:ring"),
            leftShoulder = "mimikyu shiny=true", rightShoulder = "joltik", mount = "arcanine")
    )

    private fun <T : Any> roundTrip(codec: StreamCodec<in RegistryFriendlyByteBuf, T>, payload: T) {
        val buf = RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY)
        try {
            codec.encode(buf, payload)
            assertEquals(payload, codec.decode(buf))
            assertEquals(0, buf.readableBytes())
        } finally {
            buf.release()
        }
    }

    @Test fun `the listing keeps every field`() {
        val bare = trainer(cooldown = 90_000, missing = listOf("a", "b"), locked = true)
            .copy(id = "other:joy", location = null, music = null, cosmetics = TrainerCosmetics(), heal = "", category = "")
        val league = PhoneLeague(
            "pack:council", "Council", "Referee", completed = true,
            members = listOf(PhoneLeagueMember("pack:erika", "Erika", 50, true), PhoneLeagueMember("", "", 0, false)),
            rewards = emptyList()
        )
        roundTrip(OpenBattlePhonePayload.CODEC, OpenBattlePhonePayload("red", listOf(trainer(defeated = true), bare), listOf(league)))
        roundTrip(OpenBattlePhonePayload.CODEC, OpenBattlePhonePayload("blue", emptyList(), emptyList()))
    }

    @Test fun `the other packets keep every field`() {
        roundTrip(TakeOutPhonePayload.CODEC, TakeOutPhonePayload)
        roundTrip(RequestPhoneTeamPayload.CODEC, RequestPhoneTeamPayload("pack:erika"))
        roundTrip(CallTrainerPayload.CODEC, CallTrainerPayload("pack:erika"))
        roundTrip(PhoneTeamPayload.CODEC, PhoneTeamPayload("pack:erika", listOf(TrainerTeamMember("cobblemon:eevee", listOf("shiny"), 50, ""))))
        roundTrip(CallAnswerPayload.CODEC, CallAnswerPayload("pack:erika", true, false, listOf(Component.literal("Coming"))))
    }

    @Test fun `a trainer never beaten is open, locked, or turns the team down`() {
        assertEquals(PhoneStatus.OPEN, trainer().status(0))
        assertEquals(PhoneStatus.LOCKED, trainer(missing = listOf("badge"), locked = true).status(0))
        assertEquals(PhoneStatus.TEAM_REFUSED, trainer(missing = listOf("level")).status(0))
    }

    @Test fun `a cooldown runs out while the phone is open`() {
        val resting = trainer(defeated = true, cooldown = 5000)
        assertEquals(PhoneStatus.RESTING, resting.status(4999))
        assertEquals(PhoneStatus.REMATCH, resting.status(5000))
        assertEquals(0, resting.cooldownLeft(9000))
    }

    @Test fun `a trainer beaten for good stays so whatever else is missing`() {
        val done = trainer(defeated = true, rematch = false, cooldown = 5000, missing = listOf("badge"), locked = true)
        assertEquals(PhoneStatus.DONE, done.status(0))
        assertFalse(done.answers(0))
    }

    @Test fun `each filter keeps what its name says`() {
        val open = trainer()
        val away = trainer(here = false)
        val mute = trainer(callable = false)
        val locked = trainer(missing = listOf("badge"), locked = true)
        val refused = trainer(missing = listOf("level"))
        val rematch = trainer(defeated = true)
        val resting = trainer(defeated = true, cooldown = 1000)
        val all = listOf(open, away, mute, locked, refused, rematch, resting)
        fun kept(filter: PhoneFilter) = all.filter { filter.accepts(it, 0) }

        assertEquals(all, kept(PhoneFilter.ALL))
        assertEquals(listOf(open, away, mute, refused), kept(PhoneFilter.TO_BEAT))
        assertEquals(listOf(open, rematch), kept(PhoneFilter.HERE))
        assertEquals(listOf(rematch), kept(PhoneFilter.REMATCH))
        assertEquals(listOf(locked), kept(PhoneFilter.LOCKED))
    }

    @Test fun `search ignores case, accents and word order`() {
        assertTrue(PhoneSearch.matches("", "Érika"))
        assertTrue(PhoneSearch.matches("eri", "Érika"))
        assertTrue(PhoneSearch.matches("LEAGUE érika", "Erika", "League"))
        assertFalse(PhoneSearch.matches("erika gym", "Érika", "League"))
    }
}
