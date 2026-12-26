package app.untitledlauncher.system

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** A themed icon made from an app's colored icon: crisp, never inverted, at one size. */
@RunWith(AndroidJUnit4::class)
class ThemedMarkTest {
    private val s = 192
    private val ink = 0xFF3F3A78.toInt()
    private val ground = 0xFFE2DFFF.toInt()

    /** A plate in [plate], a square drawing in [mark] taking [share] of the icon, a soft shadow under it. */
    private fun icon(plate: Int, mark: Int, share: Float, shadow: Boolean = true) = createBitmap(s, s).also { b ->
        val c = Canvas(b)
        c.drawColor(plate)
        val half = s * share / 2
        val r = RectF(s / 2 - half, s / 2 - half, s / 2 + half, s / 2 + half)
        if (shadow) c.drawRect(RectF(r).apply { offset(0f, s * 0.04f) }, Paint().apply { color = Color.argb(90, 0, 0, 0); maskFilter = android.graphics.BlurMaskFilter(s * 0.06f, android.graphics.BlurMaskFilter.Blur.NORMAL) })
        c.drawRect(r, Paint().apply { color = mark })
    }

    private fun alphaAt(b: android.graphics.Bitmap, x: Int, y: Int) = Color.alpha(b.getPixel(x, y))

    @Test
    fun aShadowLeavesNoHalo() {
        // A dark drawing with a soft shadow on a light plate: the shadow isn't part of it.
        val out = IconCache.themedMark(icon(Color.rgb(235, 235, 238), Color.rgb(25, 25, 30), 0.5f), ink, ground)
        var soft = 0
        for (y in 0 until s) for (x in 0 until s) if (alphaAt(out, x, y) in 30..220) soft++
        // Only the antialiased outline: a thin line around the square, nothing blurred.
        assertTrue("soft pixels $soft", soft < s * 4 * 2)
    }

    @Test
    fun aSmallDrawingIsSetAtTheCommonSize() {
        // A drawing taking a quarter of its icon comes out as big as one taking two thirds.
        fun width(share: Float): Int {
            val out = IconCache.themedMark(icon(Color.rgb(30, 110, 240), Color.WHITE, share, shadow = false), ink, ground)
            return (0 until s).count { x -> alphaAt(out, x, s / 2) > 128 }
        }
        val small = width(0.25f); val big = width(0.66f)
        assertTrue("small $small big $big", kotlin.math.abs(small - big) <= 4 && small > s * 0.5f)
    }

    @Test
    fun aPictureIsNeverInverted() {
        // Many colors in soft steps (a picture): its dark corner stays the darker tone, on a dark theme too.
        val pic = createBitmap(s, s).also { b ->
            for (y in 0 until s) for (x in 0 until s) b.setPixel(x, y, Color.HSVToColor(floatArrayOf((x * 360f / s), 0.6f + 0.4f * y / s, (x + y).toFloat() / (2 * s))))
        }
        val darkInk = 0xFFC6C0FF.toInt(); val darkGround = 0xFF2F2B55.toInt()
        val out = IconCache.themedMark(pic, darkInk, darkGround)
        fun lum(p: Int) = 0.299f * Color.red(p) + 0.587f * Color.green(p) + 0.114f * Color.blue(p)
        assertTrue("dark corner ${lum(out.getPixel(4, 4))} light corner ${lum(out.getPixel(s - 5, s - 5))}", lum(out.getPixel(4, 4)) < lum(out.getPixel(s - 5, s - 5)))
    }

    @Test
    fun aRingIsDrawnNotTheShadeItHolds() {
        // A light ring on a grey plate holding a larger dark disc: the ring is the drawing.
        val b = createBitmap(s, s).also { b ->
            val c = Canvas(b)
            c.drawColor(Color.rgb(158, 163, 177))
            c.drawCircle(s / 2f, s / 2f, s * 0.4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(235, 235, 238) })
            c.drawCircle(s / 2f, s / 2f, s * 0.3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(100, 104, 115) })
        }
        val out = IconCache.themedMark(b, ink, ground)
        // Set at the common size: the ring now runs from 0.225 to 0.3 of the icon from its middle.
        assertTrue("middle ${alphaAt(out, s / 2, s / 2)}", alphaAt(out, s / 2, s / 2) < 60)
        assertTrue("ring ${alphaAt(out, s / 2 + (s * 0.26f).toInt(), s / 2)}", alphaAt(out, s / 2 + (s * 0.26f).toInt(), s / 2) > 200)
    }

    @Test
    fun aWordKeepsAllItsLetters() {
        // A logo over a line of small letters, one a little bigger: none of the letters is dropped.
        val b = createBitmap(s, s).also { b ->
            val c = Canvas(b)
            c.drawColor(Color.rgb(255, 128, 0))
            val white = Paint().apply { color = Color.WHITE }
            c.drawRect(RectF(s * 0.35f, s * 0.2f, s * 0.65f, s * 0.5f), white)
            var x = s * 0.18f
            repeat(9) { n ->
                val wide = if (n == 4) 0.065f else 0.04f
                c.drawRect(RectF(x, s * 0.6f, x + s * wide, s * (if (n == 4) 0.645f else 0.64f)), white)
                x += s * (wide + 0.03f)
            }
        }
        val out = IconCache.themedMark(b, ink, ground)
        // Rows with ink, then the empty rows between the logo and its word: what's below is the word.
        val inked = (0 until s).map { y -> (0 until s).count { x -> alphaAt(out, x, y) > 128 } }
        val top = inked.indexOfFirst { it > 0 }
        val gap = (top until s).first { inked[it] == 0 }
        val word = inked.drop(gap).sum(); val all = inked.sum()
        assertTrue("word $word of $all", word > all * 0.1f)
    }
}
