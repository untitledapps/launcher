package app.untitledlauncher.ui.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.untitledlauncher.LauncherApp
import app.untitledlauncher.R
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.data.Visibility
import app.untitledlauncher.ui.components.AppIcon
import app.untitledlauncher.ui.components.RowIconSize
import app.untitledlauncher.ui.components.rememberIconLook
import io.github.untitledapps.kit.components.SectionHeader
import io.github.untitledapps.kit.components.rememberHaptics
import io.github.untitledapps.kit.settings.DisabledWhen
import io.github.untitledapps.kit.settings.SettingsPage
import io.github.untitledapps.kit.settings.SwitchRow

/**
 * The installed apps search can hand its words to, each to turn off: one that opens and ignores
 * them can't be told from here. A hidden app isn't listed: search doesn't offer it.
 */
@Composable
internal fun SearchAppsPage(app: LauncherApp, settings: LauncherSettings, set: ((LauncherSettings) -> LauncherSettings) -> Unit, onBack: () -> Unit) {
    val all by app.apps.apps.collectAsStateWithLifecycle()
    val prefs by app.store.prefs.collectAsStateWithLifecycle()
    val look = rememberIconLook(settings, RowIconSize)
    val haptic = rememberHaptics()
    val on = settings.searchInApps
    // One row an app, whatever its icons in the drawer.
    val apps = all.filter { it.searchable && prefs[it.key]?.visibility != Visibility.Hidden }.distinctBy { it.packageName }
    SettingsPage(stringResource(R.string.search_in_apps), onBack) {
        item(key = "help") { InfoBox(PageIcons.SearchApps, stringResource(R.string.search_in_apps_help), Modifier.padding(top = 8.dp, bottom = 16.dp)) }
        item(key = "on") { CardRow(0, 1) { SwitchRow(stringResource(R.string.search_in_apps), checked = on) { v -> set { it.copy(searchInApps = v) } } } }
        item(key = "h") { SectionHeader(stringResource(R.string.search_in_apps_list)) }
        if (apps.isEmpty()) item(key = "none") {
            Text(stringResource(R.string.search_in_apps_none), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp))
        }
        itemsIndexed(apps, key = { _, a -> a.packageName }) { i, a ->
            CardRow(i, apps.size) {
                DisabledWhen(!on) {
                    val used = a.packageName !in settings.searchInAppsOff
                    Row(
                        Modifier.fillMaxWidth().testTag("search_in_${a.packageName}").toggleable(used, enabled = on, role = Role.Switch) { v ->
                            haptic(if (v) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                            set { it.copy(searchInAppsOff = if (v) it.searchInAppsOff - a.packageName else it.searchInAppsOff + a.packageName) }
                        }.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(a, look, RowIconSize)
                        Spacer(Modifier.width(14.dp))
                        Text(prefs[a.key]?.name ?: a.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        Switch(used, onCheckedChange = null, enabled = on)
                    }
                }
            }
        }
    }
}
