package app.untitledlauncher.search

import androidx.compose.runtime.Immutable
import app.untitledlauncher.data.AppPrefs
import app.untitledlauncher.data.Usage
import app.untitledlauncher.data.Visibility
import app.untitledlauncher.data.WebEngine

/** A row of results. */
@Immutable
sealed interface Result {
    val id: String

    data class App(val app: AppEntry, val name: String) : Result {
        override val id get() = "app:" + app.key
    }

    data class Setting(val page: SettingPage, val label: String) : Result {
        override val id get() = "set:" + page.action
    }

    /** Read from the query itself: [value] is what it gives, [detail] what it came from. */
    data class Answer(val kind: AnswerKind, val value: String, val detail: String = "", val store: GroceryStore? = null) : Result {
        override val id get() = "ans:" + kind + (store?.let { ":" + it.id } ?: "")
    }

    /** "youtube cats": the query handed to an app's own search. */
    data class AppSearch(val app: AppEntry, val name: String, val query: String) : Result {
        override val id get() = "in:" + app.key
    }

    /** The apps that can search for the query themselves, as one row of icons. */
    data class SearchIn(val apps: List<App>, val query: String) : Result {
        override val id get() = "searchin"
    }

    /** Something found in the phone's content: a contact, a note, an event, a message… */
    data class Item(
        val kind: ItemKind,
        val key: String,
        val title: String,
        val detail: String?,
        val time: Long?,
        val intent: android.content.Intent? = null,
        val pending: android.app.PendingIntent? = null,
        val photo: android.net.Uri? = null,
        /** A number to call or text from the row's buttons. */
        val phone: String? = null,
        /** The app that posted it (notifications). */
        val app: String? = null,
    ) : Result {
        override val id get() = "it:" + key
    }

    /** Text copied a moment ago, offered when search opens. */
    data class Clipboard(val text: String, val answer: Answer?) : Result {
        override val id get() = "clip"
    }

    data class Web(val engine: WebEngine, val query: String) : Result {
        override val id get() = "web"
    }

    /** An app's own shortcut: "New message", "Incognito tab", a pinned contact. */
    data class Shortcut(val info: android.content.pm.ShortcutInfo, val app: AppEntry?, val label: String, val appName: String) : Result {
        val key get() = "sc:" + profileKey(info.`package`, info.atWork) + "/" + info.id
        override val id get() = key
    }

    /** What the web engine guesses the query is heading for. */
    data class Suggestion(val engine: WebEngine, val text: String) : Result {
        override val id get() = "sug:" + text
    }
}

/**
 * What search knows about each app, prepared once when the list or the names change: the names
 * already normalized, so a keystroke only compares strings.
 */
class SearchIndex(
    apps: List<AppEntry>,
    prefs: Map<String, AppPrefs>,
    settings: List<Pair<SettingPage, String>>,
    keywordsOf: (SettingPage) -> String,
    shortcuts: List<android.content.pm.ShortcutInfo> = emptyList(),
) {
    class Item(val result: Result, val names: List<String>, val initials: List<String>, val secondary: List<String>, val key: String?, val pinnedFor: List<String> = emptyList())

    val appItems: List<Item> = apps.mapNotNull { app ->
        val p = prefs[app.key]
        if (p?.visibility == Visibility.Hidden) return@mapNotNull null
        val shown = p?.name?.takeIf { it.isNotBlank() } ?: app.label
        val names = listOfNotNull(Text.normalize(shown), p?.name?.let { Text.normalize(app.label) })
        Item(
            result = Result.App(app, shown),
            names = names,
            initials = names.map(Text::initials),
            secondary = (p?.keywords.orEmpty().map(Text::normalize)) + Text.normalize(app.packageName.substringAfterLast('.')),
            key = app.key,
            pinnedFor = p?.pinnedFor.orEmpty(),
        )
    }

    val settingItems: List<Item> = settings.map { (page, label) ->
        val n = Text.normalize(label)
        Item(Result.Setting(page, label), listOf(n), listOf(Text.initials(n)), keywordsOf(page).split(',').map { Text.normalize(it) }.filter { it.isNotEmpty() }, null)
    }

    /** Shortcuts of the apps search shows (a hidden app's stay hidden), matched on their labels. */
    val shortcutItems: List<Item> = run {
        val shown = appItems.associateBy { (it.result as Result.App).app.profileKey }
        shortcuts.mapNotNull { info ->
            val owner = shown[profileKey(info.`package`, info.atWork)] ?: return@mapNotNull null
            val label = (info.shortLabel ?: info.longLabel)?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val names = listOfNotNull(Text.normalize(label), info.longLabel?.toString()?.takeIf { it != label }?.let(Text::normalize))
            val r = owner.result as Result.App
            val shortcut = Result.Shortcut(info, r.app, label, r.name)
            Item(shortcut, names, names.map(Text::initials), owner.names, shortcut.key)
        }
    }

    /** Apps that take a query (YouTube, Spotify, Maps…). */
    val searchable: List<Item> = appItems.filter { (it.result as Result.App).app.searchable }

    /** Apps in the drawer (search-only ones stay out), by name. */
    fun drawer(prefs: Map<String, AppPrefs>): List<Result.App> = appItems
        .filter { it.key == null || prefs[it.key]?.visibility != Visibility.SearchOnly }
        .map { it.result as Result.App }
        .sortedBy { it.name.lowercase() }
}

