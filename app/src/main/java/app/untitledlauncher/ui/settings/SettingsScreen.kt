package app.untitledlauncher.ui.settings

import app.untitledlauncher.data.DrawerSpacing
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.material.icons.rounded.Check
import io.github.untitledapps.kit.settings.AboutCard
import androidx.compose.material.icons.outlined.Update
import androidx.compose.foundation.layout.height
import androidx.compose.ui.platform.testTag
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.AppShortcut
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.foundation.lazy.itemsIndexed
import app.untitledlauncher.system.LauncherBackups
import app.untitledlauncher.system.LauncherUpdates
import app.untitledlauncher.system.updateChoices
import app.untitledlauncher.system.with
import app.untitledlauncher.ui.theme.with
import io.github.untitledapps.kit.backup.rememberBackupRows
import io.github.untitledapps.kit.settings.appearanceRows
import io.github.untitledapps.kit.settings.settingsGroup
import io.github.untitledapps.kit.updates.updateRows
import app.untitledlauncher.ui.theme.look

import io.github.untitledapps.kit.settings.ChoiceRow
import io.github.untitledapps.kit.settings.LicensesScreen
import io.github.untitledapps.kit.settings.NavRow
import io.github.untitledapps.kit.settings.SettingRow
import io.github.untitledapps.kit.settings.SettingsPage
import io.github.untitledapps.kit.settings.SwitchRow
import io.github.untitledapps.kit.settings.rememberSettingsSections

import io.github.untitledapps.kit.theme.LocalIsDark
import androidx.compose.ui.graphics.Color
import app.untitledlauncher.data.WhatsNewMode
import io.github.untitledapps.kit.whatsnew.WhatsNewSheet
import app.untitledlauncher.data.DrawerBarPosition
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.background
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Swipe
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.size
import io.github.untitledapps.kit.egg.EggScreen
import app.untitledlauncher.search.Suggest
import kotlinx.coroutines.launch
import app.untitledlauncher.search.Money
import app.untitledlauncher.system.AppLock
import app.untitledlauncher.system.IconPacks
import app.untitledlauncher.data.Source
import app.untitledlauncher.search.Content
import app.untitledlauncher.system.Notifications
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.compose.LifecycleResumeEffect
import android.widget.Toast
import android.provider.Settings
import android.os.Build
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.core.net.toUri
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.untitledlauncher.LauncherApp
import app.untitledlauncher.R
import app.untitledlauncher.MainActivity
import app.untitledlauncher.SettingsActivity
import app.untitledlauncher.data.WebEngine
import app.untitledlauncher.data.IconShape
import app.untitledlauncher.data.IconSize
import app.untitledlauncher.data.IconStyle
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.data.SwipeDistance
import app.untitledlauncher.data.SwipeDownAction
import app.untitledlauncher.data.SwipeZone
import app.untitledlauncher.data.Visibility
import app.untitledlauncher.system.Launch
import app.untitledlauncher.ui.LauncherState
import app.untitledlauncher.ui.components.AppIcon
import io.github.untitledapps.kit.components.SectionHeader
import app.untitledlauncher.search.AppEntry
import app.untitledlauncher.ui.components.RowIconSize
import app.untitledlauncher.ui.components.rememberIconLook
import app.untitledlauncher.ui.search.AppSheet

private enum class Page { Main, Apps, Memory, Weather, Sources, Web, Commands, SearchApps, Egg, Licenses }

