package app.untitledlauncher

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.media.session.MediaSession
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.untitledlauncher.data.BlockKind
import app.untitledlauncher.data.ClockStyle
import app.untitledlauncher.data.HomeBlock
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.data.Usage
import app.untitledlauncher.search.AnswerKind
import app.untitledlauncher.search.Answers
import app.untitledlauncher.search.AppEntry
import app.untitledlauncher.search.AppSearches
import app.untitledlauncher.search.Result
import app.untitledlauncher.search.Search
import app.untitledlauncher.search.SearchIndex
import app.untitledlauncher.system.NowPlaying
import app.untitledlauncher.system.artLights
import app.untitledlauncher.ui.home.BatteryNow
import app.untitledlauncher.ui.home.MusicCard
import app.untitledlauncher.ui.home.OnWallpaper
import app.untitledlauncher.ui.home.StackCard
import app.untitledlauncher.ui.home.StyledClock
import app.untitledlauncher.ui.home.cardEdge
import app.untitledlauncher.ui.home.pillKeeps
import app.untitledlauncher.ui.home.readable
import app.untitledlauncher.ui.home.songLights
import app.untitledlauncher.ui.search.gleamKey
import app.untitledlauncher.ui.search.favoriteTarget
import app.untitledlauncher.ui.search.rowShift
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The list of December 24. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class ListSixTest {
    @get:Rule val compose = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<LauncherApp>()

    // Search

    @Test
    fun timersTakeShortUnitsStuckOrNot() {
        fun timer(q: String) = Answers.find(q).singleOrNull()?.takeIf { it.kind == AnswerKind.Timer }?.value
        for (q in listOf("timer 10m", "timer 10 m", "timer 10min", "10m", "10 m", "10min")) assertEquals(q, "600", timer(q))
        for (q in listOf("timer 1h30", "timer 1h30m", "timer 1 h 30 min", "1h30m")) assertEquals(q, "5400", timer(q))
        assertEquals("7200", timer("timer 2h"))
        assertEquals("150", timer("timer 2m30"))
        assertEquals("90", timer("90s"))
        // A time of day stays an alarm; hours alone with no word stay too vague.
        assertEquals("10:00", Answers.find("10h").single().value)
        assertEquals("1:30", Answers.find("1h30").single().value)
        assertTrue(Answers.find("5 h").isEmpty())
        for (q in listOf("timer", "timer m", "timer 0m", "timer 99999999m")) assertNull(q, timer(q))
    }

    /** An app with a search screen, as its manifest would declare it. */
    private fun searcher(pkg: String, action: String = Intent.ACTION_SEARCH, exported: Boolean = true, permission: String? = null, default: Boolean = true, name: String = "Search", data: IntentFilter.() -> Unit = {}) {
        val pm = Shadows.shadowOf(app.packageManager)
        val at = ComponentName(pkg, "$pkg.$name")
        pm.addOrUpdateActivity(ActivityInfo().apply { packageName = pkg; this.name = at.className; this.exported = exported; this.permission = permission })
        pm.addIntentFilterForActivity(at, IntentFilter(action).apply { if (default) addCategory(Intent.CATEGORY_DEFAULT); data() })
    }

    @Test
    fun onlyAppsThatReallyOpenAreAskedToSearch() {
        searcher("a.open")
        searcher("a.closed", exported = false)
        searcher("a.guarded", permission = "a.guarded.PRIVATE")
        searcher("a.named", default = false)
        searcher("com.android.chrome")
        // Takes anything handed around: it searches nothing.
        searcher("a.manager", Intent.ACTION_VIEW, name = "Places") { addDataScheme("geo") }
        searcher("a.manager", android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH, name = "Songs")
        assertEquals(setOf("a.open", "a.named"), AppSearches.among(app, setOf("a.open", "a.closed", "a.guarded", "a.named", "com.android.chrome", "a.manager", "a.nothing")))
        // Started by its name: a plain start doesn't find it.
        val i = AppSearches.intents(app, "a.named", "lamp").first()
        assertEquals("a.named.Search", i.component?.className)
        assertEquals("lamp", i.getStringExtra(android.app.SearchManager.QUERY))
    }

    @Test
    fun youtubeIsAskedByItsLink() {
        val pkg = "app.morphe.android.youtube"
        searcher(pkg)
        searcher(pkg, Intent.ACTION_VIEW, name = "Links") { addDataScheme("https"); addDataAuthority("www.youtube.com", null) }
        assertEquals("https://www.youtube.com/results?search_query=cats%20%26%20dogs", AppSearches.intents(app, pkg, "cats & dogs").first().dataString)
    }

    @Test
    fun anAppTurnedOffIsNotSearchedIn() {
        fun entry(n: String) = AppEntry("p.$n/.Main", ComponentName("p.$n", "p.$n.Main"), android.os.Process.myUserHandle(), n, 0, searchable = true)
        val index = SearchIndex(listOf(entry("Tube"), entry("Shop")), emptyMap(), emptyList(), { "" })
        fun run(off: Set<String>) = Search.run("shop lamp", index, Usage(), 0L, Search.Options(settings = false, answers = false, inApps = true, web = null, appsOff = off))
        assertTrue(run(emptySet()).any { it is Result.AppSearch })
        val r = run(setOf("p.Shop"))
        assertTrue(r.none { it is Result.AppSearch })
        assertEquals(listOf("Tube"), r.filterIsInstance<Result.SearchIn>().single().apps.map { it.name })
    }

    @Test
    fun theTopResultGleamsOncePerResult() {
        // Typed on, the same timer: no second gleam. Another result: its own.
        assertEquals(gleamKey(Result.Answer(AnswerKind.Timer, "300")), gleamKey(Result.Answer(AnswerKind.Timer, "3000")))
        assertFalse(gleamKey(Result.Answer(AnswerKind.Timer, "300")) == gleamKey(Result.Answer(AnswerKind.Calc, "300")))
        assertFalse(gleamKey(Result.Answer(AnswerKind.Panel, "wifi")) == gleamKey(Result.Answer(AnswerKind.Panel, "bluetooth")))
    }

    // Drawer

    @Test
    fun aRowNotFullSitsInTheMiddle() {
        // 11 apps by 4: the last 3 start half a cell in.
        assertEquals(0f, rowShift(7, 4, 11), 0f)
        assertEquals(0.5f, rowShift(8, 4, 11), 0f)
        assertEquals(0f, rowShift(11, 4, 12), 0f)
        // Six favorites by 4: the last two are under the middle ones.
        assertEquals(4, favoriteTarget(1, Offset(0f, 100f), 100f, 100f, 4, 6))
        assertEquals(5, favoriteTarget(2, Offset(0f, 100f), 100f, 100f, 4, 6))
        assertEquals(2, favoriteTarget(5, Offset(0f, -100f), 100f, 100f, 4, 6))
        assertEquals(4, favoriteTarget(5, Offset(-100f, 0f), 100f, 100f, 4, 6))
    }

    // Home

    @Test
    fun noWeatherBlockIsLeftOnHome() {
        val home = listOf(HomeBlock(BlockKind.Date), HomeBlock(BlockKind.Weather), HomeBlock(BlockKind.Gap), HomeBlock(BlockKind.Music))
        assertEquals(listOf(BlockKind.Date, BlockKind.Gap, BlockKind.Music), HomeBlock.arranged(home).map { it.kind })
        assertTrue(HomeBlock.defaults(LauncherSettings(weather = true), emptyList()).none { it.kind == BlockKind.Weather })
    }

    @Test
    fun theOpenPillKeepsItsSwipes() {
        assertTrue(pillKeeps(true, BlockKind.Music.name))
        assertFalse(pillKeeps(false, BlockKind.Music.name))
        assertFalse(pillKeeps(true, "w1"))
        assertFalse(pillKeeps(true, null))
    }

    @Test
    fun aClockColorTooDarkGivesWayToTheInk() {
        val ink = Color(0xFF1B1B1F)
        assertEquals(Color.White, readable(Color(0xFF474747), Color.White))
        assertEquals(Color(0xFFD0BCFF), readable(Color(0xFFD0BCFF), Color.White))
        assertEquals(ink, readable(Color(0xFFD0D0D0), ink))
        assertEquals(Color(0xFF4F378B), readable(Color(0xFF4F378B), ink))
    }

    @Test
    fun thePillsEdgeShowsOnBothThemes() {
        assertTrue(cardEdge(Color(0xFF1C1B20)).let { it.luminance() > 0.5f && it.alpha > 0f })
        assertTrue(cardEdge(Color(0xFFEEEEEE)).let { it.luminance() < 0.5f && it.alpha > 0f })
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(sdk = [37], qualifiers = "w400dp-h800dp-xhdpi")
    fun theAlarmBesideAGrownClockStaysOnOneLine() {
        // Without the date, it was written one letter a line.
        val show = PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        app.getSystemService(AlarmManager::class.java).setAlarmClock(AlarmManager.AlarmClockInfo(System.currentTimeMillis() + 3_600_000, show), show)
        val s = LauncherSettings(clockStyle = ClockStyle.Side, showDate = false, alarmReminder = true)
        var scale by mutableStateOf(1f)
        var shown by mutableStateOf(s)
        compose.setContent {
            MaterialTheme {
                val d = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(d.density * scale, d.fontScale)) {
                    Box(Modifier.fillMaxWidth().background(Color.DarkGray).testTag("clock")) { StyledClock(app, shown, OnWallpaper(Color.White, null), scale) }
                }
            }
        }
        val at = android.text.format.DateFormat.getTimeFormat(app).format(java.util.Date(app.getSystemService(AlarmManager::class.java).nextAlarmClock.triggerTime))
        val sizes = listOf(0.6f, 1f, 1.4f, 2f).map { x ->
            val tall = listOf(true, false).map { date ->
                shown = s.copy(showDate = date)
                scale = x
                compose.waitForIdle()
                val r = compose.onNodeWithText(at, useUnmergedTree = true).fetchSemanticsNode().size
                assertTrue("$x $date: $r", r.width > r.height * 1.4f)
                System.getenv("SHOTS")?.let { dir -> compose.onNodeWithTag("clock").captureRoboImage("$dir/side_${x}_$date.png") }
                compose.onNode(SemanticsMatcher("the time") { n -> n.config.getOrNull(SemanticsProperties.ContentDescription)?.any { Regex("\\d+:\\d\\d").matches(it) } == true }, useUnmergedTree = true).fetchSemanticsNode().size.height
            }
            // The time keeps its size, with the date or not.
            assertEquals("$x", tall[0], tall[1])
            tall[0]
        }
        // Made smaller it is smaller, and grown it never shrinks.
        assertTrue("$sizes", sizes[0] < sizes[1] && sizes[1] <= sizes[2] && sizes[2] <= sizes[3])
    }

    // The pill

    private fun song(colors: List<Color>): NowPlaying {
        val art = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply { eraseColor((colors.firstOrNull() ?: Color.Gray).toArgb()) }
        return NowPlaying(MediaSession(app, "t").controller, "Song", "Band", art, colors.firstOrNull()?.toArgb(), null, colors.map { it.toArgb() }, 200_000, false, 0, 0, 1f)
    }

    @Test
    fun theLightsAreTheCoversColorsAndKeepTheWordsReadable() {
        val px = IntArray(1000) { i -> (if (i < 600) Color.Red else if (i < 900) Color.Blue else if (i < 990) Color.Black else Color.Green).toArgb() }
        // The green, 1 % of the cover, doesn't count.
        assertEquals(listOf(Color.Red.toArgb(), Color.Blue.toArgb()), artLights(px))
        for (found in listOf(emptyList(), listOf(Color.Yellow), listOf(Color.Red, Color.Blue, Color.Green), listOf(Color.Gray))) {
            val three = songLights(Color(0xFF808080), found)
            assertEquals(3, three.size)
            for (c in three) assertTrue("$found $c", 1.05f / (c.luminance() + 0.05f) >= 4.4f)
        }
    }

    private val soon = System.currentTimeMillis() + 5 * 3_600_000 // not pressing: the first card stays in front
    private var cards by mutableStateOf<List<StackCard>>(emptyList())
    private var open by mutableStateOf(false)
    private var playing by mutableStateOf<NowPlaying?>(null)
    private fun pill(vararg first: StackCard) {
        cards = first.toList()
        compose.setContent {
            MaterialTheme {
                Box(Modifier.size(400.dp, 500.dp).background(Color.Black).testTag("all"), contentAlignment = Alignment.BottomCenter) {
                    MusicCard(playing, open, { open = it }, cards = cards)
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun aCardThatGoesFadesOut() {
        for (o in listOf(false, true)) {
            if (cards.isEmpty()) pill(StackCard.Battery(BatteryNow(60, true, -1)), StackCard.Alarm(soon))
            open = o
            cards = listOf(StackCard.Battery(BatteryNow(60, true, -1)), StackCard.Alarm(soon))
            compose.waitForIdle()
            assertEquals(0, compose.onAllNodesWithTag("card_leaving").fetchSemanticsNodes().size)
            compose.mainClock.autoAdvance = false
            // The one on show: the battery, then the alarm it left in its place.
            cards = if (o) cards.dropLast(1) else cards.drop(1)
            androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
            compose.mainClock.advanceTimeBy(100)
            // Still there, fading, over the one that takes its place.
            assertEquals("open $o", 1, compose.onAllNodesWithTag("card_leaving").fetchSemanticsNodes().size)
            compose.mainClock.advanceTimeBy(1_000)
            assertEquals(0, compose.onAllNodesWithTag("card_leaving").fetchSemanticsNodes().size)
            compose.mainClock.autoAdvance = true
            compose.waitForIdle()
        }
    }

    @Test
    fun oneGroundGrowsFromThePillToTheCard() {
        playing = song(listOf(Color.Red))
        pill(StackCard.Music, StackCard.Alarm(soon))
        assertEquals(0, compose.onAllNodesWithTag("pill_ground").fetchSemanticsNodes().size)
        compose.mainClock.autoAdvance = false
        val heights = ArrayList<Int>()
        open = true
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        repeat(40) {
            compose.mainClock.advanceTimeByFrame()
            compose.onAllNodesWithTag("pill_ground").fetchSemanticsNodes().firstOrNull()?.let { n -> heights += n.size.height }
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        // It only grows, with no step back, then leaves its place to the card.
        assertTrue("$heights", heights.size > 10 && heights == heights.sorted() && heights.last() > heights.first() * 2)
        assertEquals(0, compose.onAllNodesWithTag("pill_ground").fetchSemanticsNodes().size)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(sdk = [37], qualifiers = "xhdpi")
    fun theCardBesideLeavesNoDot() {
        // Shrunk to nothing, its shadow stayed: a grey dot at the pill's right.
        pill(StackCard.Alarm(soon), StackCard.Alarm(soon + 1000), StackCard.Alarm(soon + 2000))
        repeat(4) { Thread.sleep(40); compose.waitForIdle() }
        val m = compose.onNodeWithTag("all").captureToImage().toPixelMap()
        val y = (0 until m.height).last { m[m.width / 2, it].let { c -> c.luminance() > 0.7f && m[m.width / 2, it - 40].luminance() > 0.7f } } - 54
        val right = (0 until m.width).last { m[it, y].luminance() > 0.7f }
        val seen = (right - 60 until right - 6).map { m[it, y] }.toSet()
        assertEquals("$seen", 1, seen.size)
    }
}