object Search {
    /** Weight of the usage history and of what was learned for a query, added to the match score. */
    private const val USAGE = 0.06f
    private const val LEARNED = 0.12f

    /**
     * Results for [raw], best first: apps, then settings pages. Each is scored on its best name
     * (secondary words count less), then nudged by how much it is used and by what was picked
     * after the same letters before. Takes well under a millisecond for a few hundred apps.
     */
    fun run(raw: String, index: SearchIndex, usage: Usage, now: Long, options: Options, limit: Int = 40): List<Result> {
        val q = Text.normalize(raw)
        if (q.isEmpty()) return emptyList()
        val withSettings = options.settings
        val scored = ArrayList<Pair<Result, Float>>()
        val pinned = ArrayList<Result>()
        // The query is an app's own name of several words, or its start ("google photos").
        var named = false
        for (item in index.appItems) {
            // Pinned to these letters: first, whatever the match or the history says.
            if (q in item.pinnedFor) { pinned += item.result; continue }
            val full = ' ' in q && startsWithFullName(q, item)
            if (full) named = true
            val m = maxOf(matchItem(q, item), if (full) Match.STRONG else 0f)
            if (m <= 0f) continue
            val key = item.key!!
            // Paused with its profile, a work app has no head start: the same app outside work, that opens, goes first.
            val habit = if ((item.result as Result.App).app.paused) 0f else USAGE * usage.weight(key, now) + LEARNED * usage.learned(q, key)
            scored += item.result to m + habit
        }
        // Turned off, the apps' shortcuts stay out of the results.
        if (options.shortcuts) for (item in index.shortcutItems) {
            // Below the apps, and only for a clear match on the shortcut's own words: its app's
            // name counts, but less ("msg new" finds Messages › New message).
            var m = 0f
            for (i in item.names.indices) m = maxOf(m, Match.score(q, item.names[i], item.initials[i]))
            if (m < Match.SPREAD || (q.length < 3 && !startsAWord(q, item.names))) continue
            // The family's own (Untitled apps, there only once installed) ahead of other apps' shortcuts.
            val family = if (isFamily((item.result as Result.Shortcut).info.`package`)) FAMILY else 0f
            scored += item.result to m - 0.03f + family + USAGE * usage.weight(item.key!!, now) + LEARNED * usage.learned(q, item.key)
        }
        if (withSettings) for (item in index.settingItems) {
            val m = matchItem(q, item)
            // Settings make room for apps: a setting needs a clear match and, for a few letters,
            // a word starting with them ("ca" is inside location, magnification, applications…).
            if (m >= Match.SPREAD && (q.length >= 4 || startsAWord(q, item))) scored += item.result to m - 0.02f
        }
        scored.sortWith(compareByDescending<Pair<Result, Float>> { it.second }.thenBy { it.first.id })
        val matches = scored.asSequence().take(limit).map { it.first }.toList()
        val out = ArrayList<Result>(matches.size + pinned.size + 4)
        out += pinned
        if (options.commands) {
            Answers.capture(raw, options.notes, options.words)?.let { out += it }
            out += Answers.groceries(raw, options.stores, options.notes, options.words)
            out += Commands.find(raw, now, options.words)
        }
        out += Answers.find(raw, options.words, options.answers, options.commands)
        // "youtube cats" searches in YouTube; "youtube music" is an app, opened before that.
        val askable = if (options.inApps) index.searchable.filter { (it.result as Result.App).app.packageName !in options.appsOff } else emptyList()
        val inApp = if (options.inApps) appSearch(raw, q, askable, usage, now) else null
        if (inApp != null && !named) out += inApp
        out += matches
        if (inApp != null && named) out += inApp
        // A command begun ("flash"): after the apps that match, Enter still opens them.
        if (options.commands) out += Commands.startedBy(raw, options.words)
        if (options.inApps) {
            val apps = askable
                .sortedWith(compareByDescending<SearchIndex.Item> { usage.weight(it.key!!, now) }.thenBy { favored(it) })
                .take(5).map { it.result as Result.App }
            if (apps.isNotEmpty()) out += Result.SearchIn(apps, raw.trim())
        }
        options.web?.let { out += Result.Web(it, raw.trim()) }
        return out
    }

    /** An Untitled app (release or debug build). */
    internal fun isFamily(pkg: String): Boolean = pkg.startsWith("io.github.untitledapps.")

