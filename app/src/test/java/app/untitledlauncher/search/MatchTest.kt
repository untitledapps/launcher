package app.untitledlauncher.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchTest {
    private fun s(q: String, name: String) = Match.score(Text.normalize(q), Text.normalize(name))

    @Test
    fun normalizes() {
        assertEquals("cafe creme", Text.normalize("Café  Crème"))
        assertEquals("google maps", Text.normalize("Google-Maps"))
        assertEquals("strasse", Text.normalize("Straße"))
        assertEquals("ym", Text.initials("youtube music"))
    }

    @Test
    fun bands() {
        assertEquals(1f, s("spotify", "Spotify"), 0f)
        assertTrue(s("spo", "Spotify") >= Match.STRONG)
        assertTrue(s("ym", "YouTube Music") >= Match.STRONG)
        assertTrue(s("maps", "Google Maps") >= Match.STRONG)
        val spread = s("ytm", "yt music")
        assertTrue(spread >= Match.SPREAD && spread < Match.STRONG)
        val typo = s("settimgs", "Settings")
        assertTrue(typo >= Match.TYPO && typo < Match.SPREAD)
        assertEquals(0f, s("xyz", "Spotify"), 0f)
        assertEquals(0f, s("qq", "Calendar"), 0f)
    }

    @Test
    fun accentsAndCase() {
        assertTrue(s("meteo", "Météo") >= Match.STRONG)
        assertTrue(s("METEO", "météo") >= Match.STRONG)
    }

    @Test
    fun orderMakesSense() {
        // The name itself beats its start, which beats a word inside, which beats letters spread out.
        val exact = s("cal", "Cal")
        val prefix = s("cal", "Calendar")
        val word = s("cal", "Google Calendar")
        val inside = s("cal", "Musical")
        val spread = s("cal", "Camera roll")
        assertTrue(exact > prefix && prefix > word && word > inside && inside > spread)
    }

    @Test
    fun shorterNameFirst() {
        assertTrue(s("ca", "Camera") > s("ca", "Calculator app"))
    }
}
