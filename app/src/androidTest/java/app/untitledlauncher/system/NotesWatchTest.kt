package app.untitledlauncher.system

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.untitledlauncher.search.Content
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Without Notes, search doesn't ask for it at each opening. */
@RunWith(AndroidJUnit4::class)
class NotesWatchTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun noNotesNothingToAskAgain() {
        assumeTrue("Untitled Notes is installed", Content.notesPackage(context) == null)
        val watch = NotesWatch(context)
        // Read once (nothing there), then nothing until a package says otherwise.
        assertEquals(true to true, watch.take())
        assertEquals(false to false, watch.take())
        watch.packageChanged(context.packageName)
        assertEquals(false to false, watch.take())
        watch.packageChanged(io.github.untitledapps.contract.NotesContract.PACKAGE_DEBUG)
        assertEquals(true to true, watch.take())
    }
}
