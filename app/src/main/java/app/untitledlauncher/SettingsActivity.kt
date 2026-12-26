package app.untitledlauncher

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.untitledapps.kit.components.LocalHaptics
import io.github.untitledapps.kit.components.receiveBackProgress
import io.github.untitledapps.kit.theme.UntitledTheme
import app.untitledlauncher.ui.theme.look
import app.untitledlauncher.ui.components.LocalIcons
import app.untitledlauncher.ui.settings.SettingsRoot

/** The launcher's settings, opened from the home screen's menu (long press) or from search. */
class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val app = application as LauncherApp
        val start = intent.getStringExtra(EXTRA_PAGE)
        setContent {
            val settings by app.store.settings.collectAsStateWithLifecycle()
            UntitledTheme(settings.look(), haptics = settings.haptics) {
                CompositionLocalProvider(LocalIcons provides app.icons, LocalHaptics provides settings.haptics) {
                    SettingsRoot(app, settings, start, onClose = ::finish)
                }
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        receiveBackProgress()
    }

    /** Leaving settings locks hidden apps again (made anew for another size or language, it isn't left). */
    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) app.untitledlauncher.system.AppLock.relock()
    }

    companion object {
        const val EXTRA_PAGE = "page"
        const val PAGE_APPS = "apps"

        /**
         * Settings in a task of their own (the manifest gives them no affinity): they show in
         * recent apps, to come back to without the long-press menu. Opened again from home, they
         * start afresh at [page].
         */
        fun intent(context: Context, page: String?): Intent =
            Intent(context, SettingsActivity::class.java).putExtra(EXTRA_PAGE, page)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}
