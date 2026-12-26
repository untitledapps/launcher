package app.untitledlauncher.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Apps with notifications, and how many. Followed by the icons that read it only: a notification
 * doesn't compose the whole screen again.
 */
val LocalBadges = compositionLocalOf<Map<String, Int>> { emptyMap() }
/** Show the number on the badge, not just a dot. */
val LocalBadgeCount = staticCompositionLocalOf { false }

/**
 * Today, as a day number: icons that change with the day (a calendar's own icon of the day) are
 * drawn again when it changes. Read only by them, so nothing else redraws at midnight.
 */
val LocalToday = compositionLocalOf { today() }

/** Days since 1970, in the phone's time zone. */
fun today(now: Long = System.currentTimeMillis()): Long {
    val zone = java.util.TimeZone.getDefault()
    return (now + zone.getOffset(now)) / 86_400_000L
}

/**
 * The badge on the icon's corner while the app has notifications; it pops in and out. Inside a
 * white edge, the theme's colors drift slowly along the diagonal. With [count] shown, a pill
 * holding the number, the same colors drifting.
 */
/**
 * The badge's colors, corner to corner: light tones in a light theme, deep ones in a dark theme.
 * Every one of them, not only their average, keeps the number readable: it's drawn over each in
 * turn as they drift (a gray theme's containers go from light to dark).
 */
internal fun badgeColors(scheme: androidx.compose.material3.ColorScheme): List<Color> {
    val tones = badgeTones(scheme)
    return if (badgeDigit(scheme) == Color.White) tones.map { it.toward(Color.Black) { l -> l <= DigitWhiteMax } }
    else tones.map { it.toward(Color.White) { l -> l >= DigitBlackMin } }
}

private fun badgeTones(scheme: androidx.compose.material3.ColorScheme): List<Color> =
    if (scheme.surface.luminance() < 0.5f) listOf(scheme.primaryContainer, scheme.tertiaryContainer, scheme.secondaryContainer, scheme.tertiaryContainer, scheme.primaryContainer)
    else listOf(scheme.primary, scheme.tertiary, scheme.secondary, scheme.tertiary, scheme.primary).map { androidx.compose.ui.graphics.lerp(it, Color.White, 0.25f) }

/** The number on the badge: white, unless a light theme's own colors are light (a pale accent). */
internal fun badgeDigit(scheme: androidx.compose.material3.ColorScheme): Color =
    if (scheme.surface.luminance() < 0.5f || badgeTones(scheme).map { it.luminance() }.average() < 0.3) Color.White else Color.Black.copy(alpha = 0.85f)

/** The lightest ground a white digit reads on, and the darkest a black one does (4.5 to 1). */
private const val DigitWhiteMax = 0.18f
private const val DigitBlackMin = 0.32f

private fun Color.toward(end: Color, fits: (Float) -> Boolean): Color =
    (0..20).map { androidx.compose.ui.graphics.lerp(this, end, it / 20f) }.first { fits(it.luminance()) }

@Composable
fun Badge(count: Int, size: Dp, showCount: Boolean) {
    val shown = count > 0
    val scale by animateFloatAsState(if (shown) 1f else 0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "badge")
    if (scale <= 0f) return
    val scheme = MaterialTheme.colorScheme
    // Inside a white edge, the theme's colors: lifted toward white in a light theme, its deep
    // tones in a dark one (the number then reads light, as everything else there).
    val colors = remember(scheme) { badgeColors(scheme) }
    val digit = remember(scheme) { badgeDigit(scheme) }
    // Its colors drift slowly along the diagonal, corner to corner: alive, nothing pulsing. A
    // slow drift: 20 frames a second.
    val time = remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val start = androidx.compose.runtime.withFrameMillis { it }
        io.github.untitledapps.kit.components.endless {
            while (true) { kotlinx.coroutines.delay(50L); androidx.compose.runtime.withFrameMillis { time.longValue = it - start } }
        }
    }
    if (showCount) {
        val h = size * 0.3f
        val text = if (count > 99) "99+" else count.toString()
        Box(
            Modifier.offset(size - h * 1.1f, -h * 0.25f).height(h).widthIn(min = h).scale(scale)
                .drawWithCache {
                    val drift = DriftBrush(colors, this.size)
                    val edge = 1.5.dp.toPx()
                    onDrawBehind {
                        drawRoundRect(Color.White, cornerRadius = CornerRadius(this.size.height / 2))
                        drawRoundRect(drift.at(time.longValue), Offset(edge, edge), androidx.compose.ui.geometry.Size(this.size.width - 2 * edge, this.size.height - 2 * edge), CornerRadius(this.size.height / 2 - edge))
                    }
                }
                .padding(horizontal = h * 0.28f),
            contentAlignment = Alignment.Center,
        ) {
            // Sized by the badge, not by the phone's text size: bigger, the digits were cut.
            val d = androidx.compose.ui.platform.LocalDensity.current
            Text(text, color = digit, style = TextStyle(fontSize = with(d) { (h * 0.71f).toSp() }, fontWeight = FontWeight.Bold, lineHeight = with(d) { (h * 0.8f).toSp() }))
        }
        return
    }
    val d = size * 0.24f
    androidx.compose.foundation.layout.Spacer(Modifier.offset(size - d * 0.95f, -d * 0.05f).size(d).scale(scale).drawWithCache {
        val drift = DriftBrush(colors, this.size)
        val r = this.size.minDimension / 2
        onDrawBehind {
            drawCircle(Color.White, r)
            drawCircle(drift.at(time.longValue), r - 1.5.dp.toPx())
        }
    })
}

/**
 * The badge's colors along the diagonal, mirrored past its ends: one shader made for the badge's
 * size, moved along by a matrix each frame (a full drift every 3.2 s).
 */
private class DriftBrush(colors: List<Color>, size: androidx.compose.ui.geometry.Size) {
    private val span = size.width + size.height
    private val slope = if (span > 0f) size.height / span else 0f
    private val shader = androidx.compose.ui.graphics.LinearGradientShader(Offset.Zero, Offset(span * 2, span * 2 * slope), colors, tileMode = TileMode.Mirror)
    private val brush = androidx.compose.ui.graphics.ShaderBrush(shader)
    private val matrix = android.graphics.Matrix()

    fun at(ms: Long): Brush {
        val o = (ms % 3200L) / 3200f * span * 2
        matrix.setTranslate(-o, -o * slope)
        shader.setLocalMatrix(matrix)
        return brush
    }
}
