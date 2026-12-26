package app.untitledlauncher.ui.home

import androidx.compose.ui.semantics.customActions
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.untitledlauncher.ui.components.today
import app.untitledlauncher.LauncherApp
import app.untitledlauncher.data.ClockColor
import app.untitledlauncher.data.ClockFont
import app.untitledlauncher.data.ClockStyle
import app.untitledlauncher.data.ClockType
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.system.Launch
import app.untitledlauncher.weather.WeatherRepo
import io.github.untitledapps.kit.components.endless
import java.util.Calendar
import java.util.Date
import app.untitledlauncher.R
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** True when the clock shows the date and the weather itself: their own blocks step aside. */
internal val LauncherSettings.clockCarriesInfo get() = true

/** The digits' width step; before it was chosen, from the old font (the condensed one: narrow). */
internal val LauncherSettings.clockWidthStep: Int get() = (clockWidth ?: if (clockFont == ClockFont.Condensed) 1 else 3).coerceIn(0, 3)

/** How the clock is drawn: its digits' kind, width and weight, and the colors they're filled with. */
internal class ClockLook(val type: ClockType, val width: Int, val weight: Int, val colors: List<Color>, val shadow: Boolean, val dim: Color, val seconds: app.untitledlauncher.data.SecondsStyle = app.untitledlauncher.data.SecondsStyle.Fill) {
    fun brush(size: androidx.compose.ui.geometry.Size): Brush =
        if (colors.size == 1) androidx.compose.ui.graphics.SolidColor(colors[0])
        else Brush.linearGradient(colors, Offset.Zero, Offset(size.width, size.height))
}

@Composable
internal fun rememberClockLook(settings: LauncherSettings, ink: OnWallpaper): ClockLook {
    val scheme = MaterialTheme.colorScheme
    // On a light wallpaper the ink is dark: the theme's colors come in their dark tones too.
    val darkInk = ink.color.luminance() < 0.5f
    // Followed only when the clock wears them.
    val wallpaper = rememberWallpaperLook().value.colors
    val colors = when (settings.clockColor) {
        ClockColor.White -> listOf(ink.color)
        ClockColor.Accent -> listOf(if (darkInk) scheme.onPrimaryFixedVariant else scheme.primaryFixedDim)
        ClockColor.Tertiary -> listOf(if (darkInk) scheme.onTertiaryFixedVariant else scheme.tertiaryFixedDim)
        ClockColor.Wallpaper -> wallpaper.map { tone(it, if (darkInk) 0.3f else 0.8f) }.ifEmpty { listOf(if (darkInk) scheme.onPrimaryFixedVariant else scheme.primaryFixedDim) }
    }.map { readable(it, ink.color) }
    return remember(settings.clockType, settings.clockWidthStep, settings.clockWeight, colors, darkInk, settings.secondsStyle, ink.color) {
        ClockLook(settings.clockType, settings.clockWidthStep, settings.clockWeight.coerceIn(0, 6), colors, shadow = !darkInk, dim = ink.color.copy(alpha = 0.2f), seconds = settings.secondsStyle)
    }
}

/**
 * [c], unless it can't be read on this wallpaper: a grey theme gives a dark grey on a dark one (the
 * lit words, the seconds looked unlit). Then the wallpaper's [ink]: white, or dark on a light one.
 */
internal fun readable(c: Color, ink: Color): Color =
    if (ink.luminance() >= 0.5f) { if (c.luminance() < 0.3f) ink else c } else { if (c.luminance() > 0.3f) ink else c }

/** [c] at a given lightness, its hue kept and enough color left to show. */
private fun tone(c: Color, lightness: Float): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(c.toArgb(), hsl)
    hsl[1] = hsl[1].coerceIn(0.35f, 0.8f)
    hsl[2] = lightness
    return Color(ColorUtils.HSLToColor(hsl))
}

/**
 * How many times the phone was unlocked while home was shown: the digits draw themselves again
 * each time. Listened for only while home is shown (it comes back on screen before the unlock is told).
 */
@Composable
private fun rememberUnlocks(): State<Int> {
    val context = LocalContext.current
    val n = remember { mutableIntStateOf(0) }
    val asleep = remember { booleanArrayOf(false) }
    androidx.lifecycle.compose.LifecycleStartEffect(context) {
        // Unlocked while home was stopped (the unlock told before home came back): counted here.
        val keyguard = context.getSystemService(android.app.KeyguardManager::class.java)
        if (asleep[0] && keyguard?.isKeyguardLocked == false) n.intValue++
        asleep[0] = false
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { n.intValue++ }
        }
        androidx.core.content.ContextCompat.registerReceiver(context, receiver, IntentFilter(Intent.ACTION_USER_PRESENT), androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
        onStopOrDispose {
            runCatching { context.unregisterReceiver(receiver) }
            asleep[0] = context.getSystemService(android.os.PowerManager::class.java)?.isInteractive == false ||
                context.getSystemService(android.app.KeyguardManager::class.java)?.isKeyguardLocked == true
        }
    }
    return n
}

/**
 * The clock block, in its face. Each face has a size for a phone 360 dp wide, grows with the
 * block's own scale, and never takes more than its share of the screen's height (wide digits
 * get smaller rather than spill).
 */
