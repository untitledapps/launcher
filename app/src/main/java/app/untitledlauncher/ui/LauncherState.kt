package app.untitledlauncher.ui

import app.untitledlauncher.search.hiddenPackages
import androidx.compose.animation.core.tween
import kotlinx.coroutines.coroutineScope
import app.untitledlauncher.search.Suggest
import android.content.Context
import android.view.View
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.TextFieldValue
import app.untitledlauncher.search.AppEntry
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.findViewTreeLifecycleOwner
import app.untitledlauncher.data.commandWords
import app.untitledlauncher.LauncherApp
import app.untitledlauncher.R
import app.untitledlauncher.search.Answers
import app.untitledlauncher.system.Capture
import app.untitledlauncher.system.Captured
import app.untitledlauncher.system.Contacts
import app.untitledlauncher.search.Content
import app.untitledlauncher.search.Result
import app.untitledlauncher.search.launch
import android.content.ClipboardManager
import androidx.compose.ui.text.TextRange
import app.untitledlauncher.search.AnswerKind
import app.untitledlauncher.search.GroceryStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import app.untitledlauncher.search.Search
import app.untitledlauncher.search.SearchIndex
import app.untitledlauncher.search.Text
import app.untitledlauncher.system.Launch
import app.untitledlauncher.ui.components.IconBounds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Which layer is over the home screen. */
enum class Layer { Home, Search, Drawer }

/** Quick, with a hint of give: a layer is there under the eye in about 250 ms. */
private val OpenSpring = spring<Float>(dampingRatio = 0.82f, stiffness = 700f)
/** Going away even quicker, without a bounce. */
private val CloseSpring = spring<Float>(dampingRatio = 1f, stiffness = 1100f)

/**
 * The live state of the home screen: the open layer and how far it is open (0 to 1, driven by the
 * finger or a spring), the query, the search index and its results.
 */
@Stable
class LauncherState(val app: LauncherApp, private val scope: CoroutineScope) {
    val store get() = app.store
    val apps get() = app.apps

    /** How open search is, 0 closed, 1 open; between while the finger drags it. */
    val search = Animatable(0f)
    val drawer = Animatable(0f)
    /** Where home is scrolled to; kept as is when leaving and coming back. */
    val homeScroll = androidx.compose.foundation.ScrollState(0)
    /** 0 when coming back from an app, springs to 1. */
    val enter = Animatable(1f)

    var query by mutableStateOf(TextFieldValue(""))
        private set
    var results by mutableStateOf<List<Result>>(emptyList())
        private set
    /** What [results] answer: a letter behind the query for the moment it takes to search. */
    private var answered by mutableStateOf<String?>(null)
    var index by mutableStateOf<SearchIndex?>(null)
        private set
    /** The first screen or the tour is over home: no touch goes through, but the gesture being tried. */
    var touring by mutableStateOf(false)
    /** The gesture the tour asks for now, on what it lights up. */
    var trying by mutableStateOf<io.github.untitledapps.kit.tour.TourGesture?>(null)
    /** An app's sheet is up in the drawer; set to false, it goes. */
    var sheetOpen by mutableStateOf(false)
    /** The pill's cards: how many, and which one is shown. */
    var pillCards by mutableIntStateOf(0)
    var pill by mutableStateOf<app.untitledlauncher.ui.home.StackMemory?>(null)

    /** Nothing typed or opened is remembered until search closes. */
    var incognito by mutableStateOf(false)

    /** A change that can still be taken back, shown for a few seconds: its message and how. */
    class Undo(val message: String, val undo: () -> Unit)
    var undo by mutableStateOf<Undo?>(null)

    /** What Untitled Notes takes from "note …" and "task …" (its sections on); checked as search opens. */
    @Volatile private var notesTakes = emptySet<AnswerKind>()
    /** Its stores, for "groceries milk @store". */
    @Volatile private var notesStores = emptyList<GroceryStore>()

    // A new screen (the language or the text size changed) knows nothing of Notes yet: read again.
    init { app.notes.again(sections = true, stores = true) }

