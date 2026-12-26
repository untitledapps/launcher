package app.untitledlauncher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37], qualifiers = "fr")
class FrenchTextsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** The same text serves a number and a first name: it said "Appeler le Léa". */
    @Test
    fun callingAndTextingReadWellWithAName() {
        assertEquals("Appeler Léa", context.getString(R.string.answer_call, "Léa"))
        assertEquals("Envoyer un SMS à Paul", context.getString(R.string.answer_message, "Paul"))
    }

    @Test
    fun aCountThatStartsATextIsFollowedByACapital() {
        val counts = listOf(
            R.plurals.widgets_count, R.plurals.stack_notifications_count, R.plurals.notes_card_tasks_count,
            R.plurals.notes_card_groceries_count, R.plurals.notes_card_notes_count, R.plurals.memory_opens,
        )
        for (c in counts) for (n in listOf(1, 3)) {
            val text = context.resources.getQuantityString(c, n, n)
            assert(text.substringAfter(' ').first().isUpperCase()) { text }
        }
    }
}
