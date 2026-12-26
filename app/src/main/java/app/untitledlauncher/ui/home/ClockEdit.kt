package app.untitledlauncher.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Timelapse
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import app.untitledlauncher.data.withClockFace
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import app.untitledlauncher.data.barStyle
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.untitledlauncher.R
import app.untitledlauncher.data.BlockKind
import app.untitledlauncher.data.ClockColor
import app.untitledlauncher.data.ClockStyle
import app.untitledlauncher.data.ClockType
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.data.Store
import io.github.untitledapps.kit.components.SheetHead
import io.github.untitledapps.kit.components.SheetIcon
import io.github.untitledapps.kit.components.SheetPart
import io.github.untitledapps.kit.settings.SliderRow
import kotlin.math.roundToInt

/** A small drawing of each face, for the chips that pick one. */
internal fun DrawScope.facePreview(face: ClockStyle, color: Color) {
    val stroke = Stroke(1.6.dp.toPx())
    val r = CornerRadius(4.dp.toPx())
    fun box(w: Float, h: Float, x: Float = (size.width - size.width * w) / 2, y: Float = (size.height - size.height * h) / 2) =
        drawRoundRect(color, Offset(x, y), Size(size.width * w, size.height * h), r, style = stroke)
    when (face) {
        ClockStyle.Classic, ClockStyle.Wide -> box(1f, 0.72f)
        ClockStyle.Tall -> box(0.7f, 1f)
        ClockStyle.Side -> { box(0.55f, 0.5f, x = 0f); drawRoundRect(color, Offset(size.width * 0.68f, size.height * 0.3f), Size(size.width * 0.32f, 1.6.dp.toPx()), r); drawRoundRect(color, Offset(size.width * 0.68f, size.height * 0.6f), Size(size.width * 0.22f, 1.6.dp.toPx()), r) }
        ClockStyle.Line -> { box(0.6f, 0.36f, y = size.height * 0.18f); drawRoundRect(color, Offset(size.width * 0.15f, size.height * 0.76f), Size(size.width * 0.7f, 1.6.dp.toPx()), r) }
        ClockStyle.Words -> for (y in 0 until 4) for (x in 0 until 5) drawCircle(color, 1.4.dp.toPx(), Offset(size.width * (0.1f + 0.2f * x), size.height * (0.15f + 0.233f * y)))
    }
}

