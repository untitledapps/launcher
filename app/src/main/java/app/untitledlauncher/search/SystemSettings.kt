package app.untitledlauncher.search

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import app.untitledlauncher.R

/**
 * A page of the phone's settings search can open directly. [keywords]: a comma list in
 * strings.xml, so each language gets its own words ("wifi, wlan, internet…").
 */
@Immutable
data class SettingPage(
    @StringRes val label: Int,
    @StringRes val keywords: Int,
    val action: String,
    val minSdk: Int = 26,
)

object SystemSettings {
    val pages = listOf(
        SettingPage(R.string.set_wifi, R.string.kw_wifi, Settings.ACTION_WIFI_SETTINGS),
        SettingPage(R.string.set_bluetooth, R.string.kw_bluetooth, Settings.ACTION_BLUETOOTH_SETTINGS),
        SettingPage(R.string.set_network, R.string.kw_network, Settings.ACTION_WIRELESS_SETTINGS),
        SettingPage(R.string.set_airplane, R.string.kw_airplane, Settings.ACTION_AIRPLANE_MODE_SETTINGS),
        SettingPage(R.string.set_data_usage, R.string.kw_data_usage, Settings.ACTION_DATA_USAGE_SETTINGS, 28),
        SettingPage(R.string.set_nfc, R.string.kw_nfc, Settings.ACTION_NFC_SETTINGS),
        SettingPage(R.string.set_vpn, R.string.kw_vpn, Settings.ACTION_VPN_SETTINGS),
        SettingPage(R.string.set_cast, R.string.kw_cast, Settings.ACTION_CAST_SETTINGS),
        SettingPage(R.string.set_display, R.string.kw_display, Settings.ACTION_DISPLAY_SETTINGS),
        SettingPage(R.string.set_night_light, R.string.kw_night_light, Settings.ACTION_NIGHT_DISPLAY_SETTINGS),
        SettingPage(R.string.set_wallpaper, R.string.kw_wallpaper, Intent.ACTION_SET_WALLPAPER),
        SettingPage(R.string.set_sound, R.string.kw_sound, Settings.ACTION_SOUND_SETTINGS),
        SettingPage(R.string.set_battery, R.string.kw_battery, Intent.ACTION_POWER_USAGE_SUMMARY),
        SettingPage(R.string.set_battery_saver, R.string.kw_battery_saver, Settings.ACTION_BATTERY_SAVER_SETTINGS),
        SettingPage(R.string.set_storage, R.string.kw_storage, Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
        SettingPage(R.string.set_apps, R.string.kw_apps, Settings.ACTION_APPLICATION_SETTINGS),
        SettingPage(R.string.set_default_apps, R.string.kw_default_apps, Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
        SettingPage(R.string.set_location, R.string.kw_location, Settings.ACTION_LOCATION_SOURCE_SETTINGS),
        SettingPage(R.string.set_security, R.string.kw_security, Settings.ACTION_SECURITY_SETTINGS),
        SettingPage(R.string.set_privacy, R.string.kw_privacy, Settings.ACTION_PRIVACY_SETTINGS),
        SettingPage(R.string.set_accounts, R.string.kw_accounts, Settings.ACTION_SYNC_SETTINGS),
        SettingPage(R.string.set_accessibility, R.string.kw_accessibility, Settings.ACTION_ACCESSIBILITY_SETTINGS),
        SettingPage(R.string.set_language, R.string.kw_language, Settings.ACTION_LOCALE_SETTINGS),
        SettingPage(R.string.set_date, R.string.kw_date, Settings.ACTION_DATE_SETTINGS),
        SettingPage(R.string.set_developer, R.string.kw_developer, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
        SettingPage(R.string.set_about, R.string.kw_about, Settings.ACTION_DEVICE_INFO_SETTINGS),
        SettingPage(R.string.set_all, R.string.kw_all, Settings.ACTION_SETTINGS),
    )

    /** The pages this phone can open, checked once (some skins drop a few). */
    fun available(context: Context): List<SettingPage> {
        val pm = context.packageManager
        return pages.filter { p ->
            Build.VERSION.SDK_INT >= p.minSdk &&
                pm.resolveActivity(Intent(p.action), PackageManager.MATCH_DEFAULT_ONLY) != null
        }
    }
}
