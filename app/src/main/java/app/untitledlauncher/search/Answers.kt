package app.untitledlauncher.search

/** What an answer does when picked. */
enum class AnswerKind { Calc, Unit, Url, Email, Call, Message, Alarm, Timer, Note, Task, Grocery, Flashlight, Panel, Event, Directions, CallName, MessageName }

/** A store of Untitled Notes' groceries, for "groceries milk @store". */
data class GroceryStore(val id: Long, val name: String)

/**
 * Answers read straight from the query, no command to learn: a calculation, a conversion, a link,
 * an address, a phone number, a time for an alarm, a length for a timer.
 */
object Answers {
    private val url = Regex("""^(https?://)?([\p{L}\d-]+\.)+\p{L}{2,}(:\d+)?(/\S*)?$""", RegexOption.IGNORE_CASE)
    private val email = Regex("""^[\p{L}\d._%+-]+@[\p{L}\d-]+(\.[\p{L}\d-]+)*\.\p{L}{2,}$""")
    private val phone = Regex("""^\+?[\d\s().-]+$""")
    private val alarm = Regex("""^(\d{1,2})(?:([:h.])(\d{2})?)?\s*(am|pm)?$""")
    private const val H = "(?:h|hr|hrs|hour|hours|heure|heures)"
    private const val M = "(?:m|min|mins|minute|minutes)"
    private const val S = "(?:s|sec|secs|second|seconds|seconde|secondes)"
    /** "10m", "1 h 30 min", "2min 30s": hours, minutes, seconds, each with its unit. */
    private val length = Regex("""^(?:(\d+)\s*$H)?\s*(?:(\d+)\s*$M)?\s*(?:(\d+)\s*$S)?$""")
    /** "1h30", "2min30": the last one goes without its unit. */
    private val hoursMore = Regex("""^(\d+)\s*$H\s*(\d{1,2})$""")
    private val minutesMore = Regex("""^(\d+)\s*$M\s*(\d{1,2})$""")

    /**
     * "note buy bread", "task call Paul tomorrow 6pm": straight into Untitled Notes, when it's there
     * and [takes] that kind (a section turned off in Notes takes nothing, so it isn't offered).
     */
    fun capture(raw: String, takes: Set<AnswerKind> = setOf(AnswerKind.Note, AnswerKind.Task), words: CommandWords = CommandWords.Default): Result.Answer? {
        val a = words.after(CommandAction.Note, raw)?.let { Result.Answer(AnswerKind.Note, it) }
            ?: words.after(CommandAction.Task, raw)?.let { Result.Answer(AnswerKind.Task, it) }
        return a?.takeIf { it.kind in takes }
    }

    /**
     * "groceries milk", "courses lait @carr": into Untitled Notes' groceries. After "@", the store
     * as typed so far: one row per store it matches (up to 3), so picking one completes it. With
     * no "@", or none matching, the first store (Notes' default). Only when Notes [takes] groceries
     * and has a store: without one it refuses them.
     */
    fun groceries(raw: String, stores: List<GroceryStore>, takes: Set<AnswerKind>, words: CommandWords = CommandWords.Default): List<Result.Answer> {
        if (AnswerKind.Grocery !in takes || stores.isEmpty()) return emptyList()
        val rest = words.after(CommandAction.Grocery, raw) ?: return emptyList()
        val at = rest.lastIndexOf('@')
        val item = (if (at >= 0) rest.substring(0, at) else rest).trim()
        if (item.isEmpty()) return emptyList()
        if (at < 0) return listOf(Result.Answer(AnswerKind.Grocery, item))
        val typed = fold(rest.substring(at + 1).trim())
        val matching = stores.filter { fold(it.name).startsWith(typed) }
            .ifEmpty { stores.filter { typed.isNotEmpty() && fold(it.name).contains(typed) } }
            .take(3)
        if (matching.isEmpty()) return listOf(Result.Answer(AnswerKind.Grocery, item))
        return matching.map { Result.Answer(AnswerKind.Grocery, item, it.name, store = it) }
    }

