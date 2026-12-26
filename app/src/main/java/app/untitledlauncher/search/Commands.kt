package app.untitledlauncher.search

import java.text.Normalizer
import java.util.Calendar

/**
 * Typed commands, in English or French, read without the network: the flashlight, a quick panel
 * of the phone's settings, a new event, directions, a call or a message to someone by name.
 * The words are [CommandWords]'. (A timer and an alarm are read by [Answers].)
 */
object Commands {
    private val clock = Regex("""^(\d{1,2})(?:(h|:)(\d{2})?)?(am|pm)?$""")

    private val days = mapOf(
        "aujourd'hui" to 0, "aujourdhui" to 0, "today" to 0,
        "demain" to 1, "tomorrow" to 1, "apres-demain" to 2, "apres demain" to 2,
    )
    private val weekdays = mapOf(
        "lundi" to Calendar.MONDAY, "mardi" to Calendar.TUESDAY, "mercredi" to Calendar.WEDNESDAY, "jeudi" to Calendar.THURSDAY,
        "vendredi" to Calendar.FRIDAY, "samedi" to Calendar.SATURDAY, "dimanche" to Calendar.SUNDAY,
        "monday" to Calendar.MONDAY, "tuesday" to Calendar.TUESDAY, "wednesday" to Calendar.WEDNESDAY, "thursday" to Calendar.THURSDAY,
        "friday" to Calendar.FRIDAY, "saturday" to Calendar.SATURDAY, "sunday" to Calendar.SUNDAY,
    )
    /** Little words between the day, the time and the title, left out of the title. */
    private val glue = setOf("a", "at", "le", "on", "pour", "for", "avec")

    /** Between a word and what it's about, left out: "directions to Lyon", "appeler à Léa" with a word of one's own. */
    private val toWhere = Regex("^(?:to|vers|pour|jusqu['’]à|à|au|aux)\\s+", RegexOption.IGNORE_CASE)
    private val toWhom = Regex("^à\\s+", RegexOption.IGNORE_CASE)

    private fun fold(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").trim().replace(Regex("\\s+"), " ")

    fun find(raw: String, now: Long = System.currentTimeMillis(), words: CommandWords = CommandWords.Default): List<Result.Answer> {
        CommandAction.entries.firstOrNull { alone(it) && (words.says(it, raw) || words.says(it, raw.replace("-", ""))) }?.let { return listOf(answer(it)) }
        fun name(a: CommandAction) = words.after(a, raw)?.replace(toWhom, "")?.takeIf { it.isNotEmpty() && it.none(Char::isDigit) }
        name(CommandAction.Call)?.let { return listOf(Result.Answer(AnswerKind.CallName, it)) }
        name(CommandAction.Message)?.let { return listOf(Result.Answer(AnswerKind.MessageName, it)) }
        words.after(CommandAction.Directions, raw)?.replace(toWhere, "")?.takeIf { it.isNotEmpty() }?.let { return listOf(Result.Answer(AnswerKind.Directions, it)) }
        words.after(CommandAction.Event, raw)?.let { eventOf(it, now) }?.let { return listOf(it) }
        return emptyList()
    }

    /** Said by its word alone: the flashlight, a panel. */
    private fun alone(a: CommandAction) = a.panel != null || a == CommandAction.Torch
    private fun answer(a: CommandAction) = a.panel?.let { Result.Answer(AnswerKind.Panel, it) } ?: Result.Answer(AnswerKind.Flashlight, "")

    /**
     * The commands that a word begun starts: "flash" the flashlight, "blue" Bluetooth (three
     * letters at least, the exact word left to [find]). Shown after the apps, never in their way.
     */
    fun startedBy(raw: String, words: CommandWords = CommandWords.Default): List<Result.Answer> =
        if (CommandWords.fold(raw).length < 3) emptyList()
        else CommandAction.entries.filter { alone(it) && words.begins(it, raw) }.take(3).map(::answer)

    /**
     * "demain 14h dentiste", "friday 9am lunch with Sam": its day, its time and its title. The
     * value is "begin|allDay|title" (begin in millis); no time, it's a day-long event.
     */
    internal fun eventOf(rest: String, now: Long): Result.Answer? {
        val cal = Calendar.getInstance().apply { timeInMillis = now; set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        var hour = -1
        var minute = 0
        var dayShift: Int? = null
        var weekday: Int? = null
        val title = ArrayList<String>()
        val words = rest.split(Regex("\\s+")).filter { it.isNotEmpty() }
        var i = 0
        while (i < words.size) {
            val w = fold(words[i])
            val two = if (i + 1 < words.size) w + " " + fold(words[i + 1]) else null
            when {
                two != null && two in days && dayShift == null -> { dayShift = days.getValue(two); i += 2; continue }
                w in days && dayShift == null -> dayShift = days.getValue(w)
                w in weekdays && weekday == null -> weekday = weekdays.getValue(w)
                hour < 0 && clock.matchEntire(w)?.takeIf { it.groupValues[2].isNotEmpty() || it.groupValues[4].isNotEmpty() } != null -> {
                    val m = clock.matchEntire(w)!!
                    var h = m.groupValues[1].toInt()
                    val half = m.groupValues[4]
                    if (half.isNotEmpty()) { if (h !in 1..12) return null; h = h % 12 + if (half == "pm") 12 else 0 }
                    val min = m.groupValues[3].ifEmpty { "0" }.toInt()
                    if (h !in 0..23 || min !in 0..59) return null
                    hour = h; minute = min
                }
                w in glue && title.isEmpty() -> Unit
                else -> title += words[i]
            }
            i++
        }
        while (title.isNotEmpty() && fold(title.last()) in glue) title.removeAt(title.lastIndex)
        if (title.isEmpty() && hour < 0 && dayShift == null && weekday == null) return null
        when {
            dayShift != null -> cal.add(Calendar.DAY_OF_MONTH, dayShift)
            weekday != null -> {
                var ahead = (weekday - cal[Calendar.DAY_OF_WEEK] + 7) % 7
                if (ahead == 0) ahead = 7
                cal.add(Calendar.DAY_OF_MONTH, ahead)
            }
        }
        val allDay = hour < 0
        if (allDay) { cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0) }
        else {
            cal.set(Calendar.HOUR_OF_DAY, hour); cal.set(Calendar.MINUTE, minute)
            // A time already past today, with no day said: tomorrow's.
            if (dayShift == null && weekday == null && cal.timeInMillis <= now) cal.add(Calendar.DAY_OF_MONTH, 1)
        }
        return Result.Answer(AnswerKind.Event, "${cal.timeInMillis}|$allDay|${title.joinToString(" ")}")
    }
}