    /** What being of the family adds to a shortcut's score: ahead of another app's for the same match, still below the apps. */
    private const val FAMILY = 0.02f

    /** Before any history, the apps people search in most come first. */
    private val usual = listOf("youtube", "spotify", "maps", "vending", "music", "firefox", "chrome", "browser", "netflix", "wikipedia")

    private fun favored(item: SearchIndex.Item): Int {
        val pkg = (item.result as Result.App).app.packageName
        val i = usual.indexOfFirst { pkg.contains(it) }
        return if (i < 0) usual.size else i
    }

    /** What search adds around the matches. */
    data class Options(val settings: Boolean, val answers: Boolean, val inApps: Boolean, val web: WebEngine?, val notes: Set<AnswerKind> = emptySet(), val stores: List<GroceryStore> = emptyList(), val shortcuts: Boolean = true, val commands: Boolean = true, val words: CommandWords = CommandWords.Default,
        /** Packages turned off in "Search in apps". */
        val appsOff: Set<String> = emptySet(),
    )

    /**
     * "youtube cats", "yt cats", "spot daft punk": the first words name an app that can search, the
     * rest is what to look for in it.
     */
    private fun appSearch(raw: String, q: String, askable: List<SearchIndex.Item>, usage: Usage, now: Long): Result.AppSearch? {
        for (head in appSearchHeads(q)) {
            val app = askable
                .filter { item -> item.names.any { it.startsWith(head) } || item.initials.any { it == head } }
                .maxByOrNull { usage.weight(it.key!!, now) }
            if (app != null) {
                val tail = appSearchTail(raw, head.count { it == ' ' } + 1)
                if (tail.isBlank()) return null
                val r = app.result as Result.App
                return Result.AppSearch(r.app, r.name, tail)
            }
        }
        return null
    }

    /**
     * The words that may name the app in "youtube music jazz": the longest first ("youtube
     * music", then "youtube"), so YouTube Music wins over YouTube. Never the whole query: the
     * rest is what to look for.
     */
    internal fun appSearchHeads(query: String): List<String> {
        val q = query.trim()
        if (' ' !in q) return emptyList()
        return buildList {
            var cut = q.lastIndexOf(' ')
            // Two letters at least: one alone names too many apps ("x player" still does).
            while (cut >= 2) {
                add(q.substring(0, cut))
                cut = q.lastIndexOf(' ', cut - 1)
            }
        }
    }

    /**
     * What's typed after the app's [words] words, as typed: words cut the way [Text] cuts them,
     * so "youtube-music jazz" leaves "jazz", as "youtube music jazz" does.
     */
    internal fun appSearchTail(raw: String, words: Int): String {
        // Word by word as typed, each counted as search counts it (a word in another script may
        // be several once spelled in Latin letters).
        var count = 0
        var end = -1
        for (token in Regex("[^\\s\\-_./:·•|]+").findAll(raw)) {
            count += Text.normalize(token.value).split(' ').count { it.isNotEmpty() }.coerceAtLeast(1)
            if (count >= words) { end = token.range.last + 1; break }
        }
        if (end < 0) return ""
        val rest = raw.substring(end)
        // One separator joined to the name goes with it ("yt.cats", "youtube-music"); after a
        // space, what's typed is kept whole: "-remix", "/r/android".
        return (if (rest.isNotEmpty() && rest[0] in "-_./:·•|") rest.substring(1) else rest).trim()
    }

    /** Apps shown with an empty query: the most used right now. */
    fun suggestions(index: SearchIndex, usage: Usage, now: Long, count: Int): List<Result.App> =
        index.appItems.asSequence()
            // Paused work apps wait until their profile is back.
            .filter { !(it.result as Result.App).app.paused }
            .map { it.result as Result.App to usage.weight(it.key!!, now) }
            .filter { it.second > 0f }
            .sortedByDescending { it.second }
            .take(count).map { it.first }.toList()

    private fun startsAWord(q: String, item: SearchIndex.Item): Boolean = startsAWord(q, item.names + item.secondary)

    private fun startsAWord(q: String, names: List<String>): Boolean = names.any { it.startsWith(q) || it.contains(" $q") }

    /** Google's apps often leave it out of their name: "google photos" is Photos. */
    private fun startsWithFullName(q: String, item: SearchIndex.Item): Boolean {
        val short = q.removePrefix("google ").takeIf { it != q && (item.result as Result.App).app.packageName.startsWith("com.google.") }
        return item.names.any { it.startsWith(q) || (short != null && it.startsWith(short)) }
    }

    private fun matchItem(q: String, item: SearchIndex.Item): Float {
        var best = 0f
        for (i in item.names.indices) best = maxOf(best, Match.score(q, item.names[i], item.initials[i]))
        if (best < Match.STRONG) for (s in item.secondary) best = maxOf(best, Match.score(q, s) * 0.97f)
        return best
    }
}
