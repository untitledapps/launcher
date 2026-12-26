package app.untitledlauncher

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.pm.LauncherApps
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.untitledlauncher.data.HomeBlock
import app.untitledlauncher.ui.home.PreviewCard
import app.untitledlauncher.ui.home.WidgetGrid
import app.untitledlauncher.ui.home.bindIntent
import app.untitledlauncher.ui.home.widgetBlock
import app.untitledlauncher.ui.theme.look
import io.github.untitledapps.kit.theme.UntitledTheme

/**
 * Another app asks to put one of its widgets on home ("Add a widget" in its own screens): Android
 * opens this over it. Nothing is added without a yes here, and the user stays in that app.
 */
class PinWidgetActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val request = runCatching { getSystemService(LauncherApps::class.java).getPinItemRequest(intent) }.getOrNull()
        val info = request
            ?.takeIf { it.isValid && it.requestType == LauncherApps.PinItemRequest.REQUEST_TYPE_APPWIDGET }
            ?.getAppWidgetProviderInfo(this)
        if (request == null || info == null) { finish(); return }
        val app = application as LauncherApp
        setContent {
            val settings by app.store.settings.collectAsStateWithLifecycle()
            UntitledTheme(settings.look(), haptics = settings.haptics) {
                PinWidgetSheet(app, info, accept = { id -> runCatching { request.isValid && request.accept(Bundle().apply { putInt(AppWidgetManager.EXTRA_APPWIDGET_ID, id) }) }.getOrDefault(false) }, onDone = ::finish)
            }
        }
    }
}

/**
 * The widget as it will look, and a yes or a no. Its own setup screen isn't opened: Android leaves
 * that to the app that asked, told of the new widget by [accept].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PinWidgetSheet(app: LauncherApp, info: AppWidgetProviderInfo, accept: (Int) -> Boolean, onDone: () -> Unit) {
    val density = LocalDensity.current.density
    // Home is upright, whichever way the app that asks is turned.
    val cell = LocalWindowInfo.current.containerSize.let { WidgetGrid.cell(minOf(it.width, it.height) / density - 40f) }
    var pending by rememberSaveable { mutableIntStateOf(-1) }

    fun keep(id: Int) {
        if (accept(id)) {
            app.store.updateHome { HomeBlock.insert(it, widgetBlock(info, id, density, cell)) }
            Toast.makeText(app, R.string.pin_widget_done, Toast.LENGTH_SHORT).show()
        } else app.widgets.delete(id)
        onDone()
    }

    // Android asks once whether the launcher may show widgets.
    val bind = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) keep(pending) else { app.widgets.delete(pending); pending = -1 }
    }

    fun add() {
        val id = app.widgets.host.allocateAppWidgetId()
        pending = id
        if (app.widgets.manager.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null)) keep(id)
        else runCatching { bind.launch(bindIntent(info, id)) }.onFailure { app.widgets.delete(id); onDone() }
    }

    ModalBottomSheet(onDismissRequest = onDone, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(R.string.pin_widget_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.padding(bottom = 16.dp))
            PreviewCard(info, onClick = null)
            Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onDone, modifier = Modifier.weight(1f)) { Text(stringResource(android.R.string.cancel)) }
                Button(onClick = ::add, enabled = pending == -1, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.home_add)) }
            }
        }
    }
}