@Composable
fun SettingsRoot(app: LauncherApp, settings: LauncherSettings, start: String?, onClose: () -> Unit) {
    val set: ((LauncherSettings) -> LauncherSettings) -> Unit = app.store::updateSettings
    val res = LocalResources.current
    var page by rememberSaveable { mutableStateOf(if (start == SettingsActivity.PAGE_APPS) Page.Apps else null) }
    val openedOnPage = start != null
    val back = { if (page != null && !openedOnPage) page = null else onClose() }
    // Pages open and close with the kit's own transition, back under the finger included, and
    // the list is found as it was left.
    val stack = if (openedOnPage && page != null) listOfNotNull(page) else listOfNotNull(Page.Main, page)
    io.github.untitledapps.kit.components.PageHost(
        stack, onBack = { page = null },
        key = { it.name },
    ) { entry ->
        when (entry) {
            Page.Main -> MainPage(app, settings, onBack = onClose) { page = it }
            Page.Apps -> AppsPage(app, settings, back)
            Page.Memory -> MemoryPage(app, settings, back)
            Page.Weather -> SettingsPage(stringResource(R.string.group_weather), back) {
                settingsGroup(
                    res.getString(R.string.stack_forecast),
                    { WeatherSwitch(app, settings, set) },
                    { WeatherPlaceRow(app, settings, set) },
                    { TempUnitRow(settings, set) },
                )
            }
            Page.Sources -> SettingsPage(stringResource(R.string.group_sources), back) {
                settingsGroup(
                    res.getString(R.string.commands_phone),
                    { SwitchRow(stringResource(R.string.search_settings), checked = settings.searchSettings, icon = Icons.Rounded.Settings) { v -> set { it.copy(searchSettings = v) } } },
                    { SwitchRow(stringResource(R.string.search_shortcuts), stringResource(R.string.search_shortcuts_sub), settings.searchShortcuts, icon = Icons.Rounded.AppShortcut) { v -> set { it.copy(searchShortcuts = v) } } },
                    { SourceRow(Source.Notifications, settings, set) },
                    { SourceRow(Source.Files, settings, set) },
                )
                settingsGroup(res.getString(R.string.sources_people), *listOf(Source.Contacts, Source.Messages, Source.Calls).map { source -> @Composable { SourceRow(source, settings, set) } }.toTypedArray())
                // Untitled Notes last: on most phones it isn't there, its gray row is out of the way.
                settingsGroup(res.getString(R.string.sources_plans), { SourceRow(Source.Calendar, settings, set) }, { SourceRow(Source.Notes, settings, set) })
            }
            Page.Web -> SettingsPage(stringResource(R.string.web_search), back) {
                settingsGroup(
                    res.getString(R.string.group_web),
                    { SwitchRow(stringResource(R.string.web_search), stringResource(R.string.web_search_sub), settings.webSearch) { v -> set { it.copy(webSearch = v) } } },
                    { MenuRow(stringResource(R.string.web_engine), WebEngine.entries, settings.webEngine, { e -> if (e == WebEngine.System) stringResource(R.string.engine_system) else e.label }, enabled = settings.webSearch) { v -> set { it.copy(webEngine = v) } } },
                    { SwitchRow(stringResource(R.string.web_suggestions), stringResource(if (Suggest.supported(settings.webEngine)) R.string.web_suggestions_sub else R.string.web_suggestions_none), settings.webSuggestions && Suggest.supported(settings.webEngine), enabled = settings.webSearch && Suggest.supported(settings.webEngine)) { v -> set { it.copy(webSuggestions = v) } } },
                )
            }
            Page.Commands -> CommandsPage(settings, set, back)
            Page.SearchApps -> SearchAppsPage(app, settings, set, back)
            Page.Egg -> EggScreen(stringResource(R.string.app_name), settings.look(), app.versionName, onBack = back)
            Page.Licenses -> LicensesScreen(launcherLibraries, onBack = back)
        }
    }
}

