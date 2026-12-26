package app.untitledlauncher.search

import kotlinx.coroutines.ensureActive
import android.content.pm.ShortcutInfo
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** One launchable activity of an installed app. */
@Immutable
data class AppEntry(
    /** Stable id, used for the saved names, visibility and history: "package/.Activity", "@work" after it for the work profile's. */
    val key: String,
    val component: ComponentName,
    val user: UserHandle,
    /** The app's own name. */
    val label: String,
    val installedAt: Long,
    /** Takes a query from another app (see [AppSearches]). */
    val searchable: Boolean = false,
    /** From the work profile: it may be there twice, once in each. */
    val work: Boolean = false,
    /** Its profile is paused: it can't open until that's turned back on. */
    val paused: Boolean = false,
) {
    val packageName: String get() = component.packageName
    /** Its package, apart from the same one in the other profile. */
    val profileKey: String get() = profileKey(packageName, work)
}

/**
 * The installed apps, kept up to date with the system's callbacks (install, update, removal),
 * so search never waits for the package manager. The main profile's, then the work profile's.
 */
class AppIndex(private val context: Context, private val scope: CoroutineScope) {
    private val self = context.packageName
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val _apps = MutableStateFlow<List<AppEntry>>(emptyList())
    val apps: StateFlow<List<AppEntry>> = _apps
    private var loading: Job? = null

    private val _work = MutableStateFlow<WorkProfile?>(null)
    /** The work profile, paused or not; null: the phone has none. */
    val work: StateFlow<WorkProfile?> = _work

