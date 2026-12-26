package app.untitledlauncher.system

import android.annotation.SuppressLint
import android.app.ActivityOptions
import android.app.AlarmManager
import android.app.role.RoleManager
import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.content.pm.LauncherApps
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.view.View
import android.widget.Toast
import app.untitledlauncher.R
import app.untitledlauncher.data.WebEngine
import app.untitledlauncher.search.AnswerKind
import app.untitledlauncher.search.AppEntry
import app.untitledlauncher.search.AppSearches
import app.untitledlauncher.search.Result
import androidx.core.net.toUri

object Launch {
    /** Opens [app], whose icon is at [from] (in window pixels) when known, with the system's own animation. */
    fun app(view: View, app: AppEntry, from: Rect?): Boolean {
        val context = view.context
        return runCatching {
            // A work profile's apps can only be reached through LauncherApps. Paused, Android itself
            // offers to turn the profile back on.
            if (app.user == android.os.Process.myUserHandle()) context.startActivity(mainIntent(app, from))
            else context.getSystemService(LauncherApps::class.java).startMainActivity(app.component, app.user, from, null)
            true
        }.getOrElse { failed(context); false }
    }

    /** What opens [app] from home, as the system's launcher asks for it: its main screen, in its own task. */
    internal fun mainIntent(app: AppEntry, from: Rect?): Intent =
        Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(app.component)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            .apply { sourceBounds = from }

    fun intent(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        failed(context); false
    } catch (_: SecurityException) {
        failed(context); false
    }

    fun settingsPage(context: Context, action: String) = intent(context, Intent(action))

    fun appInfo(context: Context, app: AppEntry) {
        runCatching { context.getSystemService(LauncherApps::class.java).startAppDetailsActivity(app.component, app.user, null, null) }
            .onFailure { failed(context) }
    }

