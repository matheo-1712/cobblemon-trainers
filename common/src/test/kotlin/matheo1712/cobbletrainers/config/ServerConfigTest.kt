package matheo1712.cobbletrainers.config

import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import matheo1712.cobbletrainers.config.ServerConfig.CallSettings
import net.minecraft.resources.ResourceLocation
import java.nio.file.Files
import kotlin.test.*

class ServerConfigTest {

    private val erika = ResourceLocation.parse("pack:champions/erika")

    private fun calls(json: String) = ServerConfig.parse("""{"calls":{$json}}""")

    @Test fun `what is written is read back, and nothing in it is a problem`() {
        val custom = ServerConfig(
            CallSettings(false, 5, 30, 200, 0),
            DisabledTrainers(setOf(erika), setOf("other.pack"))
        )
        for (config in listOf(ServerConfig(), custom)) {
            val parsed = ServerConfig.parse(config.toJson().toString())
            assertEquals(config, parsed.config)
            assertEquals(emptyList(), parsed.problems)
        }
    }

    @Test fun `a missing value is its default, silently`() {
        assertEquals(ServerConfig(), ServerConfig.parse("{}").config)
        val parsed = calls(""""sulkSeconds":60""")
        assertEquals(CallSettings(sulkSeconds = 60), parsed.config.calls)
        assertEquals(emptyList(), parsed.problems)
    }

    @Test fun `an unusable value costs that value alone`() {
        val unusable = listOf(
            """"minDistance":2""", """"maxDistance":65""", """"leashDistance":71""", """"sulkSeconds":-1""",
            """"sulkSeconds":1.5""", """"sulkSeconds":"60"""", """"sulkSeconds":null""", """"sulkSeconds":99999999999""",
            """"sulkSeconds":[]""", """"unheardOf":1"""
        )
        for (bad in unusable) {
            val parsed = calls("$bad,\"enabled\":false")
            assertEquals(CallSettings(enabled = false), parsed.config.calls, bad)
            assertEquals(1, parsed.problems.size, bad)
        }
        assertTrue(calls(""""enabled":"no"""").config.calls.enabled)
    }

    @Test fun `distances the wrong way round are both dropped`() {
        // The second one crosses a default nobody wrote.
        for (bad in listOf(""""minDistance":30,"maxDistance":15""", """"minDistance":30""")) {
            val parsed = calls(bad)
            assertEquals(CallSettings(), parsed.config.calls, bad)
            assertContains(parsed.problems.single(), "calls.minDistance")
        }
        assertEquals(20, calls(""""minDistance":20""").config.calls.minDistance)
    }

    @Test fun `a section or a file of the wrong shape`() {
        val parsed = ServerConfig.parse("""{"calls":5,"call":{}}""")
        assertEquals(ServerConfig(), parsed.config)
        assertEquals(2, parsed.problems.size)
        for (bad in listOf("", "[]", "{\"calls\":")) assertFailsWith<JsonParseException>(bad) { ServerConfig.parse(bad) }
    }

    @Test fun `a trainer is disabled by its ID or by its pack`() {
        val disabled = DisabledTrainers(setOf(erika), setOf("other"))
        assertTrue(erika in disabled)
        assertFalse(ResourceLocation.parse("pack:rival") in disabled)
        assertTrue(ResourceLocation.parse("other:anyone") in disabled)
    }

    @Test fun `one unreadable name does not cost the others`() {
        val parsed = ServerConfig.parse(
            """{"disabled":{"trainers":["pack:champions/erika","erika","Bad:ID",3,null],"packs":["other","No Way",""]}}"""
        )
        assertEquals(DisabledTrainers(setOf(erika), setOf("other")), parsed.config.disabled)
        assertEquals(6, parsed.problems.size)
        assertEquals(1, ServerConfig.parse("""{"disabled":{"packs":"other"}}""").problems.size)
    }

    @Test fun `disabling a trainer leaves the rest of the file as it was`() {
        val folder = Files.createTempDirectory("trainers-config")
        try {
            val file = folder.resolve(ServerConfigFile.FILE_NAME)
            Files.writeString(file, """{"calls":{"maxDistance":12,"typo":null},"mine":1}""")
            assertTrue(ServerConfigFile.writeDisabled(file, DisabledTrainers(setOf(erika))))

            val root = JsonParser.parseString(Files.readString(file)).asJsonObject
            assertEquals("{\"maxDistance\":12,\"typo\":null}", root.get("calls").toString())
            assertEquals(1, root.get("mine").asInt)
            assertEquals(setOf(erika), ServerConfigFile.load(file)?.config?.disabled?.trainers)
            assertFalse(ServerConfigFile.writeDisabled(folder.resolve("missing.json"), DisabledTrainers()))
            assertEquals(1, folder.toFile().list()!!.size)
        } finally {
            folder.toFile().deleteRecursively()
        }
    }

    @Test fun `a missing file is created, an existing one is never touched`() {
        val folder = Files.createTempDirectory("trainers-config")
        try {
            val file = folder.resolve("config").resolve(ServerConfigFile.FILE_NAME)
            assertEquals(ServerConfig(), ServerConfigFile.load(file)?.config)
            assertEquals(ServerConfig(), ServerConfig.parse(Files.readString(file)).config)

            val mine = "{\"calls\":{\"maxDistance\":12,\"typo\":1}}"
            Files.writeString(file, mine)
            assertEquals(12, ServerConfigFile.load(file)?.config?.calls?.maxDistance)
            assertEquals(mine, Files.readString(file))

            Files.writeString(file, "{ broken")
            assertNull(ServerConfigFile.load(file))
            assertEquals("{ broken", Files.readString(file))
        } finally {
            folder.toFile().deleteRecursively()
        }
    }
}
