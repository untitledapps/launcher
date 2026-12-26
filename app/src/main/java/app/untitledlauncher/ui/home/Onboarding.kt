package app.untitledlauncher.ui.home

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.untitledlauncher.LauncherApp
import app.untitledlauncher.R
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.system.Launch
import app.untitledlauncher.system.Notifications
import app.untitledlauncher.ui.settings.rememberWeatherOn
import io.github.untitledapps.kit.welcome.Welcome
import io.github.untitledapps.kit.welcome.WelcomeCard
import io.github.untitledapps.kit.welcome.WelcomeScreen

/** Where the notification access is asked: Android has no question of its own for it. */
internal enum class NotificationAsk {
    /** Nothing tried yet, or tried again after a visit to the app's info. */
    Access,
    /** Back without it: for an app installed outside a store, Android may block it until it's allowed in the app's info. */
    Blocked,
}

/** What the card asks next, once back from the page [last] opened. */
internal fun askAfter(last: NotificationAsk, allowed: Boolean, sdk: Int): NotificationAsk =
    if (!allowed && last == NotificationAsk.Access && sdk >= 33) NotificationAsk.Blocked else NotificationAsk.Access

/**
 * First launch: what the launcher needs to show what it can, one card each, none of them required.
 * What only search uses is asked there, when it's of use.
 */
@Composable
fun Onboarding(app: LauncherApp, settings: LauncherSettings, welcome: Welcome) {
    val context = LocalContext.current
    fun calendar() = context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
    var home by remember { mutableStateOf(Launch.isDefaultHome(context)) }
    var notifications by remember { mutableStateOf(Notifications.enabled(context)) }
    var events by remember { mutableStateOf(calendar()) }
    var located by remember { mutableStateOf(app.weather.hasLocationPermission()) }
    var ask by rememberSaveable { mutableStateOf(NotificationAsk.Access) }
    // Gone to Android's settings from the notifications' card.
    var away by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        home = Launch.isDefaultHome(context)
        notifications = Notifications.enabled(context)
        events = calendar()
        located = app.weather.hasLocationPermission()
        if (away) { away = false; ask = askAfter(ask, notifications, Build.VERSION.SDK_INT) }
        onPauseOrDispose { }
    }
    var refused by rememberSaveable { mutableIntStateOf(0) }
    val askCalendar = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        events = ok
        if (!ok) refused++
    }
    val weatherOn = rememberWeatherOn(app)
    val blocked = ask == NotificationAsk.Blocked && !notifications
    WelcomeScreen(
        welcome,
        logo = R.drawable.ic_launcher_foreground,
        name = stringResource(R.string.app_name),
        tagline = stringResource(R.string.tagline),
        cards = listOf(
            WelcomeCard(Icons.Rounded.Home, stringResource(R.string.welcome_home), stringResource(R.string.welcome_home_text), home, stringResource(R.string.set_default_pick)) {
                Launch.homeSettings(context)
            },
            WelcomeCard(
                Icons.Rounded.Notifications, stringResource(R.string.welcome_notifications),
                stringResource(if (blocked) R.string.welcome_notifications_blocked else R.string.welcome_notifications_text),
                notifications, if (blocked) stringResource(R.string.welcome_app_info) else null,
            ) {
                away = true
                if (blocked) openAppDetails(context) else openNotificationAccess(context)
            },
            WelcomeCard(Icons.Rounded.CalendarMonth, stringResource(R.string.welcome_calendar), stringResource(R.string.welcome_calendar_text), events) {
                // Refused twice, Android no longer asks: its page is the only way left.
                if (refused >= 2) openAppDetails(context) else askCalendar.launch(Manifest.permission.READ_CALENDAR)
            },
            WelcomeCard(
                Icons.Rounded.WbSunny, stringResource(R.string.weather), stringResource(R.string.welcome_weather_text),
                settings.weather && (settings.weatherPlace != null || located),
            ) { weatherOn() },
        ),
        later = stringResource(R.string.welcome_later),
        // A new install has nothing new to show: "What's new" waits for the next version.
        onContinue = { app.store.updateSettings { it.copy(onboarded = true, lastSeenVersion = app.versionName) } },
    )
}

/** The switch that lets the launcher read the notifications: its own page where Android has one, else the list of apps. */
internal fun openNotificationAccess(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= 30) {
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, Notifications.component(context).flattenToString())
    } else Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    if (runCatching { context.startActivity(intent) }.isFailure) Launch.intent(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
}

private fun openAppDetails(context: Context) =
    Launch.intent(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