    fun uninstall(context: Context, app: AppEntry) =
        // The work copy is removed on its own: the other one stays.
        intent(context, Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.packageName, null)).apply { if (app.work) putExtra(Intent.EXTRA_USER, app.user) })

    fun wallpaper(context: Context) =
        intent(context, Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), context.getString(R.string.menu_wallpaper)))

    fun alarms(context: Context) = intent(context, Intent(AlarmClock.ACTION_SHOW_ALARMS))

    fun calendar(context: Context) = intent(
        context,
        Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI.buildUpon().appendPath("time").appendPath(System.currentTimeMillis().toString()).build()),
    )

    /** Home again, over the app just opened. */
    fun home(context: Context) = intent(
        context,
        Intent(context, app.untitledlauncher.MainActivity::class.java).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION),
    )

    /** The system screen to pick the home app (role request from Android 10). */
    fun homeSettings(context: Context) = intent(context, Intent(Settings.ACTION_HOME_SETTINGS))

    fun isDefaultHome(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)
        } else {
            context.packageManager.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
                ?.activityInfo?.packageName == context.packageName
        }

    /** Pulls down the notifications or the quick settings, like a swipe from the top edge. */
    @SuppressLint("WrongConstant")
    fun expandStatusBar(context: Context, quickSettings: Boolean) {
        runCatching {
            val sb = context.getSystemService("statusbar")
            sb.javaClass.getMethod(if (quickSettings) "expandSettingsPanel" else "expandNotificationsPanel").invoke(sb)
        }
    }

    /** The next alarm the user set, if any (time in ms). */
    fun nextAlarm(context: Context): Long? =
        context.getSystemService(AlarmManager::class.java).nextAlarmClock?.triggerTime

    /** Does what an answer offers: copies a result, opens a link, dials, sets an alarm… */
    fun answer(context: Context, a: Result.Answer) {
        when (a.kind) {
            AnswerKind.Calc, AnswerKind.Unit -> copy(context, a.value.substringBefore(' ').takeIf { a.kind == AnswerKind.Unit } ?: a.value)
            AnswerKind.Url -> intent(context, Intent(Intent.ACTION_VIEW, a.value.toUri()))
            AnswerKind.Email -> intent(context, Intent(Intent.ACTION_SENDTO, "mailto:${a.value}".toUri()))
            AnswerKind.Call -> intent(context, Intent(Intent.ACTION_DIAL, "tel:${Uri.encode(a.value)}".toUri()))
            AnswerKind.Message -> intent(context, Intent(Intent.ACTION_SENDTO, "smsto:${Uri.encode(a.value)}".toUri()))
            AnswerKind.Alarm -> {
                val (h, m) = a.value.split(':').map { it.toInt() }
                intent(context, Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, h).putExtra(AlarmClock.EXTRA_MINUTES, m))
            }
            AnswerKind.Note, AnswerKind.Task, AnswerKind.Grocery -> capture(context, a)
            AnswerKind.Timer -> intent(
                context,
                Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, a.value.toInt()).putExtra(AlarmClock.EXTRA_SKIP_UI, false),
            )
            AnswerKind.Flashlight -> Torch.toggle(context)
            AnswerKind.Panel -> intent(context, panel(a.value))
            AnswerKind.Event -> {
                val (begin, allDay, title) = a.value.split('|', limit = 3)
                val day = allDay.toBoolean()
                intent(
                    context,
                    Intent(Intent.ACTION_INSERT, android.provider.CalendarContract.Events.CONTENT_URI)
                        .putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin.toLong())
                        .putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, begin.toLong() + if (day) 86_400_000L else 3_600_000L)
                        .putExtra(android.provider.CalendarContract.EXTRA_EVENT_ALL_DAY, day)
                        .putExtra(android.provider.CalendarContract.Events.TITLE, title),
                )
            }
            AnswerKind.Directions -> intent(context, Intent(Intent.ACTION_VIEW, "https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(a.value)}".toUri()))
            AnswerKind.CallName, AnswerKind.MessageName -> person(context, a, Contacts.number(context, a.value))
        }
    }

    /** "call Sam", "text Sam": the dialer or messages, with Sam's [number], or empty without one. */
    fun person(context: Context, a: Result.Answer, number: String?) {
        val call = a.kind == AnswerKind.CallName
        intent(context, when {
            call && number != null -> Intent(Intent.ACTION_DIAL, "tel:${Uri.encode(number)}".toUri())
            call -> Intent(Intent.ACTION_DIAL)
            else -> Intent(Intent.ACTION_SENDTO, "smsto:${Uri.encode(number.orEmpty())}".toUri())
        })
    }

    /**
     * A command done here, without opening the clock: a timer started, an alarm set, the
     * flashlight turned on or off. What home confirms; null if it couldn't be done (said already).
     */
    fun command(context: Context, a: Result.Answer): Captured? = when (a.kind) {
        AnswerKind.Timer -> {
            val ok = intent(context, Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, a.value.toInt()).putExtra(AlarmClock.EXTRA_SKIP_UI, true))
            if (ok) Captured(AnswerKind.Timer, app.untitledlauncher.ui.search.durationText(a.value.toLong()), null, null, Intent(AlarmClock.ACTION_SHOW_TIMERS)) else null
        }
        AnswerKind.Alarm -> {
            val (h, m) = a.value.split(':').map { it.toInt() }
            val ok = intent(context, Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, h).putExtra(AlarmClock.EXTRA_MINUTES, m).putExtra(AlarmClock.EXTRA_SKIP_UI, true))
            val at = java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, h); set(java.util.Calendar.MINUTE, m) }
            if (ok) Captured(AnswerKind.Alarm, android.text.format.DateFormat.getTimeFormat(context).format(at.time), null, null, Intent(AlarmClock.ACTION_SHOW_ALARMS)) else null
        }
        AnswerKind.Flashlight -> Torch.toggle(context)?.let { on -> Captured(AnswerKind.Flashlight, "", null, null, null, lit = on) }
        else -> { answer(context, a); null }
    }

    /** A quick panel over the screen where Android has one; else the settings page. */
    private fun panel(id: String): Intent {
        val q = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        return Intent(when (id) {
            "wifi" -> if (q) android.provider.Settings.Panel.ACTION_WIFI else android.provider.Settings.ACTION_WIFI_SETTINGS
            "internet" -> if (q) android.provider.Settings.Panel.ACTION_INTERNET_CONNECTIVITY else android.provider.Settings.ACTION_WIRELESS_SETTINGS
            "volume" -> if (q) android.provider.Settings.Panel.ACTION_VOLUME else android.provider.Settings.ACTION_SOUND_SETTINGS
            "nfc" -> if (q) android.provider.Settings.Panel.ACTION_NFC else android.provider.Settings.ACTION_NFC_SETTINGS
            "bluetooth" -> android.provider.Settings.ACTION_BLUETOOTH_SETTINGS
            "dnd" -> "android.settings.ZEN_MODE_SETTINGS"
            else -> android.provider.Settings.ACTION_AIRPLANE_MODE_SETTINGS
        })
    }

    /**
     * Into Untitled Notes: a note opens there to go on writing. A task or a grocery just lands:
     * home shows it (see LauncherState.capture), this is only the way without a home behind.
     */
    private fun capture(context: Context, a: Result.Answer) {
        val c = Capture.into(context, a) ?: return cantOpen(context)
        if (a.kind == AnswerKind.Note) c.open?.let { intent(context, it) }
    }

    fun copy(context: Context, text: String) {
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(null, text))
        // Android 13 and later show their own confirmation.
        if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
    }

    /** Hands [query] to [app]'s own search. */
    fun searchIn(context: Context, app: AppEntry, query: String): Boolean {
        for (i in AppSearches.intents(context, app.packageName, query)) {
            val ok = runCatching { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)
            if (ok) return true
        }
        failed(context)
        return false
    }

    fun web(context: Context, engine: WebEngine, query: String) {
        val url = engine.url
        if (url == null) intent(context, Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query))
        else intent(context, Intent(Intent.ACTION_VIEW, (url + Uri.encode(query)).toUri()))
    }

    fun cantOpen(context: Context) = failed(context)

    /** Lets a notification's action open its app from here (Android 14 asks the sender to say so). */
    fun pendingOptions(): android.os.Bundle? = if (Build.VERSION.SDK_INT >= 34) {
        ActivityOptions.makeBasic()
            .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
            .toBundle()
    } else null

    private fun failed(context: Context) =
        Toast.makeText(context, R.string.cant_open, Toast.LENGTH_SHORT).show()
}