/**
 * One screen, as in Untitled Notes: a card at the top when something is missing, then drop-down
 * sections (one open at a time), and the About card at the very bottom.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun MainPage(app: LauncherApp, settings: LauncherSettings, onBack: () -> Unit, open: (Page) -> Unit) {
    var whatsNew by rememberSaveable { mutableStateOf(false) }
    if (whatsNew) WhatsNewSheet(stringResource(R.string.app_name), R.drawable.ic_launcher_foreground, app.versionName.ifEmpty { "?" }, onDismiss = { whatsNew = false }, onNeverShow = null)
    val context = LocalContext.current
    val res = LocalResources.current
    val set: ((LauncherSettings) -> LauncherSettings) -> Unit = app.store::updateSettings
    // Read at once: a card appearing after the first frame would push the list down.
    var isHome by remember { mutableStateOf(Launch.isDefaultHome(context)) }
    // Back from the system's choice: the card goes once the launcher is home.
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        isHome = Launch.isDefaultHome(context)
        onPauseOrDispose { }
    }

    val appearanceTitle = stringResource(R.string.page_appearance)
    val homeTitle = stringResource(R.string.page_home)
    val gesturesTitle = stringResource(R.string.page_gestures)
    val searchTitle = stringResource(R.string.page_search)
    val drawerTitle = stringResource(R.string.page_drawer)
    val dataTitle = stringResource(R.string.group_data)
    val updatesTitle = stringResource(R.string.section_updates)
    // How it all looks first, as in Untitled Notes; then what's seen (home, the drawer, search),
    // how to move between them (and the buzz that goes with it), data, updates last. What's rarely touched
    // waits one step further, on a page.
    val sections = rememberSettingsSections(
        mapOf(
            appearanceTitle to Icons.Outlined.Palette,
            homeTitle to Icons.Outlined.Home,
            drawerTitle to Icons.Outlined.Apps,
            searchTitle to Icons.Outlined.Search,
            gesturesTitle to Icons.Outlined.Swipe,
            dataTitle to Icons.Outlined.Storage,
            updatesTitle to Icons.Outlined.Update,
        ),
    )
    val list = rememberLazyListState()
    sections.list = list
    // The rows every Untitled app has, then the launcher's own. Dimming only shows where it does something.
    val dark = LocalIsDark.current
    val appearance = buildList<@Composable () -> Unit> {
        addAll(appearanceRows(settings.look()) { l -> set { it.with(l) } })
        if (dark) add { SwitchRow(stringResource(R.string.dim_wallpaper), checked = settings.dimWallpaper) { v -> set { it.copy(dimWallpaper = v) } } }
    }
    val backups = rememberBackupRows(remember(settings.backupFolder, settings.lastBackupAt) { LauncherBackups(app) })
    val access = rememberNotificationAccess()
    // The preview's apps, drawn once for this visit to the settings.
    val seed = rememberSaveable { kotlin.random.Random.nextLong() }

    SettingsPage(stringResource(R.string.settings), onBack, state = list) { with(sections) {
        // Not the home app yet: the same card as the family's "something to fix", one line to do it.
        if (!isHome) item(key = "default") { DefaultHomeCard({ Launch.homeSettings(context) }, Modifier.animateItem()) }
        section(
            appearanceTitle,
            *appearance.toTypedArray(),
        )
        // What sits on home. The clock, the pill and the search bar are set on home itself (a long
        // press, then Customize): only a note says so here.
        section(
            homeTitle,
            *buildList<@Composable () -> Unit> {
                add { NavRow(stringResource(R.string.edit_home), stringResource(R.string.edit_home_sub)) {
                    context.startActivity(android.content.Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_EDIT, true))
                    (context as? android.app.Activity)?.finish()
                } }
                add { SwitchRow(stringResource(R.string.status_bar), checked = !settings.statusBar, help = stringResource(R.string.status_bar_help)) { v -> set { it.copy(statusBar = !v, topEdgeNotifications = v) } } }
                // Both switches go on and off together; the second can then be turned off alone.
                // Shown, Android opens the notifications from the top edge by itself: nothing to choose.
                if (!settings.statusBar) add { SwitchRow(stringResource(R.string.top_edge), checked = settings.topEdgeNotifications, help = stringResource(R.string.top_edge_help)) { v -> set { it.copy(topEdgeNotifications = v) } } }
                add { NavRow(stringResource(R.string.group_weather), icon = PageIcons.Weather) { open(Page.Weather) } }
                add { InfoBox(Icons.Rounded.TouchApp, stringResource(R.string.home_note), Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
            }.toTypedArray(),
        )
        section(
            drawerTitle,
            *buildList<@Composable () -> Unit> {
                // What the rows below change, shown as they change it: kept in sight above them.
                add { DrawerPreview(settings.copy(badges = settings.badges && access), seed) }
                add { Column {
                    RowsTitle(stringResource(R.string.drawer_grid))
                    ChoiceRow(stringResource(R.string.drawer_bar), DrawerBarPosition.entries, settings.drawerBar, { stringResource(it.label) }) { v -> set { it.copy(drawerBar = v) } }
                } }
                add { ChoiceRow(stringResource(R.string.drawer_columns), listOf(3, 4, 5), settings.drawerColumns.coerceIn(3, 5), { it.toString() }) { v -> set { it.copy(drawerColumns = v) } } }
                add { ChoiceRow(stringResource(R.string.drawer_spacing), DrawerSpacing.entries, settings.drawerSpacing, { stringResource(it.label) }) { v -> set { it.copy(drawerSpacing = v) } } }
                add { Column {
                    RowsTitle(stringResource(R.string.drawer_icons))
                    ChoiceRow(stringResource(R.string.icon_size), IconSize.entries, settings.iconSize, { stringResource(it.label) }) { v -> set { it.copy(iconSize = v) } }
                } }
                add { ChoiceRow(stringResource(R.string.icon_style), IconStyle.entries, settings.iconStyle, { stringResource(it.label) }, help = res.getString(R.string.icon_style_help)) { v -> set { it.copy(iconStyle = v) }; app.icons.clear() } }
                add { IconPackRow(settings) { v -> set { it.copy(iconPack = v) }; app.icons.clear() } }
                add { MenuRow(stringResource(R.string.icon_shape), IconShape.entries, settings.iconShape, { stringResource(it.label) }) { v -> set { it.copy(iconShape = v) }; app.icons.clear() } }
                add { Column {
                    RowsTitle(stringResource(R.string.drawer_names))
                    SwitchRow(stringResource(R.string.show_labels), checked = settings.showLabels) { v -> set { it.copy(showLabels = v) } }
                } }
                if (settings.showLabels) add { SwitchRow(stringResource(R.string.two_line_labels), checked = settings.twoLineLabels) { v -> set { it.copy(twoLineLabels = v) } } }
                add { Column {
                    RowsTitle(stringResource(R.string.source_notifications))
                    BadgesRow(settings, access, set)
                } }
                // On without the access, the dots show as off: nothing to count either.
                if (settings.badges && access) add { SwitchRow(stringResource(R.string.badge_count), checked = settings.badgeCount) { v -> set { it.copy(badgeCount = v) } } }
                add { NavRow(stringResource(R.string.page_apps), icon = PageIcons.Apps) { open(Page.Apps) } }
            }.toTypedArray(),
            pinned = true,
        )
        section(
            searchTitle,
            { SwitchRow(stringResource(R.string.auto_keyboard), checked = settings.autoKeyboard) { v -> set { it.copy(autoKeyboard = v) } } },
            { SwitchRow(stringResource(R.string.enter_launches), checked = settings.enterLaunches) { v -> set { it.copy(enterLaunches = v) } } },
            { SwitchRow(stringResource(R.string.quick_answers), stringResource(R.string.quick_answers_sub), settings.quickAnswers) { v -> set { it.copy(quickAnswers = v) } } },
            { SwitchRow(stringResource(R.string.currencies), stringResource(R.string.currencies_sub), settings.currencies, enabled = settings.quickAnswers) { v ->
                set { it.copy(currencies = v) }
                if (v) app.scope.launch(kotlinx.coroutines.Dispatchers.IO) { Money.refresh(app) }
                else Money.forget(app)
            } },
            { NavRow(stringResource(R.string.search_in_apps), icon = PageIcons.SearchApps) { open(Page.SearchApps) } },
            // Commands are search's own, not a place it looks in: here, beside the answers.
            { NavRow(stringResource(R.string.search_commands), icon = PageIcons.Commands) { open(Page.Commands) } },
            { NavRow(stringResource(R.string.group_sources), icon = PageIcons.Sources) { open(Page.Sources) } },
            { NavRow(stringResource(R.string.web_search), icon = PageIcons.Web) { open(Page.Web) } },
        )
        section(
            gesturesTitle,
            { MenuRow(stringResource(R.string.swipe_down), SwipeDownAction.entries, settings.swipeDown, { stringResource(it.label) }) { v -> set { it.copy(swipeDown = v) } } },
            // Where that swipe starts and how long it is: right under it.
            { ChoiceRow(stringResource(R.string.swipe_zone), SwipeZone.entries, settings.swipeZone, { stringResource(it.label) }) { v -> set { it.copy(swipeZone = v) } } },
            { ChoiceRow(stringResource(R.string.swipe_distance), SwipeDistance.entries, settings.swipeDistance, { stringResource(it.label) }, help = res.getString(R.string.swipe_distance_help)) { v -> set { it.copy(swipeDistance = v) } } },
            { DoubleTapRow(settings, set) },
            // Gestures and slider steps are what it buzzes for.
            { SwitchRow(stringResource(R.string.haptics), checked = settings.haptics) { v -> set { it.copy(haptics = v) } } },
        )
        section(
            dataTitle,
            *backups,
            { NavRow(stringResource(R.string.memory_title), icon = PageIcons.Memory) { open(Page.Memory) } },
        )
        // Staying up to date without a store: Obtainium is the advice, checking at launch the option.
        section(
            updatesTitle,
            *updateRows(LauncherUpdates, settings.updateChoices) { c -> set { it.with(c) } },
            { ChoiceRow(stringResource(R.string.show_whats_new), WhatsNewMode.entries, settings.whatsNew, { stringResource(it.label) }) { v -> set { it.copy(whatsNew = v) } } },
        )
        // About: always shown, at the very bottom.
        item(key = "about") {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.animateItem().fillMaxWidth().padding(top = 24.dp),
            ) {
                val version = app.versionName.ifEmpty { "?" }
                // The family's card; only what it says is ours.
                AboutCard(
                    logo = painterResource(R.drawable.ic_launcher_foreground),
                    name = stringResource(R.string.app_name),
                    tagline = stringResource(R.string.tagline),
                    version = version,
                    repoUrl = LauncherUpdates.repoUrl,
                    onReportBug = { Launch.intent(context, Intent(Intent.ACTION_VIEW, bugReportUri(version))) },
                    onWhatsNew = { whatsNew = true },
                    onLicenses = { open(Page.Licenses) },
                    onEgg = { open(Page.Egg) },
                    logoZoom = 1.9f,
                )
            }
        }
    } }
}

/** GitHub's issue form with the app version and the phone already filled in. */
private fun bugReportUri(version: String): android.net.Uri {
    val maker = Build.MANUFACTURER.replaceFirstChar(Char::uppercase)
    val phone = if (Build.MODEL.startsWith(Build.MANUFACTURER, ignoreCase = true)) Build.MODEL else "$maker ${Build.MODEL}"
    return "${LauncherUpdates.repoUrl}/issues/new".toUri().buildUpon()
        .appendQueryParameter("template", "bug.yml")
        .appendQueryParameter("version", version)
        .appendQueryParameter("device", "$phone, Android ${Build.VERSION.RELEASE}")
        .build()
}

