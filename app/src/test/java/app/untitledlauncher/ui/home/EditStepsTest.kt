package app.untitledlauncher.ui.home

import app.untitledlauncher.data.BlockKind
import app.untitledlauncher.data.HomeBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What TalkBack's actions do on home's blocks while editing: what a finger would. */
class EditStepsTest {
    private val clock = HomeBlock(BlockKind.Clock)
    private val music = HomeBlock(BlockKind.Music)
    private val date = HomeBlock(BlockKind.Date)
    private val gap = HomeBlock(BlockKind.Gap)
    private val row = HomeBlock(BlockKind.Spacer, 1, 40)
    private val search = HomeBlock(BlockKind.Search)
    private val home = listOf(clock, date, row, gap, music, search)

    @Test
    fun aBlockMovesOneStepNeverPastTheFreeSpace() {
        assertEquals(listOf(clock, row, date, gap, music, search), moved(home, date.key, 1))
        assertEquals(listOf(clock, row, date, gap, music, search), moved(home, row.key, -1))
        assertNull(moved(home, date.key, -1))
        assertNull(moved(home, row.key, 1))
        assertNull(moved(home, search.key, -1))
    }

    @Test
    fun theClockAndThePillStayPut() {
        val bar = HomeBlock(BlockKind.Search)
        val w = HomeBlock(BlockKind.Widget, 3)
        val top = listOf(bar, clock, w, row, gap, music)
        assertNull(moved(top, clock.key, -1))
        assertNull(moved(top, clock.key, 1))
        assertNull(moved(top, music.key, -1))
        // The others go between, never above the clock.
        assertEquals(listOf(bar, clock, row, w, gap, music), moved(top, w.key, 1))
        assertNull(moved(top, w.key, -1))
    }

    @Test
    fun aHiddenBlockIsStepped() {
        // The date shown by the clock isn't on home: one step goes past it.
        val seen: (HomeBlock) -> Boolean = { it.kind != BlockKind.Date }
        val w = HomeBlock(BlockKind.Widget, 5)
        assertEquals(listOf(clock, date, row, w, gap), moved(listOf(clock, w, date, row, gap), w.key, 1, seen))
    }

    @Test
    fun sizesStepWithinTheirLimits() {
        val w = HomeBlock(BlockKind.Widget, 7, spanX = 2, spanY = 2)
        val limits = intArrayOf(1, 1, 4, 3)
        assertEquals(3 to 2, stepped(w, 1, 0, 80f, limits)!!.spans(80f))
        assertNull(stepped(w.copy(spanX = 4), 1, 0, 80f, limits))
        assertEquals(1.2f, stepped(clock, 0, 1, 80f, limits)!!.scale, 0.001f)
        assertNull(stepped(clock.copy(scale = 2f), 0, 1, 80f, limits))
        assertEquals(0.6f, stepped(clock.copy(scale = 0.7f), 0, -1, 80f, limits)!!.scale, 0.001f)
        val space = HomeBlock(BlockKind.Spacer, 1, 16)
        assertEquals(40, stepped(space, 0, 1, 80f, limits)!!.heightDp)
        assertNull(stepped(music, 0, 1, 80f, limits))
    }

    @Test
    fun aSizeLeftByTheFingerGoesToTheNextFifth() {
        val limits = intArrayOf(1, 1, 4, 3)
        assertEquals(1.0f, stepped(clock.copy(scale = 1.09f), 0, -1, 80f, limits)!!.scale, 0.001f)
        assertEquals(1.2f, stepped(clock.copy(scale = 1.11f), 0, 1, 80f, limits)!!.scale, 0.001f)
        assertEquals(1.4f, stepped(clock.copy(scale = 1.2f), 0, 1, 80f, limits)!!.scale, 0.001f)
    }
}
