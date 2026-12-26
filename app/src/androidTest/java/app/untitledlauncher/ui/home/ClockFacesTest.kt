package app.untitledlauncher.ui.home

import androidx.compose.ui.test.performSemanticsAction
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.graphics.createBitmap
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.untitledlauncher.LauncherApp
import app.untitledlauncher.MainActivity
import app.untitledlauncher.R
import app.untitledlauncher.data.BlockKind
import app.untitledlauncher.data.ClockColor
import app.untitledlauncher.data.ClockStyle
import app.untitledlauncher.data.ClockType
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
import java.io.File

/** The clock's faces on the real home screen, and the sheet that changes them. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ClockFacesTest {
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
        store.saveHome(listOf(HomeBlock(BlockKind.Search), HomeBlock(BlockKind.Clock), HomeBlock(BlockKind.Music), HomeBlock(BlockKind.Gap)))
        store.updateSettings { it.copy(tourDone = true, updatesAsked = true, updateReminderAt = Long.MAX_VALUE, whatsNew = WhatsNewMode.Never, clockStyle = ClockStyle.Wide, clockType = ClockType.Rounded, clockSeconds = false) }
    }

    @After
    fun close() {
        if (::scenario.isInitialized) scenario.close()
        store.saveHome(homeBefore)
        store.updateSettings { settingsBefore }
        store.flush()
        File(app.getExternalFilesDir(null), "faces.png").delete()
    }

    private fun launch(edit: Boolean = false) {
        val intent = Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_EDIT, edit)
        scenario = ActivityScenario.launch(intent)
        compose.waitUntilAtLeastOneExists(hasTestTag("block_Clock"), 5_000)
    }

    @Test
    fun everyFaceKeepsToItsShareOfTheScreen() {
        launch()
        val screen = compose.onNode(isRoot()).getUnclippedBoundsInRoot()
        val shares = mapOf(ClockStyle.Wide to 0.24f, ClockStyle.Tall to 0.34f, ClockStyle.Side to 0.18f, ClockStyle.Line to 0.12f, ClockStyle.Words to 0.3f)
        val shots = mutableListOf<Bitmap>()
        for (type in ClockType.entries) for ((face, share) in shares) for (wide in listOf(0, 6)) {
            store.updateSettings { it.copy(clockStyle = face, clockType = type, clockWidth = wide, clockWeight = 6 - wide, clockSeconds = true) }
            compose.waitUntilAtLeastOneExists(hasTestTag("clock_face_${face.name}"), 3_000)
            compose.mainClock.advanceTimeBy(4_000)
            compose.waitForIdle()
            val b = compose.onNodeWithTag("clock_face_${face.name}").getUnclippedBoundsInRoot()
            val h = b.bottom - b.top
            // Room for a line of rounding: never past its share, never past the screen's sides.
            assertTrue("$face $type width $wide: ${h} of ${screen.bottom}", h.value <= share * screen.bottom.value + 4)
            assertTrue("$face $type width $wide: ${b.right} past ${screen.right}", b.right <= screen.right + 1.androidx())
            shots += compose.onNodeWithTag("clock_face_${face.name}").captureToImage().asAndroidBitmap()
        }
        // For a look by eye: every face, kind and width, one under the other.
        val sheet = createBitmap(shots.maxOf { it.width }, shots.sumOf { it.height + 8 })
        val c = Canvas(sheet)
        c.drawColor(android.graphics.Color.rgb(40, 44, 70))
        var y = 0f
        shots.forEach { c.drawBitmap(it, 0f, y, null); y += it.height + 8 }
        File(app.getExternalFilesDir(null), "faces.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun theSheetChangesTheClockLive() {
        launch(edit = true)
        compose.onNodeWithTag("block_Clock").performClick()
        compose.onNodeWithText(app.getString(R.string.customize)).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("clock_sheet"), 3_000)
        compose.onNodeWithTag("face_Words").performScrollTo().performClick()
        compose.waitUntil(3_000) { store.settings.value.clockStyle == ClockStyle.Words }
        compose.waitUntilAtLeastOneExists(hasTestTag("clock_face_Words"), 3_000)
        compose.onNodeWithTag("type_Dots").performScrollTo().performClick()
        compose.onNodeWithTag("show_seconds").performScrollTo().performClick()
        compose.waitUntil(3_000) { store.settings.value.clockSeconds }
        assertEquals(ClockType.Dots, store.settings.value.clockType)
        compose.waitUntilAtLeastOneExists(hasTestTag("clock_seconds"), 3_000)
    }

    @Test
    fun aWeightFromAnOddBackupDoesntBreakTheSheet() {
        store.updateSettings { it.copy(clockWeight = 9) }
        launch(edit = true)
        compose.onNodeWithTag("block_Clock").performClick()
        compose.onNodeWithText(app.getString(R.string.customize)).performClick()
        compose.waitUntilAtLeastOneExists(hasTestTag("clock_sheet"), 3_000)
        // The chips scroll sideways inside the sheet: a tap could land past the visible part.
        compose.onNodeWithTag("color_Accent").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.waitUntil(3_000) { store.settings.value.clockColor == ClockColor.Accent }
    }

    @Test
    fun growingTheClockNeverShrinksItsDigits() {
        fun digits(scale: Float): Float {
            store.saveHome(listOf(HomeBlock(BlockKind.Search), HomeBlock(BlockKind.Clock, scale = scale), HomeBlock(BlockKind.Gap)))
            compose.waitUntil(3_000) { store.home.value.first { it.kind == BlockKind.Clock }.scale == scale }
            compose.waitForIdle()
            // In pixels: a grown block's own density would turn its dp into others.
            val b = compose.onNode(SemanticsMatcher("the time") { n ->
                n.config.getOrNull(SemanticsProperties.ContentDescription)?.any { Regex("\\d{1,2}:\\d{2}").matches(it) } == true
            }).fetchSemanticsNode().boundsInRoot
            return b.height
        }
        store.updateSettings { it.copy(clockStyle = ClockStyle.Line) }
        launch()
        val plain = digits(1f)
        val grown = digits(2f)
        assertTrue("grown $grown, plain $plain", grown >= plain - 1f)
    }

}

private fun Int.androidx() = androidx.compose.ui.unit.Dp(this.toFloat())
