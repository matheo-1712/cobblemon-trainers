package matheo1712.cobbletrainers.trainers

import com.google.gson.Gson
import kotlin.test.*

class TrainerChallengeRangeTest {
    @Test fun `no challenge range unless the trainer asks for one`() {
        val battle = Gson().fromJson("""{"battle":{"level":10}}""", TrainerDefinition::class.java).battle
        assertEquals(0, battle.challengeReach())
    }

    @Test fun `the challenge range is read and bounded`() {
        val battle = Gson().fromJson("""{"battle":{"challengeRange":10}}""", TrainerDefinition::class.java).battle
        assertEquals(10, battle.challengeReach())
        assertEquals(0, TrainerBattleSettings(challengeRange = -3).challengeReach())
        assertEquals(
            TrainerBattleSettings.MAX_CHALLENGE_RANGE,
            TrainerBattleSettings(challengeRange = 200).challengeReach()
        )
    }

    @Test fun `the range reaches the client through its aspect`() {
        val aspect = TrainerAspects.CHALLENGE.of(12)
        assertEquals("trainer_challenge:12", aspect)
        assertEquals(12, TrainerAspects.CHALLENGE.read(listOf("trainer_id:a:b", aspect)))
        assertNull(TrainerAspects.CHALLENGE.read(listOf("trainer_challenge:far")))
    }
}
