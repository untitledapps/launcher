package app.untitledlauncher.ui.home

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.togetherWith
import kotlinx.coroutines.launch
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import android.text.format.DateUtils
import androidx.compose.ui.graphics.asComposeRenderEffect
import app.untitledlauncher.system.Notifications as NotificationsService
import app.untitledlauncher.search.AppEntry
import app.untitledlauncher.search.Content
import app.untitledlauncher.system.NotesBoard
import app.untitledlauncher.system.NotesBoards
import androidx.compose.ui.layout.layout
import app.untitledlauncher.ui.components.AppIcon
import app.untitledlauncher.ui.components.rememberIconLook
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.basicMarquee
import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.untitledlauncher.LauncherApp
import app.untitledlauncher.R
import app.untitledlauncher.search.ofPackage
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.system.Launch
import app.untitledlauncher.ui.components.today
import app.untitledlauncher.weather.Forecast
import app.untitledlauncher.weather.WeatherRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Date
import kotlin.math.abs

/**
 * What the pill can show besides the song playing, one card at a time, swiped through. A card with
 * nothing to say (no alarm, no event) isn't there.
 */
@androidx.compose.runtime.Immutable
sealed interface StackCard {
    val key: String
    /**
     * How pressing it is now, 0 when it isn't: the most pressing comes to the front by itself,
     * then gives the place back.
     */
    fun priority(now: Long): Int = 0
    fun urgent(now: Long): Boolean = priority(now) > 0

    data object Music : StackCard { override val key = "music" }

    /** The flashlight left on: the first thing to say. */
    data object Torch : StackCard {
        override val key = "torch"
        override fun priority(now: Long) = 90
    }

    /** Charging (no hurry), or running low (pressing). */
    data class Battery(val b: BatteryNow) : StackCard {
        override val key = "battery"
        override fun priority(now: Long) = if (!b.charging && b.level <= LOW_BATTERY) 80 else 0
    }

    data class Alarm(val at: Long) : StackCard {
        override val key = "alarm$at"
        override fun priority(now: Long) = if (at - now in 0..URGENT_ALARM) 50 else 0
    }

    data class Weather(val f: Forecast) : StackCard { override val key = "weather" }

    /**
     * The notifications waiting, newest first, and the apps they came from (for their icons):
     * like the system's own pill, the app of the latest and how many.
     */
    data class Notes(val entries: List<NotificationsService.Entry>, val apps: Map<String, AppEntry>) : StackCard {
        override val key = "notifications"
    }

    /**
     * Untitled Notes: what's left to do and to buy, and the notes, its own icon on the card
     * ([icon]: the app as home has it, for its look).
     */
    data class NotesApp(val board: app.untitledlauncher.system.NotesBoard, val icon: AppEntry?) : StackCard {
        override val key = "untitled_notes"
        override fun priority(now: Long) = board.priority(now)
    }

    data class Event(
        val id: Long,
        val title: String,
        val begin: Long,
        val end: Long,
        val location: String = "",
        val color: Int? = null,
        /** What follows it over the next three days (today included), for the open card. */
        val later: List<Event> = emptyList(),
        /** On the whole day: [begin] is then that day's local midnight. */
        val allDay: Boolean = false,
    ) : StackCard {
        override val key = "event$id$begin"
        override fun priority(now: Long) = if (!allDay && begin - now in -URGENT_STARTED..URGENT_EVENT) 60 else 0
    }
}

internal const val LOW_BATTERY = 15
private const val URGENT_ALARM = 60 * 60_000L
private const val URGENT_EVENT = 30 * 60_000L
private const val URGENT_STARTED = 10 * 60_000L
private const val ALARM_AHEAD = 24 * 3_600_000L
/** How far ahead an event brings the card: a week. */
private const val EVENT_AHEAD = 7 * 24 * 3_600_000L
/** How far ahead the open card looks for its three days. */
private const val DAYS_AHEAD = 14

/** The cards for now, music first, read again each minute. */
@Composable
fun rememberStackCards(app: LauncherApp, settings: LauncherSettings, music: Boolean, open: Boolean = false): List<StackCard> {
    val context = LocalContext.current
    // Only what a chosen card needs is followed: the minute for the alarm and the event, the
    // battery, the notifications.
    val now = if (settings.stackAlarm || settings.stackEvents) rememberMinuteClock().value else 0L
    val forecast by app.weather.forecast.collectAsStateWithLifecycle()
    val alarm = remember(now, settings.stackAlarm) {
        if (settings.stackAlarm) Launch.nextAlarm(context)?.takeIf { it - now in 0..ALARM_AHEAD } else null
    }
    // The calendar is read again only when it changes, when home comes back, and each new day;
    // the minute only picks from what was read.
    val calendar by rememberCalendarChanges(settings.stackEvents)
    val day = if (settings.stackEvents) today(now) else 0L
    val coming by produceState(emptyList<StackCard.Event>(), calendar, day, settings.stackEvents) {
        // A sync writes many changes in a row: read once they've settled.
        if (calendar > 1) kotlinx.coroutines.delay(300L)
        value = if (settings.stackEvents) withContext(Dispatchers.IO) { comingEvents(context, ClockTime.now()) } else emptyList()
    }
    val event = remember(coming, now) { nextAndLater(coming.filter { it.end > now }, now) }
    val battery = if (settings.stackBattery) rememberBattery().value else null
    // Only what's worth a card: charging, or low. Its level changing doesn't remake the others.
    val power = battery?.takeIf { settings.stackBattery && it.worthACard() }
    val torchOn = settings.stackTorch && LocalTorch.current.on.value
    val notes = if (!settings.stackNotifications) null else {
        val all by NotificationsService.active.collectAsStateWithLifecycle()
        val installed by app.apps.apps.collectAsStateWithLifecycle()
        remember(all, installed) { notesCard(all, installed, context.packageName) }
    }
    val notesApp = if (!settings.stackNotesApp) null else {
        val installed by app.apps.apps.collectAsStateWithLifecycle()
        val pkg = remember(installed) { Content.notesPackage(context) }
        val changes by rememberNotesChanges(pkg)
        val board by produceState<NotesBoard?>(null, pkg, changes) {
            if (pkg == null) { value = null; return@produceState }
            // Notes writes a few changes in a row (a task done, its next date): read once they've settled.
            if (changes > 1) kotlinx.coroutines.delay(250L)
            value = withContext(Dispatchers.IO) { NotesBoards.read(context) }
        }
        // Open, its last line checked: the card stays, with its Undo, until it has folded.
        val held = heldWhile(open, board?.worthACard == true, MusicMotion.MILLIS.toLong())
        remember(board, installed, held) {
            board?.takeIf { held }?.let { b -> StackCard.NotesApp(b, installed.ofPackage(b.pkg)) }
        }
    }
    return remember(music, alarm, forecast, settings.stackWeather, settings.weather, event, power, torchOn, notes, notesApp) {
        stackCards(music, torchOn, alarm, event, power, forecast.takeIf { settings.stackWeather && settings.weather }, notes, notesApp)
    }
}

