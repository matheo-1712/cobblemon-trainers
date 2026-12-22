package matheo1712.cobbletrainers.battle

import kotlin.test.*

class ForeignCodeTest {
    private val reported = mutableListOf<Throwable>()
    private val report = { _: String, error: Throwable -> reported += error }

    @Test fun `what does not throw goes through untouched`() {
        assertEquals(3, ForeignCode.guard("test", report) { 3 })
        assertTrue(reported.isEmpty())
    }

    @Test fun `an exception and a missing method are reported, not thrown`() {
        assertNull(ForeignCode.guard<Int>("test", report) { throw IllegalStateException() })
        assertNull(ForeignCode.guard<Int>("test", report) { throw NoSuchMethodError() })
        assertEquals(2, reported.size)
    }

    @Test fun `running out of memory is not swallowed`() {
        assertFailsWith<OutOfMemoryError> { ForeignCode.guard<Int>("test", report) { throw OutOfMemoryError() } }
    }

    @Test fun `a handler that throws does not skip the ones after it`() {
        val ran = mutableListOf<String>()
        val handlers = mutableListOf<(String) -> Unit>(
            { ran += "first $it" },
            { error("another mod") },
            { ran += "last $it" }
        )

        ForeignCode.isolate(handlers, "test", report)
        handlers.forEach { it("battle") }

        assertEquals(listOf("first battle", "last battle"), ran)
        assertEquals(1, reported.size)
    }
}
