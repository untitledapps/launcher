package app.untitledlauncher.search

import java.text.Normalizer

/** Where a command is listed on its settings page. */
enum class CommandGroup { Phone, Time, People, Notes }

/**
 * Everything search can be told to do, with the word that says it: one or two, in English
 * whatever the phone's language, and the user's own beside. [panel] is the quick panel it opens, [bare] that it also works with no word ("10 min").
 */
enum class CommandAction(val group: CommandGroup, val words: List<String>, val panel: String? = null, val bare: Boolean = false) {
    Torch(CommandGroup.Phone, listOf("flashlight")),
    Wifi(CommandGroup.Phone, listOf("wifi"), "wifi"),
    Internet(CommandGroup.Phone, listOf("internet"), "internet"),
    Bluetooth(CommandGroup.Phone, listOf("bt", "bluetooth"), "bluetooth"),
    Volume(CommandGroup.Phone, listOf("vol", "volume"), "volume"),
    Nfc(CommandGroup.Phone, listOf("nfc"), "nfc"),
    Dnd(CommandGroup.Phone, listOf("dnd"), "dnd"),
    Airplane(CommandGroup.Phone, listOf("airplane"), "airplane"),
    Timer(CommandGroup.Time, listOf("timer"), bare = true),
    Alarm(CommandGroup.Time, listOf("alarm"), bare = true),
    Event(CommandGroup.Time, listOf("event")),
    Call(CommandGroup.People, listOf("call")),
    Message(CommandGroup.People, listOf("text")),
    Directions(CommandGroup.People, listOf("go to", "directions")),
    Note(CommandGroup.Notes, listOf("note")),
    Task(CommandGroup.Notes, listOf("task")),
    Grocery(CommandGroup.Notes, listOf("groceries")),
}

/**
 * The words search understands: each action's own less those turned [off] ("Timer:minuteur"; the
 * word left empty is "no word at all"), plus the user's, by action name ([added]).
 */
class CommandWords(val off: Set<String> = emptySet(), val added: Map<String, List<String>> = emptyMap()) {
    /** The user's own words for [a]. */
    fun own(a: CommandAction): List<String> = added[a.name].orEmpty()

    fun isOn(a: CommandAction, word: String) = id(a, word) !in off

    /** With no word at all ("10 min", "7:30"). */
    fun bare(a: CommandAction) = a.bare && isOn(a, "")

    /** What's understood for [a], folded, longest first ("itinéraire vers" before "itinéraire"). */
    private val understood: Map<CommandAction, List<String>> = CommandAction.entries.associateWith { a ->
        (a.words + own(a)).filter { isOn(a, it) }.map(::fold).filter { it.isNotEmpty() }.distinct().sortedByDescending { it.length }
    }

    /** The action already understanding [word], other than [but]. */
    fun takenBy(word: String, but: CommandAction? = null): CommandAction? {
        val w = fold(word)
        return CommandAction.entries.firstOrNull { it != but && w in understood.getValue(it) }
    }

    private val alternatives = understood.mapValues { (_, words) ->
        // "(?!)" matches nothing: an action with every word off.
        if (words.isEmpty()) "(?!)" else words.joinToString("|") { w -> w.split(' ').joinToString("[\\s-]+") { Regex.escape(it) } }
    }
    private val starts = CommandAction.entries.associateWith { a ->
        Regex("^" + (if (a.group == CommandGroup.Notes) "@?" else "") + "(?:${alternatives.getValue(a)})\\s+(.+)$", RegexOption.DOT_MATCHES_ALL)
    }

    /** [raw] is one of [a]'s words, alone. */
    fun says(a: CommandAction, raw: String): Boolean = fold(raw) in understood.getValue(a)

    /** [raw] is one of [a]'s words begun, not finished. */
    fun begins(a: CommandAction, raw: String): Boolean {
        val f = fold(raw)
        return understood.getValue(a).let { words -> f !in words && words.any { it.startsWith(f) } }
    }

    /** What follows [a]'s word in [raw], as it was typed; null when it doesn't start with one. */
    fun after(a: CommandAction, raw: String): String? {
        val t = Normalizer.normalize(raw.trim(), Normalizer.Form.NFC)
        val at = starts.getValue(a).matchEntire(plain(t))?.groups?.get(1)?.range ?: return null
        return t.substring(at).trim().takeIf { it.isNotEmpty() }
    }

    /** What follows [a]'s word, or all of [raw] when it goes without one; folded. */
    fun afterOrBare(a: CommandAction, raw: String): Pair<String, Boolean>? =
        after(a, raw)?.let { plain(it) to true } ?: (plain(raw.trim()) to false).takeIf { bare(a) }

    companion object {
        val Default = CommandWords()

        @Volatile private var last = Default

        /** Kept from one letter typed to the next: made again only once the words change. */
        fun of(off: Set<String>, added: Map<String, List<String>>): CommandWords =
            last.takeIf { it.off == off && it.added == added } ?: CommandWords(off, added).also { last = it }

        fun id(a: CommandAction, word: String) = "${a.name}:$word"

        /** Lower case, no accents, letter for letter: what's matched here is cut from the typed text. */
        private fun plain(s: String): String = buildString(s.length) {
            for (c in s) append(if (c == '’') '\'' else Normalizer.normalize(c.lowercase(), Normalizer.Form.NFD).first())
        }

        /** A word as compared: "Wi-Fi" is "wi fi". */
        fun fold(s: String): String = plain(Normalizer.normalize(s, Normalizer.Form.NFC)).replace(Regex("[\\s-]+"), " ").trim()
    }
}