/** [wanted], or it was and the card is still [open] (or folding, for [foldMs]). */
@Composable
internal fun heldWhile(open: Boolean, wanted: Boolean, foldMs: Long): Boolean {
    var held by remember { mutableStateOf(false) }
    LaunchedEffect(open, wanted) {
        if (!wanted && !open && held) kotlinx.coroutines.delay(foldMs)
        if (wanted) held = true else if (!open) held = false
    }
    return wanted || held
}

/**
 * The notifications worth a card: what's left to read (not what's ongoing: music, downloads,
 * calls), not the launcher's own; none, no card.
 */
internal fun notesCard(all: List<NotificationsService.Entry>, installed: List<AppEntry>, own: String): StackCard.Notes? {
    val left = all.filter { !it.ongoing && it.app != own }
    if (left.isEmpty()) return null
    val wanted = left.mapTo(HashSet()) { it.profileKey }
    return StackCard.Notes(left, installed.filter { it.profileKey in wanted }.associateBy { it.profileKey })
}

/** Charging (until full), or running low: else the battery has nothing to say. */
internal fun BatteryNow.worthACard(): Boolean = (charging && level < 100) || level <= LOW_BATTERY

/** The cards in their order: the song, then what's on now, then what's coming, the weather last. */
internal fun stackCards(music: Boolean, torchOn: Boolean, alarm: Long?, event: StackCard.Event?, power: BatteryNow?, weather: Forecast?, notes: StackCard.Notes? = null, notesApp: StackCard.NotesApp? = null): List<StackCard> =
    buildList {
        if (music) add(StackCard.Music)
        if (torchOn) add(StackCard.Torch)
        if (alarm != null) add(StackCard.Alarm(alarm))
        event?.let { add(it) }
        notesApp?.let { add(it) }
        notes?.let { add(it) }
        power?.let { add(StackCard.Battery(it)) }
        weather?.let { add(StackCard.Weather(it)) }
    }

/** The most pressing card, or -1 if none is. On a tie, the first. */
internal fun urgentIndex(cards: List<StackCard>, now: Long): Int {
    var best = -1
    for (i in cards.indices) {
        val p = cards[i].priority(now)
        if (p > 0 && (best < 0 || p > cards[best].priority(now))) best = i
    }
    return best
}

/**
 * How far the stack's pages are turned from its cards, so the card on show ([shownKey], or if it
 * went, the one now at its place [shownAt]) stays on [page] when cards come and go.
 */
internal fun stackOffset(keys: List<String>, shownKey: String?, shownAt: Int, page: Int): Int {
    val n = keys.size
    if (n == 0) return 0
    val stay = keys.indexOf(shownKey).takeIf { it >= 0 } ?: shownAt.coerceIn(0, n - 1)
    return Math.floorMod(stay - page, n)
}

/** The card on [page] of the loop. */
internal fun cardAt(page: Int, offset: Int, n: Int): Int = if (n == 0) 0 else Math.floorMod(page + offset, n)

/**
 * With [n] cards, a [page] too near the start to go back from, moved to the middle of the loop
 * on the same card (a whole number of rounds on); null when it's fine where it is.
 */
internal fun loopPage(page: Int, n: Int): Int? =
    if (n > 1 && page < n) page + (LOOP / 2 - (LOOP / 2) % n) else null

/** The page nearest [page] that holds card [index]: the short way round. */
internal fun nearestPage(page: Int, index: Int, offset: Int, n: Int): Int {
    val ahead = Math.floorMod(index - cardAt(page, offset, n), n)
    return page + if (ahead <= n / 2) ahead else ahead - n
}

/**
 * The card the stack goes to by itself. Open, it's being read: it stays. Closed and left alone,
 * the most pressing card ([urgent]), else the first; swiped by hand, the one put there.
 */
internal fun stackTarget(open: Boolean, swiped: Boolean, urgent: Int, stay: Int): Int = when {
    open -> stay
    !swiped -> urgent.coerceAtLeast(0)
    else -> stay
}

/** Minutes, rounded up (never 0: "full in 0 min" says nothing). */
internal fun minutesLeft(ms: Long): Int = ((ms + 59_999L) / 60_000L).toInt().coerceAtLeast(1)

/** The ink that reads best on [ground]: near black or white, whichever stands out more. */
internal fun inkOn(ground: Color): Color {
    val g = ground.luminance() + 0.05f
    // Contrast against white (luminance 1) and against the near black one.
    val white = 1.05f / g
    val dark = g / (DarkInk.luminance() + 0.05f)
    return if (dark > white) DarkInk else Color.White
}

private val DarkInk = Color(0xFF1B1B1F)

/**
 * The theme's strong color in its light tone, the one that reads on the dark cards: primary in a
 * dark theme, its inverse in a light one.
 */
internal fun androidx.compose.material3.ColorScheme.lightAccent(): Color =
    if (primary.luminance() >= inversePrimary.luminance()) primary else inversePrimary

/**
 * The small round icon's color on a card: one for every card, the theme's light tone (what's
 * pressing comes to the front, it needn't change color too).
 */
internal fun cardDot(scheme: androidx.compose.material3.ColorScheme): Color =
    // On the light card, the theme's strong tone; on the dark one, its light tone.
    if (scheme.surface.luminance() < 0.5f) scheme.lightAccent() else if (scheme.primary.luminance() <= scheme.inversePrimary.luminance()) scheme.primary else scheme.inversePrimary

/**
 * The battery's fill, on its ground ([batteryGround]): on a dark theme the light tone, a light
 * red when low; on a light one the strong tone, a dark red.
 */