    /** One read of Notes at a time: a slow one (Notes waking up) can't land after a newer one. */
    private val notesRead = kotlinx.coroutines.sync.Mutex()

    fun onSearchOpened(context: Context) {
        val app = context.applicationContext
        val watch = this.app.notes
        scope.launch(Dispatchers.IO) {
            notesRead.withLock {
                // Read again only what Notes said changed: asking wakes it up.
                val (info, storesChanged) = watch.take()
                if (!info && !storesChanged) return@withLock
                // Not read (Notes updating, say): kept to read at the next search.
                val takes = if (!info) notesTakes else Content.notesTakesOrNull(app) ?: run { watch.again(true, storesChanged); return@withLock }
                val stores = when {
                    AnswerKind.Grocery !in takes -> emptyList()
                    storesChanged || AnswerKind.Grocery !in notesTakes -> Content.notesStoresOrNull(app) ?: run { watch.again(info, true); return@withLock }
                    else -> notesStores
                }
                if (takes != notesTakes || stores != notesStores) withContext(Dispatchers.Main) { notesTakes = takes; notesStores = stores; refresh() }
            }
        }
    }
    /** Text copied a moment ago, offered while the query is empty. */
    var clip by mutableStateOf<Result.Clipboard?>(null)
        private set
    private var contentJob: Job? = null

    /** Bumped each time search opens: the keyboard and the entrance replay. */
    var openCount by mutableIntStateOf(0)
        private set

    val layer: Layer
        get() = when {
            search.targetValue > 0f || search.value > 0f -> Layer.Search
            drawer.targetValue > 0f || drawer.value > 0f -> Layer.Drawer
            else -> Layer.Home
        }

    fun start(context: Context) {
        scope.launch {
            // Built for the latest inputs only: when several change in a row (at start), the
            // build under way gives way to the next.
            combine(app.apps.apps, app.store.prefs, app.settingPages, app.apps.shortcuts) { a, p, s, sc -> Inputs(a, p, s, sc) }.collectLatest { (a, p, s, sc) ->
                index = withContext(Dispatchers.Default) {
                    SearchIndex(a, p, s.map { it to context.getString(it.label) }, { context.getString(it.keywords) }, sc)
                }
                refresh()
            }
        }
    }

    /** Searches again for what's typed: what search looks in has changed. */
    fun again() = refresh()

    fun onQuery(value: TextFieldValue) {
        val flat = value.oneLine()
        val changed = flat.text != query.text
        query = flat
        if (changed) refresh()
    }

    /**
     * What search's own field says. Closing, it's not listened to: the keyboard, sent away, hands
     * back the word it was on, and the text just cleared came back into the drawer's field.
     */
    fun onSearchField(value: TextFieldValue) {
        if (search.targetValue > 0f) onQuery(value)
    }

    private fun refresh() {
        val idx = index ?: return
        val q = query.text
        val usage = store.usage.value
        val s = store.settings.value
        val options = Search.Options(s.searchSettings, s.quickAnswers, s.searchInApps, s.webEngine.takeIf { s.webSearch }, notes = notesTakes, stores = notesStores, shortcuts = s.searchShortcuts, commands = s.searchCommands, words = s.commandWords(), appsOff = s.searchInAppsOff)
        contentJob?.cancel()
        contentJob = scope.launch {
            val r = withContext(Dispatchers.Default) { Search.run(q, idx, usage, System.currentTimeMillis(), options) }
            if (q != query.text) return@launch
            results = r
            answered = q
            if (q.trim().length < 2) return@launch
            // The phone's content comes a moment later, once typing pauses: apps never wait for it.
            delay(140)
            var current = r
            if (s.sources.isNotEmpty()) {
                val items = Content.search(app, q, s.sources, hiddenPackages(store.prefs.value))
                if (q != query.text) return@launch
                if (items.isNotEmpty()) { current = withContent(current, items); results = current }
            }
            // Web suggestions last, after a longer pause: never in private search.
            if (!s.webSuggestions || !s.webSearch || incognito || touring || !Suggest.mayAsk(q, r) || !Suggest.supported(s.webEngine)) return@launch
            delay(160)
            // Turned private while waiting: nothing goes out.
            if (incognito) return@launch
            val words = withContext(Dispatchers.IO) { Suggest.fetch(s.webEngine, q.trim()) }
            if (q == query.text && !incognito && words.isNotEmpty()) results = current + words.map { Result.Suggestion(s.webEngine, it) }
        }
    }

