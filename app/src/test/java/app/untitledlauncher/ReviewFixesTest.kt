package app.untitledlauncher

import android.content.ComponentName
import android.content.pm.ActivityInfo
import android.content.pm.ShortcutInfo
import android.os.Process
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.untitledlauncher.data.AppPrefs
import app.untitledlauncher.data.BlockKind
import app.untitledlauncher.data.HomeBlock
import app.untitledlauncher.data.Usage
import app.untitledlauncher.data.Visibility
import app.untitledlauncher.search.AppEntry
import app.untitledlauncher.search.Content
import app.untitledlauncher.search.Grouped
import app.untitledlauncher.search.Result
import app.untitledlauncher.search.Search
import app.untitledlauncher.search.SearchIndex
import app.untitledlauncher.data.Source
import app.untitledlauncher.search.hiddenPackages
import app.untitledlauncher.system.BoardItem
import app.untitledlauncher.system.NotesBoard
import app.untitledlauncher.system.Notifications
import app.untitledlauncher.system.settled
import app.untitledlauncher.ui.home.HomeEditor
import app.untitledlauncher.ui.home.MusicCard
import app.untitledlauncher.ui.home.NotesAppOpen
import app.untitledlauncher.ui.home.StackCard
import app.untitledlauncher.ui.home.heldWhile
import app.untitledlauncher.ui.home.neighbor
import io.github.untitledapps.contract.NotesContract
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The review of 2026-12-21: each bug it found, held by a test. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class ReviewFixesTest {
    @get:Rule val compose = createComposeRule()

    private fun task(id: Long, title: String, at: Long? = null, repeats: Boolean = false) = BoardItem(id, NotesContract.TYPE_TASK, title, reminderAt = at, repeats = repeats)
    private fun note(id: Long) = BoardItem(id, NotesContract.TYPE_NOTE, "note $id")

    // The Notes card

    private var board by mutableStateOf(NotesBoard("p"))
    private fun notesCard(first: NotesBoard, took: Boolean = true) {
        board = first
        compose.setContent {
            MaterialTheme {
                NotesAppOpen(StackCard.NotesApp(board, null), null, write = { _, _ -> CompletableDeferred(took) }) {}
            }
        }
        compose.waitForIdle()
    }
    private fun tops(vararg titles: String) = titles.map { compose.onNodeWithText(it, useUnmergedTree = true).fetchSemanticsNode().positionInRoot.y }

    @Test
    fun takenBackALineStaysAtItsPlace() {
        val a = task(1, "a"); val b = task(2, "b"); val c = task(3, "c")
        notesCard(NotesBoard("p", tasks = listOf(a, b, c)))
        compose.mainClock.autoAdvance = false
        compose.onAllNodes(isToggleable())[0].performClick()
        compose.mainClock.advanceTimeBy(500)
        board = board.copy(tasks = listOf(b, c))
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Undo").performClick()
        compose.mainClock.advanceTimeBy(500)
        // Notes hasn't listed it again yet: it's there all the same, first.
        tops("a", "b", "c").let { assertEquals(it.sorted(), it) }
        board = board.copy(tasks = listOf(b, c, a))
        compose.mainClock.advanceTimeBy(1_000)
        tops("a", "b", "c").let { assertEquals(it.sorted(), it) }
    }

    @Test
    fun aCheckNotesRefusesIsTakenBack() {
        notesCard(NotesBoard("p", tasks = listOf(task(1, "a"))), took = false)
        compose.mainClock.autoAdvance = false
        compose.onAllNodes(isToggleable())[0].performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onAllNodes(isToggleable())[0].fetchSemanticsNode().config.let {
            assertEquals(androidx.compose.ui.state.ToggleableState.Off, it[androidx.compose.ui.semantics.SemanticsProperties.ToggleableState])
        }
        assertTrue(compose.onAllNodesWithTag("notes_undo", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun aRepeatingTaskMovesOnToItsNextDate() {
        val water = task(1, "water", at = 100, repeats = true)
        val marked = mapOf(water.key to water.copy(done = true))
        assertTrue(settled(marked, listOf(water)).isEmpty())
        assertEquals(listOf(water.key), settled(marked, listOf(water.copy(reminderAt = 900))))
        // Any other stays crossed out where it was; one taken back is let go once listed again.
        val once = task(2, "once")
        assertTrue(settled(mapOf(once.key to once.copy(done = true)), listOf(once.copy(updatedAt = 5))).isEmpty())
        assertTrue(settled(mapOf(once.key to once), emptyList()).isEmpty())
        assertEquals(listOf(once.key), settled(mapOf(once.key to once), listOf(once)))
    }

    @Test
    fun withOnlyNotesItOpensOnThem() {
        notesCard(NotesBoard("p", notes = listOf(note(1))))
        compose.onNodeWithTag("notes_tab_notes").assertIsSelected()
    }

    @Test
    fun theLastCardGoneFoldsThePill() {
        var open by mutableStateOf(true)
        var cards by mutableStateOf<List<StackCard>>(listOf(StackCard.NotesApp(NotesBoard("p", notes = listOf(note(1))), null)))
        compose.setContent { MaterialTheme { MusicCard(null, open, { open = it }, cards = cards) } }
        compose.waitForIdle()
        assertTrue(open)
        cards = emptyList()
        compose.waitForIdle()
        assertFalse(open)
    }

    @Test
    fun theOpenCardStaysAfterItsLastCheck() {
        var open by mutableStateOf(false)
        var wanted by mutableStateOf(false)
        var held = false
        compose.setContent { held = heldWhile(open, wanted, 500) }
        compose.waitForIdle()
        assertFalse(held)
        // Opened on another card: one with nothing to say doesn't come.
        open = true; compose.waitForIdle(); assertFalse(held)
        wanted = true; compose.waitForIdle(); assertTrue(held)
        wanted = false; compose.waitForIdle(); assertTrue(held)
        open = false; compose.waitForIdle(); compose.mainClock.advanceTimeBy(700); compose.waitForIdle(); assertFalse(held)
    }

    // Home

    private val bar = HomeBlock(BlockKind.Search)
    private val clock = HomeBlock(BlockKind.Clock)
    private val date = HomeBlock(BlockKind.Date)
    private val pill = HomeBlock(BlockKind.Music)
    private val row = HomeBlock(BlockKind.Spacer, 1, 40)
    private val gap = HomeBlock(BlockKind.Gap)

    @Test
    fun aHiddenDateIsNoWall() {
        val blocks = listOf(bar, clock, date, row, gap)
        assertEquals(1, neighbor(blocks, 3, -1) { it != date })
        assertEquals(3, neighbor(blocks, 1, 1) { it != date })
        assertNull(neighbor(blocks, 3, 1) { true })
    }

    @Test
    fun theBarMovesWithTalkBackToo() {
        val editor = HomeEditor().apply { begin(listOf(bar, clock, gap, pill)) }
        assertNull(editor.afterMove(bar.key, -1) { true })
        assertTrue(editor.move(bar.key, 1) { true })
        assertNotNull(editor.afterMove(bar.key, -1) { true })
        assertNull(editor.afterMove(bar.key, 1) { true })
    }

    @Test
    fun removedTheChosenBlockIsNoLongerChosen() {
        val editor = HomeEditor().apply { begin(listOf(clock, row, gap)) }
        editor.selected = row.key
        editor.remove(clock.key)
        assertEquals(row.key, editor.selected)
        editor.remove(row.key)
        assertNull(editor.selected)
    }

    @Test
    fun theBarAndThePillAddedBackTakeTheirPlace() {
        val withBar = HomeBlock.insert(listOf(clock, row, gap, pill), bar)
        assertEquals(listOf(bar, clock, row, gap, pill), withBar)
        assertEquals(withBar, HomeBlock.insert(listOf(bar, clock, row, gap), pill))
    }

    // Search

    private fun app(pkg: String, label: String, searchable: Boolean = false) =
        AppEntry("$pkg/.Main", ComponentName(pkg, "$pkg.Main"), Process.myUserHandle(), label, 0L, searchable)
    private fun find(q: String, apps: List<AppEntry>, prefs: Map<String, AppPrefs> = emptyMap(), shortcuts: List<ShortcutInfo> = emptyList()) =
        Search.run(q, SearchIndex(apps, prefs, emptyList(), { "" }, shortcuts), Usage(), 0L, Search.Options(settings = false, answers = true, inApps = true, web = null))
    private fun shortcut(pkg: String, label: String): ShortcutInfo {
        val other = ApplicationProvider.getApplicationContext<android.content.Context>().createConfigurationContext(android.content.res.Configuration())
        val context = object : android.content.ContextWrapper(other) { override fun getPackageName() = pkg }
        return ShortcutInfo.Builder(context, label).setShortLabel(label).build()
    }

    @Test
    fun anAppsWholeNameOpensItRatherThanSearchingInAnother() {
        val apps = listOf(app("com.google.android.youtube", "YouTube", true), app("com.google.android.apps.youtube.music", "YouTube Music", true), app("com.google.android.googlequicksearchbox", "Google", true), app("com.google.android.apps.photos", "Photos"))
        assertEquals("YouTube Music", (find("youtube music", apps).first() as Result.App).name)
        assertEquals("Photos", (find("google photos", apps).first() as Result.App).name)
        // Still offered, after; and still first when it names no app.
        assertTrue(find("youtube music", apps).any { it is Result.AppSearch })
        assertTrue(find("youtube cats", apps).first() is Result.AppSearch)
    }

    @Test
    fun anAppPinnedToLettersComesBeforeACommand() {
        val sonos = app("com.sonos", "Sonos")
        assertTrue(find("volume", listOf(sonos)).first() is Result.Answer)
        assertEquals("Sonos", (find("volume", listOf(sonos), mapOf(sonos.key to AppPrefs(pinnedFor = listOf("volume")))).first() as Result.App).name)
    }

    @Test
    fun theFamilysShortcutStaysBelowAnAppOfThatName() {
        val notes = app("io.github.untitledapps.notes", "Untitled Notes")
        val r = find("agenda", listOf(notes, app("com.agenda", "Agenda")), shortcuts = listOf(shortcut(notes.packageName, "Agenda")))
        assertEquals("Agenda", (r.first() as Result.App).name)
        assertTrue(r.any { it is Result.Shortcut })
    }

    @Test
    fun aLetterDoesNotBringAShortcutForItsAppsName() {
        val messages = app("com.messages", "Messages")
        assertTrue(find("m", listOf(messages), shortcuts = listOf(shortcut("com.messages", "Camera"))).none { it is Result.Shortcut })
        assertTrue(find("c", listOf(messages), shortcuts = listOf(shortcut("com.messages", "Camera"))).any { it is Result.Shortcut })
    }

    @Test
    fun aNameOfSeveralWordsStandsOut() {
        val play = Result.App(app("com.android.vending", "Google Play Store"), "Google Play Store")
        assertEquals(play, Grouped.of(listOf(play), "play store").top)
        assertEquals(play, Grouped.of(listOf(play), "google play").top)
        assertNull(Grouped.of(listOf(play), "lay store").top)
    }

    @Test
    fun typedWildcardsAreCharacters() {
        assertEquals("%IMG\\_2025%", Content.like("IMG_2025"))
        assertEquals("%100\\%%", Content.like("100%"))
        assertEquals("%a\\\\b%", Content.like("a\\b"))
        android.database.sqlite.SQLiteDatabase.create(null).use { db ->
            db.execSQL("CREATE TABLE sms (body TEXT, address TEXT, type INTEGER, thread_id INTEGER)")
            db.execSQL("INSERT INTO sms VALUES ('IMG_2025.jpg', '1', 1, 1), ('IMGx2025', '2', 1, 2), ('draft IMG_2025', '3', 3, 3), ('put away IMG_2025', '4', 1, 4)")
            fun bodies(q: String) = db.rawQuery("SELECT body FROM sms WHERE " + Content.messagesWhere(listOf(4L)), arrayOf(Content.like(q), Content.like(q))).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
            // As typed; neither the draft nor the conversation put away.
            assertEquals(listOf("IMG_2025.jpg"), bodies("IMG_2025"))
            assertTrue(bodies("__").isEmpty())
        }
    }

    /** Which conversations were deleted can't be read: the messages are still found. */
    @Test
    fun messagesAreFoundWhenTheDeletedOnesCannotBeTold() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        org.robolectric.Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.READ_SMS)
        org.robolectric.Robolectric.setupContentProvider(NoThreads::class.java, "mms-sms")
        org.robolectric.Robolectric.setupContentProvider(OneSms::class.java, "sms")
        val found = kotlinx.coroutines.runBlocking { Content.search(app, "parcel", setOf(Source.Messages)) }
        assertEquals(1, found.size)
    }

    @Test
    fun aHiddenAppsNotificationsStayOutOfSearch() {
        val prefs = mapOf("com.secret/.Main" to AppPrefs(visibility = Visibility.Hidden), "com.plain/.Main" to AppPrefs(name = "Plain"))
        assertEquals(setOf("com.secret"), hiddenPackages(prefs))
        val all = listOf("com.secret", "com.plain").map { Notifications.Entry(it, it, "Hello", "there", 0L, null) }
        assertEquals(listOf("com.plain"), Content.notifications("hello", hiddenPackages(prefs), all).map { it.app })
    }

    // Settings

    @Test
    fun turningThePhoneDoesNotMakeSettingsAnew() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val changes = context.packageManager.getActivityInfo(ComponentName(context, SettingsActivity::class.java), 0).configChanges
        for (c in listOf(ActivityInfo.CONFIG_ORIENTATION, ActivityInfo.CONFIG_SCREEN_SIZE, ActivityInfo.CONFIG_SCREEN_LAYOUT)) assertTrue(changes and c != 0)
    }
}

/** A phone that won't say which conversations were put away. */
class NoThreads : FakeProvider() {
    override fun query(uri: android.net.Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): android.database.Cursor? = throw SecurityException("no")
}

class OneSms : FakeProvider() {
    override fun query(uri: android.net.Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): android.database.Cursor =
        android.database.MatrixCursor(arrayOf("address", "body", "date")).apply { addRow(arrayOf<Any>("0600000000", "Your parcel is here", 1L)) }
}

abstract class FakeProvider : android.content.ContentProvider() {
    override fun onCreate() = true
    override fun getType(uri: android.net.Uri): String? = null
    override fun insert(uri: android.net.Uri, v: android.content.ContentValues?): android.net.Uri? = null
    override fun delete(uri: android.net.Uri, s: String?, a: Array<out String>?) = 0
    override fun update(uri: android.net.Uri, v: android.content.ContentValues?, s: String?, a: Array<out String>?) = 0
}