internal fun batteryFill(scheme: androidx.compose.material3.ColorScheme, b: BatteryNow): Color {
    val dark = scheme.surface.luminance() < 0.5f
    val low = !b.charging && b.level <= LOW_BATTERY
    val ground = batteryGround(scheme)
    return when {
        dark && low -> lightened(scheme.error, ground)
        dark -> scheme.lightAccent()
        low -> darkened(scheme.error, ground)
        else -> cardDot(scheme)
    }
}

/** [c], darkened just enough to stand out on [ground] and to carry white ink. */
internal fun darkened(c: Color, ground: Color): Color {
    for (step in 0..20) {
        val tone = androidx.compose.ui.graphics.lerp(c, Color.Black, step / 20f)
        if ((ground.luminance() + 0.05f) / (tone.luminance() + 0.05f) >= 4.5f) return tone
    }
    return Color.Black
}

/**
 * [c], whitened just enough to stand out on [ground] and to carry dark ink: a light theme's red
 * is dark, a dark theme's already light.
 */
internal fun lightened(c: Color, ground: Color): Color {
    for (step in 0..20) {
        val tone = androidx.compose.ui.graphics.lerp(c, Color.White, step / 20f)
        if ((tone.luminance() + 0.05f) / (ground.luminance() + 0.05f) >= 5f) return tone
    }
    return Color.White
}

/**
 * The pill's ground, open and closed: the theme's container, as Untitled Notes' widgets, so the
 * pill and the widgets beside it are one family.
 */
internal fun cardGround(scheme: androidx.compose.material3.ColorScheme): Color = scheme.surfaceContainer
internal val CardGround: Color
    @Composable @androidx.compose.runtime.ReadOnlyComposable get() = cardGround(MaterialTheme.colorScheme)

/** The cards' words: the theme's, as on Untitled Notes' widgets. */
internal val CardInk: Color
    @Composable @androidx.compose.runtime.ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurface

/** The empty part of the battery: the theme's highest container, as the widgets' tracks. */
internal fun batteryGround(scheme: androidx.compose.material3.ColorScheme): Color = scheme.surfaceContainerHighest
internal val BatteryGround: Color
    @Composable @androidx.compose.runtime.ReadOnlyComposable get() = batteryGround(MaterialTheme.colorScheme)

/** The dark card, kept by the song's (tinted by its cover) whatever the theme. */
internal val DarkCard = Color(0xFF16151B)

/**
 * The next event within the week (all-day ones too), with what follows it over the next three
 * days that have something, if calendars may be read.
 */
private fun comingEvents(context: Context, now: Long): List<StackCard.Event> {
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) return emptyList()
    return comingDays(context, now)
}

/**
 * A count that goes up each time the calendar changes and each time home comes back (the
 * permission may have just been given), while [on]: what reads the calendar reads it again then,
 * and not otherwise.
 */
/**
 * A count that goes up each time Untitled Notes ([pkg]) says its data changed, and each time home
 * comes back: the card reads Notes again then, and not otherwise.
 */
@Composable
private fun rememberNotesChanges(pkg: String?): androidx.compose.runtime.State<Int> {
    val context = LocalContext.current
    val n = remember { androidx.compose.runtime.mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleStartEffect(context, pkg) {
        if (pkg == null) return@LifecycleStartEffect onStopOrDispose { }
        n.intValue++
        val observer = object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { n.intValue++ }
        }
        runCatching { context.contentResolver.registerContentObserver(io.github.untitledapps.contract.NotesContract.contentUri(pkg), true, observer) }
        onStopOrDispose { runCatching { context.contentResolver.unregisterContentObserver(observer) } }
    }
    return n
}

@Composable
private fun rememberCalendarChanges(on: Boolean): androidx.compose.runtime.State<Int> {
    val context = LocalContext.current
    val n = remember { androidx.compose.runtime.mutableIntStateOf(0) }
    androidx.lifecycle.compose.LifecycleStartEffect(context, on) {
        if (!on) return@LifecycleStartEffect onStopOrDispose { }
        n.intValue++
        val observer = object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { n.intValue++ }
        }
        val allowed = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED
        if (allowed) runCatching { context.contentResolver.registerContentObserver(CalendarContract.CONTENT_URI, true, observer) }
        onStopOrDispose { runCatching { context.contentResolver.unregisterContentObserver(observer) } }
    }
    return n
}

/**
 * From [all] (sorted, none over): the first, if it begins within [EVENT_AHEAD], with the rest of
 * the first three days that have something (days with nothing are skipped, not counted).
 */
internal fun nextAndLater(all: List<StackCard.Event>, now: Long): StackCard.Event? {
    val next = all.firstOrNull()?.takeIf { it.begin <= now + EVENT_AHEAD } ?: return null
    val days = all.map { dayOf(it.begin) }.distinct().take(3).toSet()
    return next.copy(later = all.drop(1).filter { dayOf(it.begin) in days })
}

/**
 * What's on from now to [DAYS_AHEAD] days ahead (not over yet), all-day ones first in their
 * day, then by time; at most 60.
 */
private fun comingDays(context: Context, now: Long): List<StackCard.Event> {
    val today = java.util.Calendar.getInstance().apply {
        timeInMillis = now; set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
    }
    val from = today.timeInMillis
    val to = (today.clone() as java.util.Calendar).apply { add(java.util.Calendar.DAY_OF_YEAR, DAYS_AHEAD) }.timeInMillis
    // All-day events are kept at UTC midnight: a day early or late in the local day, so read wider.
    val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
        ContentUris.appendId(it, from - DateUtils.DAY_IN_MILLIS)
        ContentUris.appendId(it, to + DateUtils.DAY_IN_MILLIS)
    }.build()
    val proj = arrayOf(
        CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.END,
        CalendarContract.Instances.EVENT_LOCATION, CalendarContract.Instances.DISPLAY_COLOR, CalendarContract.Instances.ALL_DAY,
    )
    return runCatching {
        context.contentResolver.query(uri, proj, "${CalendarContract.Instances.VISIBLE} = 1", null, "${CalendarContract.Instances.BEGIN} ASC")?.use { c ->
            buildList {
                while (c.moveToNext()) {
                    val allDay = c.getInt(6) == 1
                    var begin = c.getLong(2)
                    var end = c.getLong(3)
                    if (allDay) { begin = localDay(begin); end = localDay(end) }
                    if (end <= now || begin >= to || (allDay && end <= from)) continue
                    // An all-day event begun before today shows today.
                    if (allDay && begin < from) begin = from
                    add(StackCard.Event(c.getLong(0), c.getString(1).orEmpty(), begin, end, c.getString(4).orEmpty(), if (c.isNull(5)) null else c.getInt(5), allDay = allDay))
                }
            }.sortedWith(compareBy({ dayOf(it.begin) }, { !it.allDay }, { it.begin })).take(60)
        }.orEmpty()
    }.getOrDefault(emptyList())
}

