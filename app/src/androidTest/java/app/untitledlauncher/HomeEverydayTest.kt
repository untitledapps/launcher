package app.untitledlauncher

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.untitledlauncher.data.BlockKind
import app.untitledlauncher.data.HomeBlock
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.data.WhatsNewMode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The everyday gestures on the real home screen: search an app, carry a block to another place,
 * a low battery coming to the front of the pill. Runs on a phone or an emulator:
 * ./gradlew connectedDebugAndroidTest
 * Each test puts home and the settings back as they were.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class HomeEverydayTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val store = ApplicationProvider.getApplicationContext<LauncherApp>().store
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var settingsBefore: LauncherSettings
    private lateinit var homeBefore: List<HomeBlock>

    private val layout = listOf(
        HomeBlock(BlockKind.Clock), HomeBlock(BlockKind.Spacer, 1, heightDp = 120), HomeBlock(BlockKind.Spacer, 2, heightDp = 120),
        HomeBlock(BlockKind.Gap), HomeBlock(BlockKind.Music), HomeBlock(BlockKind.Search),
    )

    private fun shell(command: String) {
        // Read to the end: the command has only finished then (a grant given after the next step fails it).
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command).let { fd ->
            android.os.ParcelFileDescriptor.AutoCloseInputStream(fd).use { it.readBytes() }
        }
    }

    @Before
    fun open() {
        settingsBefore = store.settings.value
        homeBefore = store.home.value
        // Past the tour, no "What's new", a home known in advance.
        store.saveHome(layout)
        store.updateSettings {
            it.copy(tourDone = true, updatesAsked = true, updateReminderAt = Long.MAX_VALUE, whatsNew = WhatsNewMode.Never, stackBattery = true, stackUrgent = true, stackTorch = true, stackWeather = false)
        }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntilAtLeastOneExists(hasTestTag("block_Clock"), 5_000)
    }

    @After
    fun close() {
        shell("dumpsys battery reset")
        if (::scenario.isInitialized) scenario.close()
        store.saveHome(homeBefore)
        store.updateSettings { settingsBefore }
        store.flush()
    }

    private fun text(res: Int, vararg args: Any) = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext.getString(res, *args)

    private fun bounds(key: String) = compose.onNode(hasTestTag("block_$key")).getUnclippedBoundsInRoot()

    /** Blocks are carried from "Edit home" only: held elsewhere, it's home's menu. */
    private fun edit() {
        scenario.onActivity { it.startActivity(android.content.Intent(it, MainActivity::class.java).putExtra(MainActivity.EXTRA_EDIT, true)) }
        compose.waitUntilAtLeastOneExists(hasText(text(app.untitledlauncher.R.string.home_done)), 5_000)
        compose.waitForIdle()
    }

    @Test
    fun searchFindsAnApp() {
        compose.onNode(hasText(text(app.untitledlauncher.R.string.search_hint)) and hasClickAction()).performClick()
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), 5_000)
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Settings")
        // The phone's settings app, among the results.
        compose.waitUntilAtLeastOneExists(hasText("Settings") and hasClickAction(), 5_000)
    }

    @Test
    fun holdABlockAndCarryIt() {
        // An empty row, held then carried above another (the clock stays on top): home keeps the new order.
        edit()
        val row = bounds("s2")
        val first = bounds("s1")
        val density = compose.onRoot().fetchSemanticsNode().layoutInfo.density.density
        fun px(v: androidx.compose.ui.unit.Dp) = v.value * density
        val from = Offset(px(row.left + (row.right - row.left) / 2), px(row.top + (row.bottom - row.top) / 2))
        val to = Offset(from.x, px(first.top))
        compose.onRoot().performTouchInput {
            down(from)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 200)
            // Slowly, as a finger would: the column lays each swap out before the next.
            val steps = 30
            for (i in 1..steps) {
                moveTo(from + (to - from) * (i / steps.toFloat()))
                advanceEventTime(32)
            }
            up()
        }
        compose.waitUntil(5_000) { store.home.value[1].key == "s2" }
        assertEquals(listOf("Clock", "s2", "s1"), store.home.value.map { it.key }.take(3))
    }

    @Test
    fun lowBatteryComesToTheFront() {
        shell("dumpsys battery unplug")
        shell("dumpsys battery set status 3")
        shell("dumpsys battery set level 9")
        // The pill shows it by itself; tapped, its card opens with the way to the battery page.
        val low = text(app.untitledlauncher.R.string.stack_battery_low, 9)
        compose.waitUntilAtLeastOneExists(hasText(low), 5_000)
        // Its words fade into the next: for a moment, or as it rests, there may be two of them.
        compose.onAllNodes(hasText(low), useUnmergedTree = true)[0].performClick()
        compose.waitUntilAtLeastOneExists(hasText(text(app.untitledlauncher.R.string.stack_battery_open)) and hasClickAction(), 5_000)
        compose.waitUntilAtLeastOneExists(hasText(text(app.untitledlauncher.R.string.stack_battery_level, 9)), 5_000)
    }
}
