package app.untitledlauncher.ui.home

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import app.untitledlauncher.data.BlockKind
import app.untitledlauncher.data.HomeBlock
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Home's editor without a screen: blocks laid out one under the other (two half ones side by
 * side), as the column does, after each move.
 */
class HomeEditorTest {
    /** Where the blocks are, laid out again from their order and heights. */
    private class Column(val heights: Map<String, Float>, val half: Set<String> = emptySet()) : Places() {
        val rects = LinkedHashMap<String, Rect>()
        override val keys: Collection<String> get() = rects.keys
        override fun get(key: String): Rect? = rects[key]

        fun layout(blocks: List<HomeBlock>) {
            rects.clear()
            var y = 0f
            var i = 0
            while (i < blocks.size) {
                val k = blocks[i].key
                val h = heights.getValue(k)
                val next = blocks.getOrNull(i + 1)?.key
                if (k in half && next != null && next in half) {
                    rects[k] = Rect(Offset(0f, y), Size(500f, h))
                    rects[next] = Rect(Offset(500f, y), Size(500f, h))
                    y += h; i += 2
                } else {
                    rects[k] = Rect(Offset(0f, y), Size(1000f, h)); y += h; i++
                }
            }
        }
    }

    private fun widget(id: Int, x: Int = 4, y: Int = 2) = HomeBlock(BlockKind.Widget, id, spanX = x, spanY = y)
    private val clock = HomeBlock(BlockKind.Clock)
    private val gap = HomeBlock(BlockKind.Gap)

    private fun editor(blocks: List<HomeBlock>, column: Column): HomeEditor =
        HomeEditor(column).also {
            it.density = 1f
            it.cellDp = 80f
            it.begin(blocks)
            column.layout(blocks)
        }

    /** What the column does on each frame: lays the blocks out, the carried one where it says. */
    private fun HomeEditor.frame(column: Column): Offset {
        column.layout(blocks)
        val key = dragKey ?: return Offset.Zero
        return carriedAt(column[key]!!.topLeft, Offset.Zero)
    }

    private fun keys(e: HomeEditor) = e.blocks.map { it.key }

    @Test
    fun carriedBlockNeverLeavesTheFinger() {
        // The calendar's jump: dragged past its neighbors, the block must stay under the finger,
        // swap or not, frame after frame.
        val col = Column(mapOf("w1" to 400f, "w4" to 200f, "w2" to 300f, "w3" to 250f))
        val e = editor(listOf(widget(1), widget(4), widget(2), widget(3)), col)
        e.pick("w1")
        var moved = 0f
        repeat(80) {
            e.dragBy(Offset(0f, 10f)); moved += 10f
            val at = e.frame(col)
            assertEquals("frame $it", moved, at.y, 0.01f)
            assertEquals(0f, at.x, 0.01f)
        }
        assertEquals(listOf("w4", "w2", "w3", "w1"), keys(e))
        // And back up.
        repeat(80) {
            e.dragBy(Offset(0f, -10f)); moved -= 10f
            assertEquals(moved, e.frame(col).y, 0.01f)
        }
        assertEquals(listOf("w1", "w4", "w2", "w3"), keys(e))
    }

    @Test
    fun swapsOnlyPastTheMiddleAndAMargin() {
        val col = Column(mapOf("w1" to 200f, "w2" to 300f))
        val e = editor(listOf(widget(1), widget(2)), col)
        e.pick("w1")
        // w2's middle is at 350, the margin 16: w1's bottom (200 + travel) must pass 366.
        e.dragBy(Offset(0f, 166f)); e.frame(col)
        assertEquals(listOf("w1", "w2"), keys(e))
        e.dragBy(Offset(0f, 1f)); e.frame(col)
        assertEquals(listOf("w2", "w1"), keys(e))
        // A little back up doesn't swap back (no flicker between two places).
        e.dragBy(Offset(0f, -20f)); e.frame(col)
        assertEquals(listOf("w2", "w1"), keys(e))
    }

    @Test
    fun oneSwapAtATimeUntilLaidOut() {
        val col = Column(mapOf("w1" to 100f, "w2" to 100f, "w3" to 100f, "w4" to 100f))
        val e = editor(listOf(widget(1), widget(2), widget(3), widget(4)), col)
        e.pick("w1")
        // A big jump of the finger: only one swap until the column has laid it out.
        e.dragBy(Offset(0f, 250f))
        e.dragBy(Offset(0f, 1f))
        assertEquals(listOf("w2", "w1", "w3", "w4"), keys(e))
        e.frame(col)
        e.dragBy(Offset(0f, 1f))
        assertEquals(listOf("w2", "w3", "w1", "w4"), keys(e))
    }

    @Test
    fun halfWidgetsSwapSideways() {
        val col = Column(mapOf("w1" to 200f, "w2" to 200f), half = setOf("w1", "w2"))
        val e = editor(listOf(widget(1, x = 2), widget(2, x = 2)), col)
        e.pick("w1")
        // Same row: by their middles across, not down.
        e.dragBy(Offset(0f, 300f)); e.frame(col)
        assertEquals(listOf("w1", "w2"), keys(e))
        e.dragBy(Offset(520f, -300f)); e.frame(col)
        assertEquals(listOf("w2", "w1"), keys(e))
    }

