package matheo1712.cobbletrainers.phone

import com.google.gson.JsonParser
import kotlin.test.*

class PhoneLangTest {

    private fun lang(name: String): Map<String, String> =
        javaClass.getResourceAsStream("/assets/cobblemon-trainers/lang/$name.json")!!.reader()
            .use(JsonParser::parseReader).asJsonObject.entrySet().associate { it.key to it.value.asString }

    @Test fun `both languages say the same things with the same arguments`() {
        val english = lang("en_us")
        val french = lang("fr_fr")
        assertEquals(english.keys, french.keys)
        val holes = Regex("%(\\d+\\$)?s")
        english.forEach { (key, text) ->
            assertEquals(holes.findAll(text).count(), holes.findAll(french.getValue(key)).count(), key)
        }
    }

    @Test fun `every filter and every colour has a name`() {
        val english = lang("en_us")
        PhoneFilter.entries.forEach { assertContains(english, "cobblemon-trainers.screen.battle_phone.filter.${it.key}") }
        // Spelled out: reading them off BattlePhoneItems would build items, which only a game can.
        listOf("black", "green", "pink", "red", "white", "yellow").forEach { assertContains(english, "item.cobblemon-trainers.battle_phone_$it") }
    }
}