/**
 * Everything about the clock but its place and size (that's the frame's corner), changed live
 * on home: its face, its kind of digits, their width and weight, their color, what it shows.
 * No dim behind: the clock stays in sight above.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ClockEditSheet(settings: LauncherSettings, store: Store, onFace: () -> Unit = {}, onDismiss: () -> Unit) {
    fun set(change: (LauncherSettings) -> LauncherSettings) = store.updateSettings(change)
    val scheme = MaterialTheme.colorScheme
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val percent = remember(locale) { java.text.NumberFormat.getPercentInstance(locale) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), scrimColor = Color.Transparent, modifier = Modifier.testTag("clock_sheet")) {
        // The lower half only, scrolled: the clock above stays in sight as it changes.
        SheetColumn {
            BlockHead(BlockKind.Clock, R.string.block_clock)
            Label(R.string.clock_face)
            val current = if (settings.clockStyle == ClockStyle.Classic) ClockStyle.Wide else settings.clockStyle
            Tiles(ClockStyle.choices, 5) { f, m ->
                PickTile(f == current, stringResource(f.label), m.testTag("face_${f.name}"), { if (f != current) { set { it.withClockFace(f) }; onFace() } }) { ink ->
                    Canvas(Modifier.size(30.dp, 26.dp)) { facePreview(f, ink) }
                }
            }
            Label(R.string.clock_type)
            Tiles(ClockType.entries, 3) { t, m ->
                PickTile(t == settings.clockType, stringResource(t.label), m.testTag("type_${t.name}"), { set { it.copy(clockType = t) } }) { ink -> TypePreview(t, ink) }
            }
            Column(Modifier.padding(top = 8.dp).clip(RoundedCornerShape(TilesCorner)), verticalArrangement = Arrangement.spacedBy(TileGap)) {
                // Not in dots: their width is fixed, the letters of the words too.
                if (settings.clockType != ClockType.Dots) SheetPart {
                    // Up to normal only: wider, the digits stretch out of shape.
                    val names = listOf(R.string.clock_narrow, 0, 0, R.string.clock_normal)
                    SliderRow(
                        stringResource(R.string.clock_width), settings.clockWidthStep.toFloat(), range = 0f..3f, steps = 2, padding = SliderPad,
                        label = { v -> val i = v.roundToInt().coerceIn(0, 3); names[i].let { if (it != 0) stringResource(it) else percent.format(ClockFonts.WIDTHS[i] / 100.0) } },
                    ) { v -> if (v.roundToInt() != settings.clockWidthStep) set { it.copy(clockWidth = v.roundToInt()) } }
                }
                SheetPart {
                    val weights = listOf(R.string.clock_thin, 0, 0, R.string.clock_normal, 0, 0, R.string.clock_bold)
                    SliderRow(
                        stringResource(R.string.clock_weight), settings.clockWeight.coerceIn(0, 6).toFloat(), range = 0f..6f, steps = 5, padding = SliderPad,
                        label = { v -> val i = v.roundToInt().coerceIn(0, 6); weights[i].let { if (it != 0) stringResource(it) else "${ClockFonts.WEIGHTS[i]}" } },
                    ) { v -> if (v.roundToInt() != settings.clockWeight) set { it.copy(clockWeight = v.roundToInt().coerceIn(0, 6)) } }
                }
            }
            Label(R.string.clock_color)
            Tiles(ClockColor.entries, 4) { c, m ->
                PickTile(c == settings.clockColor, stringResource(c.label), m.testTag("color_${c.name}"), { set { it.copy(clockColor = c) } }) {
                    val dots = when (c) {
                        ClockColor.White -> listOf(Color.White)
                        ClockColor.Accent -> listOf(scheme.primaryFixedDim)
                        ClockColor.Tertiary -> listOf(scheme.tertiaryFixedDim)
                        ClockColor.Wallpaper -> listOf(scheme.primaryFixedDim, scheme.secondaryFixedDim, scheme.tertiaryFixedDim)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                        // White keeps a clear ring on a light sheet.
                        for (d in dots) Box(Modifier.size(24.dp).clip(CircleShape).background(d).border(1.dp, scheme.outline, CircleShape))
                    }
                }
            }
            Label(R.string.clock_show)
            val weather = weatherTile(settings, store, settings.clockWeather) { s, on -> s.copy(clockWeather = on) }
            Toggles(listOf(
                Toggle(settings.showDate, Icons.Rounded.Event, R.string.clock_show_date, "show_date") { on -> set { it.copy(showDate = on) } },
                Toggle(weather.first, Icons.Rounded.Cloud, R.string.clock_show_weather, "show_weather", onChange = weather.second),
                Toggle(settings.alarmReminder, Icons.Rounded.Alarm, R.string.clock_show_alarm, "show_alarm") { on -> set { it.copy(alarmReminder = on) } },
                Toggle(settings.clockSeconds, Icons.Rounded.Timelapse, R.string.clock_show_seconds, "show_seconds") { on -> set { it.copy(clockSeconds = on) } },
            ))
            if (settings.clockSeconds) {
                Label(R.string.seconds_style)
                Tiles(app.untitledlauncher.data.SecondsStyle.entries, 4) { st, m ->
                    PickTile(st == settings.secondsStyle, stringResource(st.label), m.testTag("seconds_${st.name}"), { set { it.copy(secondsStyle = st) } })
                }
            }
        }
    }
}

/** The pill, changed where it is: its place on home and the cards it goes through. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PillEditSheet(settings: LauncherSettings, store: Store, onDismiss: () -> Unit) {
    fun set(change: (LauncherSettings) -> LauncherSettings) = store.updateSettings(change)
    val context = LocalContext.current
    // The calendar card needs to read the calendar: asked for as it's turned on, off again if refused.
    fun calendar() = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
    // Shown on only once they can show something: the calendar read, the notifications let in.
    var calendarOk by remember { mutableStateOf(calendar()) }
    var notificationsOk by remember { mutableStateOf(app.untitledlauncher.system.Notifications.enabled(context)) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        calendarOk = calendar()
        notificationsOk = app.untitledlauncher.system.Notifications.enabled(context)
        onPauseOrDispose { }
    }
    val askCalendar = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        calendarOk = ok
        if (!ok) set { it.copy(stackEvents = false) }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), scrimColor = Color.Transparent, modifier = Modifier.testTag("pill_sheet")) {
        SheetColumn {
            BlockHead(BlockKind.Music, R.string.block_music)
            Label(R.string.pill_cards)
            val weather = weatherTile(settings, store, settings.stackWeather) { s, on -> s.copy(stackWeather = on) }
            // Untitled Notes' card: offered once Notes is there.
            val notesThere = remember { app.untitledlauncher.search.Content.notesPackage(context) != null }
            fun listen() { runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } }
            Toggles(listOfNotNull(
                // The song needs the notifications let in, as the notifications' card does.
                Toggle(settings.musicCard && notificationsOk, Icons.Rounded.MusicNote, R.string.pill_card_music, "card_music") { on ->
                    set { it.copy(musicCard = on) }
                    if (on && !notificationsOk) listen()
                },
                Toggle(settings.stackAlarm, Icons.Rounded.Alarm, R.string.pill_card_alarm, "card_alarm") { on -> set { it.copy(stackAlarm = on) } },
                Toggle(settings.stackEvents && calendarOk, Icons.Rounded.Event, R.string.pill_card_events, "card_events") { on ->
                    set { it.copy(stackEvents = on) }
                    if (on && !calendar()) askCalendar.launch(Manifest.permission.READ_CALENDAR)
                },
                Toggle(weather.first, Icons.Rounded.Cloud, R.string.pill_card_weather, "card_weather", onChange = weather.second),
                Toggle(settings.stackBattery, Icons.Rounded.BatteryChargingFull, R.string.pill_card_battery, "card_battery") { on -> set { it.copy(stackBattery = on) } },
                Toggle(settings.stackTorch, Icons.Rounded.FlashlightOn, R.string.pill_card_torch, "card_torch") { on -> set { it.copy(stackTorch = on) } },
                Toggle(settings.stackNotifications && notificationsOk, Icons.Rounded.Notifications, R.string.pill_card_notifications, "card_notifications") { on ->
                    set { it.copy(stackNotifications = on) }
                    if (on && !notificationsOk) listen()
                },
                if (notesThere) Toggle(settings.stackNotesApp, Icons.Rounded.Checklist, R.string.pill_card_notes_app, "card_notes_app", mark = io.github.untitledapps.kit.R.drawable.kit_app_notes) { on -> set { it.copy(stackNotesApp = on) } } else null,
            ))
            Label(R.string.pill_behavior)
            Toggles(listOf(
                Toggle(settings.musicAutoFold, Icons.Rounded.CloseFullscreen, R.string.pill_folds, "pill_folds") { on -> set { it.copy(musicAutoFold = on) } },
                Toggle(settings.stackUrgent, Icons.Rounded.PriorityHigh, R.string.stack_urgent, "pill_urgent") { on -> set { it.copy(stackUrgent = on) } },
            ))
        }
    }
}

/**
 * Whether weather shows on this block, and what a tap on its tile does: with the forecast off
 * in the settings, it turns it on (asking for the place if needed), rather than being greyed.
 */
