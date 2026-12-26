package app.untitledlauncher.ui.home

import androidx.compose.ui.graphics.luminance
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.untitledlauncher.search.AppEntry
import app.untitledlauncher.ui.components.rememberIconLook
import app.untitledlauncher.ui.components.AppIcon
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Edit
import android.app.AlarmManager
import android.content.ContentUris
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlin.math.roundToInt
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.untitledlauncher.R
import app.untitledlauncher.search.ofPackage
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.system.Launch
import app.untitledlauncher.weather.WeatherRepo
import java.util.Date

/*
 * The pill's other cards, open: the same container as the open music card (30 dp corners, the
 * card's color deep under it, a tap on the background folds it back), one head on every card
 * (what it is, two lines, its actions on the right: see TopRow), then what's more, all in view.
 */

private val Ink: Color @Composable @androidx.compose.runtime.ReadOnlyComposable get() = CardInk

/** Every open card's height, the song's included: swiping from one to the next moves nothing. */
internal val OpenHeight = 180.dp

@Composable
private fun OpenCard(onClose: () -> Unit, scrolls: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .height(OpenHeight)
            // A neutral ground: the color stays in the small shape at the head.
            .cardGround(RoundedCornerShape(30.dp), CardGround)
            .clickable(onClick = onClose)
            .padding(16.dp),
    ) {
        // The lists that go by themselves ([AutoScroll]) get the room left as it is, nothing to drag.
        if (!scrolls) {
            Column(Modifier.weight(1f).fillMaxWidth(), content = content)
            return@Column
        }
        // More than fits: it scrolls, fading out at the edge where there's more.
        val scroll = rememberScrollState()
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .fadeEnds(scroll)
                .verticalScroll(scroll),
            content = content,
        )
    }
}

/**
 * Every open card's head, the same on all: what it is on the left ([lead]: an icon, or the value
 * itself, big), two lines beside it, and its actions on the right, the main one filled, at the
 * same place on every card. What's under it fits without scrolling.
 */
@Composable
private fun TopRow(
    lead: @Composable () -> Unit,
    title: String,
    sub: String,
    bigTitle: Boolean = false,
    /** In place of [title] and [sub]. */
    middle: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        lead()
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            if (middle != null) middle()
            else {
                Text(
                    title, style = if (bigTitle) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                    color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                // A line each: a sub of two lines (a time, then an app) keeps both whole.
                if (sub.isNotBlank()) for (line in sub.lines()) Text(line, style = MaterialTheme.typography.bodySmall, color = Ink.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.pillMarquee())
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) { actions() }
    }
}

/** The icon at the head of a card. */
@Composable
private fun LeadIcon(icon: ImageVector, accent: Color, label: String? = null, onClick: (() -> Unit)? = null) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(accent)
            .let { if (onClick != null) it.clickable(onClickLabel = label, onClick = onClick) else it },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(24.dp), tint = inkOn(accent))
    }
}

/** A lesser action, beside the main one: its icon only, named for TalkBack. */
@Composable
private fun IconAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(Ink.copy(alpha = 0.16f)).clickable(onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(20.dp), tint = Ink) }
}

/** The main action, at the head's right: filled. */
@Composable
private fun Action(label: String, main: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier
            .height(40.dp)
            .clip(CircleShape)
            .background(if (main) Ink else Ink.copy(alpha = 0.16f))
            .clickable(onClick = onClick)
            .padding(PaddingValues(horizontal = if (tight()) 12.dp else 18.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (main) CardGround else Ink, maxLines = 1)
    }
}


/** By the calendar, not 24 hours on: the days the clocks change have 23 or 25. */
internal fun isTomorrow(at: Long, now: Long): Boolean =
    dayOf(at) == java.util.Calendar.getInstance().apply { timeInMillis = dayOf(now); add(java.util.Calendar.DAY_OF_YEAR, 1) }.timeInMillis

/** Little room for the words (a small screen, big text): the values at the head are smaller. */
@Composable
private fun tight(): Boolean {
    val d = androidx.compose.ui.platform.LocalDensity.current
    return with(d) { androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width.toDp() } / d.fontScale <= 320.dp
}

/** "Today", "Tomorrow" or the day's name. */
@Composable
internal fun dayName(at: Long, now: Long): String = when {
    DateUtils.isToday(at) -> stringResource(R.string.stack_today)
    isTomorrow(at, now) -> stringResource(R.string.stack_tomorrow)
    else -> DateFormat.format("EEEE", at).toString().replaceFirstChar { it.titlecase() }
}