    /** Enter: opens the first result of what's typed, waiting for it if it isn't there yet (the letter before's would open). */
    fun enter(open: (Result) -> Unit) {
        scope.launch {
            kotlinx.coroutines.withTimeoutOrNull(1_000) { androidx.compose.runtime.snapshotFlow { answered == query.text }.first { it } } ?: return@launch
            results.firstOrNull { it !is Result.SearchIn }?.let(open)
        }
    }

    /** Private search on or off: on, the web's guesses already shown go, and none are asked for. */
    fun toggleIncognito() {
        incognito = !incognito
        refresh()
    }

    /** Content goes after apps, settings and answers, before "Search in" and the web. */
    private fun withContent(r: List<Result>, items: List<Result.Item>): List<Result> {
        val at = r.indexOfFirst { it is Result.SearchIn || it is Result.Web }.let { if (it < 0) r.size else it }
        return r.subList(0, at) + items + r.subList(at, r.size)
    }

    /** What was copied in the last few minutes, read as search opens (Android lets the focused app read it). */
    fun readClipboard(context: Context) {
        clip = runCatching {
            val cm = context.getSystemService(ClipboardManager::class.java)
            val desc = cm.primaryClipDescription ?: return@runCatching null
            if (System.currentTimeMillis() - desc.timestamp > 3 * 60_000) return@runCatching null
            if (desc.extras?.getBoolean("android.content.extra.IS_SENSITIVE") == true) return@runCatching null
            val text = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
            if (text.isNullOrEmpty() || text.length > 500) null
            else Result.Clipboard(text, store.settings.value.let { s -> Answers.find(text, s.commandWords(), commands = s.searchCommands) }.firstOrNull())
        }.getOrNull()
    }

    /** The music card is open (else the pill). Anything else done on home folds it back. */
    var musicOpen by mutableStateOf(false)
    /** Asked from settings: home opens in edit mode. */
    var editRequest by mutableStateOf(false)
    /** The home gesture made while already home: nothing stops, so editing has to be told to end. */
    var editEnd by mutableStateOf(false)

    /** Search opened from the drawer: its field stays where the drawer's bar was. */
    var fromDrawer by mutableStateOf(false)
        private set

    /**
     * Search's field goes where the drawer keeps its bar (top or bottom), not where home does:
     * opened from the drawer, or by a swipe down on home.
     */
    var drawerPlace by mutableStateOf(false)

    /**
     * Typing in the drawer's field, search opening over it: that field keeps the keyboard, and the
     * drawer stays (unseen), until the typing rests. Moved at the first letter, the next ones
     * typed fast were lost between the two fields.
     */
    var handing by mutableStateOf(false)

    suspend fun openSearch(swiped: Boolean = false) {
        fromDrawer = drawer.value > 0f
        drawerPlace = fromDrawer || swiped
        openCount++
        // From the drawer: search rises over it while it fades, no trip through the home screen.
        if (drawer.value > 0f) coroutineScope {
            launch { drawer.animateTo(0f, tween(180)) }
            search.animateTo(1f, OpenSpring)
        } else search.animateTo(1f, OpenSpring)
    }

    suspend fun closeSearch(animate: Boolean = true) {
        if (animate) search.animateTo(0f, CloseSpring) else search.snapTo(0f)
        clearSearch()
    }

    private fun clearSearch() {
        onQuery(TextFieldValue(""))
        incognito = false
        clip = null
    }

    /** The drawer's search field takes the keyboard as the drawer opens (a swipe down on home). */
    var drawerFocus by mutableStateOf(false)
    /** The drawer comes down from the top (a swipe down), else it rises from below. */
    var drawerFromTop by mutableStateOf(false)

