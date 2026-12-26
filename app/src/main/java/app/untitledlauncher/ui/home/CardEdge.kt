package app.untitledlauncher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.untitledapps.kit.theme.Accent

/** The room the pill's shadow takes on each side: its cards slide in a window that much wider. */
internal val EdgeAir = 12.dp

/**
 * The pill's ground, closed or open: [color] cut to [shape], a thin edge and a soft shadow, so it
 * stands out over a widget of its own color. While it opens or closes, only the cut: one ground
 * grows behind both (see [LocalGroundApart]).
 */
@Composable
internal fun Modifier.cardGround(shape: Shape, color: Color): Modifier =
    if (LocalGroundApart.current) clip(shape)
    else shadow(6.dp, shape, clip = false).clip(shape).background(color).border(1.dp, cardEdge(color), shape)

/** The thin edge round something of this color: light on a dark one, dark on a light one. */
internal fun cardEdge(ground: Color): Color = if (ground.luminance() < 0.5f) Color.White.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.2f)

/** The pill is opening or closing: its cards leave their ground to the one drawn behind them. */
internal val LocalGroundApart = androidx.compose.runtime.compositionLocalOf { false }

/** Wider than its place by [by] on each side, taking no more room for it: what's drawn there isn't cut. */
internal fun Modifier.bleed(by: Dp): Modifier = layout { m, c ->
    val x = by.roundToPx()
    val p = m.measure(if (c.hasBoundedWidth) c.copy(minWidth = c.minWidth + 2 * x, maxWidth = c.maxWidth + 2 * x) else c)
    layout((p.width - 2 * x).coerceAtLeast(0), p.height) { p.place(-x, 0) }
}

/** An open card's list, fading out at the end where there's more to scroll to. */
internal fun Modifier.fadeEnds(scroll: ScrollableState): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    // The fades made once per size, not at each frame of a scroll.
    .drawWithCache {
        val fade = 18.dp.toPx()
        val foot = Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = size.height - fade, endY = size.height)
        val head = Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = 0f, endY = fade)
        onDrawWithContent {
            drawContent()
            if (scroll.canScrollForward) drawRect(foot, blendMode = BlendMode.DstIn)
            if (scroll.canScrollBackward) drawRect(head, blendMode = BlendMode.DstIn)
        }
    }

/** Throws confetti over home from a place on screen, in shades of an accent (none: the theme's). Drawn by home, so nothing cuts it. */
internal val LocalCelebrate = staticCompositionLocalOf<(Offset, Accent) -> Unit> { { _, _ -> } }

/** [color], as one of the kit's accents: its hue, and how vivid it is. A grey one is none. */
internal fun accentOf(color: Int?): Accent {
    if (color == null) return Accent.None
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color, hsv)
    return if (hsv[1] < 0.08f) Accent.None else Accent(hsv[0], hsv[1].coerceIn(0.4f, 1f))
}
