package app.untitledlauncher.ui.home

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.untitledlauncher.data.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class SmallFixesTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun anAlarmInItsLastMinuteIsAboutToRing() {
        // It said "in 0 min".
        compose.setContent { Text(alarmIn(0)) }
        compose.onNodeWithText("About to ring").assertExists()
    }

    @Test
    fun theClockIsNeverWiderThanNormal() {
        // Wider, the digits stretched out of shape: a width saved before stays at normal.
        assertEquals(3, LauncherSettings(clockWidth = 6).clockWidthStep)
        assertEquals(1, LauncherSettings(clockWidth = 1).clockWidthStep)
    }
}
