package matheo1712.cobbletrainers.phone

import java.text.Normalizer
import java.util.Locale

/** How the phone's search field reads a name: case and accents do not count. */
object PhoneSearch {

    private val ACCENTS = Regex("\\p{Mn}+")

    fun normalize(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).replace(ACCENTS, "").lowercase(Locale.ROOT).trim()

    /** Whether every word of [query] is somewhere in one of [texts]. A blank query matches all. */
    fun matches(query: String, vararg texts: String): Boolean {
        val words = normalize(query).split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return true
        val haystack = texts.map(::normalize)
        return words.all { word -> haystack.any { word in it } }
    }
}