/** How long until [at]: "in 40 min", "in 2 h 10". */
@Composable
private fun untilText(at: Long, now: Long): String {
    val mins = ((at - now) / 60_000L).toInt().coerceAtLeast(0)
    return alarmIn(mins)
}

/**
 * The next alarm: its time big, the day; under it, the time from now to it, its two ends named
 * (now, the alarm), how long between them written over the line.
 */
@Composable
internal fun AlarmOpen(c: StackCard.Alarm, settings: LauncherSettings?, onClose: () -> Unit) {
    val context = LocalContext.current
    val now by rememberMinuteClock()
    val fmt = DateFormat.getTimeFormat(context)
    val time = fmt.format(Date(c.at))
    OpenCard(onClose) {
        // The alarm itself, in the clock app, when the clock gave a screen to open: some give a
        // message instead, that they don't answer with anything to see.
        val show = remember(c.at) {
            context.getSystemService(AlarmManager::class.java).nextAlarmClock?.showIntent
                ?.takeIf { it.opensScreen() }
        }
        // Who set it: the clock, or another app ringing a reminder the alarm's way (a to-do app,
        // say). Said under the time, and its button carries that app's icon, so it's clear
        // where it leads.
        val source = remember(show) { show?.let { alarmSource(context, it) } }
        val look = settings?.let { rememberIconLook(it, 26.dp) }
        TopRow(
            lead = { Text(time, style = if (tight()) MaterialTheme.typography.titleLarge else MaterialTheme.typography.displaySmall, color = Ink, maxLines = 1) },
            title = dayName(c.at, now),
            // The app on a line of its own: after "in 2 h 10", "Untitled Notes" was cut short.
            sub = untilText(c.at, now) + (source?.takeIf { !it.isClock }?.let { "\n" + it.label } ?: ""),
        ) {
            if (show != null) {
                val label = source?.let { stringResource(R.string.stack_alarm_open_in, it.label) } ?: stringResource(R.string.stack_alarm_edit)
                if (source?.entry != null && look != null) AppAction(label, { openAlarm(context, show) }) { AppIcon(source.entry, look, 26.dp, badge = false) }
                else if (source?.icon != null) AppAction(label, { openAlarm(context, show) }) { androidx.compose.foundation.Image(source.icon, null, Modifier.size(26.dp).clip(CircleShape)) }
                else IconAction(Icons.Rounded.Edit, label) { openAlarm(context, show) }
            }
            Action(stringResource(R.string.stack_alarms), main = true) { Launch.alarms(context) }
        }
        val mins = ((c.at - now) / 60_000L).toInt().coerceAtLeast(0)
        Text(
            when { mins >= 60 -> stringResource(R.string.duration_hours, mins / 60, mins % 60); mins == 0 -> stringResource(R.string.alarm_any_moment); else -> stringResource(R.string.duration_minutes, mins) },
            style = MaterialTheme.typography.titleMedium, color = Ink,
            modifier = Modifier.fillMaxWidth().padding(top = 18.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(fmt.format(Date(now)), style = MaterialTheme.typography.labelMedium, color = Ink.copy(alpha = 0.7f))
            Box(Modifier.weight(1f).padding(horizontal = 10.dp).height(4.dp).clip(CircleShape).background(Ink.copy(alpha = 0.35f)))
            Icon(Icons.Rounded.Alarm, null, Modifier.size(16.dp), tint = Ink)
            Text(time, style = MaterialTheme.typography.labelMedium, color = Ink, modifier = Modifier.padding(start = 4.dp))
        }
    }
}

/**
 * The next event (its title, when, the way there), then the next three days under it, day by
 * day, going by on their own when they don't fit. The icon opens the calendar app; a line, its
 * event.
 */
@Composable
internal fun EventOpen(c: StackCard.Event, onClose: () -> Unit) {
    val context = LocalContext.current
    val now by rememberMinuteClock()
    val fmt = DateFormat.getTimeFormat(context)
    val span = "${fmt.format(Date(c.begin))} – ${fmt.format(Date(c.end))}"
    val sub = when {
        c.allDay -> "${dayName(c.begin, now)} · ${stringResource(R.string.stack_all_day)}"
        c.begin <= now -> stringResource(R.string.stack_event_now, fmt.format(Date(c.end)))
        else -> "${dayName(c.begin, now)} · $span"
    }
    fun open(e: StackCard.Event) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, e.id))
                    .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, e.begin)
                    .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, e.end)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.onFailure { Launch.calendar(context) }
    }
    OpenCard(onClose, scrolls = false) {
        TopRow(
            // The theme's accent, as on every card; it opens the calendar app.
            lead = { LeadIcon(Icons.Rounded.Event, cardDot(MaterialTheme.colorScheme), stringResource(R.string.stack_open_calendar)) { Launch.calendar(context) } },
            title = c.title.ifBlank { stringResource(R.string.stack_event_untitled) }, sub = sub,
        ) {
            if (c.location.isNotBlank()) IconAction(Icons.Rounded.Directions, stringResource(R.string.stack_directions)) {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(c.location))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
            Action(stringResource(R.string.stack_open), main = true) { open(c) }
        }
        val days = remember(c.later) { c.later.groupBy { dayStart(it.begin) }.toSortedMap() }
        if (days.isNotEmpty()) AutoScroll(Modifier.padding(top = 8.dp).weight(1f).fillMaxWidth()) {
            days.forEach { (day, events) ->
                Text(
                    dayName(day, now), style = MaterialTheme.typography.labelMedium, color = Ink.copy(alpha = 0.6f),
                    modifier = Modifier.padding(top = 4.dp, start = 2.dp),
                )
                events.forEach { e ->
                    Row(
                        Modifier.testTag("later").fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { open(e) }.padding(vertical = 3.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(e.color?.let { Color(it) } ?: Ink))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (e.allDay) stringResource(R.string.stack_all_day) else fmt.format(Date(e.begin)),
                            style = MaterialTheme.typography.labelLarge, color = Ink, maxLines = 1,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(e.title.ifBlank { stringResource(R.string.stack_event_untitled) }, style = MaterialTheme.typography.bodyMedium, color = Ink.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** Local midnight of [at]'s day. */
private fun dayStart(at: Long): Long = java.util.Calendar.getInstance().apply {
    timeInMillis = at; set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
}.timeInMillis

/**
 * A list that goes by on its own when it's longer than its room, the way the closed pill's
 * lines do: it waits 1.5 s, glides up at 20 dp a second (a little slower than the pill, to read
 * as it goes) until the last line has gone by, and the first comes back from below; 2 s still,
 * again, for as long as the card is open. It fades at the edges while it moves. If it fits, it
 * stays still. Nothing to drag: it's an overview.
 */
@Composable
internal fun AutoScroll(
    modifier: Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val gap = with(density) { 24.dp.toPx() }
    val speed = with(density) { 20.dp.toPx() }
    val fade = with(density) { 14.dp.toPx() }
    var room by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var length by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val over = room > 0 && length > room
    val offset = remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(over, length) {
        offset.snapTo(0f)
        if (!over) return@LaunchedEffect
        val loop = length + gap
        io.github.untitledapps.kit.components.endless {
            kotlinx.coroutines.delay(1_500)
            while (true) {
                offset.animateTo(loop, androidx.compose.animation.core.tween((loop / speed * 1000).toInt(), easing = androidx.compose.animation.core.LinearEasing))
                // The copy below is now where the list began: back to it, nothing seen to jump.
                offset.snapTo(0f)
                kotlinx.coroutines.delay(2_000)
            }
        }
    }
    Box(
        modifier
            .clipToBounds()
            .onSizeChanged { room = it.height }
            .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
            .drawWithCache {
                val head = Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = 0f, endY = fade)
                val foot = Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = size.height - fade, endY = size.height)
                onDrawWithContent {
                    drawContent()
                    if (over && offset.value > 0f) drawRect(head, blendMode = BlendMode.DstIn)
                    if (over) drawRect(foot, blendMode = BlendMode.DstIn)
                }
            },
    ) {
        Column(
            Modifier
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .graphicsLayer { translationY = -offset.value },
        ) {
            Column(Modifier.onSizeChanged { length = it.height }, verticalArrangement = verticalArrangement, content = content)
            if (over) {
                Spacer(Modifier.height(with(density) { gap.toDp() }))
                // The same list again, to come back in from below; TalkBack reads the first only.
                Column(Modifier.clearAndSetSemantics { }, verticalArrangement = verticalArrangement, content = content)
            }
        }
    }
}

/**
 * The weather now and the hours coming, all readable at once: the temperature and the sky on one
 * line with the forecast button, then the next hours side by side (fewer on a narrow screen or
 * with a large font), with the chance of rain when there's one.
 */
@Composable
internal fun WeatherOpen(c: StackCard.Weather, settings: LauncherSettings, onClose: () -> Unit) {
    val context = LocalContext.current
    val f = c.f
    val fahrenheit = WeatherRepo.fahrenheit(settings.tempUnit)
    val today = f.days.firstOrNull()
    var sheet by remember { mutableStateOf(false) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val wide = with(density) { androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width.toDp() }
    val hours = if (wide < 380.dp || density.fontScale >= 1.2f) 5 else 6
    OpenCard(onClose) {
        TopRow(
            lead = { Text(WeatherRepo.format(f.tempC, fahrenheit), style = if (tight()) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.displaySmall, color = Ink, maxLines = 1) },
            title = "", sub = "",
            middle = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LiveIcon(skyIcon(f.sky, f.isDay), null, Modifier.size(18.dp), tint = Ink)
                    Text(stringResource(f.sky.label), style = MaterialTheme.typography.titleMedium, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp))
                }
                if (today != null) Text(
                    stringResource(R.string.stack_weather_range, WeatherRepo.format(today.maxC, fahrenheit), WeatherRepo.format(today.minC, fahrenheit)),
                    style = MaterialTheme.typography.bodySmall, color = Ink.copy(alpha = 0.7f), maxLines = 1,
                )
            },
        ) { Action(stringResource(R.string.stack_forecast), main = true) { sheet = true } }
        // The next hours, side by side.
        val hour = remember { bestPattern(java.util.Locale.getDefault(), if (DateFormat.is24HourFormat(context)) "HH" else "ha") }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            f.hours.take(hours).forEach { h ->
                Column(Modifier.testTag("hour"), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(DateFormat.format(hour, h.time).toString(), style = MaterialTheme.typography.labelMedium, color = Ink.copy(alpha = 0.7f))
                    Icon(skyIcon(h.sky, h.isDay), null, Modifier.padding(vertical = 1.dp).size(20.dp), tint = Ink)
                    Text(WeatherRepo.format(h.tempC, fahrenheit), style = MaterialTheme.typography.titleSmall, color = Ink)
                    val rain = h.rainChance
                    Text(if (rain != null && rain >= 20) percentOf(rain) else " ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                }
            }
        }
    }
    if (sheet) WeatherSheet(f, fahrenheit) { sheet = false }
}

/**
 * The battery: its level big, whether it charges; the line from now to full, as the alarm's,
 * its ends named; under it, how fast it charges, how warm it is, how long is left.
 */
@Composable
internal fun BatteryOpen(c: StackCard.Battery, settings: LauncherSettings?, onClose: () -> Unit) {
    val context = LocalContext.current
    val b = c.b
    val fill = batteryFill(b)
    val sub = stringResource(if (b.charging) R.string.stack_battery_charging_sub else R.string.stack_battery_plug)
    OpenCard(onClose) {
        TopRow(
            lead = { BatteryGlyph(b, fill, BatteryGround, BoltInk, 44.dp, Modifier.testTag("battery_glyph"), RoundedCornerShape(14.dp)) },
            title = stringResource(R.string.stack_battery_level, b.level), sub = sub, bigTitle = true,
        ) {
            // One way in: phones send the saver's page and the usage's to the same battery screen.
            Action(stringResource(R.string.stack_battery_open), main = true) {
                runCatching { context.startActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    .onFailure { runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
            }
        }
        if (b.charging) {
            val fmt = DateFormat.getTimeFormat(context)
            Row(Modifier.fillMaxWidth().padding(top = 10.dp, start = 2.dp, end = 2.dp)) {
                Text(stringResource(R.string.battery_now), style = MaterialTheme.typography.labelMedium, color = Ink.copy(alpha = 0.7f))
                Spacer(Modifier.weight(1f))
                Text(
                    if (b.fullInMs > 0) stringResource(R.string.battery_full_at, fmt.format(Date(System.currentTimeMillis() + b.fullInMs))) else stringResource(R.string.stack_battery_level, 100),
                    style = MaterialTheme.typography.labelMedium, color = Ink.copy(alpha = 0.7f),
                )
            }
        }
        ChargeBar(b, fill, Modifier.padding(top = if (b.charging) 4.dp else 16.dp, start = 2.dp, end = 2.dp))
        val fahrenheit = settings?.let { WeatherRepo.fahrenheit(it.tempUnit) } ?: false
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (b.charging) {
                val w = b.watts
                Stat(
                    stringResource(when { w == null -> R.string.battery_charging_short; w >= 15f -> R.string.battery_fast; w >= 7.5f -> R.string.battery_normal; else -> R.string.battery_slow }),
                    if (w != null) stringResource(R.string.battery_watts, w.roundToInt().toString()) else stringResource(R.string.battery_speed),
                )
            }
            b.tempC?.let { Stat(WeatherRepo.format(it.toDouble(), fahrenheit), stringResource(R.string.battery_temp)) }
            if (b.charging) Stat(if (b.fullInMs > 0) durationText(b.fullInMs) else stringResource(R.string.battery_estimating), stringResource(R.string.battery_left))
            else {
                val saver = remember { context.getSystemService(android.os.PowerManager::class.java)?.isPowerSaveMode == true }
                Stat(stringResource(if (saver) R.string.battery_saver_on else R.string.battery_saver_off), stringResource(R.string.battery_saver))
            }
        }
    }
}

/** A figure on the battery's card: the value, what it is under it, in a soft tile. */
@Composable
private fun RowScope.Stat(value: String, label: String) {
    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(Ink.copy(alpha = 0.08f)).padding(horizontal = 10.dp, vertical = 5.dp)) {
        Text(value, style = MaterialTheme.typography.titleSmall, color = Ink, maxLines = 1, modifier = Modifier.pillMarquee())
        Text(label, style = MaterialTheme.typography.labelSmall, color = Ink.copy(alpha = 0.7f), maxLines = 1, modifier = Modifier.pillMarquee())
    }
}

/** The level as a bar; charging, a light runs along it, again and again, toward full. */
@Composable
private fun ChargeBar(b: BatteryNow, fill: Color, modifier: Modifier = Modifier) {
    val run = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    if (b.charging) androidx.compose.runtime.LaunchedEffect(Unit) {
        val start = androidx.compose.runtime.withFrameMillis { it }
        io.github.untitledapps.kit.components.endless {
            while (true) {
                run.floatValue = ((androidx.compose.runtime.withFrameMillis { it } - start) % 2600L) / 2600f
                kotlinx.coroutines.delay(1000L / 30)
            }
        }
    }
    Box(
        // 4 dp, as the alarm's line.
        modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Ink.copy(alpha = 0.22f))
            .drawWithContent {
                val w = size.width * b.level / 100f
                drawRect(fill, size = size.copy(width = w))
                if (b.charging) {
                    // Subtle: a hint of light running along, not a flash.
                    val sweep = if (fill.luminance() > 0.5f) Color.Black.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.32f)
                    // A soft light across the filled part, from its start to its end.
                    val x = w * FastOutSlowInEasing.transform(run.floatValue)
                    val glow = 28.dp.toPx()
                    drawRect(
                        // A light on a dark fill, a shade on a light one: white on the dark theme's
                        // light fill didn't show at all.
                        Brush.horizontalGradient(listOf(Color.Transparent, sweep, Color.Transparent), startX = x - glow, endX = x + glow),
                        size = size.copy(width = w),
                    )
                }
            },
    )
}

/**
 * The flashlight on: its brightness, on the same slider as the settings' (stops, a tick and a
 * click at each), when the phone lets it change; the switch off at the foot, by its name.
 */
@Composable
internal fun TorchOpen(torch: Torch, onClose: () -> Unit) {
    // The theme's accent, as on every card (it was the tertiary tone, kept from an older theme).
    val accent = cardDot(MaterialTheme.colorScheme)
    OpenCard(onClose) {
        TopRow(
            lead = { LeadIcon(Icons.Rounded.FlashlightOn, accent) },
            title = stringResource(R.string.stack_torch), sub = "",
        ) { Action(stringResource(R.string.stack_torch_off), main = true) { torch.off() } }
        if (torch.steps > 1) {
            // At most ten stops: a phone with many levels gets them spread over ten.
            val stops = torch.steps.coerceAtMost(10)
            fun levelAt(i: Int) = 1 + ((i * (torch.steps - 1)).toFloat() / (stops - 1)).roundToInt()
            fun stopOf(level: Int) = (((level - 1).toFloat() * (stops - 1)) / (torch.steps - 1)).roundToInt()
            var at by remember { mutableIntStateOf(stopOf(torch.level.value)) }
            io.github.untitledapps.kit.settings.SliderRow(
                stringResource(R.string.stack_torch_strength),
                value = at.toFloat(),
                range = 0f..(stops - 1).toFloat(),
                steps = stops - 2,
                label = { percentOf(((it.roundToInt() + 1) * 100f / stops).roundToInt()) },
                padding = PaddingValues(start = 2.dp, end = 2.dp, top = 14.dp),
                ink = Ink,
                valueColor = Ink,
            ) { v ->
                at = v.roundToInt()
                torch.strength(levelAt(at))
            }
        }
    }
}

/**
 * Opens the alarm in its clock app, through what the clock gave Android for it. Often a broadcast
 * the clock answers by opening its screen: allowed only if home lends it the right to (home is in
 * front, the clock isn't). Failing that, the clock's alarm list.
 */
private fun openAlarm(context: android.content.Context, show: android.app.PendingIntent) {
    val sent = runCatching {
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            val options = android.app.ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                .toBundle()
            show.send(context, 0, null, null, null, null, options)
        } else show.send()
    }.isSuccess
    if (!sent) Launch.alarms(context)
}

