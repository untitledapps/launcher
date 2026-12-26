package app.untitledlauncher.system

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import app.untitledlauncher.search.WorkProfile
import app.untitledlauncher.search.profileKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Reads the notifications on screen, once the user allows it in Android's settings, so search
 * can find them ("the code from my bank", "Paul's message"). Nothing is kept: when a
 * notification goes, it's gone from here too.
 */
class Notifications : NotificationListenerService() {
    data class Entry(val key: String, val app: String, val title: String, val text: String, val time: Long, val contentIntent: PendingIntent?, val ongoing: Boolean = false, /** From the work copy of its app. */ val work: Boolean = false, /** From this profile, or work: not from another one (a second copy, a private space), whose apps home doesn't have. */ val known: Boolean = true) {
        /** Which app it goes with, apart from its copy in the work profile. */
        val profileKey: String get() = if (known) profileKey(app, work) else "$app@other"
    }

    /** The notifications on screen, by key: read whole once connected, then kept up one by one. */
    private val byKey = LinkedHashMap<String, Entry>()

    override fun onListenerConnected() {
        byKey.clear()
        runCatching { activeNotifications }.getOrNull().orEmpty().forEach { sbn -> read(sbn)?.let { byKey[it.key] = it } }
        publish()
    }
    override fun onListenerDisconnected() { byKey.clear(); _active.value = emptyList() }

    // Only the one notification that changed is read: a download or a player updating several
    // times a second doesn't make the whole list be copied over from the system each time.
    override fun onNotificationPosted(sbn: StatusBarNotification?) { if (sbn != null && update(byKey, sbn.key, read(sbn))) publish() }
    override fun onNotificationRemoved(sbn: StatusBarNotification?) { if (sbn != null && update(byKey, sbn.key, null)) publish() }

    private fun publish() { _active.value = byKey.values.sortedByDescending { it.time } }

    /** Any app's: one whose extras can't be read (a type of its own in them) is left out, home goes on. */
    private fun read(sbn: StatusBarNotification): Entry? = runCatching { sbn.toEntry() }.getOrNull()

    private fun StatusBarNotification.toEntry(): Entry? {
        val n = notification ?: return null
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return null
        val extras = n.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return null
        val mine = user == android.os.Process.myUserHandle()
        val work = !mine && WorkProfile.isWork(this@Notifications, user)
        return Entry(key, packageName, title, text, postTime, n.contentIntent, lasting(isOngoing, n.flags, n.category, n.extras.containsKey(Notification.EXTRA_MEDIA_SESSION)), work = work, known = mine || work)
    }

    companion object {
        /**
         * One notification posted ([entry]; null: removed, or one not to keep): whether the list
         * changed. The same notification posted again as it was changes nothing.
         */
        internal fun update(list: MutableMap<String, Entry>, key: String, entry: Entry?): Boolean {
            if (entry == null) return list.remove(key) != null
            if (list[key] == entry) return false
            list[key] = entry
            return true
        }

        /**
         * Not something to read but something going on: a player (paused too: Android stops
         * calling it ongoing then), a call, a download, a running service. Left out of the badges
         * and the pill's card.
         */
        internal fun lasting(ongoing: Boolean, flags: Int, category: String?, mediaSession: Boolean): Boolean =
            ongoing || mediaSession || category == Notification.CATEGORY_TRANSPORT ||
                flags and Notification.FLAG_FOREGROUND_SERVICE != 0

        private val _active = MutableStateFlow<List<Entry>>(emptyList())
        val active: StateFlow<List<Entry>> = _active

        fun enabled(context: Context): Boolean =
            context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

        fun component(context: Context) = ComponentName(context, Notifications::class.java)
    }
}
