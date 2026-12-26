package app.untitledlauncher.ui.search

import androidx.compose.ui.unit.sp
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.foundation.shape.RoundedCornerShape
import app.untitledlauncher.ui.components.ShortcutIcon
import app.untitledlauncher.system.Notifications
import app.untitledlauncher.search.Text
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import android.widget.Toast
import io.github.untitledapps.kit.components.SheetCard
import io.github.untitledapps.kit.components.SheetGap
import io.github.untitledapps.kit.components.SheetIcon
import io.github.untitledapps.kit.components.SheetRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.untitledlauncher.R
import app.untitledlauncher.data.Visibility
import app.untitledlauncher.search.AppEntry
import app.untitledlauncher.system.Launch
import app.untitledlauncher.ui.LauncherState
import app.untitledlauncher.ui.components.AppIcon
import app.untitledlauncher.ui.components.rememberIconLook

/**
 * What can be changed about one app: its name (search finds both names), extra words for search,
 * where it shows, plus the system's app info and uninstall. Saved as typed.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppSheet(opened: AppEntry, state: LauncherState, query: String = "", onDismiss: () -> Unit) {
    val context = LocalContext.current
    val res = LocalResources.current
    val store = state.store
    // As it is now: paused, or gone (uninstalled, the work profile removed) while the sheet is open.
    val installed by state.app.apps.apps.collectAsStateWithLifecycle()
    val now = installed.firstOrNull { it.key == opened.key }
    val app = now ?: opened
    var seen by remember(opened.key) { mutableStateOf(false) }
    // Gone: nothing is saved about it.
    LaunchedEffect(now == null) { if (now != null) seen = true else if (seen) onDismiss() }
    val allPrefs by store.prefs.collectAsStateWithLifecycle()
    val prefs = allPrefs[app.key]
    var name by rememberSaveable(app.key) { mutableStateOf(prefs?.name.orEmpty()) }
    var keywords by rememberSaveable(app.key) { mutableStateOf(prefs?.keywords.orEmpty().joinToString(", ")) }
    var visibility by rememberSaveable(app.key) { mutableStateOf(prefs?.visibility ?: Visibility.Shown) }
    val settings by store.settings.collectAsStateWithLifecycle()

    val pinned = prefs?.pinnedFor.orEmpty()
    val q = remember(query) { Text.normalize(query) }
    val all by state.app.apps.shortcuts.collectAsStateWithLifecycle()
    val shortcuts = remember(app, all) { state.app.apps.shortcutsOf(app) }
    val allNotes by Notifications.active.collectAsStateWithLifecycle()
    val notes = allNotes.filter { it.profileKey == app.profileKey && !it.ongoing }.take(3)
    val shownName = name.ifBlank { app.label }

    fun save() = store.updatePrefs(app.key) {
        it.copy(
            name = name.trim().takeIf { n -> n.isNotEmpty() && n != app.label },
            keywords = keywords.split(',').map(String::trim).filter(String::isNotEmpty),
            visibility = visibility,
        )
    }

    // Left without closing it (the app's info, home, the screen off): what was typed is kept too.
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_PAUSE) { if (now != null) save() }

    val scheme = MaterialTheme.colorScheme
    // The letters pinned as it opened keep their row, so one taken off by mistake can be put back.
    val pins = rememberSaveable(app.key, q) { (listOf(q).filter { it.isNotEmpty() } + pinned).distinct() }
    val before = remember(app.key) { visibility }
    /** Saved as it closes; just hidden, a few seconds on home to take it back. */
    fun leave() {
        save(); onDismiss()
        if (visibility == Visibility.Hidden && before != Visibility.Hidden) state.undo = LauncherState.Undo(res.getString(R.string.hidden_done, shownName)) {
            store.updatePrefs(app.key) { it.copy(visibility = before) }
        }
    }

    ModalBottomSheet(onDismissRequest = { leave() }) {
        // Scrolls on a small screen with big text: the last buttons stay within reach.
        Column(
            Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 16.dp).navigationBarsPadding().testTag("app_sheet"),
        ) {
            Row(Modifier.padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(app, rememberIconLook(settings, 48.dp), 48.dp)
                Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                    Text(shownName, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (app.work) Text(stringResource(if (app.paused) R.string.work_paused_short else R.string.work), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    if (name.isNotBlank() && name != app.label) Text(app.label, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
                // A favorite, kept by the drawer's bar: two rows at most.
                val fav = app.key in settings.drawerFavorites
                val full = !fav && favoritesShown(settings.drawerFavorites, installed, allPrefs) >= settings.drawerColumns * 2
                FilledTonalIconToggleButton(
                    fav,
                    onCheckedChange = {
                        if (full) Toast.makeText(context, R.string.favorites_full, Toast.LENGTH_SHORT).show()
                        else store.updateSettings { st -> st.copy(drawerFavorites = if (app.key in st.drawerFavorites) st.drawerFavorites - app.key else st.drawerFavorites + app.key) }
                    },
                    modifier = Modifier.testTag("app_favorite"),
                ) { Icon(if (fav) Icons.Rounded.Star else Icons.Rounded.StarOutline, stringResource(if (fav) R.string.favorite_remove else R.string.favorite_add)) }
            }
            // What it's waiting to tell you, then its own shortcuts, straight from here.
            if (notes.isNotEmpty() || shortcuts.isNotEmpty()) SheetCard(Modifier.padding(bottom = 10.dp)) {
                for (n in notes) SheetRow(n.title.ifBlank { n.text }, sub = n.text.takeIf { it.isNotBlank() && n.title.isNotBlank() }, lead = { SheetIcon(Icons.Rounded.Notifications) }) {
                    leave()
                    n.contentIntent?.let { pi -> runCatching { pi.send(context, 0, null, null, null, null, Launch.pendingOptions()) } }
                }
                for (s in shortcuts) SheetRow((s.longLabel ?: s.shortLabel).toString(), lead = { ShortcutIcon(s, rememberIconLook(settings, 36.dp), 36.dp) }) {
                    leave()
                    if (!state.app.apps.startShortcut(s, null)) Launch.cantOpen(context)
                }
            }
            // Pinned to what was typed: these letters always open this app first.
            if (pins.isNotEmpty()) SheetCard {
                for (p in pins) SheetRow(stringResource(R.string.pin_for, if (p == q) query.trim() else p), on = p in pinned, lead = { SheetIcon(Icons.Rounded.PushPin) }) {
                    store.updatePrefs(app.key) { it.copy(pinnedFor = if (p in it.pinnedFor) it.pinnedFor - p else it.pinnedFor + p) }
                }
            }
            Title(R.string.find_it_by)
            SheetCard {
                Field(name, { name = it }, R.string.app_name_field, app.label)
                Field(keywords, { keywords = it }, R.string.keywords_field, "")
            }
            Help(stringResource(R.string.find_it_by_help))
            Title(R.string.visibility_title)
            Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
                val options = Visibility.entries
                options.forEachIndexed { i, v ->
                    ToggleButton(
                        checked = visibility == v,
                        onCheckedChange = { visibility = v },
                        shapes = when (i) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(v.label), maxLines = 1, overflow = TextOverflow.Ellipsis, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.labelLarge.fontSize)) }
                }
            }
            Help(
                stringResource(
                    when (visibility) {
                        Visibility.Shown -> R.string.visibility_shown_help
                        Visibility.SearchOnly -> R.string.visibility_search_only_help
                        Visibility.Hidden -> R.string.visibility_hidden_help
                    },
                ),
            )
            val info = @Composable { m: Modifier -> SheetRow(stringResource(R.string.app_info), m, lead = { SheetIcon(Icons.Rounded.Info) }) { Launch.appInfo(context, app) } }
            val away = @Composable { m: Modifier -> SheetRow(stringResource(R.string.uninstall), m, danger = true, lead = { SheetIcon(Icons.Rounded.Delete, danger = true) }) { Launch.uninstall(context, app) } }
            SheetCard(Modifier.padding(top = 18.dp)) {
                // Side by side, one under the other with big text.
                if (LocalDensity.current.fontScale >= 1.3f) { info(Modifier); away(Modifier) }
                else Row(horizontalArrangement = Arrangement.spacedBy(SheetGap)) { info(Modifier.weight(1f)); away(Modifier.weight(1f)) }
            }
        }
    }
}