/** A choice among more options than fit a segmented row: the value, tap for the list. */
@Composable
internal fun <T> MenuRow(title: String, options: List<T>, selected: T, label: @Composable (T) -> String, enabled: Boolean = true, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        SettingRow(title, label(selected), enabled, onClick = { open = true })
        // Raised off the settings' cards (it had their color and melted into them): a lighter
        // container, a shadow, and the current choice ticked on a tinted row.
        val scheme = MaterialTheme.colorScheme
        DropdownMenu(
            open, onDismissRequest = { open = false }, shape = RoundedCornerShape(20.dp),
            containerColor = scheme.surfaceContainerHighest, shadowElevation = 8.dp, tonalElevation = 0.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.5f)),
        ) {
            for (o in options) {
                val on = o == selected
                DropdownMenuItem(
                    text = { Text(label(o), fontWeight = if (on) androidx.compose.ui.text.font.FontWeight.SemiBold else null) },
                    onClick = { open = false; onSelect(o) },
                    leadingIcon = { if (on) Icon(androidx.compose.material.icons.Icons.Rounded.Check, null) else Spacer(Modifier.size(24.dp)) },
                    colors = androidx.compose.material3.MenuDefaults.itemColors(
                        textColor = if (on) scheme.onSecondaryContainer else scheme.onSurface,
                        leadingIconColor = scheme.onSecondaryContainer,
                    ),
                    modifier = Modifier.padding(horizontal = 6.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (on) scheme.secondaryContainer else Color.Transparent)
                        .semantics { this.selected = on },
                )
            }
        }
    }
}

