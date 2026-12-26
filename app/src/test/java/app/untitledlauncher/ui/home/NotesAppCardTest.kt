package app.untitledlauncher.ui.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.untitledlauncher.search.AnswerKind
import app.untitledlauncher.search.Content
import app.untitledlauncher.search.ItemKind
import app.untitledlauncher.search.Result
import app.untitledlauncher.search.Search
import app.untitledlauncher.system.BoardItem
import app.untitledlauncher.system.NotesBoard
import app.untitledlauncher.system.NotesBoards
import app.untitledlauncher.system.keepChecked
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.untitledapps.contract.NotesContract
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import app.untitledlauncher.system.checkSound
import io.github.untitledapps.kit.sound.KitSound
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Untitled Notes on the pill: what it leads with, what it keeps, how tall it opens. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class NotesAppCardTest {
    @get:Rule val compose = createComposeRule()

    private val now = 1_797_500_460_000L // 2026-12-17 09:41 UTC

    // The same time and zone for every run, whatever the day or the tests played before.
    private val zone = java.util.TimeZone.getDefault()
    @org.junit.Before fun fixTime() { java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC")); ClockTime.fixed = now }
    @org.junit.After fun freeTime() { ClockTime.fixed = null; java.util.TimeZone.setDefault(zone) }

    private fun task(id: Long, title: String, at: Long? = null, repeats: Boolean = false, done: Boolean = false) =
        BoardItem(id, NotesContract.TYPE_TASK, title, reminderAt = at, repeats = repeats, done = done)
    private fun grocery(id: Long, title: String, store: String, done: Boolean = false) =
        BoardItem(id, NotesContract.TYPE_GROCERY, title, listName = store, color = 0xFF7FD3A7.toInt(), done = done)
    private fun note(id: Long, title: String, updated: Long, favorite: Boolean = false) =
        BoardItem(id, NotesContract.TYPE_NOTE, title, detail = "…", updatedAt = updated, favorite = favorite)

    @Test
    fun theTaskLateTheLongestLeads() {
        val b = NotesBoard("p", tasks = listOf(task(1, "a"), task(2, "late", now - 60_000), task(3, "later", now - 3_600_000), task(4, "soon", now + 60_000)))
        val lead = b.lead(now)
        assertEquals("later", lead.item?.title)
        assertTrue(lead.late)
        assertEquals(55, b.priority(now))
    }

    @Test
    fun withNothingLateTheNextDueLeadsThenTheFirst() {
        val due = NotesBoard("p", tasks = listOf(task(1, "first"), task(2, "in an hour", now + 3_600_000), task(3, "in 10 min", now + 600_000)))
        assertEquals("in 10 min", due.lead(now).item?.title)
        assertFalse(due.lead(now).late)
        assertEquals(45, due.priority(now))
        val plain = NotesBoard("p", tasks = listOf(task(1, "first")))
        assertEquals("first", plain.lead(now).item?.title)
        assertEquals(0, plain.priority(now))
        assertNull(NotesBoard("p").lead(now).item)
        assertFalse(NotesBoard("p").worthACard)
    }

    @Test
    fun theBoardKeepsWhatsLeftAndFavoriteNotesFirst() {
        val b = NotesBoards.board(
            "p",
            listOf(task(1, "to do"), task(2, "done", done = true), grocery(3, "milk", "Shop"), grocery(4, "bread", "Shop", done = true), note(5, "old", 1), note(6, "fav", 0, favorite = true), note(7, "new", 9)),
            setOf(AnswerKind.Task, AnswerKind.Grocery), counts = 7 to null,
        )
        assertEquals(listOf("to do"), b.tasks.map { it.title })
        assertEquals(listOf("milk"), b.groceries.map { it.title })
        assertEquals(listOf("fav", "new", "old"), b.notes.map { it.title })
        assertEquals(7, b.tasksLeft)
        assertEquals(1, b.groceriesLeft)
        assertFalse(b.notesOn)
    }

    @Test
    fun aLineJustCheckedStaysWhereItWas() {
        val a = task(1, "a"); val b = task(2, "b"); val c = task(3, "c")
        // Notes drops "b" once done: it stays second, crossed out; a new one comes after.
        val kept = keepChecked(listOf(a, c, task(4, "d")), mapOf(b.key to b.copy(done = true)), listOf(a.key, b.key, c.key))
        assertEquals(listOf("a", "b", "c", "d"), kept.map { it.title })
        assertTrue(kept[1].done)
        // Each list keeps only its own: a checked task isn't among the groceries.
        val milk = grocery(9, "milk", "Shop")
        assertEquals(listOf("milk"), keepChecked(listOf(milk), mapOf(b.key to b.copy(done = true)), emptyList(), NotesContract.TYPE_GROCERY).map { it.title })
    }

    @Test
    fun theStacksHeightFollowsTheSwipe() {
        val heights = listOf(180.dp, 470.dp)
        assertEquals(180.dp, swipeHeight(heights, { it % 2 }, 0, 0f))
        assertEquals(325.dp, swipeHeight(heights, { it % 2 }, 0, 0.5f))
        // Past halfway the page turns: the same height from the other side.
        assertEquals(325.dp, swipeHeight(heights, { it % 2 }, 1, -0.5f))
        assertEquals(470.dp, swipeHeight(heights, { it % 2 }, 1, 0f))
    }

    @Test
    fun itOpensTallButLeavesRoomOnASmallScreen() {
        assertEquals(NotesOpenHeight, notesOpenHeight(900.dp))
        assertEquals(340.dp, notesOpenHeight(600.dp))
        assertEquals(OpenHeight, notesOpenHeight(300.dp))
    }

    @Test
    fun itComesAfterTheEventBeforeTheNotifications() {
        val app = StackCard.NotesApp(NotesBoard("p", tasks = listOf(task(1, "a"))), null)
        val cards = stackCards(music = true, torchOn = false, alarm = null, event = null, power = null, weather = null, notesApp = app)
        assertEquals(listOf("music", "untitled_notes"), cards.map { it.key })
    }

    @Test
    fun theFamilyComesFirstInSearch() {
        fun item(kind: ItemKind, title: String) = Result.Item(kind, title, title, null, null)
        val mixed = listOf(item(ItemKind.Contact, "Paul"), item(ItemKind.Task, "Call Paul"), item(ItemKind.Message, "Hi"), item(ItemKind.Note, "Paul's gift"))
        assertEquals(listOf("Call Paul", "Paul's gift", "Paul", "Hi"), Content.familyFirst(mixed).map { it.title })
        assertTrue(Search.isFamily("io.github.untitledapps.notes.debug"))
        assertFalse(Search.isFamily("com.example.notes"))
    }

    private val board = NotesBoard(
        NotesContract.PACKAGE_DEBUG,
        tasks = listOf(task(1, "Call the garage", now - 2 * 3_600_000), task(2, "Return the book", now + 6 * 3_600_000), task(3, "Water the plants", repeats = true)),
        groceries = listOf(grocery(4, "Milk", "Market"), grocery(5, "Eggs", "Market"), grocery(6, "Bread", "Bakery")),
        notes = listOf(note(7, "Gift ideas", 2, favorite = true), note(8, "Monday meeting", 1)),
    )

    @Test
    fun theTabsArePickedByHandAndACheckCanBeUndone() {
        // No touch ripple: it fades in real time, not the test's, and the images would differ run to run.
        compose.setContent {
            MaterialTheme {
                androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalRippleConfiguration provides null) {
                    NotesAppOpen(StackCard.NotesApp(board, null), null, write = { _, _ -> kotlinx.coroutines.CompletableDeferred(true) }) {}
                }
            }
        }
        // Tasks waiting: it opens on them.
        compose.onNodeWithTag("notes_tab_tasks").assertIsSelected()
        compose.onRoot().captureRoboImage("src/test/screenshots/notes_card_tasks.png")
        compose.onAllNodesWithTag("notes_task", useUnmergedTree = true).fetchSemanticsNodes().size.let { assertEquals(3, it) }
        compose.onNodeWithText("Return the book").assertExists()
        // Checked: still there, and an Undo.
        // The clock by hand: left to run, it would skip the Undo's minute at once.
        compose.mainClock.autoAdvance = false
        compose.onAllNodes(androidx.compose.ui.test.isToggleable())[0].performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onAllNodes(androidx.compose.ui.test.isToggleable())[0].assertIsOn()
        compose.onNodeWithText("“Call the garage” done").assertExists()
        assertFalse(compose.onAllNodesWithTag("notes_undo", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        compose.onNodeWithText("Call the garage", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Undo").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onAllNodes(androidx.compose.ui.test.isToggleable())[0].assertIsOff()
        // A repeating task moves on to its next date in Notes: nothing to undo.
        compose.onAllNodes(androidx.compose.ui.test.isToggleable())[2].performClick()
        compose.mainClock.advanceTimeBy(1_000)
        assertTrue(compose.onAllNodesWithTag("notes_undo", useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
        compose.mainClock.autoAdvance = true
        // Groceries, by store.
        compose.onNodeWithTag("notes_tab_groceries").performClick()
        compose.onNodeWithTag("notes_tab_groceries").assertIsSelected()
        compose.onNodeWithText("Bakery").assertExists()
        // The task checked before stays with the tasks.
        compose.onNodeWithText("Water the plants").assertDoesNotExist()
        compose.onRoot().captureRoboImage("src/test/screenshots/notes_card_groceries.png")
        compose.onNodeWithTag("notes_tab_notes").performClick()
        compose.onNodeWithText("Gift ideas").assertExists()
    }

    @Test
    fun checkingSoundsAsInNotes() {
        fun grocery(id: Long, store: String) = BoardItem(id, NotesContract.TYPE_GROCERY, "g$id", listName = store)
        val task = BoardItem(1, NotesContract.TYPE_TASK, "t")
        assertEquals(KitSound.TaskDone, checkSound(task, true, emptyList()))
        assertEquals(KitSound.TaskUndone, checkSound(task, false, emptyList()))
        val left = listOf(grocery(1, "A"), grocery(2, "A"), grocery(3, "B"))
        assertEquals(KitSound.ItemCheck, checkSound(left[0], true, left))
        assertEquals(KitSound.ItemUncheck, checkSound(left[0], false, left))
        // The last of its own store, whatever the others still hold.
        assertEquals(KitSound.Checkout, checkSound(left[2], true, left))
    }
}
