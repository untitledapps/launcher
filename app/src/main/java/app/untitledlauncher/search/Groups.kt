package app.untitledlauncher.search

import androidx.annotation.StringRes
import app.untitledlauncher.R

/** The kinds of result search shows together, each in its own card under its own title. */
enum class Group(@StringRes val label: Int) {
    Answers(R.string.group_answers),
    Apps(R.string.group_apps),
    Contacts(R.string.group_contacts),
    Notes(R.string.group_notes),
    Events(R.string.group_events),
    Messages(R.string.group_messages),
    Photos(R.string.group_photos),
    Files(R.string.group_files),
    Settings(R.string.group_settings),
    Web(R.string.group_web),
    SearchIn(R.string.group_search_in),
}

fun groupOf(r: Result): Group = when (r) {
    is Result.App, is Result.Shortcut, is Result.AppSearch -> Group.Apps
    is Result.Setting -> Group.Settings
    is Result.Answer, is Result.Clipboard -> Group.Answers
    is Result.Web, is Result.Suggestion -> Group.Web
    is Result.SearchIn -> Group.SearchIn
    is Result.Item -> when (r.kind) {
        ItemKind.Contact -> Group.Contacts
        ItemKind.Note, ItemKind.Task, ItemKind.Grocery -> Group.Notes
        ItemKind.Event -> Group.Events
        ItemKind.Message, ItemKind.Call, ItemKind.MissedCall, ItemKind.Notification -> Group.Messages
        ItemKind.Image, ItemKind.Video -> Group.Photos
        ItemKind.Audio, ItemKind.File -> Group.Files
    }
}

/** One card of results. */
class Section(val group: Group, val results: List<Result>)

/**
 * The results laid out as on screen: the one that stands out (Enter opens it), then a section per
 * group, in the order the ranking first reached each. "Search in" always comes last.
 */
class Grouped(val top: Result?, val sections: List<Section>) {
    /** What Enter opens. */
    val first: Result? get() = top ?: sections.firstOrNull { it.group != Group.SearchIn }?.results?.firstOrNull()

    companion object {
        fun of(results: List<Result>, query: String): Grouped {
            val ranked = results.filter { it !is Result.SearchIn }
            val lead = ranked.firstOrNull()
            // Stands out: an answer read from the query, or a name that starts the way the query
            // does when the next one of its kind doesn't. "ca" between Calendar and Calculator: none.
            val top = lead?.takeIf { r ->
                r is Result.Answer || r is Result.Clipboard || (starts(r, query) && ranked.drop(1).none { groupOf(it) == groupOf(r) && starts(it, query) })
            }
            val rest = ranked.filter { it !== top }
            val sections = rest.groupBy(::groupOf).map { (g, rs) -> Section(g, rs) } +
                results.filterIsInstance<Result.SearchIn>().map { Section(Group.SearchIn, listOf(it)) }
            return Grouped(top, sections)
        }

        private fun starts(r: Result, query: String): Boolean {
            val q = Text.normalize(query.trim())
            if (q.isEmpty()) return false
            val name = when (r) {
                is Result.App -> r.name
                is Result.Shortcut -> r.label
                is Result.Setting -> r.label
                is Result.Item -> r.title
                else -> return false
            }
            val n = Text.normalize(name)
            return n.startsWith(q) || n.contains(" $q")
        }
    }
}
