package app.untitledlauncher

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.untitledlauncher.data.Source
import app.untitledlauncher.search.AnswerKind
import app.untitledlauncher.search.Content
import app.untitledlauncher.search.Result
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The launcher and Untitled Notes together, through Notes' contract: both debug builds on one
 * emulator (same debug key, ACCESS_DATA_DEBUG). Install Notes' debug build first; without it the
 * tests are skipped. Notes tests its own side (its provider); this is the launcher's.
 */
@RunWith(AndroidJUnit4::class)
class NotesLinkTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    /** What the tests put in Notes: taken back out after each, Notes is left as it was. */
    private val added = mutableListOf<app.untitledlauncher.system.Captured>()

    @After
    fun takeBack() {
        added.forEach { runCatching { app.untitledlauncher.system.Capture.undo(context, it) } }
    }

    @Before
    fun notesThere() {
        assumeTrue("Untitled Notes (debug) isn't installed", Content.notesPackage(context) != null)
    }

    @Test
    fun notesSaysWhatItTakes() {
        // Fresh Notes: every section is on, so "note …", "task …" and "groceries …" are all offered.
        assertEquals(setOf(AnswerKind.Note, AnswerKind.Task, AnswerKind.Grocery), Content.notesTakes(context))
    }

    @Test
    fun aTaskTypedInSearchLandsInNotesAndIsFound() {
        val word = "launchertest${System.currentTimeMillis()}"
        // "task …" picked in search: the launcher writes it into Notes, and reads back what Notes
        // understood (the reminder in "tomorrow 6pm").
        val c = app.untitledlauncher.system.Capture.into(context, Result.Answer(AnswerKind.Task, "call $word tomorrow 6pm"))?.also { added += it }
        assertTrue("Notes took it", c != null)
        assertTrue("reminder read: ${c!!.reminderAt}", c.reminderAt != null)
        assertTrue("opens in Notes", c.open != null)
        // Then searching finds it among Notes' items, as a task that opens in Notes.
        val found = runBlocking { Content.search(context, word, setOf(Source.Notes)) }
        val item = found.singleOrNull { it.title.contains(word) }
        assertTrue("found: ${found.map { it.title }}", item != null)
        assertTrue("opens in Notes", item!!.intent?.component?.packageName?.startsWith("io.github.untitledapps.notes") == true)
    }

    @Test
    fun aTaskJustAddedCanBeTakenBackOnce() {
        val word = "launchertest${System.currentTimeMillis()}"
        val c = app.untitledlauncher.system.Capture.into(context, Result.Answer(AnswerKind.Task, "undo $word"))!!
        // Notes 2 or later takes an insert back: the pill offers Undo.
        assertTrue("undoable", c.undoable)
        assertTrue("taken back", app.untitledlauncher.system.Capture.undo(context, c))
        assertTrue("only once", !app.untitledlauncher.system.Capture.undo(context, c))
        val found = runBlocking { Content.search(context, word, setOf(Source.Notes)) }
        assertTrue("gone: ${found.map { it.title }}", found.none { it.title.contains(word) })
    }

    @Test
    fun aGroceryGoesToTheStorePicked() {
        // Notes says groceries are on, and lists its stores for "@store".
        assertTrue(AnswerKind.Grocery in Content.notesTakes(context))
        val stores = Content.notesStores(context)
        val word = "launchertest${System.currentTimeMillis()}"
        // No store yet (a fresh Notes): Notes would refuse the item, so search doesn't offer it.
        if (stores.isEmpty()) {
            assertTrue(app.untitledlauncher.search.Answers.groceries("courses $word", stores, Content.notesTakes(context)).isEmpty())
            assumeTrue("Notes has no store yet: nothing more to check", false)
        }
        val store = stores.last()
        val typed = "courses $word @" + store.name.take(3)
        val answer = app.untitledlauncher.search.Answers.groceries(typed, stores, Content.notesTakes(context))
            .first { it.store == store }
        app.untitledlauncher.system.Capture.into(context, answer)?.also { added += it }
        val item = runBlocking { Content.search(context, word, setOf(Source.Notes)) }.singleOrNull { it.title.contains(word) }
        assertTrue("found", item != null)
        // Found under that store's name.
        assertEquals(store.name, item!!.detail)
    }

    @Test
    fun searchAsksNotesAgainOnlyWhenNotesSaysSo() {
        // Notes woken up first: as it starts it says everything may have changed, rightly read again.
        Content.notesTakes(context)
        Thread.sleep(1_500)
        val watch = app.untitledlauncher.system.NotesWatch(context)
        // First: read. Then listened to: nothing to read again.
        assertEquals(true to true, watch.take())
        assertEquals(false to false, watch.take())
        // A task changes nothing search keeps from Notes.
        app.untitledlauncher.system.Capture.into(context, Result.Answer(AnswerKind.Task, "call launchertest${System.currentTimeMillis()} tomorrow"))?.also { added += it }
        Thread.sleep(1_500)
        assertEquals(false to false, watch.take())
        // Its sections (said with its look) and its stores (with its groceries) are read again.
        watch.heard(io.github.untitledapps.contract.NotesContract.PATH_THEME)
        assertEquals(true to false, watch.take())
        watch.heard(io.github.untitledapps.contract.NotesContract.PATH_GROCERIES)
        assertEquals(false to true, watch.take())
    }
}
