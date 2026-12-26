package app.untitledlauncher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.Morph
import kotlinx.coroutines.launch

/** The shapes an icon may take when pressed: Material's expressive ones, the rounder of them. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val PressShapes by lazy {
    listOf(
        MaterialShapes.Cookie6Sided, MaterialShapes.Cookie7Sided, MaterialShapes.Cookie9Sided, MaterialShapes.Cookie12Sided,
        MaterialShapes.Clover8Leaf, MaterialShapes.Sunny, MaterialShapes.Flower, MaterialShapes.SoftBurst,
    ).map { Morph(MaterialShapes.Circle, it) }
}

/** [morph] at [progress], stretched over the bounds. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private class MorphShape(val morph: Morph, val progress: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = morph.toPath(progress, Path())
        path.transform(Matrix().apply { scale(size.width, size.height) })
        return Outline.Generic(path)
    }
}

/**
 * Pressed, the icon takes one of Material's shapes, a new one each time, a little smaller and
 * turned a little; let go, it springs back round. Everything in the layer: no recomposition.
 */
@Composable
fun Modifier.pressShape(interaction: InteractionSource?): Modifier {
    if (interaction == null) return this
    val p = remember { Animatable(0f) }
    val pick = remember { intArrayOf(0) }
    LaunchedEffect(interaction) {
        interaction.interactions.collect { i ->
            when (i) {
                is PressInteraction.Press -> {
                    pick[0] = PressShapes.indices.random()
                    launch { p.animateTo(1f, spring(0.6f, 800f)) }
                }
                is PressInteraction.Release, is PressInteraction.Cancel -> launch { p.animateTo(0f, spring(0.5f, 380f)) }
            }
        }
    }
    return graphicsLayer {
        val v = p.value
        if (v > 0.001f) {
            shape = MorphShape(PressShapes[pick[0]], v.coerceIn(0f, 1f))
            clip = true
        } else clip = false
        val s = 1f - 0.08f * v
        scaleX = s; scaleY = s
        rotationZ = 8f * v
    }
}
