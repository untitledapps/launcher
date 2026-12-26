package app.untitledlauncher.system

import android.app.Notification
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What counts as a notification to read (badges, the pill's card), and what's only going on. */
class LastingNotificationTest {
    @Test
    fun aPausedPlayerIsNotSomethingToRead() {
        // Paused, a player's notification is no longer "ongoing", but it still has its media session.
        assertTrue(Notifications.lasting(ongoing = false, flags = 0, category = null, mediaSession = true))
        assertTrue(Notifications.lasting(ongoing = false, flags = 0, category = Notification.CATEGORY_TRANSPORT, mediaSession = false))
    }

    @Test
    fun aRunningServiceIsNotSomethingToRead() {
        assertTrue(Notifications.lasting(ongoing = false, flags = Notification.FLAG_FOREGROUND_SERVICE, category = null, mediaSession = false))
    }

    @Test
    fun aMessageIsSomethingToRead() {
        assertFalse(Notifications.lasting(ongoing = false, flags = Notification.FLAG_AUTO_CANCEL, category = Notification.CATEGORY_MESSAGE, mediaSession = false))
    }
}
