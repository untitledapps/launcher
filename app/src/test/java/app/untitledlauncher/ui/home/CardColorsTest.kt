package app.untitledlauncher.ui.home

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.github.untitledapps.kit.theme.PaletteChoice
import io.github.untitledapps.kit.theme.toKolor
import com.materialkolor.material3.dynamicColorScheme
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The cards follow the theme, dark or light: what's colored on them must still read with any
 * wallpaper (gray ones make a near black primary), light or dark theme, any palette style.
 */
class CardColorsTest {
    private fun ground(s: ColorScheme) = cardGround(s)
    private fun battery(s: ColorScheme) = batteryGround(s)

    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    private val seeds = listOf(
        Color(0xFF808080), Color(0xFF202020), Color(0xFFF0F0F0), Color.Black, Color.White,
        Color(0xFF3F51B5), Color(0xFFFFEB3B), Color(0xFFE91E63), Color(0xFF2E7D32), Color(0xFF6D4C41),
    )

    private val schemes: List<Pair<String, ColorScheme>> = buildList {
        add("baseline light" to lightColorScheme())
        add("baseline dark" to darkColorScheme())
        for (seed in seeds) for (dark in listOf(false, true)) for (style in PaletteChoice.entries) for (level in listOf(0.0, 1.0)) {
            add("$seed dark=$dark $style $level" to dynamicColorScheme(seedColor = seed, isDark = dark, isAmoled = false, style = style.toKolor(), contrastLevel = level))
        }
    }

    @Test
    fun iconReadsOnTheCard() {
        for ((name, s) in schemes) {
            val dot = cardDot(s)
            assertTrue("$name: dot ${contrast(dot, ground(s))}", contrast(dot, ground(s)) >= 3.0)
            assertTrue("$name: ink", contrast(inkOn(dot), dot) >= 4.5)
        }
    }

    @Test
    fun batteryFillReadsOnTheCard() {
        for ((name, s) in schemes) for (b in listOf(BatteryNow(40, true, 0), BatteryNow(10, false, 0))) {
            val fill = batteryFill(s, b)
            assertTrue("$name $b: fill ${contrast(fill, battery(s))}", contrast(fill, battery(s)) >= 3.0)
            assertTrue("$name $b: bolt on fill", contrast(inkOn(fill), fill) >= 4.5)
        }
    }

    @Test
    fun inkPicksTheReadableOne() {
        assertTrue(inkOn(Color.White).luminance() < 0.1f)
        assertTrue(inkOn(Color.Black) == Color.White)
        assertTrue(inkOn(Color(0xFF808080)).let { contrast(it, Color(0xFF808080)) >= 3.0 })
    }

    @Test
    fun theCardIsTheWidgetsGround() {
        // As Untitled Notes' widgets: the theme's container, not a fixed near-black.
        for ((name, sc) in schemes) assertTrue(name, cardGround(sc) == sc.surfaceContainer)
    }
}
