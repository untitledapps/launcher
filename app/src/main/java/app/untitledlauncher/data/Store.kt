package app.untitledlauncher.data

import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import kotlinx.serialization.Serializable
import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.KSerializer
import app.untitledlauncher.weather.Forecast
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** A file cut short (a dead battery, a full disk) starts over from the defaults: home must open, whatever happens. */
private val Context.store by preferencesDataStore("launcher", corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() })

val AppJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }

private val SETTINGS = stringPreferencesKey("settings")
private val PREFS = stringPreferencesKey("apps")
private val USAGE = stringPreferencesKey("usage")
private val WIDGETS = stringPreferencesKey("widgets")
private val WEATHER = stringPreferencesKey("weather")
private val widgetsSerializer = ListSerializer(HomeWidget.serializer())
private val HOME = stringPreferencesKey("home")
private val homeSerializer = ListSerializer(HomeBlock.serializer())

private val prefsSerializer = MapSerializer(String.serializer(), AppPrefs.serializer())

/**
 * "Export everything": settings, what was changed per app, the history, and home's layout.
 * Widgets stay out: they belong to this phone. [home] is null in backups made before it was kept.
 */
@Serializable
data class Backup(
    /** Whose backup it is. Empty when the file doesn't say (Notes' exports once didn't): not ours. */
    val app: String = "",
    val version: Int = 1,
    val settings: LauncherSettings,
    val apps: Map<String, AppPrefs> = emptyMap(),
    val usage: Usage = Usage(),
    val home: List<HomeBlock>? = null,
)

const val BACKUP_APP = "untitled-launcher"

/**
 * Everything the launcher keeps, as JSON in one DataStore file: settings, what was changed per app,
 * and the usage history. Read once, synchronously, at startup (a few KB): the first frame already
 * has the right settings, so the home screen never flashes its defaults.
 */
class Store(private val context: Context, private val scope: CoroutineScope) {
    /** One write at a time, in order: the last state always lands last. */
    private val writer = Dispatchers.IO.limitedParallelism(1)

    private val initial: Preferences = runBlocking { context.store.data.first() }

    private fun <T> read(key: Preferences.Key<String>, serializer: KSerializer<T>, default: T): T =
        initial[key]?.let { runCatching { AppJson.decodeFromString(serializer, it) }.getOrNull() } ?: default

    private val _settings = MutableStateFlow(read(SETTINGS, LauncherSettings.serializer(), LauncherSettings()))
    val settings: StateFlow<LauncherSettings> = _settings

    // What home doesn't show at once is decoded when first asked for (search, the weather),
    // not while the launcher starts.
    private val _prefs by lazy { MutableStateFlow(read(PREFS, prefsSerializer, emptyMap())) }
    /** Per app (see [AppEntry.key]). */
    val prefs: StateFlow<Map<String, AppPrefs>> get() = _prefs

    private val _usage by lazy { MutableStateFlow(read(USAGE, Usage.serializer(), Usage())) }
    val usage: StateFlow<Usage> get() = _usage

    private val _widgets = MutableStateFlow(read(WIDGETS, widgetsSerializer, emptyList()))
    /** Top to bottom, under the clock. */
    val widgets: StateFlow<List<HomeWidget>> = _widgets

    private val _home = MutableStateFlow(
        read(HOME, homeSerializer.nullable, null)?.takeIf { it.isNotEmpty() }?.let(HomeBlock::arranged) ?: HomeBlock.defaults(_settings.value, _widgets.value),
    )
    /** The home screen, top to bottom (it replaced [widgets], kept to read older installs). */
    val home: StateFlow<List<HomeBlock>> = _home

    fun updateHome(change: (List<HomeBlock>) -> List<HomeBlock>) {
        save(HOME, homeSerializer, _home.updateAndGet { HomeBlock.arranged(change(it)) })
    }