/** An all-day time (UTC midnight of its date) as the local midnight of that same date. */
private fun localDay(utc: Long): Long {
    val u = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = utc }
    return java.util.Calendar.getInstance().apply {
        clear(); set(u.get(java.util.Calendar.YEAR), u.get(java.util.Calendar.MONTH), u.get(java.util.Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

internal fun dayOf(at: Long): Long = java.util.Calendar.getInstance().apply {
    timeInMillis = at; set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
}.timeInMillis

/**
 * The cards side by side, one shown: a swipe goes to the next, dots under say where. With
 * [smart], one that turns urgent comes to the front, once; when it no longer is, the first comes
 * back.
 */
@Composable
fun StackPager(
    cards: List<StackCard>,
    smart: Boolean,
    memory: StackMemory,
    modifier: Modifier = Modifier,
    open: Boolean = false,
    /** Open, each card's height: the stack goes from one to the next with the swipe. */
    heights: List<androidx.compose.ui.unit.Dp>? = null,
    /** False while it leaves, the other one (open or closed) taking its place: it only fades. */
    active: Boolean = true,
    card: @Composable (StackCard) -> Unit,
) {
    val n = cards.size
    // Its own pages, from where the stack is: the open one and the closed one, of different
    // widths, are both there for the time of the motion.
    val pager = remember(memory) { androidx.compose.foundation.pager.PagerState(memory.page) { memory.pages } }
    // One card or more, the same loop: another one coming doesn't move the one shown, which would
    // start afresh (an open card lost its Undo, its tab, its sheet).
    val keys = cards.map { it.key }
    // Cards come and go (charging starts, a song ends): the pages turn so the card on show stays
    // on the page shown, in the same frame. Moved after, it'd flash another card first.
    val left = remember { intArrayOf(0) }
    val offset = remember(keys, active) { if (active) stackOffset(keys, memory.shownKey.value, memory.shownAt, pager.currentPage) else left[0] }
    left[0] = offset
    fun at(page: Int) = cardAt(page, offset, n)
    val shownAt = at(pager.currentPage)
    if (active) memory.page = pager.currentPage
    // The card on show is gone (the flashlight off, unplugged): kept over the others while it
    // fades, with the height it had, the next one already in its place under it.
    val before = remember { arrayOfNulls<StackCard>(1) }
    val leaving = remember { arrayOfNulls<StackCard>(1) }
    val drop = remember { floatArrayOf(0f) }
    val lastHeight = remember { floatArrayOf(0f) }
    before[0]?.let { b ->
        if (n > 0 && b.key !in keys) {
            leaving[0] = b
            drop[0] = if (heights != null) lastHeight[0] - heights[shownAt].value else 0f
        }
    }
    val gone = leaving[0]
    if (n > 0) { before[0] = cards[shownAt]; if (heights != null) lastHeight[0] = heights[shownAt].value }
    val stays = remember(gone) { androidx.compose.animation.core.Animatable(if (gone == null) 0f else 1f) }
    LaunchedEffect(gone) { if (gone != null) { stays.animateTo(0f, androidx.compose.animation.core.tween(LEAVE_MILLIS)); leaving[0] = null; drop[0] = 0f } }
    // Read now, not at the last composition: the stack may be on its way somewhere.
    fun nearest(index: Int) = nearestPage(pager.currentPage, index, offset, n)
    val now by rememberMinuteClock()
    // The most pressing card, if any is.
    val urgent = if (smart) urgentIndex(cards, now) else -1
    val urgentKey = cards.getOrNull(urgent)?.key
    var shownFor by memory.shownFor
    var shownKey by memory.shownKey
    var swiped by memory.swiped
    LaunchedEffect(pager) {
        pager.interactionSource.interactions.collect { if (it is androidx.compose.foundation.interaction.DragInteraction.Start) swiped = true }
    }
    LaunchedEffect(keys, urgentKey, active) {
        if (n == 0 || !active) return@LaunchedEffect
        // The card shown, where it is now; gone, the one that took its place (the next, or the
        // last), not whichever the pages now fall on.
        val stay = keys.indexOf(shownKey).takeIf { it >= 0 } ?: memory.shownAt.coerceAtMost(n - 1)
        // From one card to more: the pages start counting again from the first, at page 0, where
        // there's no going back. Moved to the middle of the loop, same card.
        loopPage(pager.currentPage, n)?.let { pager.scrollToPage(it) }
        // Open, it's read: nothing comes to the front by itself.
        // Something else turned pressing: it may come to the front, even after a swipe.
        if (!open && urgentKey != shownFor) { swiped = false; shownFor = urgentKey }
        val target = stackTarget(open, swiped, urgent, stay)
        if (at(pager.currentPage) != target) {
            // Under a card that fades out, at once: the fade is the motion.
            if (open || swiped || leaving[0] != null) pager.scrollToPage(nearest(target)) else pager.animateScrollToPage(nearest(target))
        }
        androidx.compose.runtime.snapshotFlow { pager.settledPage }.collect {
            shownKey = keys.getOrNull(at(it))
            memory.shownAt = at(it)
        }
    }
    SettleWhenResting(pager)
    Column(if (open) modifier.fillMaxWidth() else modifier.width(StackWidth), horizontalAlignment = Alignment.CenterHorizontally) {
        // By place, not by card: a song starting puts the music first, in front, where it belongs.
        Box(contentAlignment = Alignment.BottomCenter) {
        HorizontalPager(
            pager,
            // Swiping is liquid, closed or open: the card shrinks aside as the next one swells
            // from the edge, the two melting into each other on the way (a blur, then only the
            // solid kept).
            Modifier.fillMaxWidth().bleed(EdgeAir)
                .let { m -> if (heights != null && heights.size == n) m.followHeights(pager, heights, { drop[0] * stays.value }) { at(it) } else m }
                .graphicsLayer {
                    val m = (abs(pager.currentPageOffsetFraction) * 2f).coerceIn(0f, 1f)
                    renderEffect = if (m < 0.02f) null else gooEffect(m * 9.dp.toPx())
                },
            userScrollEnabled = n > 1,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = EdgeAir),
            pageSpacing = 8.dp,
            // Cards of different heights: the shorter sits at the foot, where the pill was.
            verticalAlignment = if (heights != null) Alignment.Bottom else Alignment.Top,
        ) { i ->
            // Alone, it isn't its own neighbor.
            if (n == 1 && i != pager.currentPage) return@HorizontalPager
            val c = cards.getOrNull(at(i)) ?: return@HorizontalPager
            // Open, the stack is as tall as the card shown, going to the next one's height with the swipe.
            Box(Modifier.graphicsLayer {
                val off = ((pager.currentPage - i) + pager.currentPageOffsetFraction).coerceIn(-1f, 1f)
                val d = abs(off)
                // The one leaving shrinks to nothing on its way out, the next swells from nothing
                // near the edge; drawn closer in than the pages are, they meet in the middle and
                // stay clear of the edges (where they'd be cut flat).
                // Never quite 0: a layer of no size at all can't tell where a touch falls, and the
                // cards beside took the taps of the one shown.
                val s = (1f - d).coerceAtLeast(0.001f)
                // Fully aside, not drawn at all: its shadow doesn't shrink with it, and left a grey dot.
                if (d > 0.99f) alpha = 0f
                scaleX = s; scaleY = s
                translationX = off * (size.width + 8.dp.toPx()) * 0.6f
            }) { card(c) }
        }
        if (gone != null && stays.value > 0f) Box(
            Modifier.fillMaxWidth().testTag("card_leaving").graphicsLayer { alpha = stays.value }
                // Only its picture: neither touched nor read out.
                .clearAndSetSemantics { }
                .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial).changes.forEach { it.consume() } } },
        ) { card(gone) }
        }
        val dots = remember { intArrayOf(n) }
        if (n > 1) dots[0] = n
        androidx.compose.animation.AnimatedVisibility(n > 1) {
            Row(Modifier.padding(top = 6.dp).animateContentSize(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(dots[0]) { i -> PagerDot(shownAt == i) }
            }
        }
    }
}

