package matheo1712.cobbletrainers.battle.ai

import kotlin.test.*

class BattleSpeedTest {
    @Test fun `paralysis halves speed on top of the stages`() {
        assertEquals(100.0, BattleSpeed.effectiveSpeed(100, stage = 0, paralysed = false))
        assertEquals(50.0, BattleSpeed.effectiveSpeed(100, stage = 0, paralysed = true))
        assertEquals(100.0, BattleSpeed.effectiveSpeed(100, stage = 2, paralysed = true))
    }
}
