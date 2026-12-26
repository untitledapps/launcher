package app.untitledlauncher

import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.untitledlauncher.search.Result
import app.untitledlauncher.ui.LauncherState
import app.untitledlauncher.ui.search.DrawerPanel
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Typing from the drawer: search takes over at the first letter, and none of the next ones is lost. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class DrawerTypingTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theLettersTypedWhileSearchOpensAreKept() {
        lateinit var state: LauncherState
        val app = ApplicationProvider.getApplicationContext<LauncherApp>()
        compose.setContent {
            val scope = rememberCoroutineScope()
            state = androidx.compose.runtime.remember { LauncherState(app, scope) }
            DrawerPanel(state, app.store.settings.value) { 1f }
        }
        val field = compose.onNode(hasSetTextAction())
        for (l in "notes") field.performTextInput(l.toString())
        compose.runOnIdle {
            assertEquals("notes", state.query.text)
            // Opened once, not once a letter.
            assertEquals(1, state.openCount)
            assertTrue(state.search.targetValue > 0f)
            // The drawer's field keeps the keyboard until the typing rests.
            assertTrue(state.handing)
        }
    }

    @Test
    fun theDrawerOpenedWhileSearchClosesStartsEmpty() {
        lateinit var state: LauncherState
        lateinit var scope: kotlinx.coroutines.CoroutineScope
        val app = ApplicationProvider.getApplicationContext<LauncherApp>()
        compose.setContent {
            scope = rememberCoroutineScope()
            state = androidx.compose.runtime.remember { LauncherState(app, scope) }
        }
        compose.runOnIdle { state.onQuery(androidx.compose.ui.text.input.TextFieldValue("maps")); scope.launch { state.search.snapTo(1f) } }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { scope.launch { state.closeSearch() } }
        compose.mainClock.advanceTimeBy(48)
        assertTrue(state.search.value > 0f)
        compose.runOnUiThread { scope.launch { state.openDrawer() } }
        compose.mainClock.autoAdvance = true
        compose.runOnIdle { assertEquals("", state.query.text); assertEquals(1f, state.drawer.value) }
    }

    @Test
    fun theKeyboardsLastWordDoesNotComeBackAsSearchCloses() {
        lateinit var state: LauncherState
        lateinit var scope: kotlinx.coroutines.CoroutineScope
        val app = ApplicationProvider.getApplicationContext<LauncherApp>()
        compose.setContent {
            scope = rememberCoroutineScope()
            state = androidx.compose.runtime.remember { LauncherState(app, scope) }
        }
        val word = androidx.compose.ui.text.input.TextFieldValue("calendar")
        compose.runOnIdle { scope.launch { state.openSearch() } }
        compose.waitForIdle()
        compose.runOnIdle { state.onSearchField(word); assertEquals("calendar", state.query.text); scope.launch { state.closeSearch() } }
        compose.waitForIdle()
        compose.runOnIdle { state.onSearchField(word); assertEquals("", state.query.text) }
    }

    @Test
    fun enterWaitsForTheResultsOfWhatIsTyped() {
        lateinit var state: LauncherState
        val app = ApplicationProvider.getApplicationContext<LauncherApp>()
        compose.setContent {
            val scope = rememberCoroutineScope()
            state = androidx.compose.runtime.remember { LauncherState(app, scope).also { it.start(app) } }
        }
        compose.waitUntil(5_000) { state.index != null }
        var opened: Result? = null
        // Both at once: the results on hand are still the empty query's, then "2+2"'s.
        compose.runOnIdle { state.onQuery(androidx.compose.ui.text.input.TextFieldValue("2+2")) }
        compose.waitUntil(5_000) { state.results.isNotEmpty() }
        compose.runOnIdle { state.onQuery(androidx.compose.ui.text.input.TextFieldValue("2+3")); state.enter { opened = it } }
        compose.waitUntil(5_000) { opened != null }
        assertEquals("5", (opened as Result.Answer).value)
    }
}
