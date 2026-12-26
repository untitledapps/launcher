package app.untitledlauncher

import android.app.Application
import app.untitledlauncher.data.Store
import app.untitledlauncher.search.AppIndex
import app.untitledlauncher.search.SettingPage
import app.untitledlauncher.search.SystemSettings
import app.untitledlauncher.system.IconCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Lives as long as the launcher process: the saved data, the app list and the icons stay in
 * memory, so coming back home or opening search never reloads anything.
 */
class LauncherApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    lateinit var store: Store
        private set
    lateinit var apps: AppIndex
        private set
    lateinit var icons: IconCache
        private set
    /** Created on first use: most launches never touch widgets before the home screen shows. */
    private val widgetsMade = lazy { app.untitledlauncher.system.Widgets(this) }
    val widgets by widgetsMade
    /** Whether the widgets' host was ever made (then it has something to stop or let go of). */
    val widgetsInUse: Boolean get() = widgetsMade.isInitialized()
    /** Untitled Notes' sections and stores, listened to. */
    val notes by lazy { app.untitledlauncher.system.NotesWatch(this) }
    val weather by lazy { app.untitledlauncher.weather.WeatherRepo(this, store, scope) }

    private val _settingPages = MutableStateFlow<List<SettingPage>>(emptyList())
    /** The phone settings pages search can open. */
    val settingPages: StateFlow<List<SettingPage>> = _settingPages

    val versionName: String by lazy {
        runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull().orEmpty()
    }

    override fun onCreate() {
        super.onCreate()
        store = Store(this, scope)
        apps = AppIndex(this, scope)
        icons = IconCache(this)
        apps.onUpdated = { icons.forget(it); notes.packageChanged(it) }
        io.github.untitledapps.kit.sound.Sounds.init(this)
        // Off the main thread: nothing of it is needed to show home.
        store.settings.value.backupFolder?.let { scope.launch(Dispatchers.IO) { app.untitledlauncher.system.AutoBackup.resume(this@LauncherApp, true) } }
        scope.launch(Dispatchers.Default) { _settingPages.value = SystemSettings.available(this@LauncherApp) }
    }

    /** Memory short: the icons kept in memory go (half of them, or all), drawn again from disk. */
    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (!::icons.isInitialized) return
        when {
            level >= android.content.ComponentCallbacks2.TRIM_MEMORY_COMPLETE -> icons.trimMemory(all = true)
            level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> icons.trimMemory(all = false)
        }
    }
}
