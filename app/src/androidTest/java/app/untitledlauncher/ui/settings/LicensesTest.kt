package app.untitledlauncher.ui.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.untitledapps.kit.settings.LicensesScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The licenses page comes from the kit: it must name this app, not the one the kit came from. */
@RunWith(AndroidJUnit4::class)
class LicensesTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun introNamesTheLauncher() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = context.applicationInfo.loadLabel(context.packageManager).toString()
        compose.setContent { LicensesScreen(launcherLibraries, onBack = {}) }
        compose.onNodeWithText("$name is", substring = true).assertIsDisplayed()
        assertEquals(0, compose.onAllNodes(hasText("Untitled Notes", substring = true)).fetchSemanticsNodes().size)
    }
}
