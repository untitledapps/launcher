package app.untitledlauncher.ui.settings

import app.untitledlauncher.search.WORK
import app.untitledlauncher.search.hiddenPackages
import app.untitledlauncher.search.profileKeyOf
import app.untitledlauncher.system.AppLock
import androidx.compose.runtime.saveable.rememberSaveable
import io.github.untitledapps.kit.settings.SettingsPage

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Shortcut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.untitledlauncher.LauncherApp
import app.untitledlauncher.R
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.data.Usage
import app.untitledlauncher.ui.components.AppIcon
import app.untitledlauncher.ui.components.RowIconSize
import app.untitledlauncher.ui.components.rememberIconLook

/**
 * What the launcher has learned, laid open: each app it ranks, how often and when it's opened,
 * the letters it's picked after; each can be forgotten, or all of it at once.
 */
@Composable
internal fun MemoryPage(app: LauncherApp, settings: LauncherSettings, onBack: () -> Unit) {
    val usage by app.store.usage.collectAsStateWithLifecycle()
    val apps by app.apps.apps.collectAsStateWithLifecycle()
    val prefs by app.store.prefs.collectAsStateWithLifecycle()
    val look = rememberIconLook(settings, RowIconSize)
    val now = remember(usage) { System.currentTimeMillis() }
    // Most used first, as search ranks them now.
    // Behind the lock, the hidden apps aren't named here either, unless it was just opened.
    val locked = if (settings.lockHidden && !AppLock.open) hiddenPackages(prefs) else emptySet()
    val keys = remember(usage, locked) { usage.launches.keys.filter { profileKeyOf(it) !in locked }.sortedByDescending { usage.weight(it, now) } }
    var confirm by rememberSaveable { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme

    SettingsPage(stringResource(R.string.memory_title), onBack) {
        item(key = "help") {
            InfoBox(PageIcons.Memory, stringResource(R.string.memory_help), Modifier.padding(top = 8.dp, bottom = 16.dp))
        }
        if (keys.isEmpty()) item(key = "empty") {
            Text(stringResource(R.string.memory_empty), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 4.dp, vertical = 24.dp))
        }
        itemsIndexed(keys, key = { _, k -> k }) { at, key -> CardRow(at, keys.size) {
            // An app, or one of its shortcuts ("sc:package/id"), shown with the app.
            val shortcut = key.startsWith("sc:")
            val pkg = if (shortcut) profileKeyOf(key) else null
            val entry = apps.firstOrNull { if (pkg != null) it.profileKey == pkg else it.key == key }
            val name = entry?.let { prefs[it.key]?.name ?: it.label } ?: profileKeyOf(key).removeSuffix(WORK)
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (entry != null) AppIcon(entry, look, RowIconSize)
                else Icon(Icons.Rounded.Shortcut, null, Modifier.size(RowIconSize).padding(8.dp), tint = scheme.onSurfaceVariant)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(if (shortcut) "$name · ${stringResource(R.string.memory_shortcut)}" else name, style = MaterialTheme.typography.bodyLarge)
                    MemoryLines(usage, key, now)
                    // How high it ranks right now.
                    LinearProgressIndicator(
                        progress = { usage.weight(key, now) },
                        modifier = Modifier.padding(top = 6.dp).fillMaxWidth().height(4.dp).clip(MaterialTheme.shapes.small),
                        drawStopIndicator = {},
                    )
                }
                IconButton(onClick = { app.store.forget(key) }) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.memory_forget), tint = scheme.onSurfaceVariant)
                }
            }
        } }
        item(key = "reset") {
            Button(
                onClick = { confirm = true },
                enabled = keys.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = scheme.errorContainer, contentColor = scheme.onErrorContainer),
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
            ) { Text(stringResource(R.string.memory_reset)) }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.memory_reset)) },
        text = { Text(stringResource(R.string.memory_reset_confirm)) },
        confirmButton = { TextButton(onClick = { app.store.clearHistory(); confirm = false }) { Text(stringResource(R.string.memory_reset_ok)) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(android.R.string.cancel)) } },
    )
}

/** "12 openings · last 2 hours ago", "Mostly around 8 AM", "Picked after « ma », « map »". */
@Composable
private fun MemoryLines(usage: Usage, key: String, now: Long) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val times = usage.launches[key].orEmpty()
    val last = times.maxOrNull()
    val style = MaterialTheme.typography.bodySmall
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    val justNow = stringResource(R.string.memory_just_now)
    val ago = last?.let {
        if (now - it < DateUtils.MINUTE_IN_MILLIS) justNow
        else DateUtils.getRelativeTimeSpanString(it, now, DateUtils.MINUTE_IN_MILLIS).toString().replaceFirstChar { c -> c.lowercase() }
    }
    Text(
        pluralStringResource(R.plurals.memory_opens, times.size, times.size) + (ago?.let { " · " + stringResource(R.string.memory_last, it) } ?: ""),
        style = style, color = color,
    )
    usage.usualHour(key)?.let { h ->
        val at = remember(h) {
            val c = java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, h); set(java.util.Calendar.MINUTE, 0) }
            android.text.format.DateFormat.getTimeFormat(context).format(c.time)
        }
        Text(stringResource(R.string.memory_hour, at), style = style, color = color)
    }
    val typed = usage.typedFor(key)
    val quoted = stringResource(R.string.quoted)
    if (typed.isNotEmpty()) Text(stringResource(R.string.memory_typed, typed.joinToString(", ") { q -> quoted.format(q) }), style = style, color = color)
}
