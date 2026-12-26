package app.untitledlauncher.search

import app.untitledlauncher.data.BlockKind
import app.untitledlauncher.data.HomeBlock
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.data.Usage
import app.untitledlauncher.ui.home.loopPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fixes from the general audit: each was seen failing before. */
class AuditFixesTest {
    @Test
    fun aHugeNumberIsNoAnswerAndNoCrash() {
        val huge = "9".repeat(400)
        Answers.find("99999999999999999999 s")
        assertNull(Units.convert("$huge km"))
        assertNull(Units.convert("${"9".repeat(305)} km to mm"))
    }

    @Test
    fun theLongestAppNameIsTriedFirst() {
        assertEquals(listOf("youtube music", "youtube"), Search.appSearchHeads("youtube music jazz"))
        assertEquals(listOf("yt"), Search.appSearchHeads("yt cats"))
        assertEquals(emptyList<String>(), Search.appSearchHeads("youtube"))
        // A name of one letter and a word is still a name.
        assertEquals(listOf("x player"), Search.appSearchHeads("x player jazz"))
    }

    @Test
    fun whatToLookForIsCutAsTheNameIs() {
        assertEquals("jazz", Search.appSearchTail("youtube-music jazz", 2))
        assertEquals("jazz live", Search.appSearchTail("youtube-music jazz live", 2))
        assertEquals("jazz", Search.appSearchTail("youtube music  jazz", 2))
        assertEquals("", Search.appSearchTail("youtube-music", 2))
        // After a space, what's typed is kept whole.
        assertEquals("-remix", Search.appSearchTail("youtube -remix", 1))
        assertEquals("/r/android", Search.appSearchTail("reddit /r/android", 1))
        assertEquals("cats", Search.appSearchTail("yt.cats", 1))
        assertEquals(listOf("yt"), Search.appSearchHeads(" yt cats"))
    }

    @Test
    fun theFirstHomeHasThePillWhateverNowPlayingSays() {
        val home = HomeBlock.defaults(LauncherSettings(musicCard = false), emptyList())
        assertTrue(home.any { it.kind == BlockKind.Music })
    }

    @Test
    fun whatWasLearnedGoesWithTheHistory() {
        val day = 86_400_000L
        val u = Usage().withLaunch("old/.A", "ol", 0, 30).withLaunch("new/.B", "ne", 40 * day, 30)
        assertTrue("old" !in u.launches.keys.joinToString())
        assertEquals(setOf("ne"), u.picks.keys)
    }

    @Test
    fun morePillCardsStartAwayFromTheFirstPage() {
        assertNull(loopPage(0, 1))
        val p = loopPage(0, 3)!!
        assertEquals(0, p % 3)
        assertTrue(p > 3)
        assertNull(loopPage(5_000, 3))
    }

    @Test
    fun turningTheSongOffKeepsThePill() {
        val home = listOf(HomeBlock(BlockKind.Clock), HomeBlock(BlockKind.Gap), HomeBlock(BlockKind.Music))
        val s = LauncherSettings(musicCard = false, showDate = true, weather = true)
        assertEquals(home, HomeBlock.follow(home, s.copy(searchBar = app.untitledlauncher.data.SearchBarPosition.Hidden)))
        // And the date and the weather, the clock's own, add no block of theirs.
        assertTrue(HomeBlock.follow(home, s).none { it.kind == BlockKind.Date || it.kind == BlockKind.Weather })
        assertTrue(HomeBlock.settingsOf(home, LauncherSettings(musicCard = false)).musicCard.not())
    }
}
