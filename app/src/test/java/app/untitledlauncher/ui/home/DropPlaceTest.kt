package app.untitledlauncher.ui.home

import app.untitledlauncher.data.BlockKind
import app.untitledlauncher.data.HomeBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Home's order: the bar on top or at the foot, the clock on top, the pill at the foot; the rest between. */
class DropPlaceTest {
    private val search = HomeBlock(BlockKind.Search)
    private val clock = HomeBlock(BlockKind.Clock)
    private val pill = HomeBlock(BlockKind.Music)
    private val gap = HomeBlock(BlockKind.Gap)
    private val w1 = HomeBlock(BlockKind.Widget, 1, 120)
    private val w2 = HomeBlock(BlockKind.Widget, 2, 120)

    @Test
    fun anOlderLayoutTakesTheOneOrder() {
        // The pill under the search bar, the clock between two widgets.
        assertEquals(listOf(search, clock, w1, w2, gap, pill), HomeBlock.arranged(listOf(search, pill, w1, clock, w2, gap)))
        // The bar at the foot stays there, under the pill; a widget left past the free space too.
        assertEquals(listOf(clock, w1, gap, w2, pill, search), HomeBlock.arranged(listOf(clock, pill, w1, gap, w2, search)))
        assertEquals(listOf(clock, w1, gap, pill, search), HomeBlock.arranged(listOf(w1, clock, gap, search, pill)))
        // No free space, no pill, no bar: nothing invented but the free space.
        assertEquals(listOf(BlockKind.Clock, BlockKind.Widget, BlockKind.Gap), HomeBlock.arranged(listOf(w1, clock)).map { it.kind })
    }

    @Test
    fun arrangedTwiceChangesNothing() {
        for (l in listOf(listOf(search, pill, w1, clock, w2, gap), listOf(gap, pill, search, clock), listOf(clock, w1, gap, w2, pill, search))) {
            val once = HomeBlock.arranged(l)
            assertEquals(once, HomeBlock.arranged(once))
        }
    }

    @Test
    fun theBarHasTwoPlaces() {
        val top = listOf(search, clock, w1, gap, pill)
        val foot = listOf(clock, w1, gap, pill, search)
        assertEquals(foot, HomeBlock.placeBar(top, low = true))
        assertEquals(top, HomeBlock.placeBar(foot, low = false))
        assertEquals(foot, HomeBlock.placeBar(foot, low = true))
    }

    @Test
    fun theClockAndThePillAreChosenNotCarried() {
        val editor = HomeEditor().apply { begin(listOf(search, clock, w1, w2, gap, pill)) }
        for (b in listOf(clock, pill)) {
            editor.pick(b.key)
            assertEquals(b.key, editor.selected)
            assertNull(editor.dragKey)
            assertNull(editor.afterMove(b.key, -1) { true })
            assertNull(editor.afterMove(b.key, 1) { true })
        }
        // A widget moves, but not above the clock.
        editor.pick(w1.key)
        assertEquals(w1.key, editor.dragKey)
        assertNull(editor.afterMove(w1.key, -1) { true })
        assertEquals(listOf(search, clock, w2, w1, gap, pill), editor.afterMove(w1.key, 1) { true })
    }
}
