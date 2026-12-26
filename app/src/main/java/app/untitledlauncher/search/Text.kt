package app.untitledlauncher.search

import android.os.Build
import java.text.Normalizer

/**
 * Text as search compares it: lower case, no accents, other scripts spelled in Latin letters where
 * the system can ("Москва" → "moskva"), runs of spaces and separators kept as one space so word
 * starts still show. Done once per app name, never per keystroke.
 */
object Text {
    private val marks = Regex("\\p{Mn}+")
    private val separators = Regex("[\\s\\-_./:·•|]+")
    private val special = mapOf('ß' to "ss", 'æ' to "ae", 'œ' to "oe", 'ø' to "o", 'ł' to "l", 'đ' to "d", 'ð' to "d", 'þ' to "th", 'ı' to "i", '’' to "'", '‘' to "'")

    private val latin by lazy {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { android.icu.text.Transliterator.getInstance("Any-Latin; Latin-ASCII") }.getOrNull()
        } else null
    }

    fun normalize(input: String): String {
        if (input.isEmpty()) return input
        var s = input.lowercase()
        // Only letters from other scripts bring in the transliteration (its tables are heavy):
        // a typographic apostrophe or a dash is past Latin too, but has nothing to change.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && s.any { it.code > 0x24F && it.isLetter() }) {
            latin?.let { t -> s = runCatching { t.transliterate(s) }.getOrDefault(s).lowercase() }
        }
        s = Normalizer.normalize(s, Normalizer.Form.NFD).replace(marks, "")
        if (s.any { it in special }) s = buildString { for (c in s) append(special[c] ?: c) }
        return s.replace(separators, " ").trim()
    }

    /** First letter of each word: "youtube music" → "ym". */
    fun initials(normalized: String): String = buildString {
        var start = true
        for (c in normalized) {
            if (c == ' ') start = true else if (start) { append(c); start = false }
        }
    }
}