@Composable
internal fun StyledClock(app: LauncherApp, settings: LauncherSettings, ink: OnWallpaper, scale: Float = 1f) {
    val context = LocalContext.current
    val look = rememberClockLook(settings, ink)
    val now by rememberMinuteClock()
    val unlocks by rememberUnlocks()
    val is24 = DateFormat.is24HourFormat(context)
    val (hours, minutes) = remember(now, is24) {
        val c = Calendar.getInstance().apply { timeInMillis = now }
        val h = if (is24) c[Calendar.HOUR_OF_DAY] else c[Calendar.HOUR].let { if (it == 0) 12 else it }
        (if (is24) "%02d".format(h) else h.toString()) to "%02d".format(c[Calendar.MINUTE])
    }
    val info = rememberClockInfo(app, settings)
    val face = if (settings.clockStyle == ClockStyle.Classic) ClockStyle.Wide else settings.clockStyle
    val window = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    // In the block's own units (its scale is in the density).
    val screenW = with(density) { window.width.toDp() }
    val screenH = with(density) { window.height.toDp() }
    val grow = (screenW * scale) / 360.dp
    val seconds = settings.clockSeconds
    /**
     * The digits' size: [base] on a 360 dp phone, held so the face (its digits [over] times
     * their size, plus [lines] of info) stays within its [share] of the screen's height. A
     * grown block's info line grows too, so the share alone would shrink a grown clock: it never
     * gets smaller than it was at its own size, and never vanishes (a split screen).
     */
    fun fit(base: Dp, share: Float, info: Dp, over: Float): Dp {
        // The seconds line, when shown, takes its row too.
        val lines = info + if (seconds) 14.dp else 0.dp
        val now = minOf(base * grow, (screenH * share - lines) / over)
        val plain = minOf(base * grow, (screenH * scale * share - lines) / over) / scale
        // Made smaller on purpose, it is: only a grown one is held to its own size.
        return maxOf(now, if (scale > 1f) plain else 0.dp, base * 0.25f)
    }
    val gestures = LocalHomeActions.current
    val openAlarms = Modifier.semantics { customActions = gestures }.clickable(remember { MutableInteractionSource() }, null) { Launch.alarms(context) }
    BoxWithConstraints(Modifier.fillMaxWidth().testTag("clock_face_${face.name}")) {
        // In the block's units as they are now: right after a resize, maxWidth was still the old
        // size's, and the time took the room of what's beside it.
        val room = with(density) { constraints.maxWidth.toDp() }
        when (face) {
            ClockStyle.Classic, ClockStyle.Wide -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Time("$hours:$minutes", fit(132.dp, 0.24f, 34.dp, 0.78f), look, room, unlocks, openAlarms)
                if (seconds) SecondsLine(look, 0.34f, 2.dp, Modifier.padding(top = 10.dp))
                InfoLine(info, ink, 17f, Modifier.padding(top = 8.dp), scale = scale)
            }
            ClockStyle.Tall -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                val size = fit(124.dp, 0.30f, 34.dp, 1.66f)
                // One time for TalkBack, not two numbers.
                val said = "$hours:$minutes"
                Column(
                    Modifier.clearAndSetSemantics { contentDescription = said; onClick { Launch.alarms(context); true } },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Time(hours.padStart(2, '0'), size, look, room, unlocks, openAlarms)
                    Spacer(Modifier.height(size * 0.1f))
                    Time(minutes, size, look, room, unlocks, openAlarms, firstDelay = 2)
                }
                if (seconds) SecondsLine(look, 0.22f, 2.dp, Modifier.padding(top = 12.dp))
                InfoLine(info, ink, 17f, Modifier.padding(top = 10.dp), scale = scale)
            }
            ClockStyle.Side -> Row(Modifier.fillMaxWidth().padding(horizontal = air(8f, scale)), verticalAlignment = Alignment.CenterVertically) {
                // The time takes what the day and date leave it, read at 13 sp at least: on a
                // narrow screen with a big font, "December 17" stays whole.
                val measurer = androidx.compose.ui.text.rememberTextMeasurer()
                val least = TextStyle(fontSize = (infoSp(17f, scale) * 13f / 17f).sp, fontFamily = ClockFonts.family(3, 500))
                val density = LocalDensity.current
                // The weather and the alarm too: with no date beside them, they were left a sliver, one letter a line.
                val small = TextStyle(fontSize = infoSp(16f, scale).sp, fontFamily = ClockFonts.family(3, 500))
                fun wide(t: String, s: TextStyle) = with(density) { measurer.measure(t, s, maxLines = 1).size.width.toDp() }
                val need = maxOf(
                    // The date's own room even when it's not shown: the time doesn't change size with it.
                    info.today.maxOf { wide(it, least) },
                    listOfNotNull(info.weather?.second, info.alarm).maxOfOrNull { wide(it, small) + (infoSp(16f, scale) + 6).dp } ?: 0.dp,
                )
                // Nothing beside it: the time takes the whole width. Its own padding counts too.
                val side = info.day != null || info.dayOfMonth != null || info.weather != null || info.alarm != null || seconds
                val share = if (!side) room else minOf(room * 0.62f, room - need - air(48f, scale)).coerceAtLeast(room * 0.4f)
                Time("$hours:$minutes", fit(96.dp, 0.18f, 0.dp, 0.8f), look, share, unlocks, openAlarms)
                Spacer(Modifier.width(air(14f, scale)))
                if (side) SideInfo(info, ink, look, seconds, scale, Modifier.weight(1f))
            }
            ClockStyle.Line -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Time("$hours:$minutes", fit(60.dp, 0.12f, 30.dp, 0.78f), look, room, unlocks, openAlarms)
                if (seconds) SecondsLine(look, 0.1f, 1.5.dp, Modifier.padding(top = 6.dp))
                InfoLine(info, ink, 15f, Modifier.padding(top = 6.dp), long = true, scale = scale)
            }
            ClockStyle.Words -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                WordsClock(now, look, fit(25.dp, 0.3f, 34.dp, 12.5f), room, openAlarms)
                if (seconds) SecondsLine(look, 0.18f, 1.5.dp, Modifier.padding(top = 10.dp))
                InfoLine(info, ink, 17f, Modifier.padding(top = 10.dp), scale = scale)
            }
        }
    }
}

/** What the line under the time says: the date, the weather, the next alarm (each if wanted and known). */
@androidx.compose.runtime.Immutable
private data class ClockInfo(val short: String?, val long: String?, val day: String?, val dayOfMonth: String?, val weather: Pair<androidx.compose.ui.graphics.vector.ImageVector, String>?, val alarm: String?, val today: List<String>)

@Composable
private fun rememberClockInfo(app: LauncherApp, settings: LauncherSettings): ClockInfo {
    val context = LocalContext.current
    val now by rememberMinuteClock()
    val locale = LocalConfiguration.current.locales[0]
    val forecast by app.weather.forecast.collectAsStateWithLifecycle()
    val f = forecast
    val weather = if (settings.weather && settings.clockWeather && f != null) skyIcon(f.sky, f.isDay) to WeatherRepo.format(f.tempC, WeatherRepo.fahrenheit(settings.tempUnit)) else null
    val alarm = remember(now, settings.alarmReminder) {
        val at = if (settings.alarmReminder) Launch.nextAlarm(context) else null
        at?.takeIf { it - now in 0..12 * 3_600_000L }?.let { DateFormat.getTimeFormat(context).format(Date(it)) }
    }
    // The date is written again once a day, not each minute.
    val day = today(now)
    val dates = remember(day, locale, settings.showDate) {
        fun fmt(p: String) = DateFormat.format(bestPattern(locale, p), now).toString().replaceFirstChar { it.titlecase(locale) }
        listOf(fmt("EEEdMMM"), fmt("EEEEdMMMM"), fmt("EEEE"), fmt("dMMMM"))
    }
    return remember(dates, weather, alarm, settings.showDate) {
        fun shown(i: Int) = dates[i].takeIf { settings.showDate }
        ClockInfo(short = shown(0), long = shown(1), day = shown(2), dayOfMonth = shown(3), weather = weather, alarm = alarm, today = dates.drop(2))
    }
}

