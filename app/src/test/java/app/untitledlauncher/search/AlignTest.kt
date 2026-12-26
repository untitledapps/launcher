package app.untitledlauncher.search

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlignTest {
    private fun at(q: String, name: String) = Match.align(q, name)!!.positions.toList()

    @Test
    fun picksWordStartsOverFirstLetters() {
        // The "m" of "maps", not the one hiding earlier in "gmail maps".
        assertTrue(at("gm", "google maps") == listOf(0, 7))
        assertTrue(at("ym", "youtube music") == listOf(0, 8))
        assertTrue(at("cal", "google calendar") == listOf(7, 8, 9))
    }

    @Test
    fun tighterScoresHigher() {
        assertTrue(Match.spread("ytm", "yt music") > Match.spread("ytm", "your tiny map"))
        assertTrue(Match.spread("ytm", "your tiny map") > Match.spread("ytm", "yesterday at home"))
        assertNull(Match.align("xyz", "spotify"))
    }

    @Test
    fun highlightsTheNameAsShown() {
        assertArrayEquals(intArrayOf(0, 1, 2), Highlight.positions("met", "Météo"))
        assertArrayEquals(intArrayOf(0, 7), Highlight.positions("gm", "Google Maps"))
        assertArrayEquals(intArrayOf(0, 1, 2, 3, 4, 5, 7, 8), Highlight.positions("google ma", "Google-Maps"))
        // A guess at a typo isn't drawn as a match.
        assertNull(Highlight.positions("settimgs", "Settings"))
    }
}