/**
 * At rest between two pages (its motion cut short by a card coming or going, say), the pager goes
 * on to the nearest: left there, the cards stay melted into each other, a blur off to one side.
 */
@Composable
internal fun SettleWhenResting(pager: androidx.compose.foundation.pager.PagerState) {
    LaunchedEffect(pager) {
        while (true) {
            androidx.compose.runtime.snapshotFlow { !pager.isScrollInProgress && abs(pager.currentPageOffsetFraction) > 0.001f }.first { it }
            // Another motion may be taking over this very moment: its turn first.
            kotlinx.coroutines.delay(60)
            if (pager.isScrollInProgress) continue
            try {
                pager.animateScrollToPage(pager.currentPage)
            } catch (e: kotlinx.coroutines.CancellationException) {
                // A finger or another motion took it: followed again, unless this is leaving.
                currentCoroutineContext().ensureActive()
            }
        }
    }
}

/**
 * The stack's height, from the card shown to the next one's with the swipe ([heights], by card;
 * [cardOf] gives a page's card): read as it's laid out, so a swipe lays out again, nothing more.
 */
private fun Modifier.followHeights(pager: androidx.compose.foundation.pager.PagerState, heights: List<androidx.compose.ui.unit.Dp>, more: () -> Float, cardOf: (Int) -> Int): Modifier =
    layout { m, c ->
        // [more]: what is left of the height of a card that is going.
        val h = (swipeHeight(heights, cardOf, pager.currentPage, pager.currentPageOffsetFraction) + more().dp).roundToPx().coerceIn(c.minHeight, c.maxHeight)
        val p = m.measure(c.copy(minHeight = h, maxHeight = h))
        layout(p.width, h) { p.place(0, 0) }
    }

/** On [page], [fraction] of the way to the next page (or the one before, below 0): its height, between the two cards'. */
internal fun swipeHeight(heights: List<androidx.compose.ui.unit.Dp>, cardOf: (Int) -> Int, page: Int, fraction: Float): androidx.compose.ui.unit.Dp {
    val here = heights[cardOf(page)]
    if (fraction == 0f) return here
    val there = heights[cardOf(if (fraction > 0f) page + 1 else page - 1)]
    return androidx.compose.ui.unit.lerp(here, there, abs(fraction).coerceAtMost(1f))
}

/** One of the pager's dots: its own scope, so its growing doesn't compose the whole pager again. */
@Composable
private fun PagerDot(on: Boolean) {
    val w by androidx.compose.animation.core.animateDpAsState(if (on) 14.dp else 5.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "dot")
    Box(Modifier.width(w).height(5.dp).clip(CircleShape).background(Color.White.copy(alpha = if (on) 0.95f else 0.4f)))
}

private const val LOOP = 10_000

/**
 * Where the stack is, kept by the pill while a card is open (the stack is gone meanwhile): it
 * comes back on the card it was on.
 */
class StackMemory {
    /** The page shown, in a loop of [pages]: a multiple of 1 to 4 cards, it starts on the first. */
    var page = LOOP / 2 - (LOOP / 2) % 12
    val pages = LOOP
    /** The urgent card last brought to the front. */
    val shownFor = mutableStateOf<String?>(null)
    /** The card on show, by what it is: cards coming and going around it don't move it. */
    val shownKey = mutableStateOf<String?>(null)
    /** Swiped by hand: the stack stays where it was put (until something else turns urgent). */
    val swiped = mutableStateOf(false)
    /** Where the card shown was, by place: for when it goes. */
    var shownAt = 0
}

/**
 * Blurs, then keeps only what's solid enough, crisp: shapes near each other melt into one, like
 * drops. Android 12 and later; before, the cards only shrink and swell.
 */
internal fun gooEffect(radius: Float): androidx.compose.ui.graphics.RenderEffect? {
    if (android.os.Build.VERSION.SDK_INT < 31) return null
    return android.graphics.RenderEffect.createColorFilterEffect(
        GooThreshold,
        android.graphics.RenderEffect.createBlurEffect(radius, radius, android.graphics.Shader.TileMode.DECAL),
    ).asComposeRenderEffect()
}