/**
 * The app that set the next alarm: its name, its icon, and whether it's the phone's clock. [entry]
 * is the app as the drawer has it, to draw its icon in the launcher's icon style.
 */
internal class AlarmSource(val label: String, val icon: androidx.compose.ui.graphics.ImageBitmap?, val isClock: Boolean, val entry: AppEntry? = null)

internal fun alarmSource(context: android.content.Context, show: android.app.PendingIntent): AlarmSource? {
    val pkg = show.creatorPackage ?: return null
    val pm = context.packageManager
    return runCatching {
        val info = pm.getApplicationInfo(pkg, 0)
        val clock = Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS).resolveActivity(pm)?.packageName
        val icon = runCatching { pm.getApplicationIcon(info).toBitmap(96, 96).asImageBitmap() }.getOrNull()
        val entry = (context.applicationContext as? app.untitledlauncher.LauncherApp)?.apps?.apps?.value?.ofPackage(pkg)
        AlarmSource(pm.getApplicationLabel(info).toString(), icon, pkg == clock, entry)
    }.getOrNull()
}

/** A lesser action that opens another app: that app's icon, named for TalkBack. */
@Composable
private fun AppAction(label: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(Ink.copy(alpha = 0.16f)).clickable(onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { icon() }
}

/** Whether sending it shows something: a screen, not a message its app may answer with nothing. */
internal fun android.app.PendingIntent.opensScreen(): Boolean = android.os.Build.VERSION.SDK_INT >= 31 && isActivity

/**
 * The notifications waiting: the latest three, one line each (its app, who or what, what it
 * says), a tap opens one; all of them in the system's shade.
 */
@Composable
internal fun NotesOpen(c: StackCard.Notes, settings: LauncherSettings?, onClose: () -> Unit) {
    val context = LocalContext.current
    val n = c.entries.size
    OpenCard(onClose, scrolls = false) {
        TopRow(
            lead = { LeadIcon(Icons.Rounded.Notifications, cardDot(MaterialTheme.colorScheme)) },
            title = stringResource(R.string.stack_notifications), sub = pluralStringResource(R.plurals.stack_notifications_count, n, n),
        ) { Action(stringResource(R.string.stack_notifications_all), main = true) { Launch.expandStatusBar(context, quickSettings = false) } }
        val look = settings?.let { rememberIconLook(it, 22.dp) }
        // All of them, going by on their own when they don't fit: an overview, nothing to drag.
        AutoScroll(Modifier.padding(top = 8.dp).weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            c.entries.forEach { e ->
                val app = c.apps[e.profileKey]
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).testTag("note_row")
                        .clickable { runCatching { e.contentIntent?.send(context, 0, null, null, null, null, Launch.pendingOptions()) } }
                        .padding(horizontal = 2.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // No dot: the card already lists its notifications.
                    if (app != null && look != null) AppIcon(app, look, 22.dp, badge = false)
                    else Icon(Icons.Rounded.Notifications, null, Modifier.size(22.dp), tint = Ink)
                    Spacer(Modifier.width(10.dp))
                    Text(e.title.ifBlank { app?.label.orEmpty() }, style = MaterialTheme.typography.labelLarge, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (e.text.isNotBlank()) Text(
                        "  " + e.text.lineSequence().first(), style = MaterialTheme.typography.bodyMedium, color = Ink.copy(alpha = 0.75f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** A percent the way the phone's language writes it: "20%" in English, "20 %" in French. */
@Composable
private fun percentOf(value: Int): String {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    return remember(locale) { java.text.NumberFormat.getPercentInstance(locale) }.format(value / 100.0)
}
