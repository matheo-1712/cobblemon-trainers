package matheo1712.cobbletrainers.battle.ai

import java.util.UUID
import kotlin.test.*

class GimmickLedgerTest {
    private val battle = UUID.randomUUID()
    private val left = UUID.randomUUID()
    private val right = UUID.randomUUID()
    private val ledger = GimmickLedger()

    private fun request(pokemon: UUID, turn: Int = 1) = DecisionKey(battle, turn, pokemon, forceSwitch = false)

    @Test fun `both Pokemon of a double battle get their first answer back`() {
        ledger.settle(request(left), "flareblitz", "mega")
        ledger.settle(request(right), "surf", null)

        assertEquals("mega", ledger.recall(request(left), "flareblitz")?.gimmick)
        val partner = assertNotNull(ledger.recall(request(right), "surf"))
        assertNull(partner.gimmick)
    }

    @Test fun `a gimmick weighed for another move is weighed again`() {
        ledger.settle(request(left), "flareblitz", "zmove")
        assertNull(ledger.recall(request(left), "earthquake"))
    }

    @Test fun `one Pokemon spending a gimmick keeps it from its partner only`() {
        ledger.settle(request(left), "flareblitz", "mega")
        assertTrue(ledger.isTaken("mega", request(right)))
        assertFalse(ledger.isTaken("terastal", request(right)))
        assertFalse(ledger.isTaken("mega", request(left)))
    }

    @Test fun `a gimmick that never went out can be tried again next turn`() {
        ledger.settle(request(left), "flareblitz", "mega")
        assertFalse(ledger.isTaken("mega", request(left, turn = 2)))
        assertFalse(ledger.isTaken("mega", request(right, turn = 2)))
        assertNull(ledger.recall(request(left, turn = 2), "flareblitz"))
    }
}
