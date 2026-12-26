package app.untitledlauncher.ui.search

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.untitledlauncher.R
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.data.Source
import app.untitledlauncher.search.Content
import app.untitledlauncher.ui.home.openNotificationAccess
import app.untitledlauncher.ui.settings.icon
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** What search can also look in, in the order it's offered; each with its words. */
private enum class Hint(val source: Source, @StringRes val label: Int) {
    Files(Source.Files, R.string.hint_files),
    Contacts(Source.Contacts, R.string.hint_contacts),
    Calendar(Source.Calendar, R.string.hint_calendar),
    Messages(Source.Messages, R.string.hint_messages),
    Calls(Source.Calls, R.string.hint_calls),
    Notifications(Source.Notifications, R.string.hint_notifications),
}

/**
 * The one place search could also look in, to remind of under the results: not one already
 * searched, closed before or turned off in the settings, and one a day at most.
 */
internal fun hintFor(s: LauncherSettings, today: LocalDate, zone: ZoneId = ZoneId.systemDefault(), ready: (Source) -> Boolean): Source? {
    if (s.sourceHintAt != null && Instant.ofEpochMilli(s.sourceHintAt).atZone(zone).toLocalDate() == today) return null
    return Hint.entries.map { it.source }.firstOrNull { it !in s.sourceHintsOff && !(it in s.sources && ready(it)) }
}

/** The reminder's answer, either way: the next one waits for another day. */
internal fun LauncherSettings.hintClosed(source: Source, now: Long) = copy(sourceHintsOff = sourceHintsOff + source, sourceHintAt = now)

/** Quiet, after the results: what search could also look in, the access to give, a cross to never see it again. */
@Composable
internal fun SourceHint(source: Source, onAllow: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val hint = Hint.entries.first { it.source == source }
    Surface(
        shape = RoundedCornerShape(28.dp), color = Color.Transparent, border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = modifier.fillMaxWidth().padding(top = 16.dp).testTag("source_hint"),
    ) {
        Row(Modifier.padding(start = 18.dp, end = 4.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(source.icon(), null, tint = scheme.onSurfaceVariant)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(hint.label), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
                TextButton(onAllow, Modifier.widthIn(min = 1.dp), contentPadding = PaddingValues(end = 12.dp)) { Text(stringResource(io.github.untitledapps.kit.R.string.kit_allow)) }
            }
            IconButton(onClose) { Icon(Icons.Rounded.Close, stringResource(R.string.hint_close), tint = scheme.onSurfaceVariant) }
        }
    }
}

/**
 * Asks for what a [Source] needs, then calls [onReady] with it if it was given. Notifications are
 * let in from Android's settings: known on the way back.
 */
@Composable
internal fun rememberSourceAsk(onReady: (Source) -> Unit): (Source) -> Unit {
    val context = LocalContext.current
    val ready by rememberUpdatedState(onReady)
    var asked by rememberSaveable { mutableStateOf<Source?>(null) }
    LifecycleResumeEffect(Unit) {
        if (asked == Source.Notifications) { asked = null; if (Content.ready(context, Source.Notifications)) ready(Source.Notifications) }
        onPauseOrDispose { }
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val s = asked ?: return@rememberLauncherForActivityResult
        asked = null
        if (Content.ready(context, s)) ready(s) else Toast.makeText(context, R.string.source_denied, Toast.LENGTH_LONG).show()
    }
    return { s ->
        if (Content.ready(context, s)) ready(s)
        else {
            asked = s
            if (s == Source.Notifications) openNotificationAccess(context) else ask.launch(Content.permissions(s).toTypedArray())
        }
    }
}