    /** The work profile made, removed, paused or turned back on. */
    private val profiles = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) = reload()
    }

    private val _shortcuts = MutableStateFlow<List<ShortcutInfo>>(emptyList())
    /**
     * The apps' own shortcuts ("New message", "Incognito tab", a pinned contact). Android shares
     * them only with the phone's default home app: empty until the launcher is that.
     */
    val shortcuts: StateFlow<List<ShortcutInfo>> = _shortcuts
    private var loadingShortcuts: Job? = null

    /** An app installed, updated or removed: its old icon mustn't stay (set by the app, to the icon cache). */
    var onUpdated: (String) -> Unit = {}

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) { onUpdated(packageName); reload() }
        override fun onPackageAdded(packageName: String, user: UserHandle) { onUpdated(packageName); reload() }
        override fun onPackageChanged(packageName: String, user: UserHandle) { onUpdated(packageName); reload() }
        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) { packageNames.forEach(onUpdated); reload() }
        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) { packageNames.forEach(onUpdated); reload() }
        // An app often changes several at once: read them all once it's done.
        override fun onShortcutsChanged(packageName: String, shortcuts: MutableList<ShortcutInfo>, user: UserHandle) = reloadShortcuts(wait = 500L)
    }

    init {
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        // Only the system can send these.
        ContextCompat.registerReceiver(context, profiles, IntentFilter().apply {
            addAction(Intent.ACTION_MANAGED_PROFILE_ADDED)
            addAction(Intent.ACTION_MANAGED_PROFILE_REMOVED)
            addAction(Intent.ACTION_MANAGED_PROFILE_AVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNAVAILABLE)
            addAction(Intent.ACTION_MANAGED_PROFILE_UNLOCKED)
            // Locked again on its own, without being paused: its shortcuts can't be read any more.
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) addAction(Intent.ACTION_PROFILE_INACCESSIBLE)
        }, ContextCompat.RECEIVER_EXPORTED)
        reload()
    }

    fun reload() {
        loading?.cancel()
        loading = scope.launch(Dispatchers.Default) {
            val me = Process.myUserHandle()
            // The launcher itself is left out: there's no point opening it from itself.
            // The system may fail to answer: what was known stays.
            val found = (runCatching { launcherApps.getActivityList(null, me) }.getOrNull() ?: return@launch).filter { it.componentName.packageName != self }
            val searchers = AppSearches.among(context, found.mapTo(HashSet()) { it.componentName.packageName })
            val work = WorkProfile.of(context)
            // Other apps can't be asked to search across profiles: a work app only opens.
            val atWork = work?.let { w -> runCatching { launcherApps.getActivityList(null, w.user) }.getOrNull() }.orEmpty().filter { it.componentName.packageName != self }
            val list = (found.map { it.toEntry(me, it.componentName.packageName in searchers) } + atWork.map { it.toEntry(work!!.user, false, work) })
                .sortedBy { it.label.lowercase() }
            // Another change came meanwhile: its own reading is the right one.
            ensureActive()
            _apps.value = list
            _work.value = work
        }
        reloadShortcuts()
    }

    /** Whether the shortcuts could be read last time (only the default home app may). */
    @Volatile private var shortcutsAllowed: Boolean? = null

    /**
     * Home is back: the shortcuts are read again only if the launcher has just become the default
     * home app (or stopped being it). Otherwise the system's callbacks keep them up to date.
     */
    fun shortcutsMaybeAllowed() {
        val now = runCatching { launcherApps.hasShortcutHostPermission() }.getOrDefault(false)
        if (now != shortcutsAllowed) reloadShortcuts()
    }

    fun reloadShortcuts(wait: Long = 0L) {
        loadingShortcuts?.cancel()
        loadingShortcuts = scope.launch(Dispatchers.Default) {
            if (wait > 0) kotlinx.coroutines.delay(wait)
            val next = runCatching {
                val allowed = launcherApps.hasShortcutHostPermission()
                shortcutsAllowed = allowed
                if (!allowed) return@runCatching emptyList()
                val q = LauncherApps.ShortcutQuery().setQueryFlags(
                    LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
                )
                // The work profile's too (none while it's paused).
                listOfNotNull(Process.myUserHandle(), WorkProfile.of(context)?.takeIf { !it.paused }?.user)
                    .flatMap { u -> runCatching { launcherApps.getShortcuts(q, u) }.getOrNull().orEmpty() }.filter { it.isEnabled }
                    .sortedWith(compareBy({ it.atWork }, { it.`package` }, { it.rank }))
            }.getOrDefault(emptyList())
            ensureActive()
            // The same shortcuts read again (ShortcutInfo has no equals of its own): search
            // isn't rebuilt for nothing.
            if (shortcutsSignature(next) != shortcutsSignature(_shortcuts.value)) _shortcuts.value = next
        }
    }

    fun shortcutsOf(app: AppEntry): List<ShortcutInfo> =
        _shortcuts.value.filter { it.`package` == app.packageName && it.atWork == app.work && !it.isPinned }.take(5)

    fun startShortcut(info: ShortcutInfo, bounds: android.graphics.Rect?): Boolean =
        runCatching { launcherApps.startShortcut(info, bounds, null); true }.getOrDefault(false)

    fun shortcutIcon(info: ShortcutInfo, density: Int): android.graphics.drawable.Drawable? =
        runCatching { launcherApps.getShortcutIconDrawable(info, density) }.getOrNull()

    fun info(app: AppEntry): LauncherActivityInfo? =
        runCatching { launcherApps.resolveActivity(android.content.Intent(android.content.Intent.ACTION_MAIN).setComponent(app.component), app.user) }.getOrNull()

    private fun LauncherActivityInfo.toEntry(user: UserHandle, searchable: Boolean, work: WorkProfile? = null) = AppEntry(
        key = profileKey(componentName.flattenToShortString(), work != null),
        component = componentName,
        user = user,
        label = label?.toString()?.trim().orEmpty().ifEmpty { componentName.packageName },
        installedAt = firstInstallTime,
        searchable = searchable,
        work = work != null,
        paused = work?.paused == true,
    )
}

/** One of a work app's shortcuts. */
val ShortcutInfo.atWork: Boolean get() = userHandle != Process.myUserHandle()

/** The app of this package in the main profile, not its work copy. */
fun List<AppEntry>.ofPackage(pkg: String?): AppEntry? = firstOrNull { !it.work && it.packageName == pkg }

/** What search reads of the shortcuts, to tell a list really changed from the same one read again. */
internal fun shortcutsSignature(list: List<ShortcutInfo>): List<Any?> =
    list.map { listOf(it.atWork, it.`package`, it.id, it.shortLabel?.toString(), it.longLabel?.toString(), it.rank, it.isPinned, it.isEnabled) }