/** Every app, with what was changed about it; tap one to change its name, words or visibility. */
@Composable
private fun AppsPage(app: LauncherApp, settings: LauncherSettings, onBack: () -> Unit) {
    val context = LocalContext.current
    val res = LocalResources.current
    val apps by app.apps.apps.collectAsStateWithLifecycle()
    val prefs by app.store.prefs.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val state = remember { LauncherState(app, scope) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val look = rememberIconLook(settings, RowIconSize)
    // Typed above the lists: by the app's name or the one given to it, case and accents aside.
    var query by rememberSaveable { mutableStateOf("") }
    val q = plain(query.trim())
    val found = if (q.isEmpty()) apps else apps.filter { a -> q in plain(a.label) || prefs[a.key]?.name?.let { q in plain(it) } == true }
    // The favorites on their own at the top, in the drawer's order; each app is listed once.
    val favorites = settings.drawerFavorites.mapNotNull { k -> found.firstOrNull { it.key == k } }
    val (changed, others) = (found - favorites.toSet()).partition { prefs[it.key] != null }
    // Locked: nothing listed until the fingerprint or screen lock says so; asked again on return.
    if (settings.lockHidden && !AppLock.open) {
        LaunchedEffect(Unit) { AppLock.unlock(context) { ok -> if (!ok) onBack() } }
        SettingsPage(stringResource(R.string.page_apps), onBack) { }
        return
    }
    SettingsPage(stringResource(R.string.page_apps), onBack) {
        item(key = "help") { InfoBox(PageIcons.Apps, stringResource(R.string.apps_help), Modifier.padding(vertical = 8.dp)) }
        item(key = "find") { FindField(query, { query = it }) }
        if (found.isEmpty()) item(key = "none") {
            Text(stringResource(R.string.apps_none), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp))
        }
        if (q.isEmpty()) settingsGroup(res.getString(R.string.apps_hidden), {
            SwitchRow(stringResource(R.string.lock_hidden), stringResource(R.string.lock_hidden_sub), settings.lockHidden) { on ->
                if (on && !AppLock.available(context)) Toast.makeText(context, R.string.lock_needs_screen_lock, Toast.LENGTH_LONG).show()
                else {
                    // On only once the lock said yes (it stays open while here); cancelled, nothing changes.
                    if (on) AppLock.unlock(context) { ok -> if (ok) app.store.updateSettings { it.copy(lockHidden = true) } }
                    else app.store.updateSettings { it.copy(lockHidden = false) }
                }
            }
        })
        for ((title, list) in listOf(res.getString(R.string.apps_favorites) to favorites, res.getString(R.string.apps_changed) to changed, res.getString(R.string.apps_all) to others)) {
            if (list.isEmpty()) continue
            item(key = "h-$title") { SectionHeader(title) }
            itemsIndexed(list, key = { _, a -> a.key }) { i, a -> CardRow(i, list.size) {
                val p = prefs[a.key]
                Row(
                    Modifier.fillMaxWidth().clickable { editing = a.key }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(a, look, RowIconSize)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p?.name ?: a.label, style = MaterialTheme.typography.bodyLarge)
                        val sub = listOfNotNull(
                            res.getString(if (a.paused) R.string.work_paused_short else R.string.work).takeIf { a.work },
                            p?.name?.let { a.label },
                            p?.visibility?.takeIf { it != Visibility.Shown }?.let { res.getString(it.label) },
                            p?.keywords?.takeIf { it.isNotEmpty() }?.joinToString(", "),
                        ).joinToString(" · ")
                        if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } }
        }
    }
    val edited = apps.firstOrNull { it.key == editing }
    // Gone while its sheet was open: it doesn't open again if the app comes back.
    LaunchedEffect(edited == null, apps.isEmpty()) { if (edited == null && apps.isNotEmpty()) editing = null }
    edited?.let { a -> AppSheet(a, state) { editing = null } }
}

