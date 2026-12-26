package app.untitledlauncher.ui.home

import app.untitledlauncher.data.BlockKind
import app.untitledlauncher.data.HomeBlock
import app.untitledlauncher.data.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The clock in words, and where the pill goes. */
class WordsClockTest {
    @Test
    fun frenchSaysItLikeAPerson() {
        assertEquals(listOf("IL", "EST", "NEUF", "HEURES", "MOINS", "m5"), timeWords(true, 8, 53))
        assertEquals(listOf("IL", "EST", "MIDI", "ET2", "DEMI"), timeWords(true, 12, 30))
        assertEquals(listOf("IL", "EST", "MINUIT", "ET2", "DEMI"), timeWords(true, 0, 30))
        assertEquals(listOf("IL", "EST", "DEUX", "HEURES", "ET2", "DEMIE"), timeWords(true, 14, 30))
        assertEquals(listOf("IL", "EST", "UNE", "HEURE", "MOINS", "LE", "QUART"), timeWords(true, 0, 45))
        assertEquals(listOf("IL", "EST", "MINUIT"), timeWords(true, 23, 58))
        assertEquals(listOf("IL", "EST", "DEUX", "HEURES", "ET", "QUART"), timeWords(true, 14, 14))
    }

    @Test
    fun englishToo() {
        assertEquals(listOf("IT", "IS", "m5", "TO", "NINE"), timeWords(false, 8, 53))
        assertEquals(listOf("IT", "IS", "THREE", "OCLOCK"), timeWords(false, 15, 1))
        assertEquals(listOf("IT", "IS", "TWENTY", "m5", "PAST", "TEN"), timeWords(false, 10, 26))
        assertEquals(listOf("IT", "IS", "TWELVE", "OCLOCK"), timeWords(false, 23, 59))
    }

    @Test
    fun everyTimeReadsInOrderInItsGrid() {
        // All day long, each word found after the one before it: the grid reads left to right, top to bottom.
        for (french in listOf(true, false)) for (h in 0 until 24) for (m in 0 until 60) {
            val words = timeWords(french, h, m)
            val starts = words.map { w -> litCells(french, listOf(w)).also { assertTrue("$w in the grid", it.isNotEmpty()) }.min() }
            assertEquals("$h:$m $words", starts.sorted(), starts)
            assertEquals("$h:$m $words", starts.size, starts.toSet().size)
        }
    }

    @Test
    fun theClocksDateIsntUndoneByItsOldBlock() {
        // A home from before the clock showed the date: a date block left, hidden under the clock.
        val home = listOf(HomeBlock(BlockKind.Search), HomeBlock(BlockKind.Clock), HomeBlock(BlockKind.Date), HomeBlock(BlockKind.Gap))
        val off = LauncherSettings(showDate = false, weather = true)
        assertEquals(false, HomeBlock.settingsOf(home, off).showDate)
        assertEquals(true, HomeBlock.settingsOf(home, off).weather)
        // Without a clock neither: it comes back as it was.
        assertEquals(false, HomeBlock.settingsOf(home.filterNot { it.kind == BlockKind.Clock }, off).showDate)
    }
}
