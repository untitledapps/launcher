package app.untitledlauncher.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ManageSearch
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.untitledapps.kit.components.segmentShape

/** Each sub-page's own icon: on the row that opens it, and in its info box when it has one. */
internal object PageIcons {
    val Weather = Icons.Rounded.Cloud
    val Apps = Icons.Rounded.Edit
    val Commands = Icons.Rounded.Bolt
    val SearchApps = Icons.Rounded.Search
    val Sources = Icons.AutoMirrored.Rounded.ManageSearch
    val Web = Icons.Rounded.Language
    val Memory = Icons.Rounded.Shield
}

/** A page's info box: what it's for, or how it works. */
@Composable
internal fun InfoBox(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(20.dp), color = scheme.secondaryContainer, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = scheme.onSecondaryContainer)
            Spacer(Modifier.width(14.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = scheme.onSecondaryContainer)
        }
    }
}

/** Row [index] of a card of [count], as the kit's groups draw theirs: for lists too long to be one. */
@Composable
internal fun CardRow(index: Int, count: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        shape = segmentShape(index, count),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth().padding(bottom = 2.dp),
        content = content,
    )
}

/** An icon in a round, as the kit's rows wear theirs. */
@Composable
internal fun RoundIcon(icon: ImageVector) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.size(36.dp).background(scheme.secondaryContainer, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(20.dp), tint = scheme.onSecondaryContainer)
    }
}

/** A small title inside a section, over the first of the rows it names. */
@Composable
internal fun RowsTitle(text: String) {
    Text(
        text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp).semantics { heading() },
    )
}