    suspend fun openDrawer(focus: Boolean = false) {
        // Search still closing is cut short: what it does at its end is done now, or its words
        // would stay in the drawer's field.
        search.snapTo(0f)
        if (query.text.isNotEmpty()) clearSearch()
        if (focus) { drawerFocus = true; drawerFromTop = true }
        drawer.animateTo(1f, OpenSpring)
    }

    suspend fun closeDrawer(animate: Boolean = true) {
        // Off at once: opened again before it's shut, the field asks for the keyboard anew.
        drawerFocus = false
        if (animate) drawer.animateTo(0f, CloseSpring) else drawer.snapTo(0f)
        drawerFocus = false
        drawerFromTop = false
    }

    /** Runs [block] in the composition's scope, which has the frame clock animations need. */
    fun post(block: suspend LauncherState.() -> Unit) {
        scope.launch { block() }
    }

    suspend fun welcome() {
        enter.snapTo(0f)
        enter.animateTo(1f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow))
    }

    suspend fun closeAll(animate: Boolean = true) {
        // Still opening counts: a back at its first frame closes it.
        if (search.value > 0f || search.targetValue > 0f) closeSearch(animate)
        if (drawer.value > 0f || drawer.targetValue > 0f) closeDrawer(animate)
    }

    /** A task or a grocery Notes just took from search: home confirms it, then it goes. */
    var captured by mutableStateOf<Captured?>(null)

    /** Into Notes, off the main thread; then search closes on home showing what landed. */
    private fun capture(context: Context, a: Result.Answer) {
        val ctx = context.applicationContext
        scope.launch {
            val c = withContext(Dispatchers.IO) { Capture.into(ctx, a) }
            if (c == null) { Launch.cantOpen(context); return@launch }
            closeSearch()
            captured = c
        }
    }

    /**
     * A command done without opening anything (a timer, an alarm, the flashlight): search closes
     * and home confirms it with Notes' own card, as a task added.
     */
    private fun command(view: View, a: Result.Answer) {
        val done = Launch.command(view.context, a) ?: return
        scope.launch {
            if (a.kind == AnswerKind.Flashlight) closeSearch()
            // Stayed in the clock: no word of it minutes later.
            else { launch { closeSearch() }; if (!backFromClock(view)) return@launch }
            captured = done
        }
    }

    /**
     * Some clocks open for a timer or an alarm though asked not to: once theirs covers home, home
     * comes back over it, and only then is there someone to confirm it to: whether it did.
     */
    private suspend fun backFromClock(view: View): Boolean {
        val at = view.findViewTreeLifecycleOwner()?.lifecycle?.currentStateFlow ?: return true
        withTimeoutOrNull(500) { at.first { it < Lifecycle.State.RESUMED } } ?: return true
        // Gone behind it (not only paused while the clock took the order): back.
        val covered = withTimeoutOrNull(3000) { at.first { it < Lifecycle.State.STARTED || it == Lifecycle.State.RESUMED } }
        if (covered != null && covered < Lifecycle.State.STARTED) Launch.home(view.context)
        return withTimeoutOrNull(10_000) { at.first { it == Lifecycle.State.RESUMED } } != null
    }

    /** A note goes into Notes off the main thread (Notes may be starting), then opens there to go on writing. */
    private fun captureNote(context: Context, a: Result.Answer) {
        val ctx = context.applicationContext
        scope.launch {
            val c = withContext(Dispatchers.IO) { Capture.into(ctx, a) }
            if (c == null) { Launch.cantOpen(context); return@launch }
            c.open?.let { Launch.intent(context, it) }
        }
    }

    /** Takes the capture shown back out of Notes; refused, the pill says so. */
    fun undoCapture(context: Context, c: Captured) {
        val ctx = context.applicationContext
        scope.launch {
            val ok = withContext(Dispatchers.IO) { Capture.undo(ctx, c) }
            if (captured?.at == c.at) captured = if (ok) null else c.copy(undoFailed = true)
        }
    }

    /** Asks for what a place to search needs, then adds it. Set by the screen that can ask. */
    var askSource: ((app.untitledlauncher.data.Source) -> Unit)? = null

    /** Asks for the contacts, then says whether they may be read. Set by the screen that can ask. */
    var askContacts: (((Boolean) -> Unit) -> Unit)? = null

    /** "call Sam", "text Sam": the contacts are asked for the first time they're needed. */
    private fun reach(context: Context, a: Result.Answer) {
        val ask = askContacts
        if (ask == null || Contacts.allowed(context)) reach(context, a, Contacts.allowed(context)) else ask { reach(context, a, it) }
    }

    /** Refused, the app still opens, empty; without a number there, only a word of it. */
    private fun reach(context: Context, a: Result.Answer, allowed: Boolean) {
        val ctx = context.applicationContext
        scope.launch {
            val number = if (allowed) withContext(Dispatchers.IO) { Contacts.number(ctx, a.value) } else null
            if (number == null) {
                val why = if (allowed) ctx.getString(R.string.no_number, a.value) else ctx.getString(R.string.contacts_denied)
                Toast.makeText(ctx, why, Toast.LENGTH_LONG).show()
            }
            if (number != null || !allowed) Launch.person(context, a, number)
        }
    }

    /** Opens a result; from search, remembers it was picked for these letters. */
    fun open(view: View, result: Result, bounds: IconBounds?, fromSearch: Boolean) {
        // An app tapped where the tour asks to hold it: it stays.
        if (touring) return
        when (result) {
            is Result.App -> {
                val q = if (fromSearch) query.text.takeIf { it.isNotBlank() } else null
                if (Launch.app(view, result.app, bounds?.rect()) && !incognito) store.recordLaunch(result.app.key, q?.let { Text.normalize(it) })
            }
            is Result.Setting -> Launch.settingsPage(view.context, result.page.action)
            is Result.Answer -> when (result.kind) {
                AnswerKind.Task, AnswerKind.Grocery -> capture(view.context, result)
                AnswerKind.Note -> captureNote(view.context, result)
                AnswerKind.Timer, AnswerKind.Alarm, AnswerKind.Flashlight -> command(view, result)
                AnswerKind.CallName, AnswerKind.MessageName -> reach(view.context, result)
                else -> Launch.answer(view.context, result)
            }
            is Result.AppSearch -> if (Launch.searchIn(view.context, result.app, result.query) && !incognito) store.recordLaunch(result.app.key, null)
            is Result.Item -> if (!result.launch(view.context, Launch.pendingOptions())) Launch.cantOpen(view.context)
            is Result.Clipboard -> { clip = null; if (result.answer != null) open(view, result.answer, bounds, fromSearch) else { val t = result.text.replace(Spaces, " "); onQuery(TextFieldValue(t, TextRange(t.length))) } }
            is Result.SearchIn -> Unit
            is Result.Web -> Launch.web(view.context, result.engine, result.query)
            is Result.Suggestion -> Launch.web(view.context, result.engine, result.text)
            is Result.Shortcut -> if (!app.apps.startShortcut(result.info, bounds?.rect())) Launch.cantOpen(view.context) else if (!incognito) {
                val q = if (fromSearch) query.text.takeIf { it.isNotBlank() } else null
                store.recordLaunch(result.key, q?.let { Text.normalize(it) })
            }
        }
    }
}

private data class Inputs(val a: List<app.untitledlauncher.search.AppEntry>, val p: Map<String, app.untitledlauncher.data.AppPrefs>, val s: List<app.untitledlauncher.search.SettingPage>, val sc: List<android.content.pm.ShortcutInfo>)

private val Spaces = Regex("\\s+")
private val Breaks = Regex("[\\n\\r\\u000B\\u000C\\u0085\\u2028\\u2029]")

/**
 * Its line breaks as spaces, one for one so the cursor stays right: the field shows a single line,
 * and a text pasted on several left only the last one in sight, often empty.
 */
internal fun TextFieldValue.oneLine() = if (Breaks.containsMatchIn(text)) copy(text = text.replace(Breaks, " ")) else this
