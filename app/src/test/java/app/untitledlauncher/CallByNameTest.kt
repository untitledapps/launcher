package app.untitledlauncher

import android.Manifest
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.MatrixCursor
import android.net.Uri
import android.provider.ContactsContract
import android.view.View
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.untitledlauncher.search.AnswerKind
import app.untitledlauncher.search.Result
import app.untitledlauncher.ui.LauncherState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

/** "call Sam", "text Sam": the dialer opened empty, with no word of the contacts not being allowed. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class CallByNameTest {
    @get:Rule
    val compose = createComposeRule()

    private val app = ApplicationProvider.getApplicationContext<LauncherApp>()
    private lateinit var state: LauncherState
    private lateinit var view: View
    private var asked = 0
    private val scope = kotlinx.coroutines.MainScope()

    /** Knows Sam's number, and nobody else's. */
    class Book : ContentProvider() {
        override fun onCreate() = true
        override fun query(uri: Uri, p: Array<String>?, s: String?, a: Array<String>?, o: String?) =
            MatrixCursor(arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER)).apply { if (uri.lastPathSegment == "Sam") addRow(arrayOf("0612345678")) }
        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, v: ContentValues?): Uri? = null
        override fun delete(uri: Uri, s: String?, a: Array<String>?) = 0
        override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<String>?) = 0
    }

    @Before
    fun setUp() {
        Robolectric.buildContentProvider(Book::class.java).create(ContactsContract.AUTHORITY)
        ShadowToast.reset()
        compose.setContent {
            view = LocalView.current
            // The app's own scope stays on the main thread; a test's composition scope may not.
            state = remember { LauncherState(app, scope) }
        }
    }

    /** What opens, the contacts [granted] or not when asked. */
    private fun run(kind: AnswerKind, name: String, granted: Boolean): Intent? {
        compose.runOnIdle {
            state.askContacts = { then ->
                asked++
                if (granted) Shadows.shadowOf(app).grantPermissions(Manifest.permission.READ_CONTACTS)
                then(granted)
            }
            state.open(view, Result.Answer(kind, name), null, fromSearch = true)
        }
        var next: Intent? = null
        // The number is read off the main thread: until something opens or is said.
        compose.waitUntil(5000) {
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            next = next ?: Shadows.shadowOf(app).nextStartedActivity
            next != null || ShadowToast.shownToastCount() > 0
        }
        compose.waitForIdle()
        return next ?: Shadows.shadowOf(app).nextStartedActivity
    }

    @Test
    fun allowedTheNumberIsFoundAndNotAskedAgain() {
        val call = run(AnswerKind.CallName, "Sam", granted = true)!!
        assertEquals(Intent.ACTION_DIAL to "tel:0612345678", call.action to call.dataString)
        val text = run(AnswerKind.MessageName, "Sam", granted = true)!!
        assertEquals(Intent.ACTION_SENDTO to "smsto:0612345678", text.action to text.dataString)
        assertEquals(1, asked)
        assertEquals(0, ShadowToast.shownToastCount())
    }

    @Test
    fun refusedTheAppOpensEmptyAndSaysWhy() {
        val call = run(AnswerKind.CallName, "Sam", granted = false)!!
        assertEquals(Intent.ACTION_DIAL to null, call.action to call.dataString)
        assertEquals(app.getString(R.string.contacts_denied), ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun aNameWithoutANumberIsSaidAndNothingOpens() {
        assertNull(run(AnswerKind.CallName, "Zoe", granted = true))
        assertEquals(app.getString(R.string.no_number, "Zoe"), ShadowToast.getTextOfLatestToast())
    }
}