/** The goo's sharpening: alpha pushed hard, so blurred shapes meet with a clean edge. Made once. */
private val GooThreshold by lazy {
    android.graphics.ColorMatrixColorFilter(
        android.graphics.ColorMatrix(
            floatArrayOf(
                1f, 0f, 0f, 0f, 0f,
                0f, 1f, 0f, 0f, 0f,
                0f, 0f, 1f, 0f, 0f,
                0f, 0f, 0f, 14f, -6f * 255f,
            ),
        ),
    )
}

/** A loop: past the last card comes the first again (many pages, one card each, by place). */
@Composable
fun rememberStackMemory(): StackMemory = remember { StackMemory() }

/** The pill's width: the system's own pill (192 x 56 dp, as measured on the lock screen), so both read as one. */
internal val StackWidth = 192.dp

/** The pill's two lines, sized like the system's pill: the title bold, the line under it a touch smaller. */
@Composable
internal fun pillTitle() = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp, lineHeight = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)

@Composable
internal fun pillSub() = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 16.sp)

/**
 * The pill's title and the line under it. Too long, they scroll by, a few times then rest (no
 * endless motion on home), and again when the text changes.
 */
@Composable
internal fun PillLines(title: String, sub: String?, ink: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, style = pillTitle(), color = ink, maxLines = 1, modifier = Modifier.pillMarquee())
        if (!sub.isNullOrBlank()) Text(sub, style = pillSub(), color = ink.copy(alpha = 0.9f), maxLines = 1, modifier = Modifier.pillMarquee())
    }
}

/**
 * Scrolls by, fading out at both ends rather than cut there. The fades are in the empty room each
 * side of the line, where a text at rest (or a short one) never is: its first letter stays whole.
 */
internal fun Modifier.pillMarquee() = this
    .bleed(MarqueeFade)
    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
    .drawWithCache {
        val at = MarqueeFade.toPx() / size.width.coerceAtLeast(1f)
        val fade = androidx.compose.ui.graphics.Brush.horizontalGradient(0f to Color.Transparent, at to Color.Black, 1f - at to Color.Black, 1f to Color.Transparent)
        onDrawWithContent { drawContent(); drawRect(fade, blendMode = androidx.compose.ui.graphics.BlendMode.DstIn) }
    }
    .basicMarquee(iterations = 3, initialDelayMillis = 1500, repeatDelayMillis = 2000)
    .padding(horizontal = MarqueeFade)

/** How wide the scrolling text's fades are: the room between it and the icon. */
private val MarqueeFade = 8.dp

/** A card of the pill that isn't the song: a round icon, two lines, the same size as the music's. */
@Composable
private fun InfoCard(icon: ImageVector?, title: String, sub: String, onClick: () -> Unit, modifier: Modifier = Modifier, motion: DotMotion = DotMotion.None, cue: Any? = null, art: (@Composable () -> Unit)? = null) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .cardGround(CircleShape, CardGround)
            .then(modifier)
            .clickable(onClick = onClick)
            .padding(start = 13.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Colour only in the small round icon, the same on every card: the theme's light tone,
        // the one that reads on the dark card whatever the wallpaper made of the theme.
        val dot = cardDot(scheme)
        if (art != null) art() else Box(Modifier.testTag("card_dot").size(28.dp).dotMotion(motion, cue, dot), contentAlignment = Alignment.Center) {
            Box(Modifier.matchParentSize().clip(CircleShape).background(dot))
            if (icon != null) LiveIcon(icon, null, Modifier.size(17.dp).iconMotion(motion, cue), tint = inkOn(dot))
        }
        Spacer(Modifier.width(8.dp))
        // A new title rolls in from below (a notification more, a new reading).
        androidx.compose.animation.AnimatedContent(
            title, Modifier.weight(1f),
            transitionSpec = {
                (androidx.compose.animation.slideInVertically(spring(0.8f, 380f)) { it / 2 } + androidx.compose.animation.fadeIn())
                    .togetherWith(androidx.compose.animation.slideOutVertically(spring(0.8f, 380f)) { -it / 2 } + androidx.compose.animation.fadeOut())
            },
            label = "cardTitle",
        ) { t -> PillLines(t, sub, CardInk) }
        Spacer(Modifier.width(6.dp))
    }
}

/** How long until [at], "in 40 min" or "in 2 h 10". */
@Composable
private fun inText(at: Long, now: Long): String {
    val mins = ((at - now) / 60_000L).toInt().coerceAtLeast(0)
    return alarmIn(mins)
}

@Composable
internal fun AlarmCard(c: StackCard.Alarm, onOpen: () -> Unit) {
    val context = LocalContext.current
    val now by rememberMinuteClock()
    val time = DateFormat.getTimeFormat(context).format(Date(c.at))
    // The bell swings as the card comes, and once a minute in the last hour.
    InfoCard(Icons.Rounded.Alarm, stringResource(R.string.stack_alarm, time), inText(c.at, now), onOpen, motion = DotMotion.Swing, cue = if (c.at - now <= 3_600_000L) now else null)
}

/**
 * When it is, on one line: "now · until 14:30", "06:00 · in 40 min" today, "Tomorrow · 06:00"
 * later, "Tuesday · All day" for a whole day.
 */
@Composable
internal fun eventWhen(c: StackCard.Event, now: Long, fmt: java.text.DateFormat): String = when {
    c.allDay -> "${dayName(c.begin, now)} · ${stringResource(R.string.stack_all_day)}"
    c.begin <= now -> stringResource(R.string.stack_event_now, fmt.format(Date(c.end)))
    android.text.format.DateUtils.isToday(c.begin) -> "${fmt.format(Date(c.begin))} · ${inText(c.begin, now)}"
    else -> "${dayName(c.begin, now)} · ${fmt.format(Date(c.begin))}"
}

@Composable
internal fun EventCard(c: StackCard.Event, onOpen: () -> Unit) {
    val context = LocalContext.current
    val now by rememberMinuteClock()
    val fmt = DateFormat.getTimeFormat(context)
    val sub = eventWhen(c, now, fmt)
    // The page lifts as the card comes; in the last half hour, a ring leaves the dot every 3 s.
    val soon = !c.allDay && c.begin > now && c.begin - now <= 30 * 60_000L
    InfoCard(Icons.Rounded.Event, c.title.ifBlank { stringResource(R.string.stack_event_untitled) }, sub, onOpen, motion = if (soon) DotMotion.LiftAndCall else DotMotion.Lift)
}