/** How many favorites the drawer shows: one uninstalled or hidden since doesn't take a place. */
internal fun favoritesShown(favorites: List<String>, installed: List<AppEntry>, prefs: Map<String, app.untitledlauncher.data.AppPrefs>): Int {
    val shown = installed.mapNotNullTo(HashSet()) { a -> a.key.takeIf { (prefs[it]?.visibility ?: Visibility.Shown) == Visibility.Shown } }
    return favorites.count { it in shown }
}

@Composable
private fun Title(res: Int) =
    Text(stringResource(res), Modifier.padding(start = 8.dp, top = 18.dp, bottom = 8.dp).semantics { heading() }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun Help(text: String) =
    Text(text, Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** A field as a row of its card: no outline, its name above what's typed. */
@Composable
private fun Field(value: String, onChange: (String) -> Unit, label: Int, hint: String) {
    val ground = MaterialTheme.colorScheme.surfaceContainerHigh
    val none = androidx.compose.ui.graphics.Color.Transparent
    TextField(
        value, onChange, Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(6.dp),
        label = { Text(stringResource(label)) }, placeholder = { Text(hint) },
        colors = TextFieldDefaults.colors(focusedContainerColor = ground, unfocusedContainerColor = ground, focusedIndicatorColor = none, unfocusedIndicatorColor = none),
    )
}
