package app.untitledlauncher.ui.settings

import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.untitledlauncher.ui.home.chargeWatts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class MenuAndChargeTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun theMenuMarksTheCurrentChoice() {
        // The list said nothing of the current choice, and had the cards' own color.
        compose.setContent { MenuRow("Pick", listOf("One", "Two"), "Two", { it }) {} }
        compose.onNodeWithText("Pick").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("One").assertIsNotSelected()
        compose.onNode(androidx.compose.ui.test.hasText("Two") and !androidx.compose.ui.test.hasText("Pick")).assertIsSelected()
    }

    @Test
    fun wattsFromMicroOrMilliAmps() {
        // 2 A at 4.5 V: 9 W, whether the phone says µA or mA, charging or not (sign).
        assertEquals(9f, chargeWatts(2_000_000, 4_500)!!, 0.01f)
        assertEquals(9f, chargeWatts(-2_000, 4_500)!!, 0.01f)
        assertNull(chargeWatts(0, 4_500))
        assertNull(chargeWatts(Int.MIN_VALUE, 4_500))
    }
}
