package app.untitledlauncher.ui.home

import app.untitledlauncher.system.Notifications.Entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Which notifications make the pill's card. */
class NotesCardTest {
    private fun e(app: String, ongoing: Boolean = false, time: Long = 0) = Entry("$app$time", app, "t", "x", time, null, ongoing)

    @Test
    fun onlyWhatsLeftToRead() {
        // Music playing, a download, the launcher's own: not worth a card.
        assertNull(notesCard(listOf(e("music", ongoing = true), e("me")), emptyList(), "me"))
        val c = notesCard(listOf(e("chat", time = 2), e("music", ongoing = true), e("mail", time = 1)), emptyList(), "me")!!
        assertEquals(listOf("chat", "mail"), c.entries.map { it.app })
    }

    @Test
    fun comesAfterTheEventBeforeTheBattery() {
        val notes = notesCard(listOf(e("chat")), emptyList(), "me")
        val cards = stackCards(music = false, torchOn = false, alarm = null, event = null, power = BatteryNow(50, true, 0), weather = null, notes = notes)
        assertEquals(listOf("notifications", "battery"), cards.map { it.key })
    }
}