@Composable
private fun weatherTile(settings: LauncherSettings, store: Store, here: Boolean, with: (LauncherSettings, Boolean) -> LauncherSettings): Pair<Boolean, (Boolean) -> Unit> {
    val turnOn = app.untitledlauncher.ui.settings.rememberWeatherOn(LocalContext.current.applicationContext as app.untitledlauncher.LauncherApp)
    return (here && settings.weather) to { on ->
        store.updateSettings { with(it, on) }
        if (on && !settings.weather) turnOn()
    }
}

private val TileGap = 4.dp
private val TilesCorner = 24.dp
private val SliderPad = PaddingValues(horizontal = 18.dp, vertical = 10.dp)

/** A sheet's title: the block's icon in a round, its name. */
@Composable
private fun BlockHead(kind: BlockKind, title: Int) = SheetHead(blockIcon(kind), stringResource(title), Modifier.padding(bottom = 4.dp))

/** [items] in rows of [columns] tiles of one width and one height, less of them a row with a big font. */
@Composable
internal fun <T> Tiles(items: List<T>, columns: Int, tile: @Composable (T, Modifier) -> Unit) {
    val n = if (LocalDensity.current.fontScale >= 1.3f) (columns + 1) / 2 else columns
    Column(Modifier.clip(RoundedCornerShape(TilesCorner)), verticalArrangement = Arrangement.spacedBy(TileGap)) {
        for (row in items.chunked(n)) Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(TileGap)) {
            for (t in row) tile(t, Modifier.weight(1f).fillMaxHeight())
            repeat(n - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** One of a few looks: a small drawing of it over its name. The one chosen is filled and rounder. */
@Composable
private fun PickTile(on: Boolean, label: String, modifier: Modifier, onClick: () -> Unit, art: (@Composable (Color) -> Unit)? = null) {
    val scheme = MaterialTheme.colorScheme
    val ground by animateColorAsState(if (on) scheme.primary else scheme.surfaceContainerHigh, MaterialTheme.motionScheme.fastEffectsSpec(), label = "tile")
    val ink by animateColorAsState(if (on) scheme.onPrimary else scheme.onSurface, MaterialTheme.motionScheme.fastEffectsSpec(), label = "tileInk")
    val corner by animateDpAsState(if (on) 22.dp else 6.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "tileCorner")
    Column(
        modifier.clip(RoundedCornerShape(corner.coerceAtLeast(0.dp))).background(ground)
            .selectable(on, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 48.dp).padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        if (art != null) Box(Modifier.height(34.dp), contentAlignment = Alignment.Center) { art(ink) }
        TileText(label, ink)
    }
}

/** On one line, a little smaller when it's long. */
@Composable
private fun TileText(text: String, color: Color, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.labelLarge
    Text(
        text, modifier, color = color, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis,
        autoSize = TextAutoSize.StepBased(minFontSize = (10f / LocalDensity.current.fontScale).sp, maxFontSize = style.fontSize),
    )
}

/** What a 36 dp round holds: an [icon], or an Untitled app's own logo ([mark]) in one color. */
@Composable
internal fun TileIcon(icon: ImageVector, mark: Int?, tint: Color) {
    // The logo has an app icon's margins round it: drawn larger, it's an icon's size.
    if (mark != null) Icon(androidx.compose.ui.res.painterResource(mark), null, Modifier.requiredSize(48.dp), tint = tint)
    else Icon(icon, null, Modifier.size(20.dp), tint = tint)
}

/** Something to add or do, on a tile as the [Toggles]'. */
@Composable
internal fun IconTile(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.clip(RoundedCornerShape(6.dp)).background(scheme.surfaceContainerHigh).clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 60.dp).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SheetIcon(icon)
        TileText(label, scheme.onSurface, Modifier.weight(1f))
    }
}

/** Something shown or not, on a tile: [onChange] gets what it becomes. [mark]: an app's own logo, in place of the icon. */
private class Toggle(val on: Boolean, val icon: ImageVector, val label: Int, val tag: String, val mark: Int? = null, val onChange: (Boolean) -> Unit)

/** Two by two: each with its icon in a round that turns square once on. */
@Composable
private fun Toggles(items: List<Toggle>) {
    val scheme = MaterialTheme.colorScheme
    val haptic = io.github.untitledapps.kit.components.rememberHaptics()
    // One alone takes the whole width.
    Tiles(items, if (items.size == 1) 1 else 2) { t, m ->
        val ground by animateColorAsState(if (t.on) scheme.secondaryContainer else scheme.surfaceContainerHigh, MaterialTheme.motionScheme.fastEffectsSpec(), label = "toggle")
        val ink by animateColorAsState(if (t.on) scheme.onSecondaryContainer else scheme.onSurfaceVariant, MaterialTheme.motionScheme.fastEffectsSpec(), label = "toggleInk")
        val dot by animateColorAsState(if (t.on) scheme.primary else scheme.surfaceContainerHighest, MaterialTheme.motionScheme.fastEffectsSpec(), label = "toggleDot")
        val corner by animateDpAsState(if (t.on) 22.dp else 6.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "toggleCorner")
        val round by animateDpAsState(if (t.on) 12.dp else 18.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "toggleRound")
        Row(
            m.testTag(t.tag).clip(RoundedCornerShape(corner.coerceAtLeast(0.dp))).background(ground)
                .toggleable(t.on, role = Role.Switch) { on -> haptic(if (on) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff); t.onChange(on) }
                .heightIn(min = 60.dp).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(36.dp).background(dot, RoundedCornerShape(round.coerceAtLeast(0.dp))), contentAlignment = Alignment.Center) {
                val tint = if (t.on) scheme.onPrimary else scheme.onSurfaceVariant
                TileIcon(t.icon, t.mark, tint)
            }
            TileText(stringResource(t.label), ink, Modifier.weight(1f))
        }
    }
}

