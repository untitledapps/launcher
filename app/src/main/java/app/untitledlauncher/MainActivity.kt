package app.untitledlauncher

import app.untitledlauncher.ui.home.LocalMinuteClock
import app.untitledlauncher.ui.home.minuteClockSource
import app.untitledlauncher.ui.home.LocalWallpaperLook
import app.untitledlauncher.ui.home.wallpaperLookSource
import app.untitledlauncher.ui.components.today
import app.untitledlauncher.system.Launch
import app.untitledlauncher.ui.components.LocalBadgeCount
import kotlinx.coroutines.launch
import app.untitledlauncher.system.Notifications
import app.untitledlauncher.ui.components.LocalBadges
import app.untitledlauncher.ui.components.LocalToday
import android.content.Intent
import android.graphics.Color
import android.graphics.RectF
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.untitledlauncher.system.GestureNav
import app.untitledlauncher.ui.LauncherState
import io.github.untitledapps.kit.components.LocalHaptics
import io.github.untitledapps.kit.components.receiveBackProgress
import io.github.untitledapps.kit.theme.UntitledTheme
import app.untitledlauncher.ui.theme.look
import app.untitledlauncher.ui.components.LocalIcons
import app.untitledlauncher.ui.home.LauncherRoot

/** The home screen. */
class MainActivity : ComponentActivity() {
    private var state: LauncherState? = null
    private var away = false
    private var onContacts: ((Boolean) -> Unit)? = null
    private val contacts = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        onContacts.also { onContacts = null }?.invoke(ok)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        receiveBackProgress()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // See-through bars over the wallpaper, light icons (the clock is light too).
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        answerGesture(intent)
        val app = application as LauncherApp
        setContent {
            val settings by app.store.settings.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()
            val launcher = remember {
                LauncherState(app, scope).also {
                    it.start(this); state = it
                    it.askContacts = { then -> onContacts = then; contacts.launch(android.Manifest.permission.READ_CONTACTS) }
                    if (intent.getBooleanExtra(EXTRA_EDIT, false)) it.editRequest = true
                }
            }
            // The status bar shown or kept out of the way (a swipe from the top still shows it).
            androidx.compose.runtime.LaunchedEffect(settings.statusBar) {
                val bars = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                bars.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (settings.statusBar) bars.show(androidx.core.view.WindowInsetsCompat.Type.statusBars())
                else bars.hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
            }
            UntitledTheme(settings.look(), haptics = settings.haptics) {
                // The day, from the minute clock: a calendar's icon of the day follows it.
                // Read through a derived state: the screen redraws once a day for it, not every minute.
                val minute = minuteClockSource()
                val wallpaper = wallpaperLookSource()
                val day by remember { androidx.compose.runtime.derivedStateOf { today(minute.value) } }
                val notes by Notifications.active.collectAsStateWithLifecycle()
                val badges = remember(notes, settings.badges) { if (settings.badges) notes.filter { !it.ongoing }.groupingBy { it.profileKey }.eachCount() else emptyMap() }
                CompositionLocalProvider(
                    LocalIcons provides app.icons, LocalHaptics provides settings.haptics,
                    LocalMinuteClock provides minute, LocalWallpaperLook provides wallpaper,
                    LocalToday provides day, LocalBadges provides badges, LocalBadgeCount provides settings.badgeCount,
                ) {
                    LauncherRoot(launcher, settings)
                }
            }
        }
    }

    /**
     * Whether this is the phone's home app. Only then does the launcher tidy itself when left or
     * come back to. Opened as an app, it must not change while away: Android shows the still it
     * kept of the screen (taken as the swipe away begins) and cross-fades it into the real one
     * on return; if they differ (a drawer closed meanwhile), both show at once, one over the other.
     */
    private val isHome get() = Launch.isDefaultHome(this)

    companion object {
        /** Opens home straight into edit mode (from settings). */
        const val EXTRA_EDIT = "edit"
    }

    /** Home pressed while already home: close what is open. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        answerGesture(intent)
        val edit = intent.getBooleanExtra(EXTRA_EDIT, false)
        if (isHome) state?.post { if (!edit) editEnd = true; if (!touring) closeAll() }
        if (edit) state?.post { editRequest = true }
    }

    /** An app swiped home shrinks into the middle of the screen, where the home gathers it. */
    private fun answerGesture(intent: Intent) {
        val metrics = resources.displayMetrics
        val half = 26 * metrics.density
        val cx = metrics.widthPixels / 2f
        val cy = metrics.heightPixels * 0.45f
        GestureNav.answer(intent, RectF(cx - half, cy - half, cx + half, cy + half))
    }

    /** Coming back from an app: the home settles in, as if the app had just landed. */
    override fun onStart() {
        super.onStart()
        // The widgets' host only listens when home has widgets: none, it isn't even made.
        (application as LauncherApp).let { a -> if (a.store.home.value.any { it.kind == app.untitledlauncher.data.BlockKind.Widget }) a.widgets.start() }
        (application as LauncherApp).weather.refresh()
        // Shortcuts are shared only with the default home app, which the user may have just made us.
        (application as LauncherApp).apps.shortcutsMaybeAllowed()
        (application as LauncherApp).let { a ->
            // Rates only serve the quick answers: off, nothing goes out.
            val s = a.store.settings.value
            if (s.quickAnswers && s.currencies) a.scope.launch(kotlinx.coroutines.Dispatchers.IO) { app.untitledlauncher.search.Money.refresh(a) }
        }
        if (away && isHome) state?.post { welcome() }
        away = false
    }

    /** The host outlives this screen: it lets go of the widgets' views, and this screen with them. */
    override fun onDestroy() {
        (application as LauncherApp).let { a -> if (a.widgetsInUse) a.widgets.clearViews() }
        super.onDestroy()
    }

    /** Back from an app opened from search: the home screen is clean again. */
    override fun onStop() {
        super.onStop()
        (application as LauncherApp).let { a -> if (a.widgetsInUse) a.widgets.stop() }
        away = true
        // The tour has its own screens open: it finds them as it left them.
        if (isHome) state?.post { if (!touring) closeAll(animate = false) }
    }
}
