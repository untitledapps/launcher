package app.untitledlauncher.search

import android.content.Context
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import androidx.compose.runtime.Immutable

/** The phone's work profile, when it has one: its own set of apps, that can be paused as a whole. */
@Immutable
data class WorkProfile(val user: UserHandle, val paused: Boolean) {
    companion object {
        fun of(context: Context): WorkProfile? = runCatching {
            val launcherApps = context.getSystemService(LauncherApps::class.java)
            val user = launcherApps.profiles.firstOrNull { it != Process.myUserHandle() && isWork(context, it) } ?: return null
            WorkProfile(user, context.getSystemService(UserManager::class.java).isQuietModeEnabled(user))
        }.getOrNull()

        /** Whether another profile than the main one is a work one. */
        fun isWork(context: Context, user: UserHandle): Boolean =
            // Android says what a profile is from version 15; what it won't say isn't taken for work.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                isWork(runCatching { context.getSystemService(LauncherApps::class.java).getLauncherUserInfo(user)?.userType }.getOrNull().orEmpty(), user.hashCode())
            } else isWork(null, user.hashCode()) && !isClone(context, user)

        /** Android 14's own second copy of an app has a number like a work profile's: told by the "Clone" it adds to names. */
        private fun isClone(context: Context, user: UserHandle): Boolean = runCatching {
            val res = android.content.res.Resources.getSystem()
            val id = res.getIdentifier("clone_profile_label_badge", "string", "android")
            id != 0 && context.packageManager.getUserBadgedLabel("x", user).toString() == res.getString(id, "x")
        }.getOrDefault(false)

        /**
         * Phones also make profiles for a second copy of an app (WhatsApp twice) and for locked
         * folders: these aren't work, and stay out. Told apart by the [type] Android gives, else
         * by the numbers makers keep for them ([id], the profile's own number).
         */
        internal fun isWork(type: String?, id: Int): Boolean =
            if (type != null) type == "android.os.usertype.profile.MANAGED" else id !in 95..99 && id !in 128..129 && id !in 150..160 && id != 999

        /** Whether the launcher may pause it and turn it back on: Android lets only the home app, from version 9. */
        fun canPause(context: Context): Boolean =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && app.untitledlauncher.system.Launch.isDefaultHome(context)

        /** Pauses it, or turns it back on (Android may ask for the work lock first). */
        fun pause(context: Context, work: WorkProfile, paused: Boolean): Boolean =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && runCatching {
                context.getSystemService(UserManager::class.java).requestQuietModeEnabled(paused, work.user); true
            }.getOrDefault(false)
    }
}

/** What tells an app from its copy in the work profile, wherever apps go by their package's name. */
fun profileKey(pkg: String, work: Boolean): String = if (work) pkg + WORK else pkg

/** The same, from what's saved about an app ("package/.Activity@work") or a shortcut ("sc:package@work/id"). */
fun profileKeyOf(key: String): String {
    val pkg = key.removePrefix("sc:").substringBefore('/')
    return if (key.startsWith("sc:")) pkg else profileKey(pkg, key.endsWith(WORK))
}

/** Added to what's saved about a work app (its name, history, place in the favorites): it has its own. */
const val WORK = "@work"
