package app.untitledlauncher.ui.components

import android.graphics.Rect
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Work
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.search.AppEntry
import app.untitledlauncher.search.atWork
import app.untitledlauncher.system.IconCache
import app.untitledlauncher.system.IconLook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

val LocalIcons = staticCompositionLocalOf<IconCache> { error("No icon cache") }

/** The look icons get from the settings and the theme. */
@Composable
fun rememberIconLook(settings: LauncherSettings, size: Dp): IconLook {
    val px = with(LocalDensity.current) { size.roundToPx() }
    val scheme = MaterialTheme.colorScheme
    // The theme's colors only matter to icons that wear them (themed, or a monochrome pack):
    // for the others, a new wallpaper or a switch to dark keeps every icon already drawn.
    val tinted = settings.iconStyle != app.untitledlauncher.data.IconStyle.Original ||
        settings.iconPack?.let { app.untitledlauncher.system.IconPacks.isMonochrome(it) } == true
    val bg = if (tinted) scheme.primaryContainer.toArgb() else 0
    val fg = if (tinted) scheme.onPrimaryContainer.toArgb() else 0
    return remember(settings.iconStyle, settings.iconShape, px, bg, fg, settings.iconPack) {
        IconLook(settings.iconStyle, settings.iconShape, px, bg, fg, settings.iconPack)
    }
}

/** Holds where an icon sits on screen, for the launch animation to grow from it. */
class IconBounds {
    var coordinates: LayoutCoordinates? = null
    fun rect(): Rect? = coordinates?.takeIf { it.isAttached }?.boundsInWindow()?.let {
        Rect(it.left.roundToInt(), it.top.roundToInt(), it.right.roundToInt(), it.bottom.roundToInt())
    }
}

@Composable
fun AppIcon(
    app: AppEntry, look: IconLook, size: Dp, modifier: Modifier = Modifier, bounds: IconBounds? = null, press: androidx.compose.foundation.interaction.InteractionSource? = null,
    /** The notification dot: off where the notifications themselves are shown (the pill's card). */
    badge: Boolean = true,
) {
    val icons = LocalIcons.current
    // On a new app the state keeps the last one's icon: start again from this app's, never keep that.
    // A new day draws a calendar's icon of the day again (the others come back from the cache).
    val day = LocalToday.current
    val bitmap: ImageBitmap? by produceState(icons.cached(app, look), app.key, look, day) {
        value = icons.cached(app, look) ?: withContext(Dispatchers.IO) { icons.load(app, look) }
    }
    val badges = LocalBadges.current[app.profileKey] ?: 0
    Box(modifier.size(size).let { m -> if (bounds != null) m.onGloballyPositioned { bounds.coordinates = it } else m }) {
        Box(Modifier.pressShape(press)) {
            // Its profile paused: grey, and paler.
            bitmap?.let { Image(it, contentDescription = null, Modifier.size(size), alpha = if (app.paused) 0.5f else 1f, colorFilter = if (app.paused) Grey else null) }
        }
        if (app.work) WorkMark(size, app.paused, Modifier.align(androidx.compose.ui.Alignment.BottomEnd))
        if (badge) Badge(badges, size, LocalBadgeCount.current)
    }
}

private val Grey = androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(0f) })

/** The briefcase on a work app's icon: what tells it from the same app outside work. */
@Composable
private fun WorkMark(size: Dp, paused: Boolean, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val d = size * 0.4f
    Box(
        modifier.offset(d * 0.12f, d * 0.12f).size(d)
            .background(scheme.surface, CircleShape).padding(d * 0.08f)
            .background(if (paused) scheme.surfaceContainerHighest else scheme.primary, CircleShape),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        androidx.compose.material3.Icon(
            Icons.Rounded.Work, androidx.compose.ui.res.stringResource(if (paused) app.untitledlauncher.R.string.work_paused_short else app.untitledlauncher.R.string.work),
            Modifier.size(d * 0.52f), tint = if (paused) scheme.onSurfaceVariant else scheme.onPrimary,
        )
    }
}

@Composable
fun ShortcutIcon(info: android.content.pm.ShortcutInfo, look: IconLook, size: Dp, modifier: Modifier = Modifier) {
    val icons = LocalIcons.current
    val bitmap: ImageBitmap? by produceState(icons.cachedShortcut(info, look), info.id, info.`package`, info.atWork, look) {
        value = icons.cachedShortcut(info, look) ?: withContext(Dispatchers.IO) { icons.loadShortcut(info, look) }
    }
    Box(modifier.size(size)) {
        bitmap?.let { Image(it, contentDescription = null, Modifier.size(size)) }
        if (info.atWork) WorkMark(size, false, Modifier.align(androidx.compose.ui.Alignment.BottomEnd))
    }
}

val RowIconSize = 40.dp