@Composable
internal fun Source.icon() = when (this) {
    Source.Contacts -> Icons.Rounded.Person
    Source.Notes -> ImageVector.vectorResource(R.drawable.mark_notes)
    Source.Calendar -> Icons.Rounded.CalendarMonth
    Source.Messages -> Icons.Rounded.Sms
    Source.Calls -> Icons.Rounded.Call
    Source.Notifications -> Icons.Rounded.Notifications
    Source.Files -> Icons.Rounded.PermMedia
}

/** One place search may look in; turning it on asks for its access first. */
@Composable
private fun SourceRow(source: Source, settings: LauncherSettings, set: ((LauncherSettings) -> LauncherSettings) -> Unit) {
    val context = LocalContext.current
    var ready by remember { mutableStateOf(Content.ready(context, source)) }
    // Back from Android's settings (notification access, permissions): read it again.
    LifecycleResumeEffect(source) {
        ready = Content.ready(context, source)
        onPauseOrDispose {}
    }
    val ask = app.untitledlauncher.ui.search.rememberSourceAsk { s ->
        ready = true
        set { it.copy(sources = it.sources + s) }
    }
    val missing = source == Source.Notes && Content.notesPackage(context) == null
    SwitchRow(
        stringResource(source.label),
        (if (missing) R.string.source_notes_missing else source.sub)?.let { stringResource(it) },
        checked = source in settings.sources && ready,
        enabled = !missing,
        icon = source.icon(),
    ) { on ->
        // Turned off here, search doesn't suggest it either.
        if (on) ask(source) else set { it.copy(sources = it.sources - source, sourceHintsOff = it.sourceHintsOff + source) }
    }
}