/** The clock's kinds of digits, drawn small: solid, hollow, in dots. */
@Composable
private fun TypePreview(type: ClockType, color: Color) {
    if (type == ClockType.Dots) {
        // "12" on two grids of 3 by 5.
        Canvas(Modifier.size(38.dp, 26.dp)) {
            val step = size.height / 5
            for ((k, rows) in listOf(listOf(2, 6, 2, 2, 7), listOf(7, 1, 7, 4, 7)).withIndex()) for ((y, bits) in rows.withIndex()) for (x in 0 until 3) {
                if (bits shr (2 - x) and 1 == 1) drawCircle(color, step * 0.4f, Offset((k * 4 + x + 0.5f) * step, (y + 0.5f) * step))
            }
        }
        return
    }
    val density = LocalDensity.current
    Text(
        "12", color = color, maxLines = 1,
        style = androidx.compose.ui.text.TextStyle(
            // A drawing: the same size whatever the phone's text size.
            fontFamily = ClockFonts.family(), fontSize = with(density) { 30.dp.toSp() }, lineHeight = with(density) { 32.dp.toSp() },
            drawStyle = if (type == ClockType.Outline) Stroke(with(density) { 1.4.dp.toPx() }) else null,
        ),
        modifier = Modifier.clearAndSetSemantics { },
    )
}

