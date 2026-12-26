package app.untitledlauncher

import android.content.ComponentName
import android.os.Process
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.data.Source
import app.untitledlauncher.search.SearchIndex
import app.untitledlauncher.search.AppEntry
import app.untitledlauncher.ui.home.NotificationAsk
import app.untitledlauncher.ui.home.askAfter
import app.untitledlauncher.ui.home.tourSteps
import app.untitledlauncher.ui.home.typedFor
import app.untitledlauncher.ui.search.hintClosed
import app.untitledlauncher.ui.search.hintFor
import io.github.untitledapps.kit.tour.TourGesture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneOffset

/** What the first screen, the tour and search's reminder decide, apart from what they show. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class TourTest {
    @Test
    fun aGestureThatDoesNothingIsNotAsked() {
        assertEquals(9, tourSteps(true, 2) {}.size)
        assertEquals(listOf(TourGesture.SwipeDown, TourGesture.Hold, TourGesture.SwipeLeft, TourGesture.Hold), tourSteps(true, 2) {}.mapNotNull { it.gesture })
        assertEquals(listOf(TourGesture.Hold, TourGesture.Hold), tourSteps(false, 1) {}.mapNotNull { it.gesture })
    }

    private fun index(vararg names: String) = SearchIndex(
        names.map { AppEntry(it, ComponentName("test.$it", "$it.Main"), Process.myUserHandle(), it, 0L) }, emptyMap(), emptyList(), { "" },
    )

    @Test
    fun theTwoLettersTypedFindOneApp() {
        assertEquals("Maps" to "ma", typedFor(index("Calculator", "Calendar", "Maps"))?.let { it.first.name to it.second })
        assertEquals("ca", typedFor(index("Calculator", "Calendar"))?.second)
        assertNull(typedFor(index()))
        assertNull(typedFor(null))
    }

    @Test
    fun backWithoutTheNotificationAccessTheAppsInfoIsOffered() {
        assertEquals(NotificationAsk.Blocked, askAfter(NotificationAsk.Access, allowed = false, sdk = 37))
        // Back from the app's info: the access can be asked again.
        assertEquals(NotificationAsk.Access, askAfter(NotificationAsk.Blocked, allowed = false, sdk = 37))
        assertEquals(NotificationAsk.Access, askAfter(NotificationAsk.Access, allowed = true, sdk = 37))
        // Android blocks it from 13 on.
        assertEquals(NotificationAsk.Access, askAfter(NotificationAsk.Access, allowed = false, sdk = 32))
    }

    @Test
    fun oneReminderADayAndNeverTwiceTheSame() {
        val day = LocalDate.of(2026, 12, 26)
        val noon = day.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        fun LauncherSettings.on(d: LocalDate, ready: Set<Source> = emptySet()) = hintFor(this, d, ZoneOffset.UTC) { it in ready }
        val s = LauncherSettings()
        assertEquals(Source.Files, s.on(day))
        val closed = s.hintClosed(Source.Files, noon)
        assertNull(closed.on(day))
        assertEquals(Source.Contacts, closed.on(day.plusDays(1)))
        // Already searched: nothing to say. Turned on, then refused in Android's settings: it's said again.
        val on = s.copy(sources = setOf(Source.Files))
        assertEquals(Source.Contacts, on.on(day, setOf(Source.Files)))
        assertEquals(Source.Files, on.on(day))
        // Calls and texts are known to Android, not to search: still offered.
        assertNull(s.copy(sourceHintsOff = Source.entries.toSet()).on(day))
    }
}
