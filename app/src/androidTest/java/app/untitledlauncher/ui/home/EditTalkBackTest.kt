package app.untitledlauncher.ui.home

import app.untitledlauncher.data.ClockStyle
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.untitledlauncher.LauncherApp
import app.untitledlauncher.MainActivity
import app.untitledlauncher.R
import app.untitledlauncher.data.BlockKind
import app.untitledlauncher.data.HomeBlock
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.data.WhatsNewMode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Home's edit mode with TalkBack: each block is one thing, with what the finger does as actions. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class EditTalkBackTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = ApplicationProvider.getApplicationContext<LauncherApp>()
    private val store = app.store
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var settingsBefore: LauncherSettings
    private lateinit var homeBefore: List<HomeBlock>

    @Before
    fun open() {
        settingsBefore = store.settings.value
        homeBefore = store.home.value
        store.saveHome(listOf(HomeBlock(BlockKind.Search), HomeBlock(BlockKind.Clock), HomeBlock(BlockKind.Gap), HomeBlock(BlockKind.Music)))
        store.updateSettings { it.copy(tourDone = true, updatesAsked = true, updateReminderAt = Long.MAX_VALUE, whatsNew = WhatsNewMode.Never) }
        scenario = ActivityScenario.launch(Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_EDIT, true))
        compose.waitUntilAtLeastOneExists(hasTestTag("block_Clock"), 5_000)
    }

    @After
    fun close() {
        if (::scenario.isInitialized) scenario.close()
        store.saveHome(homeBefore)
        store.updateSettings { settingsBefore }
        store.flush()
    }

    private fun text(res: Int) = app.getString(res)

    private fun block(res: Int) = compose.onNode(hasContentDescription(text(res)) and SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))

    private fun act(res: Int, label: Int) {
        val action = block(res).fetchSemanticsNode().config[SemanticsActions.CustomActions].first { it.label == text(label) }
        compose.runOnUiThread { action.action() }
    }

    private fun labels(res: Int) = block(res).fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }

    /** The review's point 21: chosen, a thin row grew to its resize handle's height. */
    @Test
    fun aThinRowChosenKeepsItsHeight() {
        val row = HomeBlock(BlockKind.Spacer, 1, 16)
        scenario.close()
        store.saveHome(listOf(HomeBlock(BlockKind.Search), HomeBlock(BlockKind.Clock), row, HomeBlock(BlockKind.Gap)))
        scenario = ActivityScenario.launch(Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_EDIT, true))
        compose.waitUntilAtLeastOneExists(hasTestTag("block_${row.key}"), 5_000)
        fun height() = compose.onNode(hasTestTag("block_${row.key}")).fetchSemanticsNode().size.height
        val before = height()
        val select = block(R.string.block_spacer).fetchSemanticsNode().config[SemanticsActions.OnClick]
        compose.runOnUiThread { select.action!!.invoke() }
        compose.waitUntilAtLeastOneExists(hasTestTag("resize_${row.key}"), 5_000)
        compose.waitForIdle()
        assertEquals(before, height())
        // And the handle still takes the finger.
        compose.onNode(hasTestTag("resize_${row.key}"), useUnmergedTree = true).performTouchInput { swipe(center, center + androidx.compose.ui.geometry.Offset(0f, 200f), 400) }
        compose.waitForIdle()
        assertTrue(height() > before + 100)
    }

    @Test
    fun aBlockMovesAndGrowsByItsActions() {
        // Only what it can do: the clock stays on top.
        compose.waitForIdle()
        assertTrue(text(R.string.home_a11y_move_down) !in labels(R.string.block_clock))
        assertTrue(text(R.string.home_a11y_move_up) !in labels(R.string.block_clock))
        act(R.string.block_clock, R.string.home_a11y_bigger)
        compose.waitUntil(3_000) { store.home.value.first { it.kind == BlockKind.Clock }.scale > 1.1f }
        // The pill has no size of its own.
        assertTrue(labels(R.string.block_music).none { it == text(R.string.home_a11y_bigger) })
    }

    @Test
    fun whatsInsideABlockIsOutOfReach() {
        // The search bar's own button isn't a target while editing: the block is.
        val hidden = SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility)
        val bar = compose.onAllNodes(hasText(text(R.string.search_hint)), useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue(bar.isNotEmpty())
        compose.onAllNodes(hasText(text(R.string.search_hint)) and (hidden or androidx.compose.ui.test.hasAnyAncestor(hidden)), useUnmergedTree = true).fetchSemanticsNodes().let { assertEquals(bar.size, it.size) }
        val said = block(R.string.block_clock).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription).orEmpty()
        assertTrue(said, said.startsWith(app.getString(R.string.home_a11y_position, 2, 3)))
    }

    /** Heard with TalkBack: an empty row said its name twice, and a block chosen didn't say so. */
    @Test
    fun aBlockSaysItsNameOnceAndThatItIsChosen() {
        val row = HomeBlock(BlockKind.Spacer, 1, 48)
        scenario.close()
        store.saveHome(listOf(HomeBlock(BlockKind.Search), HomeBlock(BlockKind.Clock), row, HomeBlock(BlockKind.Gap)))
        scenario = ActivityScenario.launch(Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_EDIT, true))
        compose.waitUntilAtLeastOneExists(hasTestTag("block_${row.key}"), 5_000)
        compose.waitForIdle()
        val node = block(R.string.block_spacer).fetchSemanticsNode().config
        assertTrue(node.getOrNull(SemanticsProperties.Text).orEmpty().isEmpty())
        compose.runOnUiThread { node[SemanticsActions.OnClick].action!!.invoke() }
        compose.waitUntil(3_000) { block(R.string.block_spacer).fetchSemanticsNode().config[SemanticsProperties.StateDescription].startsWith(text(R.string.home_a11y_selected)) }
    }

    @Test
    fun anotherFaceFromTalkBackStartsAtItsOwnSize() {
        // The card's faces were out of TalkBack's reach; a face changed kept the old size once saved.
        act(R.string.block_clock, R.string.home_a11y_bigger)
        compose.waitUntil(3_000) { store.home.value.first { it.kind == BlockKind.Clock }.scale > 1.1f }
        val words = app.getString(R.string.home_a11y_face, text(ClockStyle.Words.label))
        compose.waitForIdle()
        val action = block(R.string.block_clock).fetchSemanticsNode().config[SemanticsActions.CustomActions].first { it.label == words }
        compose.runOnUiThread { action.action() }
        compose.waitUntil(3_000) { store.settings.value.clockStyle == ClockStyle.Words }
        compose.waitUntil(3_000) { store.home.value.first { it.kind == BlockKind.Clock }.scale == 1f }
    }
}