@Composable
internal fun WeatherCard(c: StackCard.Weather, settings: LauncherSettings, onOpen: () -> Unit) {
    val f = c.f
    val fahrenheit = WeatherRepo.fahrenheit(settings.tempUnit)
    val today = f.days.firstOrNull()
    val sub = if (today != null) stringResource(R.string.stack_weather_range, WeatherRepo.format(today.maxC, fahrenheit), WeatherRepo.format(today.minC, fahrenheit)) else ""
    InfoCard(skyIcon(f.sky, f.isDay), "${WeatherRepo.format(f.tempC, fahrenheit)} · ${stringResource(f.sky.label)}", sub, onOpen)
}

/** "45 min" or "1 h 10": how long, plainly. */
@Composable
internal fun durationText(ms: Long): String {
    val mins = minutesLeft(ms)
    return if (mins >= 60) stringResource(R.string.duration_hours, mins / 60, mins % 60) else stringResource(R.string.duration_minutes, mins)
}

/**
 * What the battery's card says under its title: when it'll be full, if Android knows. Else,
 * [open] (the title being only the level), that it charges; closed (the title says so), that
 * it's plugged in.
 */
@Composable
internal fun batterySub(b: BatteryNow, open: Boolean): String = when {
    b.charging && b.fullInMs > 0 -> stringResource(R.string.stack_battery_full_in, durationText(b.fullInMs))
    b.charging -> stringResource(if (open) R.string.stack_battery_charging_sub else R.string.stack_battery_plugged)
    else -> stringResource(R.string.stack_battery_plug)
}

@Composable
internal fun batteryTitle(b: BatteryNow): String =
    stringResource(if (b.charging) R.string.stack_battery_charging else R.string.stack_battery_low, b.level)

@Composable
internal fun batteryFill(b: BatteryNow): Color = batteryFill(MaterialTheme.colorScheme, b)

@Composable
internal fun BatteryCard(c: StackCard.Battery, onOpen: () -> Unit) {
    // Just plugged in: a wave of the level's color fills the card up to the level, sways, calms,
    // then fades away, back to the dark card. Once per plugging, not each time home shows.
    val fill = batteryFill(c.b)
    val glow = remember { androidx.compose.animation.core.Animatable(0f) }
    val time = remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    androidx.compose.runtime.LaunchedEffect(c.b.charging) {
        if (!ChargeWave.play(c.b.charging)) return@LaunchedEffect
        kotlinx.coroutines.coroutineScope {
            val start = androidx.compose.runtime.withFrameMillis { it }
            val frames = launch { io.github.untitledapps.kit.components.endless { while (true) androidx.compose.runtime.withFrameMillis { time.longValue = it - start } } }
            glow.animateTo(1f, androidx.compose.animation.core.tween(500))
            kotlinx.coroutines.delay(2_200)
            glow.animateTo(0f, androidx.compose.animation.core.tween(1_400))
            frames.cancel()
        }
    }
    val wave = remember { androidx.compose.ui.graphics.Path() }
    val ground = Modifier.drawBehind {
        val g = glow.value
        if (g <= 0f) return@drawBehind
        val t = time.longValue / 1000f
        // The swell calms as it goes: wide at first, nearly still by the end.
        val amp = 5.dp.toPx() * (1f - (t / 3f).coerceIn(0f, 0.85f))
        val edge = size.width * (c.b.level / 100f).coerceIn(0.08f, 1f)
        wave.reset()
        wave.moveTo(0f, 0f)
        var y = 0f
        while (y <= size.height) {
            wave.lineTo(edge + amp * kotlin.math.sin(y / size.height * 2f * Math.PI.toFloat() + t * 4f), y)
            y += 2f
        }
        wave.lineTo(0f, size.height)
        wave.close()
        drawPath(wave, fill.copy(alpha = 0.32f * g))
    }
    // On a dark ground, the level in color, the bolt in white: readable however full.
    InfoCard(null, batteryTitle(c.b), batterySub(c.b, open = false), onOpen, ground) {
        BatteryGlyph(c.b, batteryFill(c.b), BatteryGround, BoltInk, 28.dp)
    }
}


/** The bolt over the battery's level: white on the dark card, dark on the light one (the level is a light tone either way). */
internal val BoltInk: Color
    @Composable @androidx.compose.runtime.ReadOnlyComposable get() = if (io.github.untitledapps.kit.theme.LocalIsDark.current) Color.White else Color(0xFF1B1B1F)

/** The wave plays when plugging in, not each time the card shows: once per plug. */
internal object ChargeWave {
    private var played = false
    /** Each battery reading: unplugged, the next plug plays again. */
    fun read(charging: Boolean) { if (!charging) played = false }
    /** Whether the card, charging, plays the wave now (then not again until unplugged). */
    fun play(charging: Boolean): Boolean {
        if (!charging || played) return false
        played = true
        return true
    }
}

/** Like the system's pill: how many are waiting, and from which apps. */
@Composable
internal fun NotesCard(c: StackCard.Notes, onOpen: () -> Unit) {
    val n = c.entries.size
    // How many, then from which apps, newest first: by their name on home, else the system's.
    val pm = LocalContext.current.packageManager
    val from = remember(c) {
        c.entries.distinctBy { it.app }.joinToString(", ") { e ->
            val p = e.app
            c.apps[e.profileKey]?.label ?: runCatching { pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString() }.getOrDefault(p.substringAfterLast('.'))
        }
    }
    // The bell rings with each new one.
    val newest = c.entries.maxOfOrNull { it.time }
    InfoCard(Icons.Rounded.Notifications, pluralStringResource(R.plurals.stack_notifications_count, n, n), from, onOpen, motion = DotMotion.Ring, cue = newest)
}

/**
 * Untitled Notes, closed: its own icon, the task that matters most now (late, or due today, else
 * the first to do) and what's left; nothing to do, how many notes.
 */