@Composable
private fun IconPackRow(settings: LauncherSettings, onPick: (String?) -> Unit) {
    val context = LocalContext.current
    val packs by androidx.compose.runtime.produceState(emptyList<IconPacks.Pack>()) { value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { IconPacks.installed(context) } }
    val options = listOf<IconPacks.Pack?>(null) + packs
    val current = packs.firstOrNull { it.pkg == settings.iconPack }
    MenuRow(stringResource(R.string.icon_pack), options, current, { it?.label ?: stringResource(R.string.icon_pack_none) }, enabled = packs.isNotEmpty()) { onPick(it?.pkg) }
}

/** Not the phone's home app yet: a neutral card like the sections below it, and one button to pick it. */
@Composable
private fun DefaultHomeCard(onPick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceContainer,
        modifier = modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp),
    ) {
        Column {
            Row(Modifier.padding(start = 16.dp, end = 20.dp, top = 16.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).background(colors.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Home, null, Modifier.size(22.dp), tint = colors.onPrimaryContainer)
                }
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(stringResource(R.string.set_default_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.set_default_body), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
            HorizontalDivider(thickness = 2.dp, color = colors.surface)
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.set_default_row), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Button(onClick = onPick) { Text(stringResource(R.string.set_default_pick)) }
            }
        }
    }
}

