package app.untitledlauncher.ui.home

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.compose.material3.MaterialTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The home menu, opened by a long press. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class HomeMenuTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun closingStaysWhereItWasOpened() {
        // Dismissed by a tap elsewhere, it went up to the screen's top corner as it faded.
        val at = mutableStateOf<Offset?>(Offset(300f, 900f))
        compose.setContent {
            MaterialTheme { HomeMenu(at.value, null, false, {}, null, {}, { at.value = null }) }
        }
        compose.waitForIdle()
        // The menu hangs from this point: where it goes, the menu goes.
        val anchor = compose.onNodeWithTag("menu_anchor")
        val open = anchor.fetchSemanticsNode().positionInRoot.y
        compose.runOnUiThread { at.value = null }
        compose.waitForIdle()
        // Closed, it still hangs from there: the way out (fading, folding) runs at the finger.
        val closed = anchor.fetchSemanticsNode().positionInRoot.y
        assertTrue("opened at $open, closed at $closed", open == 900f && closed == open)
    }
}
