package app.untitledlauncher

import android.content.ComponentName
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Process
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.search.AnswerKind
import app.untitledlauncher.search.AppEntry
import app.untitledlauncher.search.Commands
import app.untitledlauncher.search.Result
import app.untitledlauncher.search.Search
import app.untitledlauncher.search.SearchIndex
import app.untitledlauncher.data.Usage
import app.untitledlauncher.system.IconDisk
import app.untitledlauncher.system.fillsSquare
import app.untitledlauncher.ui.home.EnglishGrid
import app.untitledlauncher.ui.home.FrenchGrid
import app.untitledlauncher.ui.home.LETTER_DOTS
import app.untitledlauncher.ui.search.entryAt
import app.untitledlauncher.ui.search.favoriteTarget
import app.untitledlauncher.ui.search.fromFinger
import app.untitledlauncher.ui.search.moveFavorite
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class ListThreeTest {
    private val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun everyLetterOfTheWordsClockHasItsDots() {
        // In Dots, the Words face drew its letters filled: none had dots.
        for (g in listOf(FrenchGrid, EnglishGrid)) for (row in g.rows) for (c in row) assertNotNull("$c", LETTER_DOTS[c])
    }

    @Test
    fun anOldIconIsShapedLikeTheOthers() {
        // Drawn as is, a round or padded old-style icon ignored the shape chosen.
        val full = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        assertTrue(fillsSquare(full))
        val round = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        Canvas(round).drawCircle(50f, 50f, 50f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.RED })
        assertFalse(fillsSquare(round))
    }

    @Test
    fun iconsComeBackFromDiskForTheSameVersionOnly() {
        val disk = IconDisk(java.io.File(ctx.cacheDir, "icons-test"))
        val bmp = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLUE) }.asImageBitmap()
        disk.write("com.a", "com.a/.Main|look", "1-0", bmp)
        assertNotNull(disk.read("com.a", "com.a/.Main|look", "1-0"))
        // Updated since: drawn again.
        assertNull(disk.read("com.a", "com.a/.Main|look", "2-0"))
        disk.forget("com.a")
        assertNull(disk.read("com.a", "com.a/.Main|look", "1-0"))
        disk.clear()
    }

    @Test
    fun favoritesMoveAndLand() {
        assertEquals(listOf("b", "a", "c", "gone"), moveFavorite(listOf("a", "b", "c", "gone"), listOf("a", "b", "c"), 0, 1))
        // Carried a cell right and a row down, in rows of 4.
        assertEquals(5, favoriteTarget(0, Offset(100f, 120f), 100f, 120f, 4, 8))
        // Past the last one: the last place.
        assertEquals(5, favoriteTarget(0, Offset(300f, 120f), 100f, 120f, 4, 6))
    }

    @Test
    fun theDrawerOpensFromTheFinger() {
        val w = 1000f; val h = 2000f
        // Bar at the foot: the cells by it come first, the top ones last.
        assertTrue(fromFinger(500f, 1950f, w, h, true) < fromFinger(500f, 50f, w, h, true))
        // Bar on top: the other way round.
        assertTrue(fromFinger(500f, 50f, w, h, false) < fromFinger(500f, 1950f, w, h, false))
        assertEquals(1f, entryAt(1f, 1f))
        assertEquals(0f, entryAt(0f, 0f))
        assertTrue(entryAt(0.5f, 0.1f) > entryAt(0.5f, 0.9f))
    }

    @Test
    fun commandsAreRead() {
        fun one(q: String) = Commands.find(q).single()
        assertEquals(AnswerKind.Flashlight, one("Flashlight").kind)
        assertEquals(AnswerKind.Flashlight, one("flashlight").kind)
        assertEquals("wifi", one("Wi-Fi").value)
        assertEquals("dnd", one("DND").value)
        assertEquals(Result.Answer(AnswerKind.CallName, "Léa"), one("call Léa"))
        assertEquals(Result.Answer(AnswerKind.MessageName, "Sam"), one("text Sam"))
        assertEquals(Result.Answer(AnswerKind.Directions, "gare de Lyon"), one("go to gare de Lyon"))
        // A number is the phone number answer's, not a name.
        assertTrue(Commands.find("call 0612345678").isEmpty())
        assertTrue(Commands.find("lamp").isEmpty())
    }

    @Test
    fun anEventTakesItsDayTimeAndTitle() {
        val now = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 20, 10, 0, 0) }.timeInMillis
        val (begin, allDay, title) = Commands.find("event demain 14h dentiste", now).single().value.split('|', limit = 3)
        val at = Calendar.getInstance().apply { timeInMillis = begin.toLong() }
        assertEquals(21, at[Calendar.DAY_OF_MONTH]); assertEquals(14, at[Calendar.HOUR_OF_DAY])
        assertEquals("false", allDay); assertEquals("dentiste", title)
        // A time already past today, no day said: tomorrow.
        val early = Commands.find("event 9am standup", now).single().value.split('|')
        assertEquals(21, Calendar.getInstance().apply { timeInMillis = early[0].toLong() }[Calendar.DAY_OF_MONTH])
        // No time: all day; a weekday is the next one.
        val fri = Commands.find("event vendredi bilan", now).single().value.split('|')
        assertEquals("true", fri[1])
        assertEquals(Calendar.FRIDAY, Calendar.getInstance().apply { timeInMillis = fri[0].toLong() }[Calendar.DAY_OF_WEEK])
    }

    @Test
    fun shortcutsCanBeLeftOutOfSearch() {
        val app = AppEntry("com.yt/.Main", ComponentName("com.yt", "com.yt.Main"), Process.myUserHandle(), "Tube", 0L)
        val sc = ShortcutInfo.Builder(ctx, "search").setShortLabel("Search videos").setIntent(android.content.Intent("x")).build()
        val field = ShortcutInfo::class.java.getDeclaredField("mPackageName").apply { isAccessible = true }
        field.set(sc, "com.yt")
        val index = SearchIndex(listOf(app), emptyMap(), emptyList(), { "" }, listOf(sc))
        fun run(on: Boolean) = Search.run("search vid", index, Usage(), 0L, Search.Options(false, false, false, null, shortcuts = on, commands = false))
        assertTrue(run(true).any { it is Result.Shortcut })
        assertFalse(run(false).any { it is Result.Shortcut })
    }

    @Test
    fun newSettingsHaveTheirDefaults() {
        val s = LauncherSettings()
        assertTrue(s.searchShortcuts && s.searchCommands)
        assertFalse(s.twoLineLabels || s.dimWallpaper)
        assertTrue(s.drawerFavorites.isEmpty())
    }
}
