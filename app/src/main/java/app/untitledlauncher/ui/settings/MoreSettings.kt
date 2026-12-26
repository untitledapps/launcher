package app.untitledlauncher.ui.settings

import androidx.compose.runtime.saveable.rememberSaveable
import io.github.untitledapps.kit.settings.NavRow
import io.github.untitledapps.kit.settings.SwitchRow

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.untitledlauncher.LauncherApp
import app.untitledlauncher.R
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.weather.Place
import app.untitledlauncher.weather.Providers
import app.untitledlauncher.weather.TempUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

typealias SetSettings = ((LauncherSettings) -> LauncherSettings) -> Unit

/** Turns the forecast on: asks for the rough location (unless a city is picked), then fetches a first one. */
@Composable
internal fun rememberWeatherOn(app: LauncherApp): () -> Unit {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (!ok) Toast.makeText(context, R.string.location_denied, Toast.LENGTH_LONG).show()
        app.weather.refresh(force = true)
    }
    return {
        app.store.updateSettings { it.copy(weather = true) }
        if (app.store.settings.value.weatherPlace == null && !app.weather.hasLocationPermission()) ask.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        else app.weather.refresh(force = true)
    }
}

@Composable
fun WeatherSwitch(app: LauncherApp, settings: LauncherSettings, set: SetSettings) {
    val turnOn = rememberWeatherOn(app)
    SwitchRow(stringResource(R.string.weather), stringResource(R.string.weather_sub), settings.weather) { on ->
        if (on) turnOn()
        else {
            set { it.copy(weather = false) }
            app.weather.forget()
        }
    }
}

/** The phone's location, or a city found by name. */
@Composable
fun WeatherPlaceRow(app: LauncherApp, settings: LauncherSettings, set: SetSettings) {
    var picking by rememberSaveable { mutableStateOf(false) }
    // Asks for the location when it's needed and not allowed yet.
    val refresh = rememberWeatherOn(app)
    NavRow(stringResource(R.string.weather_place), settings.weatherPlace?.name ?: stringResource(R.string.weather_here), enabled = settings.weather) { picking = true }
    if (!picking) return
    var query by rememberSaveable { mutableStateOf("") }
    var found by remember { mutableStateOf<List<Place>>(emptyList()) }
    LaunchedEffect(query) {
        if (query.trim().length < 2) { found = emptyList(); return@LaunchedEffect }
        delay(350)
        found = withContext(Dispatchers.IO) { runCatching { Providers.places(query.trim()) }.getOrDefault(emptyList()) }
    }
    fun pick(p: Place?) {
        set { it.copy(weatherPlace = p) }
        picking = false
        app.weather.forget()
        refresh()
    }
    AlertDialog(
        onDismissRequest = { picking = false },
        title = { Text(stringResource(R.string.weather_pick)) },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, label = { Text(stringResource(R.string.weather_city_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                LazyColumn(Modifier.heightIn(max = 280.dp)) {
                    items(found) { p ->
                        Text(p.name, Modifier.fillMaxWidth().clickable { pick(p) }.padding(vertical = 12.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { pick(null) }) {
                Icon(Icons.Rounded.MyLocation, null)
                Text(stringResource(R.string.weather_here), Modifier.padding(start = 8.dp))
            }
        },
    )
}

@Composable
fun TempUnitRow(settings: LauncherSettings, set: SetSettings) {
    MenuRow(stringResource(R.string.weather_unit), TempUnit.entries, settings.tempUnit, { stringResource(it.label) }, enabled = settings.weather) { v ->
        set { it.copy(tempUnit = v) }
    }
}

/** Whether the launcher may read the notifications, checked again on the way back from Android's settings. */
@Composable
internal fun rememberNotificationAccess(): Boolean {
    val context = LocalContext.current
    var access by remember { mutableStateOf(app.untitledlauncher.system.Notifications.enabled(context)) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        access = app.untitledlauncher.system.Notifications.enabled(context)
        onPauseOrDispose { }
    }
    return access
}

/** A dot on apps with notifications: like the music card, it needs notification access. */
@Composable
fun BadgesRow(settings: LauncherSettings, access: Boolean, set: SetSettings) {
    val context = LocalContext.current
    val sub = if (settings.badges && !access) stringResource(R.string.badges_access) else null
    SwitchRow(stringResource(R.string.badges), sub, settings.badges && access) { on ->
        set { it.copy(badges = on) }
        if (on && !access) runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
    }
}

/** Picking an action only the accessibility service can do sends the user to turn it on. */
@Composable
fun DoubleTapRow(settings: LauncherSettings, set: SetSettings) {
    val context = LocalContext.current
    val options = app.untitledlauncher.data.HomeAction.entries.filter { app.untitledlauncher.system.SystemActions.supported(it) }
    MenuRow(stringResource(R.string.double_tap), options, settings.doubleTap, { stringResource(it.label) }) { v ->
        set { it.copy(doubleTap = v) }
        if (app.untitledlauncher.system.SystemActions.needsService(v) && !app.untitledlauncher.system.SystemActions.enabled(context)) {
            Toast.makeText(context, R.string.actions_turn_on, Toast.LENGTH_LONG).show()
            app.untitledlauncher.system.SystemActions.openSettings(context)
        }
    }
}
