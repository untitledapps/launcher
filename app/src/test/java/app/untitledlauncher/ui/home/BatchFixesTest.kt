package app.untitledlauncher.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.untitledlauncher.data.ClockStyle
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.data.SecondsStyle
import app.untitledlauncher.data.withClockFace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class BatchFixesTest {
    @get:Rule val compose = createComposeRule()
    private val ink = OnWallpaper(Color.White, null)

    @Test
    fun aHoldOnTheHomeBarDoesNotOpenSearch() {
        // Letting go after the hold opened search over home's menu.
        var opened = 0
        compose.setContent { HomeSearchBar(LauncherSettings(), ink) { opened++ } }
        val bar = compose.onNodeWithText("Search")
        bar.performTouchInput { longClick() }
        compose.waitForIdle()
        assertEquals(0, opened)
        bar.performClick()
        assertEquals(1, opened)
    }

    @Test
    fun theSecondsStyleChangesTheClockAtOnce() {
        // The look was kept until something else on the clock changed.
        var settings by mutableStateOf(LauncherSettings(secondsStyle = SecondsStyle.Fill))
        var seen: SecondsStyle? = null
        compose.setContent { seen = rememberClockLook(settings, ink).seconds }
        compose.waitForIdle()
        settings = settings.copy(secondsStyle = SecondsStyle.Wavy)
        compose.waitForIdle()
        assertEquals(SecondsStyle.Wavy, seen)
    }

    @Test
    fun aGrownClockBarelyGrowsItsInfo() {
        // The info grew as much as the clock and went to two lines.
        assertEquals(17f, infoSp(17f, 1f), 0.001f)
        assertEquals(15f, infoSp(15f, 0.8f), 0.001f)
        for (scale in listOf(1.2f, 1.6f, 2f)) assertTrue(infoSp(17f, scale) * scale <= 17f * 1.2f + 0.001f)
    }

    @Test
    fun anotherFaceStartsFromItsFirstLook() {
        val tuned = LauncherSettings(clockWidth = 0, clockWeight = 6, clockColor = app.untitledlauncher.data.ClockColor.Accent, clockSeconds = true)
        val next = tuned.withClockFace(ClockStyle.entries.last { it != tuned.clockStyle })
        assertEquals(3, next.clockWidth)
        assertEquals(LauncherSettings().clockWeight, next.clockWeight)
        assertEquals(tuned.clockColor, next.clockColor)
        assertTrue(next.clockSeconds)
    }
}