    /** Lowercase, no accents: "Épicerie" matches "epi". */
    private fun fold(s: String) = java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

    /** [answers]: what's read in it (a sum, a link, a number); [commands]: a timer or an alarm to set. */
    fun find(raw: String, words: CommandWords = CommandWords.Default, answers: Boolean = true, commands: Boolean = true): List<Result.Answer> {
        val t = raw.trim()
        if (t.isEmpty()) return emptyList()
        if (answers) reading(t)?.let { return listOf(it) }
        if (commands) time(t, words)?.let { return listOf(it) }
        if (answers && phone.matches(t)) {
            val digits = t.count { it.isDigit() }
            if (digits in 4..15) return listOf(Result.Answer(AnswerKind.Call, t), Result.Answer(AnswerKind.Message, t))
        }
        return emptyList()
    }

    /** A calculation, a conversion, an address or a link. */
    private fun reading(t: String): Result.Answer? {
        Calc.eval(t)?.let { return Result.Answer(AnswerKind.Calc, Calc.format(it), t) }
        Units.convert(t)?.let { c -> return Result.Answer(AnswerKind.Unit, Units.format(c.result, c.to), Units.format(c.amount, c.from)) }
        Money.convert(t)?.let { c -> return Result.Answer(AnswerKind.Unit, Money.format(c.result, c.to), "${Money.format(c.amount, c.from)} · ${c.date}") }
        if (email.matches(t)) return Result.Answer(AnswerKind.Email, t)
        if (' ' !in t && url.matches(t) && t.any { it.isLetter() }) {
            val web = t.startsWith("http://", ignoreCase = true) || t.startsWith("https://", ignoreCase = true)
            return Result.Answer(AnswerKind.Url, if (web) t else "https://$t", t.removePrefix("https://").removePrefix("http://"))
        }
        return null
    }

    private val vague = Regex("""^\d+\s*h$""")

    /** How long "1h30", "10 m" or "90s" lasts, in seconds; null if it isn't a length of time. */
    internal fun seconds(t: String): Long? {
        if (t.isBlank()) return null
        val parts = hoursMore.matchEntire(t)?.let { listOf(it.groupValues[1], it.groupValues[2], "") }
            ?: minutesMore.matchEntire(t)?.let { listOf("", it.groupValues[1], it.groupValues[2]) }
            ?: length.matchEntire(t)?.groupValues?.drop(1) ?: return null
        // A long number pasted isn't a timer (and wouldn't fit).
        val (h, m, s) = parts.map { p -> if (p.isEmpty()) 0L else p.toLongOrNull()?.takeIf { it <= 86_400 } ?: return null }
        return h * 3600 + m * 60 + s
    }

    /** "alarm 7:30", "7pm", "timer 1h30", "10m". */
    private fun time(t: String, words: CommandWords): Result.Answer? {
        words.afterOrBare(CommandAction.Alarm, t)?.let { (rest, named) ->
            val (hour, sep, minute, half) = alarm.matchEntire(rest)?.destructured ?: return@let
            // "7" alone says nothing.
            if (!named && sep.isEmpty() && half.isEmpty()) return@let
            var h = hour.toInt()
            val min = minute.ifEmpty { "0" }.toInt()
            if (half.isNotEmpty()) { if (h !in 1..12) return@let; h = h % 12 + if (half == "pm") 12 else 0 }
            if (h in 0..23 && min in 0..59) return Result.Answer(AnswerKind.Alarm, "%d:%02d".format(h, min))
        }
        words.afterOrBare(CommandAction.Timer, t)?.let { (rest, named) ->
            // "5 h" alone is too vague (and "5h" is a time of day); "10m", "90 s", "timer 2 h" are clear.
            if (!named && vague.matches(rest)) return@let
            val seconds = seconds(rest) ?: return@let
            if (seconds in 1..86_400) return Result.Answer(AnswerKind.Timer, seconds.toString())
        }
        return null
    }
}
