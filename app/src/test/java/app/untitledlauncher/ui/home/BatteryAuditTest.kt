package app.untitledlauncher.ui.home

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.untitledlauncher.search.Text
import app.untitledlauncher.system.IconDisk
import app.untitledlauncher.system.Notifications
import app.untitledlauncher.weather.WeatherRepo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The battery and performance audit of 2026-12-20: what it found stays fixed. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class BatteryAuditTest {
    @get:Rule val compose = createComposeRule()

    private fun tickReceivers(): Int {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        return shadowOf(app).registeredReceivers.count { it.intentFilter.hasAction(Intent.ACTION_TIME_TICK) }
    }

    @Test
    fun oneMinuteClockForTheWholeScreen() {
        // Each clock, card and line listened for the minute on its own: six receivers at once.
        val before = tickReceivers()
        compose.setContent {
            val minute = minuteClockSource()
            CompositionLocalProvider(LocalMinuteClock provides minute) {
                repeat(4) { rememberMinuteClock() }
            }
        }
        compose.waitForIdle()
        assertEquals(1, tickReceivers() - before)
    }

    @Test
    fun aLevelGoneDownStartsTheEstimateOver() {
        // Unplugged and plugged again while home was away: the pace mixed both charges.
        val e = ChargeEstimate
        val min = 60_000L
        e.read(0, false, 0)
        e.read(50, true, 0)
        e.read(51, true, min)
        e.read(60, true, 10 * min)
        // Back at 40 %: nothing to go on yet, rather than a time from the old charge.
        assertEquals(-1L, e.read(40, true, 20 * min))
        assertEquals(-1L, e.read(41, true, 21 * min))
    }

    @Test
    fun aNotificationPostedAgainAsItWasChangesNothing() {
        // Each post read the whole list back from the system and published it again.
        val list = LinkedHashMap<String, Notifications.Entry>()
        val e = Notifications.Entry("k", "pkg", "Paul", "Hi", 1L, null)
        assertTrue(Notifications.update(list, "k", e))
        assertFalse(Notifications.update(list, "k", e.copy()))
        assertTrue(Notifications.update(list, "k", e.copy(text = "Hi again")))
        assertTrue(Notifications.update(list, "k", null))
        assertFalse(Notifications.update(list, "k", null))
        assertTrue(list.isEmpty())
    }

    @Test
    fun theRingAsksForNoFrameWhileItRests() {
        assertEquals(0L, ringRest(DotMotion.LiftAndCall, 500L))
        assertEquals(1_600L, ringRest(DotMotion.LiftAndCall, 1_400L))
        assertEquals(100L, ringRest(DotMotion.LiftAndCall, 5_900L))
        assertEquals(0L, ringRest(DotMotion.Halo, 2_000L))
    }

    @Test
    fun theCoverBeatGoesBackAndForth() {
        assertEquals(0f, coverBeat(0L, 1000), 1e-4f)
        assertEquals(1f, coverBeat(1000L, 1000), 1e-4f)
        assertEquals(0f, coverBeat(2000L, 1000), 1e-4f)
    }

    @Test
    fun aFailedTryWaitsBeforeTheNext() {
        // Offline, each return home asked for a location and the network again.
        val wait = WeatherRepo.RETRY_WEATHER
        assertTrue(WeatherRepo.retryDue(0L, 10L, wait))
        assertFalse(WeatherRepo.retryDue(1_000L, 1_000L + wait - 1, wait))
        assertTrue(WeatherRepo.retryDue(1_000L, 1_000L + wait, wait))
    }

    @Test
    fun anApostropheNeedsNoTransliteration() {
        // The French ’ is past Latin: it brought in the heavy transliteration for everyone.
        assertEquals(Text.normalize("l'app"), Text.normalize("L’app"))
        assertEquals("ecran", Text.normalize("Écran"))
    }

    @Test
    fun iconsOnDiskStayUnderTheirLimitAndAClearWins() {
        val dir = java.io.File(ApplicationProvider.getApplicationContext<android.content.Context>().cacheDir, "audit-icons").apply { deleteRecursively() }
        val disk = IconDisk(dir, limit = 1L)
        val icon = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).asImageBitmap()
        // Drawn before a clear, written after it: not kept.
        val since = disk.generation
        disk.clear()
        disk.write("a", "k", "v", icon, since)
        assertNull(disk.read("a", "k", "v"))
        // Over the limit: the oldest go.
        repeat(3) { disk.write("p$it", "k", "v", icon) }
        disk.trim()
        assertTrue((dir.listFiles { f -> f.name.endsWith(".png") }?.size ?: 0) < 3)
        assertTrue(dir.listFiles { f -> f.name.endsWith(".tmp") }.isNullOrEmpty())
        dir.deleteRecursively()
    }
}