    /** Saves home's blocks, and the settings that follow from them (the search bar's place...). */
    fun saveHome(list: List<HomeBlock>) {
        updateHome { list }
        if (HomeBlock.settingsOf(list, settings.value) != settings.value) updateSettings { HomeBlock.settingsOf(list, it) }
    }

    private val _weather by lazy { MutableStateFlow(read(WEATHER, Forecast.serializer().nullable, null)) }
    /** The last forecast fetched, kept so home shows it at once. */
    val weather: StateFlow<Forecast?> get() = _weather

    fun setWeather(f: Forecast?) {
        _weather.value = f
        save(WEATHER, Forecast.serializer().nullable, f)
    }

    fun updateSettings(change: (LauncherSettings) -> LauncherSettings) {
        val s = _settings.updateAndGet(change)
        save(SETTINGS, LauncherSettings.serializer(), s)
    }

    fun updatePrefs(key: String, change: (AppPrefs) -> AppPrefs) {
        val all = _prefs.updateAndGet { map ->
            val p = change(map[key] ?: AppPrefs())
            if (p == AppPrefs()) map - key else map + (key to p)
        }
        save(PREFS, prefsSerializer, all)
    }

    /** Remembers a launch, and which result was picked for [query] (null outside search). */
    fun recordLaunch(key: String, query: String?) {
        val days = _settings.value.historyDays
        val u = _usage.updateAndGet { it.withLaunch(key, query, System.currentTimeMillis(), days) }
        save(USAGE, Usage.serializer(), u)
    }

    fun exportJson(): String =
        AppJson.encodeToString(Backup.serializer(), Backup(app = BACKUP_APP, settings = _settings.value.copy(backupFolder = null, lastBackupAt = null), apps = _prefs.value, usage = _usage.value, home = _home.value.filterNot { it.kind == BlockKind.Widget }))

    /** Reads a backup; null if the text isn't one of ours. */
    fun readBackup(json: String): Backup? =
        runCatching { AppJson.decodeFromString(Backup.serializer(), json) }.getOrNull()?.takeIf { it.app == BACKUP_APP }

    /** Replaces settings, app changes, history and home's layout with the backup's; this phone's widgets and backup folder stay. */
    fun restore(b: Backup) {
        val s = b.settings.copy(backupFolder = settings.value.backupFolder, lastBackupAt = settings.value.lastBackupAt)
        _settings.value = s
        _prefs.value = b.apps
        _usage.value = b.usage
        save(SETTINGS, LauncherSettings.serializer(), s)
        save(PREFS, prefsSerializer, b.apps)
        save(USAGE, Usage.serializer(), b.usage)
        // Straight in, not through saveHome: the backup's settings already say what its home shows.
        b.home?.let { saved -> updateHome { now -> HomeBlock.withWidgets(saved, now) } }
    }

    /** Forgets what was learned about [key] alone. */
    fun forget(key: String) {
        val u = _usage.updateAndGet { it.forget(key) }
        save(USAGE, Usage.serializer(), u)
    }

    fun clearHistory() {
        _usage.value = Usage()
        save(USAGE, Usage.serializer(), Usage())
    }

    /** The last write asked for: the writes go one after the other, so it's the last to land. */
    @Volatile private var lastWrite: kotlinx.coroutines.Job? = null

    private fun <T> save(key: Preferences.Key<String>, serializer: KSerializer<T>, value: T) {
        lastWrite = scope.launch(writer) {
            // The disk full: kept in memory only, the next write tries again.
            try { context.store.edit { it[key] = AppJson.encodeToString(serializer, value) } } catch (e: java.io.IOException) { android.util.Log.w("Store", "not saved", e) }
        }
    }

    /** Until every write asked for so far is on disk: in the background, the process may go right after. */
    suspend fun written() { lastWrite?.join() }

    /** Waits for every write asked for so far to be on disk (tests putting things back before they end). */
    @androidx.annotation.VisibleForTesting
    fun flush() = kotlinx.coroutines.runBlocking { lastWrite?.join() }
}
