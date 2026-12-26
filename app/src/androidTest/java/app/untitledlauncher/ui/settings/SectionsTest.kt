package app.untitledlauncher.ui.settings

import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.untitledlauncher.R
import app.untitledlauncher.SettingsActivity
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/** Settings' drop-down sections: an opened one lands in the middle of the list when it fits. */
@RunWith(AndroidJUnit4::class)
class SectionsTest {
    @get:Rule
    val compose = createAndroidComposeRule<SettingsActivity>()

    private fun text(id: Int) = compose.activity.getString(id)

    @Test
    fun aShortSectionOpenedAfterALongOneIsCentered() {
        // Appearance is long; opening Gestures folds it, and Gestures must still end up centered.
        compose.onNodeWithText(text(R.string.page_appearance)).performClick()
        compose.waitForIdle()
        // As a person would: scroll down to Gestures below the long open section, then tap it.
        compose.onAllNodes(hasScrollAction())[0].performScrollToNode(androidx.compose.ui.test.hasText(text(R.string.page_gestures)))
        compose.waitForIdle()
        compose.onNodeWithText(text(R.string.page_gestures)).performClick()
        compose.waitForIdle()
        val list = compose.onAllNodes(hasScrollAction())[0].getBoundsInRoot()
        val header = compose.onNodeWithText(text(R.string.page_gestures)).getBoundsInRoot()
        val rows = compose.onAllNodes(androidx.compose.ui.test.hasText(text(R.string.haptics))).fetchSemanticsNodes()
        assertTrue("Gestures' last row isn't on screen: list $list, Gestures at $header", rows.isNotEmpty())
        val last = compose.onNodeWithText(text(R.string.haptics)).getBoundsInRoot()
        val above = (header.top - list.top).value
        // The last row's text sits inside its row: measure to the row's text, with room for padding.
        val below = (list.bottom - last.bottom).value
        assertTrue("above $above, below $below", abs(above - below) < 60f)
    }

    @Test
    fun backFromAPageFindsItsSectionStillOpen() {
        // Search › Web search, then back: the Search section had folded again.
        compose.onAllNodes(hasScrollAction())[0].performScrollToNode(androidx.compose.ui.test.hasText(text(R.string.page_search)))
        compose.onNodeWithText(text(R.string.page_search)).performClick()
        compose.waitForIdle()
        compose.onAllNodes(hasScrollAction())[0].performScrollToNode(androidx.compose.ui.test.hasText(text(R.string.web_search)))
        compose.onNodeWithText(text(R.string.web_search)).performClick()
        compose.waitForIdle()
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        compose.waitUntil(3_000) { compose.onAllNodes(androidx.compose.ui.test.hasText(text(R.string.web_search))).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun openLookIn() {
        compose.onAllNodes(hasScrollAction())[0].performScrollToNode(androidx.compose.ui.test.hasText(text(R.string.page_search)))
        compose.onNodeWithText(text(R.string.page_search)).performClick()
        compose.waitForIdle()
        compose.onAllNodes(hasScrollAction())[0].performScrollToNode(androidx.compose.ui.test.hasText(text(R.string.group_sources)))
        compose.onNodeWithText(text(R.string.group_sources)).performClick()
        compose.waitForIdle()
    }

    /** The finger itself moves: the page follows it, not the gesture's progress alone. */
    private fun back(at: Float) = androidx.activity.BackEventCompat(10f + at * 800f, 1000f, at, androidx.activity.BackEventCompat.EDGE_LEFT)

    @Test
    fun backPushesThePageOffTheListWaitingBehind() {
        openLookIn()
        fun shown(id: Int) = compose.onAllNodes(androidx.compose.ui.test.hasText(text(id))).fetchSemanticsNodes().isNotEmpty()
        val dispatcher = compose.activity.onBackPressedDispatcher
        val still = compose.onNodeWithText(text(R.string.source_contacts)).getBoundsInRoot()
        assertTrue(!shown(R.string.settings))
        compose.runOnUiThread { dispatcher.dispatchOnBackStarted(back(0f)); dispatcher.dispatchOnBackProgressed(back(0.8f)) }
        compose.waitForIdle()
        // Under the finger: the page is pushed right, and the list is there behind it.
        val held = compose.onNodeWithText(text(R.string.source_contacts)).getBoundsInRoot()
        assertTrue("still $still, held $held", held.left > still.left)
        assertTrue("the list isn't behind the page", shown(R.string.settings))
        // Cancelled: the page is back in place, the list gone.
        compose.runOnUiThread { dispatcher.dispatchOnBackCancelled() }
        compose.waitUntil(3_000) { !shown(R.string.settings) }
        assertTrue(abs((compose.onNodeWithText(text(R.string.source_contacts)).getBoundsInRoot().left - still.left).value) < 1f)
        // Let go: the list, alone.
        compose.runOnUiThread { dispatcher.dispatchOnBackStarted(back(0f)); dispatcher.dispatchOnBackProgressed(back(0.8f)); dispatcher.onBackPressed() }
        compose.waitUntil(3_000) { !shown(R.string.source_contacts) }
        assertTrue(shown(R.string.settings))
    }

    @Test
    fun backOutOfSettingsIsLeftToAndroid() {
        compose.waitForIdle()
        // Nothing of ours takes the gesture: Android plays its own, home behind.
        assertTrue(!compose.activity.onBackPressedDispatcher.hasEnabledCallbacks())
        openLookIn()
        assertTrue(compose.activity.onBackPressedDispatcher.hasEnabledCallbacks())
    }

    @Test
    fun aBackStartedWhileThePageOpensStillFollowsTheFinger() {
        compose.onAllNodes(hasScrollAction())[0].performScrollToNode(androidx.compose.ui.test.hasText(text(R.string.page_search)))
        compose.onNodeWithText(text(R.string.page_search)).performClick()
        compose.waitForIdle()
        compose.onAllNodes(hasScrollAction())[0].performScrollToNode(androidx.compose.ui.test.hasText(text(R.string.group_sources)))
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText(text(R.string.group_sources)).performClick()
        compose.mainClock.advanceTimeBy(80)
        val dispatcher = compose.activity.onBackPressedDispatcher
        compose.runOnUiThread { dispatcher.dispatchOnBackStarted(back(0f)); dispatcher.dispatchOnBackProgressed(back(0.8f)) }
        compose.mainClock.advanceTimeBy(1_000)
        val held = compose.onNodeWithText(text(R.string.source_contacts)).getUnclippedBoundsInRoot()
        compose.runOnUiThread { dispatcher.dispatchOnBackCancelled() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        val still = compose.onNodeWithText(text(R.string.source_contacts)).getBoundsInRoot()
        assertTrue("held $held, still $still", held.left > still.left)
    }

    @Test
    fun untitledNotesComesLastInLookIn() {
        openLookIn()
        compose.onAllNodes(hasScrollAction())[0].performScrollToNode(androidx.compose.ui.test.hasText(text(R.string.source_notes)))
        val notes = compose.onNodeWithText(text(R.string.source_notes)).getBoundsInRoot()
        val files = compose.onNodeWithText(text(R.string.source_files)).getBoundsInRoot()
        assertTrue("notes $notes, files $files", notes.top > files.top)
    }
}
