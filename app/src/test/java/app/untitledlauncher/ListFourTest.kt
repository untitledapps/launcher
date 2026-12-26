package app.untitledlauncher

import android.content.ComponentName
import android.graphics.Rect
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.untitledlauncher.data.BlockKind
import app.untitledlauncher.data.HomeBlock
import app.untitledlauncher.search.AnswerKind
import app.untitledlauncher.search.AppEntry
import app.untitledlauncher.search.Commands
import app.untitledlauncher.search.Content
import app.untitledlauncher.system.Launch
import app.untitledlauncher.ui.components.badgeDigit
import app.untitledlauncher.ui.home.rememberShownBlocks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/** The fourth list's bugs, each held by a test. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class ListFourTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun theEditScreenFollowsABlockRemovedOrResized() {
        // While editing, the blocks are the editor's own list, changed in place.
        val blocks = mutableStateListOf(HomeBlock(BlockKind.Clock), HomeBlock(BlockKind.Spacer, 1, 40), HomeBlock(BlockKind.Music))
        var shown = emptyList<HomeBlock>()
        compose.setContent { shown = rememberShownBlocks(blocks, pinned = false, editing = true, clockCarriesInfo = false) }
        compose.waitForIdle()
        assertEquals(3, shown.size)
        blocks.removeAt(1)
        compose.waitForIdle()
        assertEquals(listOf(BlockKind.Clock, BlockKind.Music), shown.map { it.kind })
        blocks[0] = blocks[0].copy(scale = 1.5f)
        compose.waitForIdle()
        assertEquals(1.5f, shown[0].scale)
    }

    @Test
    fun aCommandsConfirmationIsShorterThanOneToUndo() {
        val shown = androidx.compose.runtime.mutableStateOf<app.untitledlauncher.system.Captured?>(null)
        compose.mainClock.autoAdvance = false
        compose.setContent { androidx.compose.material3.MaterialTheme { app.untitledlauncher.ui.home.FamilyConfirm(shown.value, { shown.value = null }) } }
        fun staysFor(kind: AnswerKind): Long {
            compose.runOnUiThread { shown.value = app.untitledlauncher.system.Captured(kind, "x", null, null, null, at = kind.ordinal.toLong()) }
            compose.waitForIdle()
            var t = 0L
            while (t < 6000) { compose.mainClock.advanceTimeBy(100); t += 100; if (compose.runOnUiThread { shown.value == null }) break }
            return t
        }
        staysFor(AnswerKind.Timer).let { assertTrue("$it", it in 1700..2400) }
        staysFor(AnswerKind.Task).let { assertTrue("$it", it in 3000..3900) }
    }

    @Test
    fun aConfirmationStaysClearOfThePill() {
        // It landed on the pill, half over it.
        val up = app.untitledlauncher.ui.home.liftAbove(bottom = 2772f, margin = 135f, top = 2510f, air = 24f)
        assertEquals(2510f - 24f, 2772f - 135f + up, 1f)
        // Nothing in its way: where it was.
        assertEquals(0, app.untitledlauncher.ui.home.liftAbove(2772f, 135f, 2700f, 24f))
    }

    @Test
    fun anAppOpensFromItsIconWithTheSystemsAnimation() {
        val activity = Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        val app = AppEntry("test.app/.Main", ComponentName("test.app", "test.app.Main"), android.os.Process.myUserHandle(), "App", 0L)
        assertTrue(Launch.app(activity.window.decorView, app, Rect(0, 0, 10, 10)))
        val started = Shadows.shadowOf(activity).nextStartedActivityForResult
        assertNotNull(started)
        assertEquals(ComponentName("test.app", "test.app.Main"), started.intent.component)
        // The system plays its own.
        assertTrue(started.intent.flags and android.content.Intent.FLAG_ACTIVITY_NO_ANIMATION == 0)
        assertEquals(Rect(0, 0, 10, 10), started.intent.sourceBounds)
    }

    @Test
    fun aCommandIsFoundFromItsFirstLetters() {
        assertEquals(listOf(AnswerKind.Flashlight), Commands.startedBy("flash").map { it.kind })
        assertEquals(listOf("bluetooth"), Commands.startedBy("blue").map { it.value })
        // Too short to mean anything, or already the whole word (then it's the command itself).
        assertTrue(Commands.startedBy("fl").isEmpty())
        assertTrue(Commands.startedBy("flashlight").isEmpty())
        assertEquals(AnswerKind.Flashlight, Commands.find("flashlight").single().kind)
    }

    @Test
    fun theBadgesNumberFollowsTheBadgeNotTheTheme() {
        // Dark badges on a light theme: the number was black on them.
        val deep = lightColorScheme(primary = Color(0xFF5B1A1A), tertiary = Color(0xFF4A2A10), secondary = Color(0xFF503030), primaryContainer = Color(0xFF6A2020))
        assertEquals(Color.White, badgeDigit(deep))
        // Pale badges on a light theme: a dark number.
        val pale = lightColorScheme(primary = Color(0xFFFFD9B0), tertiary = Color(0xFFF5E6A0), secondary = Color(0xFFFFE0D0))
        assertTrue(badgeDigit(pale).luminance() < 0.5f)
    }

    @Test
    fun putAwayConversationsStayOutOfTheSearch() {
        assertFalse("NOT IN" in Content.messagesWhere(emptyList()))
        assertTrue(Content.messagesWhere(listOf(7L, 53L)).endsWith("thread_id NOT IN (7,53)"))
    }
}
