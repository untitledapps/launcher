package app.untitledlauncher.ui.home

import org.junit.Assert.assertEquals
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.untitledlauncher.weather.Forecast
import app.untitledlauncher.weather.Sky
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The pill's stack and its open cards, on a real screen. Runs on a phone or an emulator:
 * ./gradlew connectedDebugAndroidTest
 */
@RunWith(AndroidJUnit4::class)
class StackUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val now = System.currentTimeMillis()
    private val sessions = mutableListOf<android.media.session.MediaSession>()

    @After
    fun release() = sessions.forEach { it.release() }
    private val weather = StackCard.Weather(Forecast(now, 0.0, 0.0, 10.0, Sky.Cloudy, true, emptyList(), emptyList()))
    private val alarm = StackCard.Alarm(now + 3 * 3_600_000L)
    private val charging = StackCard.Battery(BatteryNow(44, charging = true, fullInMs = 0))

    /** A stack whose cards show their key, so the test sees which one is on show. */
    private fun stack(start: List<StackCard>, shown: String?, open: Boolean = false, smart: Boolean = true): androidx.compose.runtime.MutableState<List<StackCard>> {
        val cards = mutableStateOf(start)
        compose.setContent {
            val memory = rememberStackMemory()
            memory.shownKey.value = memory.shownKey.value ?: shown
            if (shown != null) memory.swiped.value = true
            StackPager(cards.value, smart, memory, open = open) { c ->
                Text(c.key)
            }
        }
        compose.waitForIdle()
        return cards
    }

    /** A song to show, on a real (empty) media session. */
    private fun song(title: String): app.untitledlauncher.system.NowPlaying {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val session = android.media.session.MediaSession(context, "test").also { sessions += it }
        return app.untitledlauncher.system.NowPlaying(session.controller, title, "", null, null, duration = 0, playing = false, position = 0, updatedAt = now, speed = 1f)
    }

    /** How far the play button sits from the pill's right edge. */
    private fun playGap(): Float {
        val pill = compose.onNodeWithTag("music_pill").getBoundsInRoot()
        val play = compose.onNodeWithContentDescription(InstrumentationRegistry.getInstrumentation().targetContext.getString(app.untitledlauncher.R.string.music_play)).getBoundsInRoot()
        return (pill.right - play.right).value
    }

    @Test
    fun playButtonKeepsToThePillsEdge() {
        val n = song("Short")
        // Alone, the pill hugs the title; in a stack, it fills the page: the button stays at the edge.
        val cards = mutableStateOf(listOf<StackCard>(StackCard.Music))
        compose.setContent { MusicCard(n, open = false, onOpen = {}, cards = cards.value, smart = false) }
        compose.waitForIdle()
        assertTrue("alone: ${playGap()}", playGap() < 12f)
        compose.runOnUiThread { cards.value = listOf(StackCard.Music, weather) }
        compose.waitForIdle()
        assertTrue("in a stack: ${playGap()}", playGap() < 12f)
    }

    @Test
    fun weatherHoursReadWithoutScrolling() {
        // The open weather card: the next hours fit, nothing to scroll (it was cut before).
        val hours = (1..6).map { app.untitledlauncher.weather.Hour(now + it * 3_600_000L, 10.0 + it, Sky.Rain, rainChance = 60) }
        val c = StackCard.Weather(Forecast(now, 0.0, 0.0, 11.0, Sky.Cloudy, true, hours, emptyList()))
        compose.setContent { WeatherOpen(c, app.untitledlauncher.data.LauncherSettings(tempUnit = app.untitledlauncher.weather.TempUnit.Celsius)) {} }
        compose.waitForIdle()
        val scroll = compose.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange))
            .fetchSemanticsNodes().single().config[androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange]
        assertTrue("scrolls by ${scroll.maxValue()}", scroll.maxValue() == 0f)
        compose.onNodeWithText("12°").assertIsDisplayed()
        compose.onNodeWithText("15°").assertIsDisplayed()
    }

    @Test
    fun pillIsTheSystemsSize() {
        // 192 x 56 dp, like the system's own pill (as measured on the lock screen), alone and in a stack.
        val cards = mutableStateOf(listOf<StackCard>(StackCard.Music))
        compose.setContent { MusicCard(song("A song with a rather long title"), open = false, onOpen = {}, cards = cards.value, smart = false) }
        compose.waitForIdle()
        fun size() = compose.onNodeWithTag("music_pill").getBoundsInRoot().let { (it.right - it.left).value to (it.bottom - it.top).value }
        assertTrue("alone: ${size()}", kotlin.math.abs(size().first - 192f) < 1f && kotlin.math.abs(size().second - 56f) < 1f)
        compose.runOnUiThread { cards.value = listOf(StackCard.Music, weather) }
        compose.waitForIdle()
        assertTrue("in a stack: ${size()}", kotlin.math.abs(size().first - 192f) < 1f)
    }

    @Test
    fun everyCardsIconHasOneColor() {
        // An alarm ringing soon (urgent) and one far off: the round icon is the same color.
        compose.setContent {
            androidx.compose.foundation.layout.Column {
                AlarmCard(StackCard.Alarm(System.currentTimeMillis() + 10 * 60_000L)) {}
                AlarmCard(StackCard.Alarm(System.currentTimeMillis() + 20 * 3_600_000L)) {}
            }
        }
        compose.waitForIdle()
        val dots = compose.onAllNodes(androidx.compose.ui.test.hasTestTag("card_dot"), useUnmergedTree = true).fetchSemanticsNodes().indices.map { i ->
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag("card_dot"), useUnmergedTree = true)[i].captureToImage().asAndroidBitmap().let { it.getPixel(3, it.height / 2) }
        }
        assertEquals(2, dots.size)
        assertEquals("urgent ${Integer.toHexString(dots[0])} vs not ${Integer.toHexString(dots[1])}", dots[0], dots[1])
    }

    @Test
    fun eventsShowTheNextDaysWithNothingToDrag() {
        // The open calendar card: the next three days under the event, going by on their own when
        // they don't fit (it showed only the rest of the day, and was empty most days).
        val h = 3_600_000L
        val later = (1..6).map { StackCard.Event(10L + it, "Next $it", now + it * 8 * h, now + (it * 8 + 1) * h) }
        val c = StackCard.Event(1, "Team lunch", now + h, now + 2 * h, location = "Rue de la Loi 16, Brussels", later = later)
        compose.setContent { EventOpen(c) {} }
        compose.waitForIdle()
        val scrolls = compose.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange)).fetchSemanticsNodes()
        assertTrue("a list to drag", scrolls.isEmpty())
        compose.onNodeWithText("Next 1").assertIsDisplayed()
        compose.onNodeWithText("Next 6").assertExists()
    }

    @Test
    fun notificationsAllThereWithNothingToDrag() {
        // Six waiting: all in the open card (three only before), going by on their own.
        val entries = (1..6).map { app.untitledlauncher.system.Notifications.Entry("k$it", "pkg$it", "Sender $it", "Message number $it", now - it, null) }
        compose.setContent { NotesOpen(StackCard.Notes(entries, emptyMap()), null) {} }
        compose.waitForIdle()
        val scrolls = compose.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange)).fetchSemanticsNodes()
        assertTrue("a list to drag", scrolls.isEmpty())
        compose.onNodeWithText("Sender 1").assertIsDisplayed()
        compose.onNodeWithText("Sender 6").assertExists()
    }

    @Test
    fun cardArrivingNeverFlashesInFront() {
        val cards = stack(listOf(StackCard.Music, alarm, weather), shown = "weather", open = true)
        compose.onNodeWithText("weather").assertIsDisplayed()
        // Charging starts: the battery card comes in before the weather, the page shown doesn't change.
        // Each frame: the cards beside it are made too, but unseen, aside; the one shown never moves.
        val at = compose.onNodeWithText("weather").getBoundsInRoot()
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { cards.value = listOf(StackCard.Music, alarm, charging, weather) }
        repeat(30) {
            compose.mainClock.advanceTimeByFrame()
            assertEquals("frame $it", at, compose.onNodeWithText("weather").getBoundsInRoot())
        }
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("weather").assertIsDisplayed()
    }

    @Test
    fun cardLeavingLeavesTheNextOne() {
        val cards = stack(listOf(StackCard.Music, StackCard.Torch, alarm, weather), shown = "torch", open = true)
        compose.onNodeWithText("torch").assertIsDisplayed()
        // The flashlight turned off while its card was open: the alarm takes its place.
        cards.value = listOf(StackCard.Music, alarm, weather)
        compose.waitForIdle()
        compose.onNodeWithText(alarm.key).assertIsDisplayed()
    }

    @Test
    fun pressingCardComesForwardByItself() {
        val cards = stack(listOf(StackCard.Music, weather), shown = null)
        compose.onNodeWithText("music").assertIsDisplayed()
        cards.value = listOf(StackCard.Music, StackCard.Torch, weather)
        compose.waitForIdle()
        compose.onNodeWithText("torch").assertIsDisplayed()
        // Off again: back to the song.
        cards.value = listOf(StackCard.Music, weather)
        compose.waitForIdle()
        compose.onNodeWithText("music").assertIsDisplayed()
    }

    @Test
    fun batteryGaugeSitsInTheHead() {
        compose.setContent { BatteryOpen(charging, null) {} }
        compose.waitForIdle()
        val glyph = compose.onNodeWithTag("battery_glyph", useUnmergedTree = true).assertIsDisplayed().getBoundsInRoot()
        val title = compose.onNodeWithText("44%", substring = true, useUnmergedTree = true).assertIsDisplayed().getBoundsInRoot()
        // Left of the title, beside it: not under it in the text column.
        assertTrue("glyph $glyph title $title", glyph.right <= title.left)
        assertTrue("glyph $glyph title $title", glyph.top < title.bottom && title.top < glyph.bottom)
        assertTrue(glyph.right - glyph.left >= 40.dp)
    }

    @Test
    fun alarmEditOnlyForAScreen() {
        assumeTrue(Build.VERSION.SDK_INT >= 31)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val flags = PendingIntent.FLAG_IMMUTABLE
        val message = PendingIntent.getBroadcast(context, 0, Intent("test.alarm").setPackage(context.packageName), flags)
        val screen = PendingIntent.getActivity(context, 0, Intent(Intent.ACTION_MAIN).setPackage(context.packageName), flags)
        // A clock that answers with a message (the phone's): no Edit, it would open nothing.
        assertFalse(message.opensScreen())
        assertTrue(screen.opensScreen())
    }
}
