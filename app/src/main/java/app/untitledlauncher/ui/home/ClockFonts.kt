package app.untitledlauncher.ui.home

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.res.ResourcesCompat
import app.untitledlauncher.R

/**
 * The clock's one font, shipped with the app (a rounded font that stretches in width and
 * weight), in seven steps each way: between them it stays readable, a thin narrow 1 never
 * passes for a 7, wide bold digits never touch.
 */
object ClockFonts {
    val WIDTHS = intArrayOf(50, 62, 75, 87, 100, 112, 125)
    val WEIGHTS = intArrayOf(250, 320, 390, 460, 530, 600, 680)

    private var base: Typeface? = null
    private val families = HashMap<Long, FontFamily>()

    fun typeface(context: Context): Typeface =
        base ?: (runCatching { ResourcesCompat.getFont(context, R.font.google_sans_flex) }.getOrNull() ?: Typeface.DEFAULT).also { base = it }

    private fun width(step: Int) = WIDTHS[step.coerceIn(0, 6)]
    private fun weight(step: Int) = WEIGHTS[step.coerceIn(0, 6)]

    /** A paint for drawing the digits as outlines, [sizePx] tall. */
    fun paint(context: Context, sizePx: Float, widthStep: Int, weightStep: Int): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = typeface(context)
        textSize = sizePx
        fontVariationSettings = "'wdth' ${width(widthStep)}, 'wght' ${weight(weightStep)}, 'ROND' 100"
        fontFeatureSettings = "tnum"
    }

    /** The same font for text (the line under the time), at a [weight] of its own. */
    fun family(widthStep: Int = 3, weight: Int = 500): FontFamily = families.getOrPut(widthStep.toLong() * 10_000 + weight) {
        FontFamily(
            Font(
                R.font.google_sans_flex,
                FontWeight(weight),
                variationSettings = FontVariation.Settings(
                    FontVariation.weight(weight),
                    FontVariation.width(width(widthStep).toFloat()),
                    FontVariation.Setting("ROND", 100f),
                ),
            ),
        )
    }
}
