package app.untitledlauncher

import android.content.ComponentName
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.untitledlauncher.data.AppPrefs
import app.untitledlauncher.data.IconShape
import app.untitledlauncher.data.IconStyle
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.data.Visibility
import app.untitledlauncher.search.AnswerKind
import app.untitledlauncher.search.AppEntry
import app.untitledlauncher.search.Result
import app.untitledlauncher.search.Suggest
import app.untitledlauncher.system.IconLook
import app.untitledlauncher.system.Notifications
import app.untitledlauncher.ui.components.LocalIcons
import app.untitledlauncher.ui.home.StackCard
import app.untitledlauncher.ui.home.StackMemory
import app.untitledlauncher.ui.home.StackPager
import app.untitledlauncher.ui.home.isTomorrow
import app.untitledlauncher.ui.search.DrawerFavorites
import app.untitledlauncher.ui.search.favoritesShown
import app.untitledlauncher.ui.search.moveFavorite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

/** What the review before the release found. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class BeforeReleaseTest {
    @get:Rule
    val compose = createComposeRule()

    private val icons get() = ApplicationProvider.getApplicationContext<LauncherApp>().icons
    private fun app(n: String) = AppEntry("p.$n/.Main", ComponentName("p.$n", "p.$n.Main"), android.os.Process.myUserHandle(), n, 0L)

    /** A note's text, someone's number: they went to the search engine for suggestions. */
    @Test
    fun whatTheLauncherAnswersStaysOnThePhone() {
        fun with(kind: AnswerKind) = listOf(Result.Answer(kind, "x"))
        for (k in AnswerKind.entries - AnswerKind.Panel) assertFalse("$k", Suggest.mayAsk("note code 4829", with(k)))
        assertTrue(Suggest.mayAsk("wifi", with(AnswerKind.Panel)))
        assertTrue(Suggest.mayAsk("weather paris", emptyList()))
        assertFalse(Suggest.mayAsk("06 12 34", emptyList()))
    }

    @Test
    fun aFavoriteGoneDoesNotTakeAPlace() {
        val prefs = mapOf("p.b/.Main" to AppPrefs(visibility = Visibility.Hidden))
        assertEquals(1, favoritesShown(listOf("p.a/.Main", "p.b/.Main", "p.gone/.Main"), listOf(app("a"), app("b"), app("c")), prefs))
    }

    /** 29 March 2026 has 23 hours in Paris, 25 October 25. */
    @Test
    fun tomorrowIsByTheCalendar() {
        val zone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Paris"))
        try {
            fun at(month: Int, day: Int, hour: Int, minute: Int = 0) = Calendar.getInstance().apply { clear(); set(2026, month, day, hour, minute) }.timeInMillis
            assertTrue(isTomorrow(at(Calendar.MARCH, 30, 0), at(Calendar.MARCH, 29, 12)))
            assertTrue(isTomorrow(at(Calendar.OCTOBER, 26, 0), at(Calendar.OCTOBER, 25, 12)))
            assertFalse(isTomorrow(at(Calendar.MARCH, 31, 0, 30), at(Calendar.MARCH, 29, 12)))
            assertFalse(isTomorrow(at(Calendar.MARCH, 29, 13), at(Calendar.MARCH, 29, 12)))
        } finally { TimeZone.setDefault(zone) }
    }

    /** The open card started over (its Undo, its tab gone) when a second card came, or left. */
    @Test
    fun aCardComingOrGoingLeavesTheOneShownAsItIs() {
        val alarm = StackCard.Alarm(System.currentTimeMillis() + 5 * 3_600_000L)
        var cards by mutableStateOf<List<StackCard>>(listOf(alarm))
        compose.setContent {
            val memory = remember { StackMemory() }
            StackPager(cards, smart = false, memory = memory, open = true) { c ->
                var taps by remember { mutableStateOf(0) }
                BasicText("${c.key} $taps", Modifier.width(200.dp).clickable { taps++ })
            }
        }
        compose.onNodeWithText("${alarm.key} 0").performClick()
        compose.onNodeWithText("${alarm.key} 1").assertIsDisplayed()
        cards = listOf(StackCard.Torch, alarm)
        compose.onNodeWithText("${alarm.key} 1").assertIsDisplayed()
        cards = listOf(alarm)
        compose.onNodeWithText("${alarm.key} 1").assertIsDisplayed()
    }

    /** The second move was made from the order before the first, which it undid. */
    @Test
    fun favoritesMovedTwiceKeepBothMoves() {
        val all = listOf("a", "b", "c", "d").map { Result.App(app(it), it) }
        var order by mutableStateOf(all.map { it.app.key })
        val look = IconLook(IconStyle.Original, IconShape.Circle, 96, 0, 0)
        compose.setContent {
            val shown = order.map { k -> all.first { it.app.key == k } }
            CompositionLocalProvider(LocalIcons provides icons) { DrawerFavorites(shown, LauncherSettings(drawerColumns = 4), look, { 1f }, Modifier.width(320.dp), { _, _ -> }, {}, { from, to -> order = moveFavorite(order, shown.map { it.app.key }, from, to) }) }
        }
        fun carry(name: String) {
            compose.onNodeWithText(name, useUnmergedTree = true).performTouchInput {
                down(center); advanceEventTime(800); moveBy(Offset(40.dp.toPx(), 0f)); moveBy(Offset(40.dp.toPx(), 0f)); up()
            }
            compose.waitForIdle()
        }
        carry("c")
        assertEquals("abdc", order.joinToString("") { it.removePrefix("p.").take(1) })
        carry("a")
        assertEquals("badc", order.joinToString("") { it.removePrefix("p.").take(1) })
    }

    /** Names off, TalkBack had nothing to say of any app. */
    @Test
    fun withoutItsNameAnIconStillSaysIt() {
        val look = IconLook(IconStyle.Original, IconShape.Circle, 96, 0, 0)
        compose.setContent { CompositionLocalProvider(LocalIcons provides icons) { DrawerFavorites(listOf(Result.App(app("maps"), "maps")), LauncherSettings(showLabels = false), look, { 1f }, Modifier.width(320.dp), { _, _ -> }, {}, { _, _ -> }) } }
        compose.onNodeWithContentDescription("maps").assertIsDisplayed()
    }

    /** Notes' exports once had no name: one passed for the launcher's, and reset it. */
    @Test
    fun aFileThatDoesNotSayWhoseItIsIsRefused() {
        val store = ApplicationProvider.getApplicationContext<LauncherApp>().store
        org.junit.Assert.assertNull(store.readBackup("""{"version":1,"settings":{},"notes":[]}"""))
        org.junit.Assert.assertNull(store.readBackup("""{"app":"untitled-notes","version":1,"settings":{}}"""))
        org.junit.Assert.assertNotNull(store.readBackup(store.exportJson()))
    }

    /** One app's broken notification closed the whole launcher. */
    @Test
    fun aNotificationThatCannotBeReadIsLeftOut() {
        val service = Robolectric.buildService(Notifications::class.java).create().get()
        val n = android.app.Notification().apply { extras = null }
        @Suppress("DEPRECATION")
        service.onNotificationPosted(android.service.notification.StatusBarNotification("p", "p", 1, null, 0, 0, 0, n, android.os.Process.myUserHandle(), 0L))
        assertTrue(Notifications.active.value.isEmpty())
    }
}