/** The info's size in a block grown [scale] times (its density grown with it): what shows is [baseSp] times at most 1.2. */
internal fun infoSp(baseSp: Float, scale: Float): Float =
    if (scale <= 1f) baseSp else baseSp * minOf(Math.pow(scale.toDouble(), 0.3).toFloat(), 1.2f) / scale

/** "Tue 15 Dec ☁ 6° ⏰ 7:00": a tap on the date opens the calendar. */
@Composable
private fun InfoLine(info: ClockInfo, ink: OnWallpaper, baseSp: Float, modifier: Modifier = Modifier, long: Boolean = false, centered: Boolean = true, scale: Float = 1f) {
    val context = LocalContext.current
    // A grown clock grows everything in its block: the info only a little, and never past a fifth
    // more (it went to two lines on the biggest clocks). Smaller clocks shrink it as they are.
    val sizeSp = infoSp(baseSp, scale)
    val date = if (long) info.long else info.short
    if (date == null && info.weather == null && info.alarm == null) return
    val style = TextStyle(color = ink.color.copy(alpha = 0.82f), shadow = ink.shadow, fontSize = sizeSp.sp, fontFamily = ClockFonts.family(3, 500))
    val dim = style.copy(color = ink.color.copy(alpha = 0.66f))
    val alarmSaid = stringResource(R.string.clock_show_alarm)
    // On a narrow screen or with big text, what doesn't fit goes to a second line.
    FlowRow(
        modifier.clickable(remember { MutableInteractionSource() }, null) { Launch.calendar(context) },
        horizontalArrangement = Arrangement.spacedBy(10.dp, if (centered) Alignment.CenterHorizontally else Alignment.Start),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (date != null) Text(date, style = style)
        info.weather?.let { (icon, t) -> IconText(icon, t, dim, sizeSp) }
        info.alarm?.let { IconText(Icons.Rounded.Alarm, it, dim, sizeSp, alarmSaid) }
    }
}

@Composable
private fun IconText(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, style: TextStyle, sizeSp: Float, said: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        LiveIcon(icon, said, Modifier.size((sizeSp + 1).dp), tint = style.color)
        Spacer(Modifier.width(4.dp))
        // Never on two lines: a time cut in two can't be read.
        Text(text, style = style, maxLines = 1, softWrap = false)
    }
}

/** Beside the time, after a thin bar: the day, the date, then the weather and the alarm. */
@Composable
private fun SideInfo(info: ClockInfo, ink: OnWallpaper, look: ClockLook, seconds: Boolean, scale: Float, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    // A grown clock grows it only a little, as the line under the other faces.
    val big = infoSp(17f, scale)
    val style = TextStyle(color = ink.color.copy(alpha = 0.85f), shadow = ink.shadow, fontSize = big.sp, lineHeight = 1.4.em, fontFamily = ClockFonts.family(3, 500))
    val dim = style.copy(color = ink.color.copy(alpha = 0.66f))
    val bar = ink.color.copy(alpha = 0.35f)
    val alarmSaid = stringResource(R.string.clock_show_alarm)
    Column(
        modifier
            .clickable(remember { MutableInteractionSource() }, null) { Launch.calendar(context) }
            .drawBehindBar(bar, air(2f, scale))
            .padding(start = air(12f, scale)),
    ) {
        // One line each, smaller when narrow (a small screen, a big font): never cut inside a word.
        val fits = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = (big * 11f / 17f).sp, maxFontSize = big.sp)
        // Still too long (a big clock on a small screen): an ellipsis, never half a word.
        val cut = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        info.day?.let { androidx.compose.foundation.text.BasicText(it, style = style, maxLines = 1, overflow = cut, autoSize = fits) }
        info.dayOfMonth?.let { androidx.compose.foundation.text.BasicText(it, style = style, maxLines = 1, overflow = cut, autoSize = fits) }
        val extras = listOfNotNull(info.weather?.let { Triple(it.first, it.second, null) }, info.alarm?.let { Triple(Icons.Rounded.Alarm, it, alarmSaid) })
        if (extras.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { extras.forEach { (i, t, said) -> IconText(i, t, dim.copy(fontSize = infoSp(16f, scale).sp), infoSp(16f, scale), said) } }
        if (seconds) SecondsLine(look, 0.56f, 1.5.dp, Modifier.padding(top = 7.dp))
    }
}

/** Space round the info of a clock grown [scale] times: it stays as it was, the digits get the rest. */
private fun air(dp: Float, scale: Float): Dp = (dp / maxOf(scale, 1f)).dp

private fun Modifier.drawBehindBar(color: Color, width: Dp) = drawBehind {
    drawRoundRect(color, size = androidx.compose.ui.geometry.Size(width.toPx(), size.height), cornerRadius = androidx.compose.ui.geometry.CornerRadius(width.toPx() / 2))
}

/**
 * The seconds: a thin line that goes once a minute, in the clock's color. Read from the time at
 * every frame, so it never runs ahead (a faster animation scale used to fill it early, and it
 * then went back). Its [ClockLook.seconds] style: filling; filling with a soft light at its tip
 * and a glint at the full minute; a dot on the rail; or Material's wavy line.
 */
