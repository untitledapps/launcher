package app.untitledlauncher.ui.home

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.untitledlauncher.search.AnswerKind
import app.untitledlauncher.system.Captured
import app.untitledlauncher.R
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The family's confirmation on home, after search put something in Notes. */
@RunWith(AndroidJUnit4::class)
class ConfirmTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun saysWhatLandedThenGoes() {
        val tomorrow = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, 1); set(java.util.Calendar.HOUR_OF_DAY, 18); set(java.util.Calendar.MINUTE, 0) }.timeInMillis
        val shown = mutableStateOf<Captured?>(Captured(AnswerKind.Task, "Call Paul", null, tomorrow, null))
        compose.mainClock.autoAdvance = false
        compose.setContent { FamilyConfirm(shown.value, { shown.value = null }) }
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithText(text(R.string.task_added)).assertIsDisplayed()
        // What Notes understood: the title it kept and the reminder it read.
        compose.onNodeWithText("Call Paul · tomorrow", substring = true).assertIsDisplayed()
        // It goes by itself.
        compose.mainClock.advanceTimeBy(CONFIRM_MILLIS + 1000)
        assertEquals(null, shown.value)
        compose.mainClock.advanceTimeBy(1000)
        compose.onNodeWithTag("family_confirm").assertDoesNotExist()
    }

    @Test
    fun aGroceryNamesItsStore() {
        val shown = mutableStateOf<Captured?>(Captured(AnswerKind.Grocery, "Milk", "Carrefour", null, null))
        compose.mainClock.autoAdvance = false
        compose.setContent { FamilyConfirm(shown.value, { shown.value = null }) }
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithText(text(R.string.grocery_added)).assertIsDisplayed()
        compose.onNodeWithText("Milk · Carrefour").assertIsDisplayed()
    }

    @Test
    fun undoOnlyWhenNotesTakesItBack() {
        var undone: Captured? = null
        val old = Captured(AnswerKind.Task, "Call Paul", null, null, null)
        val shown = mutableStateOf<Captured?>(old)
        compose.mainClock.autoAdvance = false
        compose.setContent { FamilyConfirm(shown.value, { shown.value = null }) { undone = it } }
        compose.mainClock.advanceTimeBy(800)
        // An older Notes can't take it back: no Undo.
        compose.onNodeWithText(text(R.string.undo)).assertDoesNotExist()
        compose.runOnUiThread { shown.value = old.copy(undoable = true, at = old.at + 1) }
        compose.mainClock.advanceTimeBy(800)
        compose.onNodeWithText(text(R.string.undo)).performClick()
        assertEquals("Call Paul", undone?.title)
        // Refused by Notes: said, and no Undo again.
        compose.runOnUiThread { shown.value = shown.value!!.copy(undoFailed = true) }
        compose.mainClock.advanceTimeBy(300)
        compose.onNodeWithText(text(R.string.confirm_undo_failed)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.undo)).assertDoesNotExist()
    }

    private fun text(res: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(res)
}