/**
 * A sheet's content in the screen's lower part, scrolled, fading at its foot while there's more
 * below; taller on a small screen or with a big font, where half would show little. The status
 * bar above keeps the icons the wallpaper needs (the sheet's window would make them dark).
 */
@Composable
private fun SheetColumn(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val view = androidx.compose.ui.platform.LocalView.current
    val lightWallpaper = LocalLightWallpaper.current
    val dark = io.github.untitledapps.kit.theme.LocalIsDark.current
    androidx.compose.runtime.SideEffect {
        var v: android.view.ViewParent? = view.parent
        while (v != null && v !is androidx.compose.ui.window.DialogWindowProvider) v = v.parent
        (v as? androidx.compose.ui.window.DialogWindowProvider)?.window?.let { w ->
            androidx.core.view.WindowCompat.getInsetsController(w, w.decorView).apply {
                isAppearanceLightStatusBars = lightWallpaper
                // The navigation bar sits on the sheet: the app's theme, not the phone's.
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    val density = LocalDensity.current
    val screen = LocalWindowInfo.current.containerSize.height
    // Its handle and the navigation bar come on top: the clock above keeps a good share in sight.
    val share = if (density.fontScale >= 1.2f || with(density) { screen.toDp() } < 700.dp) 0.55f else 0.5f
    val max = with(density) { (screen * share).toDp() } - 48.dp
    val scroll = rememberScrollState()
    val fade = MaterialTheme.colorScheme.surfaceContainerLow
    Column(
        Modifier
            .heightIn(max = max)
            .drawWithContent {
                drawContent()
                // More below: the foot fades out, so the list reads as one that goes on.
                if (scroll.canScrollForward) {
                    val h = 32.dp.toPx()
                    // Lighter as the end comes: gone once there's nothing left below.
                    val left = ((scroll.maxValue - scroll.value) / h).coerceIn(0f, 1f)
                    drawRect(Brush.verticalGradient(listOf(Color.Transparent, fade.copy(alpha = fade.alpha * left)), startY = size.height - h, endY = size.height), topLeft = Offset(0f, size.height - h))
                }
            }
            .verticalScroll(scroll)
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        content = content,
    )
}

@Composable
private fun Label(res: Int) {
    Text(stringResource(res), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp, top = 18.dp, bottom = 8.dp).semantics { heading() })
}

/**
 * The home search bar's sheet, changed live on home: its look, its height (the kit's slider,
 * ticking at each step), a mic for voice search, and whether it stays at the top as home
 * scrolls (above the clock only). Its place is the block's own, moved or removed in edit mode.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SearchBarEditSheet(settings: LauncherSettings, store: Store, onTop: Boolean, onDismiss: () -> Unit) {
    fun set(change: (LauncherSettings) -> LauncherSettings) = store.updateSettings(change)
    val style = settings.barStyle()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), scrimColor = Color.Transparent, modifier = Modifier.testTag("bar_sheet")) {
        SheetColumn {
            BlockHead(BlockKind.Search, R.string.block_search)
            Label(R.string.bar_style)
            Tiles(app.untitledlauncher.data.SearchBarStyle.entries, 4) { st, m ->
                PickTile(st == style, stringResource(st.label), m.testTag("bar_${st.name}"), { set { it.copy(searchBarStyle = st, searchBarClear = false) } }) { ink ->
                    val shape = Modifier.size(56.dp, 22.dp).clip(CircleShape)
                    Box(when (st) {
                        app.untitledlauncher.data.SearchBarStyle.Filled -> shape.background(ink.copy(alpha = 0.75f))
                        app.untitledlauncher.data.SearchBarStyle.Clear -> shape.background(ink.copy(alpha = 0.18f))
                        app.untitledlauncher.data.SearchBarStyle.Outline -> shape.border(1.5.dp, ink, CircleShape)
                        app.untitledlauncher.data.SearchBarStyle.Tonal -> shape.background(MaterialTheme.colorScheme.secondaryContainer).border(1.dp, ink.copy(alpha = 0.3f), CircleShape)
                    })
                }
            }
            val names = mapOf(40 to R.string.bar_compact, 48 to R.string.clock_normal, 64 to R.string.bar_large)
            Column(Modifier.padding(top = 8.dp).clip(RoundedCornerShape(TilesCorner))) {
                SheetPart {
                    SliderRow(
                        stringResource(R.string.bar_height), ((settings.searchBarHeight.coerceIn(40, 64) - 40) / 4).toFloat(), range = 0f..6f, steps = 5, padding = SliderPad,
                        label = { v -> val h = 40 + v.roundToInt() * 4; names[h]?.let { stringResource(it) } ?: "$h dp" },
                    ) { v -> val h = 40 + v.roundToInt().coerceIn(0, 6) * 4; if (h != settings.searchBarHeight) set { it.copy(searchBarHeight = h) } }
                }
            }
            Label(R.string.clock_show)
            Toggles(listOfNotNull(
                Toggle(settings.searchBarMic, Icons.Rounded.Mic, R.string.bar_mic, "bar_mic_chip") { on -> set { it.copy(searchBarMic = on) } },
                if (onTop) Toggle(settings.searchBarFollows, Icons.Rounded.PushPin, R.string.bar_follows, "bar_follows") { on -> set { it.copy(searchBarFollows = on) } } else null,
            ))
        }
    }
}
