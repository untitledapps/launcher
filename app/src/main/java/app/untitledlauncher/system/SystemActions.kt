package app.untitledlauncher.system

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import app.untitledlauncher.data.HomeAction

/**
 * Lets a home gesture lock the screen, open recent apps, take a screenshot or show the power
 * menu: things only the system, or an accessibility service the user turns on, can do. It reads
 * nothing on screen and listens to no events; it only performs the action asked.
 */
class SystemActions : AccessibilityService() {
    override fun onServiceConnected() { instance = this }
    override fun onUnbind(intent: Intent?): Boolean { instance = null; return super.onUnbind(intent) }
    override fun onDestroy() { instance = null; super.onDestroy() }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    companion object {
        private var instance: SystemActions? = null

        fun component(context: Context) = ComponentName(context, SystemActions::class.java)

        fun enabled(context: Context): Boolean {
            val on = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
            val me = component(context)
            return on.split(':').any { ComponentName.unflattenFromString(it) == me }
        }

        /** The actions the service is needed for; the rest the launcher does itself. */
        fun needsService(action: HomeAction) = action in setOf(HomeAction.Lock, HomeAction.Recents, HomeAction.Screenshot, HomeAction.PowerMenu)

        /** The actions this Android version can do. */
        fun supported(action: HomeAction) = when (action) {
            HomeAction.Lock, HomeAction.Screenshot -> Build.VERSION.SDK_INT >= 28
            else -> true
        }

        /** False when the service is off: the caller sends the user to turn it on. */
        fun perform(action: HomeAction): Boolean {
            val s = instance ?: return false
            val global = when (action) {
                HomeAction.Lock -> if (Build.VERSION.SDK_INT >= 28) GLOBAL_ACTION_LOCK_SCREEN else return false
                HomeAction.Screenshot -> if (Build.VERSION.SDK_INT >= 28) GLOBAL_ACTION_TAKE_SCREENSHOT else return false
                HomeAction.Recents -> GLOBAL_ACTION_RECENTS
                HomeAction.PowerMenu -> GLOBAL_ACTION_POWER_DIALOG
                else -> return false
            }
            return s.performGlobalAction(global)
        }

        fun openSettings(context: Context) {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }
}
