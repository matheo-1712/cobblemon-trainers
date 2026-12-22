package matheo1712.cobbletrainers.battle.ai

import kotlin.test.*

class BattleMemoryTest {
    private val memory = BattleMemory()

    @Test fun `a plain screen is down after five turns`() {
        memory.screenPlayed(BattleScreens.REFLECT, turn = 3, lightClay = false)
        assertEquals(setOf(BattleScreens.REFLECT), memory.screensUp(turn = 7))
        assertEquals(emptySet(), memory.screensUp(turn = 8))
    }

    @Test fun `a Light Clay keeps it up for eight`() {
        memory.screenPlayed(BattleScreens.REFLECT, turn = 3, lightClay = true)
        assertEquals(setOf(BattleScreens.REFLECT), memory.screensUp(turn = 10))
        assertEquals(emptySet(), memory.screensUp(turn = 11))
    }

    @Test fun `each screen runs out on its own`() {
        memory.screenPlayed(BattleScreens.REFLECT, turn = 1, lightClay = false)
        memory.screenPlayed(BattleScreens.LIGHT_SCREEN, turn = 4, lightClay = false)
        assertEquals(setOf(BattleScreens.LIGHT_SCREEN), memory.screensUp(turn = 6))
    }
}
