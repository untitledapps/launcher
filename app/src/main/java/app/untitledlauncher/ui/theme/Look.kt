package app.untitledlauncher.ui.theme

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

object Look {
    /** Behind search and the drawer: nearly opaque, as they come in. */
    fun veil(solid: Color, p: Float): Color = solid.copy(alpha = 0.9f * p)
}

/** The launcher's surfaces: a plain Material 3 [Surface]. */
@Composable
fun StyledSurface(
    shape: Shape,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    if (onClick != null) Surface(onClick = onClick, shape = shape, color = color, modifier = modifier, content = content)
    else Surface(shape = shape, color = color, modifier = modifier, content = content)
}