@Composable
internal fun NotesAppCard(c: StackCard.NotesApp, settings: LauncherSettings?, onOpen: () -> Unit) {
    val context = LocalContext.current
    val now by rememberMinuteClock()
    val b = c.board
    val lead = remember(b, now) { b.lead(now) }
    val fmt = DateFormat.getTimeFormat(context)
    val left = buildList {
        if (b.tasksOn && b.tasksLeft > 0) add(pluralStringResource(R.plurals.notes_card_tasks_count, b.tasksLeft, b.tasksLeft))
        if (b.groceriesOn && b.groceriesLeft > 0) add(pluralStringResource(R.plurals.notes_card_groceries_count, b.groceriesLeft, b.groceriesLeft))
    }.joinToString(" · ")
    val item = lead.item
    val at = item?.reminderAt
    val title = item?.title?.ifBlank { null } ?: stringResource(R.string.notes_card_nothing)
    val sub = when {
        at != null && lead.late -> stringResource(R.string.notes_card_late, whenText(at, now, fmt))
        at != null -> listOf(whenText(at, now, fmt), left).filter { it.isNotEmpty() }.joinToString(" · ")
        left.isNotEmpty() -> left
        else -> pluralStringResource(R.plurals.notes_card_notes_count, b.notesCount, b.notesCount)
    }
    val look = settings?.let { rememberIconLook(it, 28.dp) }
    val icon = c.icon
    InfoCard(
        Icons.Rounded.Checklist, title, sub, onOpen,
        // The app's own icon, in home's look: the card says at once whose it is.
        art = if (icon != null && look != null) ({ Box(Modifier.testTag("card_dot").size(28.dp)) { AppIcon(icon, look, 28.dp, badge = false) } }) else null,
    )
}

/** The flashlight on: a tap on the card turns it off. */
@Composable
internal fun TorchCard(torch: Torch) {
    InfoCard(Icons.Rounded.FlashlightOn, stringResource(R.string.stack_torch), stringResource(R.string.stack_torch_hint), { torch.off() }, motion = DotMotion.Halo)
}

/** The flashlight, for the pill: read once for home. */
val LocalTorch = androidx.compose.runtime.staticCompositionLocalOf<Torch> { error("No torch") }

/** How a card's round icon moves: once as the card comes (and on [cue]), or for as long as it shows. */
internal enum class DotMotion { None, Swing, Ring, Lift, LiftAndCall, Halo }

/** A damped swing: [a] degrees at first, gone in about 1.6 s. */
private fun swing(t: Float, a: Float, w: Float): Float = if (t < 0f || t > 1.6f) 0f else a * kotlin.math.exp(-t * 3.2f) * kotlin.math.sin(t * w)

/**
 * The time since the card came or [cue] changed, by frames, for [forMs] (null: for as long as it
 * shows). For as long as it shows, the frames come [gap] ms apart at most, and [rest] says how
 * long nothing moves from a given time (then no frame is asked for at all).
 */
@Composable
private fun motionTime(on: Boolean, cue: Any?, forMs: Long?, gap: Long = 0L, rest: (Long) -> Long = { 0L }): androidx.compose.runtime.State<Long> {
    val t = remember { androidx.compose.runtime.mutableLongStateOf(-1L) }
    androidx.compose.runtime.LaunchedEffect(on, cue) {
        if (!on) { t.longValue = -1L; return@LaunchedEffect }
        val start = androidx.compose.runtime.withFrameMillis { it }
        if (forMs == null) io.github.untitledapps.kit.components.endless {
            while (true) {
                val idle = rest(t.longValue.coerceAtLeast(0L))
                kotlinx.coroutines.delay(maxOf(gap, idle))
                androidx.compose.runtime.withFrameMillis { t.longValue = it - start }
            }
        } else {
            while (t.longValue < forMs) androidx.compose.runtime.withFrameMillis { t.longValue = it - start }
            t.longValue = -1L
        }
    }
    return t
}

/** The icon's own move: the bell swings or rings from its top, the page lifts. */
@Composable
private fun Modifier.iconMotion(motion: DotMotion, cue: Any?): Modifier {
    val once = motion == DotMotion.Swing || motion == DotMotion.Ring || motion == DotMotion.Lift || motion == DotMotion.LiftAndCall
    val t by motionTime(once, cue, 1_600L)
    return graphicsLayer {
        val s = t / 1000f
        if (t < 0) return@graphicsLayer
        when (motion) {
            DotMotion.Swing -> { transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.3f); rotationZ = swing(s - 0.2f, 16f, 22f) }
            DotMotion.Ring -> { transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.1f); rotationZ = swing(s - 0.2f, 20f, 26f) }
            DotMotion.Lift, DotMotion.LiftAndCall -> translationY = -kotlin.math.max(0f, kotlin.math.sin((s * 4f).coerceAtMost(Math.PI.toFloat()))) * 2.5.dp.toPx()
            else -> Unit
        }
    }
}

/** Around the dot: a ring leaving it every 3 s (an event about to begin), or a breathing halo (the torch on). */
@Composable
private fun Modifier.dotMotion(motion: DotMotion, cue: Any?, dot: Color): Modifier {
    val going = motion == DotMotion.LiftAndCall || motion == DotMotion.Halo
    // The ring: 30 frames a second while it leaves the dot (1.4 s), none in the 1.6 s it rests.
    // The halo breathes slowly: 20 a second.
    val t by motionTime(going, cue, null, gap = if (motion == DotMotion.Halo) 50L else 33L, rest = { ms -> ringRest(motion, ms) })
    return drawWithCache {
        val r = size.minDimension / 2
        val ring = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx())
        // Made once, at its widest; each frame scales it and sets how strong it shows.
        val wide = r * 1.9f
        val halo = Brush.radialGradient(listOf(dot, Color.Transparent), Offset.Zero, wide)
        onDrawBehind {
            if (t < 0) return@onDrawBehind
            val s = t / 1000f
            if (motion == DotMotion.LiftAndCall) {
                val c = (s % 3f) / 1.4f
                if (c < 1f) drawCircle(dot.copy(alpha = 0.8f * (1f - c)), radius = r * (1f + 0.8f * c), style = ring)
            } else {
                val v = 0.5f + 0.5f * kotlin.math.sin(s * Math.PI.toFloat() / 1.2f)
                val k = (1.5f + 0.4f * v) / 1.9f
                translate(center.x, center.y) {
                    scale(k, k, Offset.Zero) { drawCircle(halo, radius = wide, center = Offset.Zero, alpha = 0.25f + 0.3f * v) }
                }
            }
        }
    }
}

/** How long the ring rests from [ms] into its 3 s cycle: nothing to draw from 1.4 s to 3 s. */
internal fun ringRest(motion: DotMotion, ms: Long): Long {
    if (motion != DotMotion.LiftAndCall) return 0L
    val inCycle = ms % 3_000L
    return if (inCycle >= 1_400L) 3_000L - inCycle else 0L
}