@Composable
private fun SecondsLine(look: ClockLook, fraction: Float, thick: Dp, modifier: Modifier = Modifier) {
    val time = remember { androidx.compose.runtime.mutableLongStateOf(ClockTime.now()) }
    // Frames stop while the screen is off: the time is read again at the first one back. Few of
    // them: the line moves a few pixels a second (15 frames a second; 30 for the wave and the
    // comet's glint), so the screen can idle at its lowest rate in between.
    LaunchedEffect(look.seconds) {
        endless {
            while (true) {
                val quick = look.seconds == app.untitledlauncher.data.SecondsStyle.Wavy ||
                    (look.seconds == app.untitledlauncher.data.SecondsStyle.Comet && ClockTime.now() % 60_000L < 500L)
                kotlinx.coroutines.delay(if (quick) 33L else 66L)
                androidx.compose.runtime.withFrameMillis { time.longValue = ClockTime.now() }
            }
        }
    }
    val wave = remember { Path() }
    // Drawn past its own height (the glow, the dot, the wave): its place in the layout stays the line's.
    // The brushes and strokes are made once per size; each frame only moves them.
    androidx.compose.foundation.layout.Spacer(modifier.fillMaxWidth(fraction).height(thick).testTag("clock_seconds").drawWithCache {
        val brush = look.brush(size)
        val h = size.height
        val y = h / 2
        val r = androidx.compose.ui.geometry.CornerRadius(h / 2)
        val waveStroke = Stroke(h, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val tip = look.colors.last()
        val halo = Brush.radialGradient(listOf(tip.copy(alpha = 0.55f), Color.Transparent), Offset.Zero, h * 4f)
        onDrawBehind {
        val ms = time.longValue % 60_000L
        val p = ms / 60_000f
        val x = size.width * p
        when (look.seconds) {
            app.untitledlauncher.data.SecondsStyle.Fill -> {
                drawRoundRect(look.dim, cornerRadius = r)
                drawRoundRect(brush, size = size.copy(width = x), cornerRadius = r)
            }
            app.untitledlauncher.data.SecondsStyle.Comet -> {
                // Just past the minute the rail glints, then settles back.
                val glint = if (ms < 450L) 1f - ms / 450f else 0f
                drawRoundRect(look.dim.copy(alpha = (look.dim.alpha + glint * 0.5f).coerceAtMost(1f)), cornerRadius = r)
                drawRoundRect(brush, size = size.copy(width = x), cornerRadius = r)
                translate(x, y) { drawCircle(halo, radius = h * 4f, center = Offset.Zero) }
            }
            app.untitledlauncher.data.SecondsStyle.Dot -> {
                drawRoundRect(look.dim, cornerRadius = r)
                drawCircle(brush, radius = h * 1.6f, center = Offset(x.coerceIn(h * 1.6f, size.width - h * 1.6f), y))
            }
            app.untitledlauncher.data.SecondsStyle.Wavy -> {
                // The part gone waves (a wavelength of 20 dp, one sway every 2 s); a small gap, then the flat rail.
                val length = 20.dp.toPx()
                val amp = h * 1.2f
                val phase = (time.longValue % 2_000L) / 2_000f * 2f * Math.PI.toFloat()
                wave.reset()
                var i = 0f
                wave.moveTo(0f, y)
                while (i <= x) {
                    wave.lineTo(i, y + amp * kotlin.math.sin(i / length * 2f * Math.PI.toFloat() - phase))
                    i += 2f
                }
                if (x > 1f) drawPath(wave, brush, style = waveStroke)
                val gap = 4.dp.toPx()
                if (x + gap < size.width) drawLine(look.dim, Offset(x + gap, y), Offset(size.width, y), h, StrokeCap.Round)
            }
        }
        }
    })
}

// region Digits

/** One place in the time: the character shown, the one it replaces, and how far it is drawn. */
private class Slot(ch: Char) {
    var ch by mutableStateOf(ch)
    var old by mutableStateOf<Char?>(null)
    val p = Animatable(1f)
}

private val Draw = CubicBezierEasing(0.45f, 0f, 0.25f, 1f)

/**
 * The time in the clock's font, [size] tall (the font's size), never wider than [room]. It draws
 * itself when it first shows and at each unlock; at each minute, only the digits that change.
 * Rounded digits are written in one stroke the way a hand would; outlines are traced along
 * their edge; dots come one by one.
 */
@Composable
private fun Time(text: String, size: Dp, look: ClockLook, room: Dp, unlocks: Int, modifier: Modifier = Modifier, firstDelay: Int = 0) {
    val context = LocalContext.current
    val density = LocalDensity.current
    // Fitted to the room: measured at 100 px, the width grows with the size.
    val probeShapes = remember(look.width, look.weight) { DigitShapes(ClockFonts.paint(context, 100f, look.width, look.weight)) }
    val sizePx = with(density) {
        val want = size.toPx()
        val unit = (if (look.type == ClockType.Dots) dotsWidth(text, 100f) else probeShapes.width(text)).coerceAtLeast(1f)
        minOf(want, room.toPx() * 0.98f / unit * 100f).coerceAtLeast(1f)
    }
    val paint = remember(look.width, look.weight, sizePx) { ClockFonts.paint(context, sizePx, look.width, look.weight) }
    val slots = remember(text.length) { text.map { Slot(it) } }
    var seen by remember { mutableIntStateOf(-1) }
    var seenLength by remember { mutableIntStateOf(text.length) }
    LaunchedEffect(text, unlocks) {
        // Unlocked, or a digit more or less (9:59 to 10:00 in 12 h): all of it is written again.
        val all = unlocks != seen || text.length != seenLength
        seen = unlocks
        seenLength = text.length
        coroutineScope {
            var order = firstDelay
            text.forEachIndexed { i, c ->
                val s = slots.getOrNull(i) ?: return@forEachIndexed
                val turn = if (c == ':') -1 else order++
                // Also one left halfway (cut short by the minute turning): it goes on from there.
                val fresh = all || s.ch != c
                if (fresh || s.p.value < 1f) {
                    if (fresh) {
                        // A digit not yet begun has nothing to fade out.
                        s.old = if (all || s.p.value == 0f) null else s.ch
                        s.ch = c
                    }
                    launch {
                        if (fresh) s.p.snapTo(0f)
                        val step = when (look.type) { ClockType.Rounded -> 260L; ClockType.Outline -> 120L; ClockType.Dots -> 140L }
                        if (fresh) delay(if (all) step * maxOf(turn, 0) else 0L)
                        val ms = when (look.type) {
                            ClockType.Rounded -> if (c == '1' || c == '7') 500 else 780
                            ClockType.Outline -> 1100
                            ClockType.Dots -> 620
                        }
                        s.p.animateTo(1f, tween(if (c == ':') 380 else ms, easing = if (look.type == ClockType.Dots) LinearEasing else Draw))
                        s.old = null
                    }
                }
            }
        }
    }
    val shapes = remember(paint) { DigitShapes(paint, spines = true) }
    val pad = with(density) { 3.dp.toPx() }
    val dotH = sizePx * 0.72f
    val widthPx = if (look.type == ClockType.Dots) dotsWidth(text, sizePx) else shapes.width(text)
    val heightPx = if (look.type == ClockType.Dots) dotH else shapes.bottom - shapes.top
    val w = with(density) { (widthPx + 2 * pad).toDp() }
    val h = with(density) { (heightPx + 2 * pad).toDp() }
    Canvas(modifier.size(w, h).semantics { contentDescription = text }) {
        val brush = look.brush(this.size)
        var x = pad
        val baseline = pad - shapes.top
        slots.forEachIndexed { i, s ->
            val c = s.ch
            val adv = if (look.type == ClockType.Dots) dotsGlyphWidth(c, sizePx) else shapes.advance(c)
            val p = s.p.value
            when (look.type) {
                ClockType.Dots -> drawDots(c, s.old, p, x, pad, dotH, look, brush)
                ClockType.Rounded, ClockType.Outline -> {
                    s.old?.let { o -> if (p < 0.6f) drawGlyph(shapes, o, x, baseline, look, brush, 1f, alpha = 1f - p / 0.6f, sizePx = sizePx) }
                    drawGlyph(shapes, c, x, baseline, look, brush, p, alpha = 1f, sizePx = sizePx)
                }
            }
            x += adv
        }
    }
}

/**
 * The digits' real outlines and the room each takes, set from their shapes: a paint's own widths
 * don't follow the font's width and weight everywhere (Android 8). Digits share one width, so
 * the time doesn't shift as it changes; each is centered in it.
 */
private class DigitShapes(paint: android.graphics.Paint, spines: Boolean = false) {
    /** Kept for the writing, frame after frame: the spine's part passed, and the stroke along it. */
    val part = android.graphics.Path()
    val passed = android.graphics.Path()
    val passedPath: Path = passed.asComposePath()

    private val paths = HashMap<Char, android.graphics.Path>()
    private val boxes = HashMap<Char, android.graphics.RectF>()
    private val drawn = HashMap<Char, Path>()
    /** Each digit's spine, measured once: the pen runs along it as the digit is written. */
    private val pens = HashMap<Char, android.graphics.PathMeasure>()

    init {
        for (c in "0123456789:") {
            val p = android.graphics.Path()
            paint.getTextPath(c.toString(), 0, 1, 0f, 0f, p)
            // Fonts may draw a glyph from overlapping parts: merged into one outline.
            p.op(android.graphics.Path(), android.graphics.Path.Op.UNION)
            paths[c] = p
            val box = android.graphics.RectF().also { p.computeBounds(it, true) }
            boxes[c] = box
            drawn[c] = p.asComposePath()
            if (spines) spinePath(c, box)?.let { pens[c] = android.graphics.PathMeasure(it, false) }
        }
    }

    /** The pen that writes the digits: as wide as a third of their height, round at both ends. */
    val nib = android.graphics.Paint().apply {
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = (boxes.getValue('0').height()) * 0.3f
        strokeCap = android.graphics.Paint.Cap.ROUND
        strokeJoin = android.graphics.Paint.Join.ROUND
    }

    fun drawn(c: Char): Path = drawn[c] ?: drawn.getValue('0')
    fun pen(c: Char): android.graphics.PathMeasure? = pens[c]

    private val digits = "0123456789".map { boxes.getValue(it) }
    private val widest = digits.maxOf { it.width() }
    private val cell = widest + paint.textSize * 0.05f + widest * 0.12f
    private val colon = boxes.getValue(':').width() + paint.textSize * 0.16f
    val top = digits.minOf { it.top }
    val bottom = digits.maxOf { it.bottom }

    fun path(c: Char): android.graphics.Path = paths[c] ?: paths.getValue('0')
    fun advance(c: Char) = if (c == ':') colon else cell
    fun width(text: String) = text.sumOf { advance(it).toDouble() }.toFloat()
    /** How far to move [c]'s outline so it sits in the middle of its room. */
    fun offset(c: Char): Float {
        val b = boxes[c] ?: return 0f
        return (advance(c) - b.width()) / 2 - b.left
    }
}

private fun DrawScope.drawGlyph(
    shapes: DigitShapes, c: Char, x: Float, baseline: Float, look: ClockLook, brush: Brush, p: Float, alpha: Float, sizePx: Float,
) {
    if (p <= 0f || alpha <= 0f) return
    val g = shapes.path(c)
    val path = shapes.drawn(c)
    val shadow = Color.Black.copy(alpha = 0.18f)
    translate(x + shapes.offset(c), baseline) {
        if (look.type == ClockType.Outline) {
            val stroke = Stroke(maxOf(1.4.dp.toPx(), sizePx * 0.013f), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val drawn = if (p >= 1f) path else traced(g, p)
            // A thin line needs its shade most of all on a busy wallpaper.
            if (look.shadow) translate(0f, 1.5.dp.toPx()) { drawPath(drawn, shadow, alpha = alpha, style = stroke) }
            drawPath(drawn, brush, alpha = alpha, style = stroke)
            return@translate
        }
        val pen = shapes.pen(c)
        if (p >= 1f || pen == null) {
            // No spine (the colon): it simply fades in.
            val a = if (p >= 1f) alpha else alpha * p
            if (look.shadow) translate(0f, 2.dp.toPx()) { drawPath(path, shadow, alpha = a) }
            drawPath(path, brush, alpha = a)
            return@translate
        }
        // Written: the glyph shows only where a thick round stroke, running along its spine, has
        // passed. Clipped to it rather than cut out of it (no shape sums on the processor at each
        // frame), in paths kept from one frame to the next.
        val part = shapes.part.apply { reset() }
        pen.getSegment(0f, pen.length * p, part, true)
        val passed = shapes.passed.apply { reset() }
        @Suppress("DEPRECATION") shapes.nib.getFillPath(part, passed)
        val clip = shapes.passedPath
        clipPath(clip) {
            if (look.shadow) translate(0f, 2.dp.toPx()) { drawPath(path, shadow, alpha = alpha) }
            drawPath(path, brush, alpha = alpha)
        }
    }
}

/** The outline of [g] traced [p] of the way, each of its contours at once. */
private fun traced(g: android.graphics.Path, p: Float): Path {
    val out = android.graphics.Path()
    val m = android.graphics.PathMeasure(g, false)
    do {
        val part = android.graphics.Path()
        m.getSegment(0f, m.length * p, part, true)
        out.addPath(part)
    } while (m.nextContour())
    return out.asComposePath()
}

/**
 * Each digit's spine, the way a hand writes it, in its ink box (0 to 1 across and down): the
 * 5 from its top bar down to its closing curve, the 8 in one loop like an infinity sign.
 */
private val SPINES = mapOf(
    '0' to "M.5 .07C.2 .07 .1 .32 .1 .5C.1 .7 .2 .93 .5 .93C.8 .93 .9 .7 .9 .5C.9 .3 .8 .07 .5 .07",
    '1' to "M.12 .26L.62 .05L.62 .95",
    '2' to "M.12 .3C.14 .14 .3 .07 .5 .07C.74 .07 .88 .2 .88 .33C.88 .52 .66 .62 .12 .93L.92 .93",
    '3' to "M.12 .22C.2 .11 .34 .07 .5 .07C.72 .07 .86 .17 .86 .29C.86 .43 .7 .5 .45 .5C.76 .5 .9 .6 .9 .72C.9 .86 .72 .93 .5 .93C.3 .93 .16 .86 .09 .75",
    '4' to "M.68 .95L.68 .05L.07 .69L.94 .69",
    '5' to "M.86 .08L.24 .08L.16 .5C.28 .41 .4 .38 .52 .38C.76 .38 .9 .52 .9 .66C.9 .84 .74 .93 .5 .93C.3 .93 .16 .86 .09 .75",
    '6' to "M.74 .07L.3 .52C.18 .64 .12 .7 .12 .74C.12 .86 .3 .93 .5 .93C.72 .93 .88 .84 .88 .7C.88 .56 .72 .47 .5 .47C.36 .47 .25 .52 .18 .6",
    '7' to "M.08 .08L.92 .08L.36 .95",
    '8' to "M.5 .5C.28 .46 .16 .38 .16 .27C.16 .14 .32 .07 .5 .07C.68 .07 .84 .14 .84 .27C.84 .38 .72 .46 .5 .5C.26 .54 .12 .62 .12 .73C.12 .86 .3 .93 .5 .93C.7 .93 .88 .86 .88 .73C.88 .62 .74 .54 .5 .5",
    '9' to "M.26 .93L.7 .48C.82 .36 .88 .3 .88 .26C.88 .14 .7 .07 .5 .07C.28 .07 .12 .16 .12 .3C.12 .44 .28 .53 .5 .53C.64 .53 .75 .48 .82 .4",
)

private val SpineTokens = Regex("[MLC]|-?\\d*\\.?\\d+")

/** A spine laid over a glyph's [box]: its M, L and C commands, scaled from the unit square. */
internal fun spinePath(c: Char, box: android.graphics.RectF): android.graphics.Path? {
    val d = SPINES[c] ?: return null
    val out = android.graphics.Path()
    val tokens = SpineTokens.findAll(d).map { it.value }.toList()
    var i = 0
    var cmd = 'M'
    fun num() = tokens[i++].toFloat()
    fun x() = box.left + num() * box.width()
    fun y() = box.top + num() * box.height()
    while (i < tokens.size) {
        if (tokens[i].length == 1 && tokens[i][0] in "MLC") cmd = tokens[i++][0]
        when (cmd) {
            'M' -> { val a = x(); val b = y(); out.moveTo(a, b); cmd = 'L' }
            'L' -> { val a = x(); val b = y(); out.lineTo(a, b) }
            'C' -> { val a = x(); val b = y(); val c1 = x(); val d1 = y(); val e = x(); val f = y(); out.cubicTo(a, b, c1, d1, e, f) }
        }
    }
    return out
}

/** Round-dot digits, 5 dots across and 7 down (the colon one across). */
private val DOTS = mapOf(
    '0' to listOf(" ### ", "#   #", "#   #", "#   #", "#   #", "#   #", " ### "),
    '1' to listOf("  #  ", " ##  ", "  #  ", "  #  ", "  #  ", "  #  ", " ### "),
    '2' to listOf(" ### ", "#   #", "    #", "   # ", "  #  ", " #   ", "#####"),
    '3' to listOf(" ### ", "#   #", "    #", "  ## ", "    #", "#   #", " ### "),
    '4' to listOf("   # ", "  ## ", " # # ", "#  # ", "#####", "   # ", "   # "),
    '5' to listOf("#####", "#    ", "#### ", "    #", "    #", "#   #", " ### "),
    '6' to listOf("  ## ", " #   ", "#    ", "#### ", "#   #", "#   #", " ### "),
    '7' to listOf("#####", "    #", "   # ", "  #  ", " #   ", " #   ", " #   "),
    '8' to listOf(" ### ", "#   #", "#   #", " ### ", "#   #", "#   #", " ### "),
    '9' to listOf(" ### ", "#   #", "#   #", " ####", "    #", "   # ", " ##  "),
    ':' to listOf(" ", " ", "#", " ", "#", " ", " "),
)

/** The Words face's letters in the same dots, 5 across and 7 down. */
internal val LETTER_DOTS = mapOf(
    'A' to listOf(" ### ", "#   #", "#   #", "#####", "#   #", "#   #", "#   #"),
    'B' to listOf("#### ", "#   #", "#   #", "#### ", "#   #", "#   #", "#### "),
    'C' to listOf(" ### ", "#   #", "#    ", "#    ", "#    ", "#   #", " ### "),
    'D' to listOf("#### ", "#   #", "#   #", "#   #", "#   #", "#   #", "#### "),
    'E' to listOf("#####", "#    ", "#    ", "#### ", "#    ", "#    ", "#####"),
    'F' to listOf("#####", "#    ", "#    ", "#### ", "#    ", "#    ", "#    "),
    'G' to listOf(" ### ", "#   #", "#    ", "# ###", "#   #", "#   #", " ####"),
    'H' to listOf("#   #", "#   #", "#   #", "#####", "#   #", "#   #", "#   #"),
    'I' to listOf(" ### ", "  #  ", "  #  ", "  #  ", "  #  ", "  #  ", " ### "),
    'J' to listOf("  ###", "   # ", "   # ", "   # ", "   # ", "#  # ", " ##  "),
    'K' to listOf("#   #", "#  # ", "# #  ", "##   ", "# #  ", "#  # ", "#   #"),
    'L' to listOf("#    ", "#    ", "#    ", "#    ", "#    ", "#    ", "#####"),
    'M' to listOf("#   #", "## ##", "# # #", "# # #", "#   #", "#   #", "#   #"),
    'N' to listOf("#   #", "#   #", "##  #", "# # #", "#  ##", "#   #", "#   #"),
    'O' to listOf(" ### ", "#   #", "#   #", "#   #", "#   #", "#   #", " ### "),
    'P' to listOf("#### ", "#   #", "#   #", "#### ", "#    ", "#    ", "#    "),
    'Q' to listOf(" ### ", "#   #", "#   #", "#   #", "# # #", "#  # ", " ## #"),
    'R' to listOf("#### ", "#   #", "#   #", "#### ", "# #  ", "#  # ", "#   #"),
    'S' to listOf(" ####", "#    ", "#    ", " ### ", "    #", "    #", "#### "),
    'T' to listOf("#####", "  #  ", "  #  ", "  #  ", "  #  ", "  #  ", "  #  "),
    'U' to listOf("#   #", "#   #", "#   #", "#   #", "#   #", "#   #", " ### "),
    'V' to listOf("#   #", "#   #", "#   #", "#   #", "#   #", " # # ", "  #  "),
    'W' to listOf("#   #", "#   #", "#   #", "# # #", "# # #", "# # #", " # # "),
    'X' to listOf("#   #", "#   #", " # # ", "  #  ", " # # ", "#   #", "#   #"),
    'Y' to listOf("#   #", "#   #", " # # ", "  #  ", "  #  ", "  #  ", "  #  "),
    'Z' to listOf("#####", "    #", "   # ", "  #  ", " #   ", "#    ", "#####"),
    '-' to listOf("     ", "     ", "     ", "#####", "     ", "     ", "     "),
)

private fun dotsGlyphWidth(c: Char, sizePx: Float): Float {
    val pitch = sizePx * 0.72f / 7f
    return ((DOTS[c]?.first()?.length ?: 5) + 1) * pitch
}

private fun dotsWidth(text: String, sizePx: Float) = text.sumOf { dotsGlyphWidth(it, sizePx).toDouble() }.toFloat() - sizePx * 0.72f / 7f

/** A gentle overshoot: dots pop a little past their size and settle. */
private fun pop(t: Float): Float {
    val u = t.coerceIn(0f, 1f) - 1f
    return 1f + 2.70158f * u * u * u + 1.70158f * u * u
}

private fun DrawScope.drawDots(c: Char, old: Char?, p: Float, x: Float, top: Float, h: Float, look: ClockLook, brush: Brush) {
    val pitch = h / 7f
    val r = pitch * (0.3f + 0.025f * look.weight)
    val now = DOTS[c] ?: return
    val before = old?.let { DOTS[it] }
    fun on(rows: List<String>?, col: Int, row: Int) = rows?.getOrNull(row)?.getOrNull(col) == '#'
    val cols = maxOf(now.first().length, before?.first()?.length ?: 0)
    // The new dots in reading order: each its turn, a little after the one before.
    var n = 0
    val total = (0 until 7).sumOf { row -> (0 until cols).count { col -> on(now, col, row) && (before == null || !on(before, col, row)) } }.coerceAtLeast(1)
    for (row in 0 until 7) for (col in 0 until cols) {
        val isNow = on(now, col, row)
        val wasThen = on(before, col, row)
        val center = Offset(x + (col + 0.5f) * pitch, top + (row + 0.5f) * pitch)
        val k = when {
            isNow && wasThen -> 1f
            isNow -> { val at = n++.toFloat() / total * 0.6f; pop((p - at) / 0.4f) }
            wasThen -> 1f - (p / 0.3f).coerceIn(0f, 1f)
            else -> 0f
        }
        if (k > 0.01f) {
            if (look.shadow) drawCircle(Color.Black.copy(alpha = 0.16f), r * k, center + Offset(0f, 1.5.dp.toPx()))
            drawCircle(brush, r * k, center)
        }
    }
}

// endregion

// region Words

internal class WordGrid(val rows: List<String>, val words: Map<String, Triple<Int, Int, Int>>)

/** Letters of a grid made for this clock: the words of the time are found in it, in reading order. */
internal val FrenchGrid = WordGrid(
    listOf("ILNESTODEUX", "QUATRETROIS", "NEUFUNESEPT", "HUITSIXCINQ", "MIDIXMINUIT", "ONZERHEURES", "MOINSOLEDIX", "ETRQUARTPMD", "VINGT-CINQU", "ETSDEMIEPAM"),
    mapOf(
        "IL" to Triple(0, 0, 2), "EST" to Triple(0, 3, 6), "DEUX" to Triple(0, 7, 11),
        "QUATRE" to Triple(1, 0, 6), "TROIS" to Triple(1, 6, 11),
        "NEUF" to Triple(2, 0, 4), "UNE" to Triple(2, 4, 7), "SEPT" to Triple(2, 7, 11),
        "HUIT" to Triple(3, 0, 4), "SIX" to Triple(3, 4, 7), "CINQ" to Triple(3, 7, 11),
        "MIDI" to Triple(4, 0, 4), "DIX" to Triple(4, 2, 5), "MINUIT" to Triple(4, 5, 11),
        "ONZE" to Triple(5, 0, 4), "HEURE" to Triple(5, 5, 10), "HEURES" to Triple(5, 5, 11),
        "MOINS" to Triple(6, 0, 5), "LE" to Triple(6, 6, 8), "m10" to Triple(6, 8, 11),
        "ET" to Triple(7, 0, 2), "QUART" to Triple(7, 3, 8),
        "m20" to Triple(8, 0, 5), "m25" to Triple(8, 0, 10), "m5" to Triple(8, 6, 10),
        "ET2" to Triple(9, 0, 2), "DEMI" to Triple(9, 3, 7), "DEMIE" to Triple(9, 3, 8),
    ),
)

internal val EnglishGrid = WordGrid(
    listOf("ITSISRHALFBY", "TENQUARTERXA", "TWENTYFIVELK", "TOLPASTKONEM", "THREETWOSIXA", "FOURVFIVENZE", "SEVENEIGHTAM", "NINEOTENRLMU", "ELEVENTWELVE", "PMOCLOCKDAWN"),
    mapOf(
        "IT" to Triple(0, 0, 2), "IS" to Triple(0, 3, 5), "HALF" to Triple(0, 6, 10),
        "m10" to Triple(1, 0, 3), "QUARTER" to Triple(1, 3, 10),
        "TWENTY" to Triple(2, 0, 6), "m5" to Triple(2, 6, 10),
        "TO" to Triple(3, 0, 2), "PAST" to Triple(3, 3, 7), "ONE" to Triple(3, 8, 11),
        "THREE" to Triple(4, 0, 5), "TWO" to Triple(4, 5, 8), "SIX" to Triple(4, 8, 11),
        "FOUR" to Triple(5, 0, 4), "FIVE" to Triple(5, 5, 9),
        "SEVEN" to Triple(6, 0, 5), "EIGHT" to Triple(6, 5, 10),
        "NINE" to Triple(7, 0, 4), "TEN" to Triple(7, 5, 8),
        "ELEVEN" to Triple(8, 0, 6), "TWELVE" to Triple(8, 6, 12),
        "OCLOCK" to Triple(9, 2, 8),
    ),
)

/** The words saying [hour]:[minute] (to the nearest five minutes), as keys of the grid of [french] or English. */
internal fun timeWords(french: Boolean, hour: Int, minute: Int): List<String> {
    var m = (minute + 2) / 5 * 5
    var h = hour
    if (m == 60) { m = 0; h++ }
    if (french) {
        val to = m > 30
        if (to) h++
        val hh = h % 24
        val name = when (hh) {
            0 -> "MINUIT"; 12 -> "MIDI"
            else -> listOf("", "UNE", "DEUX", "TROIS", "QUATRE", "CINQ", "SIX", "SEPT", "HUIT", "NEUF", "DIX", "ONZE")[hh % 12].ifEmpty { "MIDI" }
        }
        val out = mutableListOf("IL", "EST", name)
        if (name != "MIDI" && name != "MINUIT") out += if (hh % 12 == 1) "HEURE" else "HEURES"
        val left = if (to) 60 - m else m
        if (to) out += "MOINS"
        out += when (left) {
            0 -> emptyList()
            5 -> listOf("m5"); 10 -> listOf("m10"); 20 -> listOf("m20"); 25 -> listOf("m25")
            15 -> if (to) listOf("LE", "QUART") else listOf("ET", "QUART")
            // Midi and minuit take « demi », the hours « demie ».
            30 -> listOf("ET2", if (name == "MIDI" || name == "MINUIT") "DEMI" else "DEMIE")
            else -> emptyList()
        }
        return out
    }
    val to = m > 30
    if (to) h++
    val name = listOf("TWELVE", "ONE", "TWO", "THREE", "FOUR", "FIVE", "SIX", "SEVEN", "EIGHT", "NINE", "TEN", "ELEVEN")[h % 12]
    val left = if (to) 60 - m else m
    val out = mutableListOf("IT", "IS")
    out += when (left) {
        0 -> emptyList()
        5 -> listOf("m5"); 10 -> listOf("m10"); 15 -> listOf("QUARTER"); 20 -> listOf("TWENTY"); 25 -> listOf("TWENTY", "m5"); 30 -> listOf("HALF")
        else -> emptyList()
    }
    if (left != 0) out += if (to) "TO" else "PAST"
    out += name
    if (left == 0) out += "OCLOCK"
    return out
}

/** The letters lit for [words] in [french]'s grid or the English one, as row * columns + column. */
internal fun litCells(french: Boolean, words: List<String>): Set<Int> {
    val g = if (french) FrenchGrid else EnglishGrid
    val cols = g.rows.first().length
    return words.flatMap { w -> g.words[w]?.let { (r, a, b) -> (a until b).map { r * cols + it } } ?: emptyList() }.toSet()
}

/** The time in words, lit in a grid of letters; the others stay faint. [letter] is the letters' size. */
@Composable
private fun WordsClock(now: Long, look: ClockLook, letter: Dp, room: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val french = LocalConfiguration.current.locales[0].language == "fr"
    val grid = if (french) FrenchGrid else EnglishGrid
    val cols = grid.rows.first().length
    val (hour, minute) = remember(now) { Calendar.getInstance().apply { timeInMillis = now }.let { it[Calendar.HOUR_OF_DAY] to it[Calendar.MINUTE] } }
    val words = timeWords(french, hour, minute)
    val lit = remember(french, words) { litCells(french, words) }
    // Fits the room: the letters shrink with the face, the grid stays in the middle.
    val sizePx = with(density) { minOf(letter.toPx(), room.toPx() / (cols * 1.12f)) }
    val paint = remember(look.width, look.weight, sizePx) { ClockFonts.paint(context, sizePx, look.width, look.weight) }
    var before by remember(french) { mutableStateOf(lit) }
    val t = remember { Animatable(1f) }
    LaunchedEffect(lit) {
        if (lit == before) return@LaunchedEffect
        t.snapTo(0f)
        t.animateTo(1f, tween(600, easing = Draw))
        before = lit
    }
    val cell = sizePx * 1.12f
    val line = sizePx * 1.25f
    val glyphs = remember(paint) { HashMap<Char, Pair<Path, Float>>() }
    fun glyph(c: Char) = glyphs.getOrPut(c) {
        // Centered by its shape, not the paint's width (which doesn't follow the font's width everywhere).
        val p = android.graphics.Path().also { paint.getTextPath(c.toString(), 0, 1, 0f, 0f, it) }
        // Fonts draw some letters from overlapping parts (E's middle bar, T, A): merged into one
        // outline, or the Outline style traced the seams too.
        p.op(android.graphics.Path(), android.graphics.Path.Op.UNION)
        val b = android.graphics.RectF().also { p.computeBounds(it, true) }
        p.offset(-b.left, 0f)
        p.asComposePath() to b.width()
    }
    // Capitals' height from a letter's own outline: each row's letters sit in its middle.
    val cap = remember(paint) { android.graphics.RectF().also { b -> android.graphics.Path().also { paint.getTextPath("H", 0, 1, 0f, 0f, it) }.computeBounds(b, true) }.height() }
    val said = remember(now) { DateFormat.getTimeFormat(context).format(Date(now)) }
    val w = with(density) { (cell * cols).toDp() }
    val h = with(density) { (line * grid.rows.size).toDp() }
    Canvas(modifier.size(w, h).semantics { contentDescription = said }) {
        val brush = look.brush(size)
        val shade = Color.Black.copy(alpha = 0.18f)
        grid.rows.forEachIndexed { r, row ->
            row.forEachIndexed { c, ch ->
                val i = r * cols + c
                val on = (if (i in lit) t.value else 0f) + (if (i in before && lit != before) 1f - t.value else 0f)
                if (look.type == ClockType.Dots) {
                    // Each letter in dots, the height of a capital: lit ones in the clock's color.
                    val rows = LETTER_DOTS[ch] ?: return@forEachIndexed
                    val pitch = cap / 7f
                    val rad = pitch * (0.3f + 0.025f * look.weight)
                    val left = c * cell + (cell - 5 * pitch) / 2
                    val top = r * line + (line - cap) / 2
                    for (y in 0 until 7) for (x in 0 until 5) if (rows[y][x] == '#') {
                        val center = Offset(left + (x + 0.5f) * pitch, top + (y + 0.5f) * pitch)
                        drawCircle(look.dim, rad, center)
                        if (on > 0.01f) {
                            if (look.shadow) drawCircle(shade, rad, center + Offset(0f, 1.dp.toPx()), alpha = on)
                            drawCircle(brush, rad, center, alpha = on)
                        }
                    }
                    return@forEachIndexed
                }
                val (path, adv) = glyph(ch)
                translate(c * cell + (cell - adv) / 2, r * line + (line + cap) / 2) {
                    drawPath(path, look.dim)
                    if (on > 0.01f) {
                        val style = if (look.type == ClockType.Outline) Stroke(1.2.dp.toPx()) else Fill
                        if (look.shadow) translate(0f, 1.dp.toPx()) { drawPath(path, shade, alpha = on, style = style) }
                        drawPath(path, brush, alpha = on, style = style)
                    }
                }
            }
        }
    }
}

// endregion

/** The clock folded into one line, pinned at the top once home has scrolled past it. */
@Composable
internal fun CompactClock(app: LauncherApp, settings: LauncherSettings, ink: OnWallpaper, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val now by rememberMinuteClock()
    val time = remember(now) { DateFormat.getTimeFormat(context).format(Date(now)) }
    val info = rememberClockInfo(app, settings)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            time,
            style = TextStyle(color = Color.White, shadow = ink.shadow, fontSize = 24.sp, fontFamily = ClockFonts.family(settings.clockWidthStep, 560), fontFeatureSettings = "tnum", textAlign = TextAlign.Start),
            modifier = Modifier.clickable(remember { MutableInteractionSource() }, null) { Launch.alarms(context) },
        )
        Spacer(Modifier.width(12.dp))
        // On the dark band under the status bar: white, as the time.
        InfoLine(info, OnWallpaper(Color.White, ink.shadow), 14f, centered = false)
    }
}
