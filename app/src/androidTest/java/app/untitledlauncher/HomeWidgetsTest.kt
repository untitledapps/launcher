package app.untitledlauncher

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.view.View
import android.view.ViewGroup
import android.widget.RemoteViews
import android.widget.TextView
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.untitledlauncher.data.BlockKind
import app.untitledlauncher.data.HomeBlock
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.data.WhatsNewMode
import app.untitledlauncher.system.WidgetView
import app.untitledlauncher.widget.TestWidget
import app.untitledlauncher.test.R as TestR
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/**
 * A real widget on the real home screen (the tests' own, a colored square with a word): carried,
 * resized, and its app's new look while it moves. Runs on a phone or an emulator:
 * ./gradlew connectedDebugAndroidTest
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class HomeWidgetsTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<LauncherApp>()
    private val store = app.store
    private val tests = InstrumentationRegistry.getInstrumentation().context
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var settingsBefore: LauncherSettings
    private lateinit var homeBefore: List<HomeBlock>
    private var id = 0

    private fun shell(command: String) {
        // Read to the end: the command has only finished then (a grant given after the next step fails it).
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command).let { fd ->
            android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).use { it.readBytes() }
        }
    }

    /**
     * The widget's app sends a new look: the word it shows. False where the tests can't speak for
     * it: up to Android 8 they run in the launcher's process, which the system won't let send it.
     * The widget then shows its first look ("A", its initial layout).
     */
    private fun show(word: String): Boolean = try {
        val views = RemoteViews(tests.packageName, TestR.layout.test_widget)
        views.setTextViewText(TestR.id.test_widget_text, word)
        AppWidgetManager.getInstance(tests).updateAppWidget(id, views)
        true
    } catch (_: SecurityException) {
        false
    }

    /** The word the widget shows on home right now. */
    private fun shown(): String? {
        var word: String? = null
        scenario.onActivity { a ->
            fun find(v: View): WidgetView? = when (v) {
                is WidgetView -> v
                is ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it)) }
                else -> null
            }
            fun text(v: View): String? = when (v) {
                is TextView -> v.text.toString()
                is ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { text(v.getChildAt(it)) }
                else -> null
            }
            word = find(a.window.decorView)?.let(::text)
        }
        return word
    }

    @Before
    fun open() {
        settingsBefore = store.settings.value
        homeBefore = store.home.value
        // Home may bind widgets without asking: what the user grants when picking one.
        shell("appwidget grantbind --package ${app.packageName}")
        id = app.widgets.host.allocateAppWidgetId()
        val bound = app.widgets.manager.bindAppWidgetIdIfAllowed(id, ComponentName(tests, TestWidget::class.java))
        assertTrue("widget bound", bound)
        show("A")
        store.saveHome(
            listOf(
                HomeBlock(BlockKind.Clock), HomeBlock(BlockKind.Widget, id, spanX = 2, spanY = 2),
                HomeBlock(BlockKind.Spacer, 1, heightDp = 160), HomeBlock(BlockKind.Gap), HomeBlock(BlockKind.Search),
            ),
        )
        store.updateSettings { it.copy(tourDone = true, updatesAsked = true, updateReminderAt = Long.MAX_VALUE, whatsNew = WhatsNewMode.Never) }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntilAtLeastOneExists(hasTestTag("block_w$id"), 5_000)
        compose.waitUntil(5_000) { shown() == "A" }
    }

    /** A finger still down: a test that failed mid-carry lets go, so the next starts clean. */
    private var down = false

    @After
    fun close() {
        if (down) runCatching { lift() }
        compose.mainClock.autoAdvance = true
        if (::scenario.isInitialized) scenario.close()
        store.saveHome(homeBefore)
        store.updateSettings { settingsBefore }
        store.flush()
        app.widgets.delete(id)
    }

    /**
     * A finger put down and held: home times a hold in real time (not the tests' clock), so the
     * test waits for real.
     */
    private fun press(at: Offset) {
        // While a block is carried home draws every frame (it follows the finger, scrolls at the
        // edges): the test steps the frames itself rather than wait for a rest that won't come.
        compose.mainClock.autoAdvance = false
        home().performTouchInput { down(at) }
        down = true
        val long = android.view.ViewConfiguration.getLongPressTimeout().toLong() + 300
        Thread.sleep(long)
        frames(long)
    }

    /** Lets [ms] of frames go by, in real time too (home times holds and widget looks in it). */
    private fun frames(ms: Long = 48) {
        compose.mainClock.advanceTimeBy(ms)
        Thread.sleep(16)
    }

    /** The finger let go: home settles, as it would with no one holding the clock. */
    private fun lift() {
        down = false
        home().performTouchInput { up() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
    }

    /** Home's own window: a hold also opens the block's menu, a window of its own. */
    private fun home() = compose.onAllNodes(isRoot())[0]

    private val density get() = home().fetchSemanticsNode().layoutInfo.density.density
    private fun px(v: Dp) = v.value * density
    private fun topOf(key: String) = px(compose.onNode(hasTestTag("block_$key")).getUnclippedBoundsInRoot().top)

    /** Blocks are carried from "Edit home" only: held elsewhere, it's home's menu. */
    private fun edit() {
        scenario.onActivity { it.startActivity(android.content.Intent(it, MainActivity::class.java).putExtra(MainActivity.EXTRA_EDIT, true)) }
        compose.waitUntilAtLeastOneExists(androidx.compose.ui.test.hasText(app.getString(R.string.home_done)), 5_000)
        compose.waitForIdle()
    }

    @Test
    fun widgetStaysUnderTheFingerAsItIsCarried() {
        // The calendar's jump: carried past the row below, the widget must not leap away from the
        // finger, neither when the two swap nor after.
        edit()
        val r = compose.onNode(hasTestTag("block_w$id")).getUnclippedBoundsInRoot()
        val start = Offset(px(r.left) + 40f, px(r.top) + 40f)
        press(start)
        val grip = start.y - topOf("w$id")
        var at = start
        repeat(24) {
            at += Offset(0f, px(Dp(14f)))
            home().performTouchInput { moveTo(at); advanceEventTime(32) }
            // Every frame: a jump of a single one shows.
            repeat(3) { f ->
                frames(16)
                val gap = at.y - topOf("w$id")
                assertTrue("step $it frame $f: grip ${"%.1f".format(grip)} now ${"%.1f".format(gap)}", abs(gap - grip) < 3f)
            }
        }
        lift()
        compose.waitUntil(5_000) { store.home.value.map { it.kind }.let { it.indexOf(BlockKind.Spacer) < it.indexOf(BlockKind.Widget) } }
        assertEquals(listOf(BlockKind.Clock, BlockKind.Spacer, BlockKind.Widget), store.home.value.map { it.kind }.take(3))
    }

    @Test
    fun newLookWaitsForTheMoveThenShows() {
        // While the widget is carried its app's new look waits (no stall mid-gesture); let go,
        // it shows. The calendar once stayed on its old month after this.
        edit()
        val r = compose.onNode(hasTestTag("block_w$id")).getUnclippedBoundsInRoot()
        val start = Offset(px(r.left) + 40f, px(r.top) + 40f)
        press(start)
        home().performTouchInput { moveTo(start + Offset(0f, px(Dp(30f)))); advanceEventTime(32) }
        frames()
        org.junit.Assume.assumeTrue("the tests can't update the widget here", show("B"))
        repeat(10) { frames(60) }
        assertEquals("held while carried", "A", shown())
        lift()
        compose.waitUntil(4_000) { shown() == "B" }
    }

    @Test
    fun resizeFromTheCorner() {
        // Picked (held, moved a little: editing starts, the widget chosen), then its corner
        // dragged a cell and a bit to the right and down.
        edit()
        val r = compose.onNode(hasTestTag("block_w$id")).getUnclippedBoundsInRoot()
        val start = Offset(px(r.left) + 40f, px(r.top) + 40f)
        press(start)
        home().performTouchInput { moveTo(start + Offset(0f, px(Dp(20f)))); advanceEventTime(32) }
        frames()
        home().performTouchInput { moveTo(start); advanceEventTime(32) }
        frames()
        lift()
        compose.waitUntilAtLeastOneExists(hasTestTag("resize_w$id"), 5_000)
        val handle = compose.onNode(hasTestTag("resize_w$id")).getUnclippedBoundsInRoot()
        val from = Offset(px(handle.left + (handle.right - handle.left) / 2), px(handle.top + (handle.bottom - handle.top) / 2))
        val cell = (px(r.right - r.left) + px(Dp(12f))) / 2f
        home().performTouchInput {
            down(from)
            val steps = 20
            for (i in 1..steps) { moveTo(from + Offset(cell * 1.2f, cell * 1.1f) * (i / steps.toFloat())); advanceEventTime(24) }
            up()
        }
        compose.waitUntil(5_000) { store.home.value.firstOrNull { it.kind == BlockKind.Widget }?.spanX == 3 }
        val w = store.home.value.first { it.kind == BlockKind.Widget }
        assertEquals(3, w.spanX)
        assertEquals(3, w.spanY)
    }
}
