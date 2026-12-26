package app.untitledlauncher.ui.home

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Dehaze
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.Umbrella
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.untitledlauncher.R
import app.untitledlauncher.weather.Forecast
import app.untitledlauncher.weather.Sky
import app.untitledlauncher.weather.WeatherRepo
import java.util.Date

fun skyIcon(sky: Sky, day: Boolean): ImageVector = when (sky) {
    Sky.Clear -> if (day) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay
    Sky.PartlyCloudy -> if (day) Icons.Rounded.WbCloudy else Icons.Rounded.NightsStay
    Sky.Cloudy -> Icons.Rounded.Cloud
    Sky.Fog -> Icons.Rounded.Dehaze
    Sky.Drizzle -> Icons.Rounded.Grain
    Sky.Rain -> Icons.Rounded.Umbrella
    Sky.Snow -> Icons.Rounded.AcUnit
    Sky.Storm -> Icons.Rounded.Thunderstorm
}

/**
 * A weather icon that lives a little: the sun turns slowly, clouds and the moon drift, the
 * snowflake turns, rain falls under its icon. Any other icon stays still. Driven by frames, so
 * it stops with the screen off; held still in the interface tests (the kit's endless).
 */
@Composable
fun LiveIcon(icon: ImageVector, contentDescription: String?, modifier: Modifier, tint: androidx.compose.ui.graphics.Color) {
    val motion = when (icon) {
        Icons.Rounded.WbSunny, Icons.Rounded.AcUnit -> 1
        Icons.Rounded.Cloud, Icons.Rounded.WbCloudy, Icons.Rounded.NightsStay, Icons.Rounded.Dehaze -> 2
        Icons.Rounded.Umbrella, Icons.Rounded.Grain, Icons.Rounded.Thunderstorm -> 3
        else -> 0
    }
    if (motion == 0) { Icon(icon, contentDescription, modifier, tint = tint); return }
    val time = remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    androidx.compose.runtime.LaunchedEffect(motion) {
        val start = androidx.compose.runtime.withFrameMillis { it }
        // A slow drift needs few frames: 15 a second (30 for the rain), so the screen can idle
        // at its lowest rate in between.
        val gap = if (motion == 3) 33L else 66L
        io.github.untitledapps.kit.components.endless {
            while (true) { kotlinx.coroutines.delay(gap); androidx.compose.runtime.withFrameMillis { time.longValue = it - start } }
        }
    }
    Icon(
        icon, contentDescription,
        modifier
            .graphicsLayer {
                val t = time.longValue / 1000f
                when (motion) {
                    // One turn in 24 s for the sun, 40 s for the snowflake.
                    1 -> rotationZ = t * if (icon == Icons.Rounded.WbSunny) 15f else 9f
                    2 -> translationX = kotlin.math.sin(t / 5f * 2f * Math.PI.toFloat()) * 1.2.dp.toPx()
                }
            }
            .drawWithContent {
                drawContent()
                if (motion != 3) return@drawWithContent
                // Three drops, each falling under the icon in 1.2 s, one after the other.
                val t = time.longValue / 1200f
                for (i in 0 until 3) {
                    val p = (t + i / 3f) % 1f
                    val x = size.width * (0.3f + 0.2f * i)
                    val y = size.height * (0.72f + 0.4f * p)
                    drawLine(tint.copy(alpha = tint.alpha * (1f - p)), androidx.compose.ui.geometry.Offset(x, y), androidx.compose.ui.geometry.Offset(x - 0.6.dp.toPx(), y + 2.5.dp.toPx()), 1.2.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
                }
            },
        tint = tint,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WeatherSheet(f: Forecast, fahrenheit: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(skyIcon(f.sky, f.isDay), null, Modifier.size(40.dp), tint = scheme.primary)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(WeatherRepo.format(f.tempC, fahrenheit), style = MaterialTheme.typography.displaySmall)
                    Text(stringResource(f.sky.label), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(20.dp))
            // The hours run to the sheet's edges, not cut short at the margin.
            LazyRow(
                Modifier.layout { m, c ->
                    val edge = 24.dp.roundToPx()
                    val p = m.measure(c.copy(minWidth = c.maxWidth + 2 * edge, maxWidth = c.maxWidth + 2 * edge))
                    layout(c.maxWidth, p.height) { p.place(-edge, 0) }
                },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                items(f.hours, key = { it.time }) { h ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(DateFormat.getTimeFormat(context).format(Date(h.time)).replace(":00", ""), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                        Icon(skyIcon(h.sky, h.isDay), null, Modifier.padding(vertical = 6.dp).size(22.dp), tint = scheme.primary)
                        Text(WeatherRepo.format(h.tempC, fahrenheit), style = MaterialTheme.typography.bodyMedium)
                        h.rainChance?.takeIf { it >= 20 }?.let { Text(java.text.NumberFormat.getPercentInstance().format(it / 100.0), style = MaterialTheme.typography.labelSmall, color = scheme.tertiary) }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            for ((i, d) in f.days.withIndex()) {
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    val name = if (i == 0) stringResource(R.string.weather_today)
                    else DateUtils.formatDateTime(context, d.date, DateUtils.FORMAT_SHOW_WEEKDAY).replaceFirstChar { it.titlecase() }
                    Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Icon(skyIcon(d.sky, true), null, Modifier.size(22.dp), tint = scheme.primary)
                    Text(WeatherRepo.format(d.minC, fahrenheit), Modifier.widthIn(min = 56.dp), textAlign = TextAlign.End, color = scheme.onSurfaceVariant)
                    Text(WeatherRepo.format(d.maxC, fahrenheit), Modifier.widthIn(min = 48.dp), textAlign = TextAlign.End)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                // Open-Meteo asks to be credited (CC BY 4.0).
                "Open-Meteo · " + stringResource(R.string.weather_updated, DateUtils.getRelativeTimeSpanString(f.at, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}