    @Test
    fun freeSpaceIsAWall() {
        val col = Column(mapOf("w1" to 200f, "Gap" to 400f, "w2" to 200f))
        val e = editor(listOf(widget(1), gap, widget(2)), col)
        e.pick("w1")
        repeat(100) { e.dragBy(Offset(0f, 10f)); e.frame(col) }
        assertEquals(listOf("w1", "Gap", "w2"), keys(e))
    }

    @Test
    fun dropSettlesIntoItsSlot() = runBlocking {
        val col = Column(mapOf("w1" to 200f, "w2" to 300f))
        val e = editor(listOf(widget(1), widget(2)), col)
        e.pick("w1")
        e.dragBy(Offset(30f, 400f)); e.frame(col)
        e.dragBy(Offset(0f, 1f)); e.frame(col)
        assertEquals(listOf("w2", "w1"), keys(e))
        var t = 0L
        val frames = object : MonotonicFrameClock {
            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R { t += 16_000_000L; return onFrame(t) }
        }
        withContext(frames) { e.drop() }
        assertNull(e.dragKey)
        assertEquals(Offset.Zero, e.drag)
    }

    @Test
    fun widgetResizesByCellsWithinItsLimits() {
        val col = Column(mapOf("w1" to 200f))
        val e = editor(listOf(widget(1, x = 2, y = 2)), col)
        e.limits = { intArrayOf(1, 1, 4, 3) }
        val step = (80f + WidgetGrid.GAP)
        e.startResize("w1")
        e.resizeBy(Offset(step * 0.4f, 0f), 1000f, 1f)
        assertEquals(2, e.pending!!.spanX)
        e.resizeBy(Offset(step * 0.2f, step * 0.6f), 1000f, 1f)
        assertEquals(3, e.pending!!.spanX)
        assertEquals(3, e.pending!!.spanY)
        // Past its limits (4 across, 3 down): it stops there, the frame stretches less and less.
        e.resizeBy(Offset(step * 4f, step * 4f), 1000f, 1f)
        assertEquals(4, e.pending!!.spanX)
        assertEquals(3, e.pending!!.spanY)
        assertTrue(e.rest.x < step * 4.6f && e.rest.x > step * 2f)
        e.endResize()
        assertEquals(4, e.blocks[0].spanX)
        assertEquals(3, e.blocks[0].spanY)
        // Only the stretch past the cells is left for the frame to spring back from.
        assertTrue(e.rest.x > 0f && e.rest.x < step * 2f)
        assertTrue(!e.resizing)
    }

    @Test
    fun spacerAndClockStayInBounds() {
        val spacer = HomeBlock(BlockKind.Spacer, 7, heightDp = 48)
        val col = Column(mapOf("s7" to 48f, "Clock" to 200f))
        val e = editor(listOf(spacer, clock), col)
        e.startResize("s7"); e.resizeBy(Offset(0f, 10_000f), 1000f, 1f); e.endResize()
        assertEquals(480, e.blocks[0].heightDp)
        e.startResize("s7"); e.resizeBy(Offset(0f, -10_000f), 1000f, 1f); e.endResize()
        // Never thinner than can still be picked while editing.
        assertEquals(SpacerMin, e.blocks[0].heightDp)
        e.startResize("Clock"); e.resizeBy(Offset(5_000f, 5_000f), 1000f, 1f); e.endResize()
        assertEquals(2f, e.blocks[1].scale, 0f)
        e.startResize("Clock"); e.resizeBy(Offset(-50_000f, 0f), 1000f, 1f); e.endResize()
        assertEquals(0.6f, e.blocks[1].scale, 0f)
    }

    @Test
    fun savedChangesWaitForTheHandToLetGo() {
        val col = Column(mapOf("w1" to 200f, "w2" to 200f, "w3" to 200f))
        val e = editor(listOf(widget(1), widget(2)), col)
        e.pick("w1")
        e.sync(listOf(widget(1), widget(2), widget(3)))
        assertEquals(listOf("w1", "w2"), keys(e))
        runBlocking {
            withContext(object : MonotonicFrameClock {
                var t = 0L
                override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R { t += 16_000_000L; return onFrame(t) }
            }) { e.drop() }
        }
        e.sync(listOf(widget(1), widget(2), widget(3)))
        assertEquals(listOf("w1", "w2", "w3"), keys(e))
    }

    @Test
    fun longPressFindsTheBlockNotTheFreeSpace() {
        val col = Column(mapOf("w1" to 200f, "Gap" to 400f, "w2" to 200f))
        val e = editor(listOf(widget(1), gap, widget(2)), col)
        assertEquals("w1", e.keyAt(Offset(10f, 10f)))
        assertNull(e.keyAt(Offset(10f, 300f)))
        assertEquals("w2", e.keyAt(Offset(10f, 700f)))
    }
}
