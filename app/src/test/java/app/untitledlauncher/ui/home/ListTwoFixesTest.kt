package app.untitledlauncher.ui.home

import app.untitledlauncher.data.BlockKind
import app.untitledlauncher.data.HomeBlock
import app.untitledlauncher.search.Highlight
import app.untitledlauncher.system.dailyIndex
import app.untitledlauncher.system.dailyKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ListTwoFixesTest {
    @Test
    fun theCalendarsIconOfTheDayIsTodaysAndChangesAtMidnight() {
        assertEquals(0, dailyIndex(1, 31))
        assertEquals(18, dailyIndex(19, 31))
        assertEquals(30, dailyIndex(31, 31))
        // A short set never reads past its end.
        assertEquals(29, dailyIndex(31, 30))
        // Kept under the day: the next day draws it again; other icons keep one key.
        assertNotEquals(dailyKey("cal|look", true, 19), dailyKey("cal|look", true, 20))
        assertEquals(dailyKey("app|look", false, 19), dailyKey("app|look", false, 20))
    }

    @Test
    fun boldOnlyWhereItReads() {
        // Letters picked across "Consommation des données" for "notes" were bold here and there.
        assertNull(Highlight.positions("notes", "Consommation des données"))
        assertTrue(Highlight.readable(intArrayOf(9, 10, 11, 12), "Untitled Notes"))
        assertTrue(Highlight.readable(intArrayOf(0, 7), "Google Maps"))
        assertFalse(Highlight.readable(intArrayOf(2, 6, 9), "Consommation"))
    }

    @Test
    fun aClockAddedAgainGoesOnTop() {
        val bar = HomeBlock(BlockKind.Search)
        val pill = HomeBlock(BlockKind.Music)
        val w = HomeBlock(BlockKind.Widget, 4)
        val gap = HomeBlock(BlockKind.Gap)
        val clock = HomeBlock(BlockKind.Clock)
        assertEquals(listOf(bar, clock, w, gap, pill), HomeBlock.insert(listOf(bar, w, gap, pill), clock))
        // Other blocks go before the free space.
        assertEquals(listOf(bar, clock, w, gap, pill), HomeBlock.insert(listOf(bar, clock, gap, pill), w))
    }
}