/** [count] apps for the drawer's preview: any but the hidden ones, the same for the same [seed] whatever changes in the settings. */
internal fun previewApps(apps: List<AppEntry>, prefs: Map<String, app.untitledlauncher.data.AppPrefs>, seed: Long, count: Int = 5): List<AppEntry> =
    apps.filter { (prefs[it.key]?.visibility ?: Visibility.Shown) == Visibility.Shown }.sortedBy { it.key }.shuffled(kotlin.random.Random(seed)).take(count)

/**
 * A row of the drawer as it will look: a few apps picked at random, at the chosen columns, icon
 * size and names; icons drawn with the chosen style, pack and shape, the first with its
 * notification dot. One row wherever the drawer's bar is; the room between rows shows around it.
 */
@Composable
internal fun DrawerPreview(settings: LauncherSettings, seed: Long) {
    val launcher = LocalContext.current.applicationContext as LauncherApp
    val apps by launcher.apps.apps.collectAsStateWithLifecycle()
    val prefs by launcher.store.prefs.collectAsStateWithLifecycle()
    val columns = settings.drawerColumns.coerceIn(3, 5)
    val picked = remember(apps, prefs, seed) { previewApps(apps, prefs, seed) }
    // One icon always with its dot (or count), so the badges' look shows even with none waiting.
    val badges = remember(settings.badges, picked) {
        picked.firstOrNull()?.profileKey?.takeIf { settings.badges }?.let { mapOf(it to 3) }.orEmpty()
    }
    val look = rememberIconLook(settings, settings.iconSize.dp.dp)
    val row = picked.take(columns)
    androidx.compose.runtime.CompositionLocalProvider(
        app.untitledlauncher.ui.components.LocalBadges provides badges,
        app.untitledlauncher.ui.components.LocalBadgeCount provides settings.badgeCount,
    ) {
        Row(
            Modifier.fillMaxWidth().testTag("drawer_preview")
                .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())
                // The room between rows, half of it on each side.
                .padding(horizontal = 8.dp, vertical = 8.dp + (settings.drawerSpacing.dp / 2).dp),
        ) {
            // Each cell as the drawer's own (its 6 dp above and below included).
            for (a in row) Column(Modifier.weight(1f).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                AppIcon(a, look, settings.iconSize.dp.dp)
                if (settings.showLabels) Text(
                    prefs[a.key]?.name ?: a.label, style = MaterialTheme.typography.labelMedium, maxLines = if (settings.twoLineLabels) 2 else 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp),
                )
            }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** Lower case, accents off: "Météo" is found by "meteo". */
private fun plain(s: String): String =
    java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

/** A search field like the launcher's bar: the magnifier, the words, and a cross to clear them. */
@Composable
private fun FindField(text: String, onText: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp).height(52.dp).clip(CircleShape).background(scheme.surfaceContainerHigh).padding(start = 18.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(androidx.compose.material.icons.Icons.Rounded.Search, null, tint = scheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (text.isEmpty()) Text(stringResource(R.string.apps_find), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
            androidx.compose.foundation.text.BasicTextField(
                text, onText, singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(scheme.primary),
                modifier = Modifier.fillMaxWidth().testTag("apps_find"),
            )
        }
        if (text.isNotEmpty()) androidx.compose.material3.IconButton(onClick = { onText("") }) {
            Icon(androidx.compose.material.icons.Icons.Rounded.Close, stringResource(R.string.clear), tint = scheme.onSurfaceVariant)
        } else Spacer(Modifier.size(48.dp))
    }
}
