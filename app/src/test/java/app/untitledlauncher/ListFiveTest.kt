package app.untitledlauncher

import android.content.ComponentName
import android.content.Intent
import android.graphics.Outline
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.untitledlauncher.data.AppJson
import app.untitledlauncher.data.AppPrefs
import app.untitledlauncher.data.Backup
import app.untitledlauncher.data.BlockKind
import app.untitledlauncher.data.HomeBlock
import app.untitledlauncher.data.IconShape
import app.untitledlauncher.data.IconStyle
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.data.Visibility
import app.untitledlauncher.data.WhatsNewMode
import app.untitledlauncher.search.AppEntry
import app.untitledlauncher.search.Result
import app.untitledlauncher.system.IconLook
import app.untitledlauncher.system.LauncherBackups
import app.untitledlauncher.ui.components.badgeColors
import app.untitledlauncher.ui.components.badgeDigit
import app.untitledlauncher.ui.home.PillLines
import app.untitledlauncher.ui.home.SettleWhenResting
import app.untitledlauncher.ui.home.accentOf
import app.untitledlauncher.ui.home.barAlpha
import app.untitledlauncher.ui.home.cardAbove
import app.untitledlauncher.ui.home.fadeEnds
import app.untitledlauncher.ui.home.headLook
import app.untitledlauncher.ui.home.outlineCorner
import app.untitledlauncher.ui.search.drawerSplit
import app.untitledlauncher.ui.settings.previewApps
import io.github.untitledapps.kit.theme.contrast
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/** The fifth list, each point that can be held by a test. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class ListFiveTest {
    @get:Rule val compose = createComposeRule()

    /** [check], once the first frame is on screen: a picture taken before it shows the bare window. */
    private fun eventually(check: () -> Boolean): Boolean {
        repeat(60) { if (check()) return true; frame.intValue++; Thread.sleep(25) }
        return false
    }
    private val frame = androidx.compose.runtime.mutableIntStateOf(0)
    /** Drawn again at each try of [eventually]: the window sends a new frame. */
    private fun Modifier.redrawn() = drawBehind { drawRect(Color.Black, alpha = 1f - frame.intValue * 1e-6f) }

    private fun app(name: String) = AppEntry("p.$name/.Main", ComponentName("p.$name", "p.$name.Main"), android.os.Process.myUserHandle(), name, 0L)
    private val apps = ('A'..'N').map { app("$it") }

    @Test
    fun aFavoriteShowsByTheBarOnly() {
        val all = apps.map { Result.App(it, it.label) }
        val keys = listOf("p.C/.Main", "p.A/.Main", "p.gone/.Main")
        val (favorites, rest) = drawerSplit(all, keys, columns = 4)
        assertEquals(listOf("C", "A"), favorites.map { it.name })
        assertEquals(all.map { it.name } - setOf("A", "C"), rest.map { it.name })
        // More than two rows: those that don't fit stay in the list.
        val (first, others) = drawerSplit(all, all.map { it.app.key }, columns = 3)
        assertEquals(6, first.size)
        assertEquals(all.size - 6, others.size)
    }

    @Test
    fun thePreviewsAppsStayTheSameAndLeaveHiddenOnesOut() {
        val hidden = mapOf(apps[0].key to AppPrefs(visibility = Visibility.Hidden))
        val five = previewApps(apps, hidden, seed = 7)
        assertEquals(5, five.size)
        assertEquals(five, previewApps(apps.reversed(), hidden, seed = 7))
        assertTrue((0L..50L).none { apps[0] in previewApps(apps, hidden, it) })
        assertTrue((0L..20L).map { previewApps(apps, hidden, it) }.toSet().size > 1)
    }

    @Test
    fun theBadgesNumberReadsOnEveryColorItDriftsOver() {
        // A gray theme's containers: from light to dark, a black number fell on the dark ones.
        val gray = darkColorScheme(surface = Color(0xFF111111), primaryContainer = Color(0xFFD0D0D0), secondaryContainer = Color(0xFF444444), tertiaryContainer = Color(0xFF8A8A8A))
        assertEquals(Color.White, badgeDigit(gray))
        val light = lightColorScheme(primary = Color(0xFF9A9A9A), secondary = Color(0xFF404040), tertiary = Color(0xFFD8D8D8))
        for (s in listOf(gray, light)) for (c in badgeColors(s)) assertTrue("$c", contrast(if (badgeDigit(s) == Color.White) Color.White else Color.Black, c) >= 4.5f)
    }

    @Test
    fun theClockGoneTheWeatherAndTheDateStayAsTheyWere() {
        val home = listOf(HomeBlock(BlockKind.Search), HomeBlock(BlockKind.Clock), HomeBlock(BlockKind.Gap))
        val s = LauncherSettings(weather = true, showDate = true)
        val without = HomeBlock.settingsOf(home.filterNot { it.kind == BlockKind.Clock }, s)
        assertTrue(without.weather && without.showDate)
        assertEquals(s, HomeBlock.settingsOf(home, without))
    }

    @Test
    fun aBackupWithAnOpeningStillLoads() {
        val old = """{"app":"untitled-launcher","version":1,"settings":{"appOpening":"FromIcon","drawerColumns":3}}"""
        assertEquals(3, AppJson.decodeFromString(Backup.serializer(), old).settings.drawerColumns)
        val source = LauncherBackups(ApplicationProvider.getApplicationContext())
        assertNotNull(source.read(old))
        assertNull(source.read("""{"app":"another"}"""))
        assertNull(source.read("not a backup"))
    }

    @Test
    fun aBackupKeepsThisPhonesFolderToItself() {
        val app = ApplicationProvider.getApplicationContext<LauncherApp>()
        val before = app.store.settings.value
        try {
            app.store.updateSettings { it.copy(backupFolder = "content://here", lastBackupAt = 5L, drawerColumns = 3) }
            val source = LauncherBackups(app)
            val text = source.export()
            assertTrue("content://here" !in text)
            app.store.updateSettings { it.copy(drawerColumns = 5) }
            source.read(text)!!()
            assertEquals(3, app.store.settings.value.drawerColumns)
            assertEquals("content://here", app.store.settings.value.backupFolder)
            assertEquals(5L, app.store.settings.value.lastBackupAt)
        } finally {
            app.store.updateSettings { before }
        }
    }

    @Test
    fun theDailyBackupFollowsTheFolder() {
        val app = ApplicationProvider.getApplicationContext<LauncherApp>()
        val jobs = app.getSystemService(android.app.job.JobScheduler::class.java)
        val before = app.store.settings.value
        try {
            LauncherBackups(app).chooseFolder("content://here")
            assertTrue(jobs.getPendingJob(1)!!.isPeriodic)
            LauncherBackups(app).chooseFolder(null)
            assertNull(jobs.getPendingJob(1))
        } finally {
            app.store.updateSettings { before }
        }
    }

    @Test
    fun aPillStoppedBetweenTwoCardsGoesOnToOne() {
        val left = PagerState(1) { 3 }
        val settled = PagerState(1) { 3 }
        compose.setContent {
            for (p in listOf(left, settled)) Box(Modifier.size(200.dp, 56.dp)) { HorizontalPager(p) { Box(Modifier.size(200.dp, 56.dp)) } }
            SettleWhenResting(settled)
        }
        compose.waitForIdle()
        compose.runOnUiThread { for (p in listOf(left, settled)) p.dispatchRawDelta(60f) }
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
        // Nothing else brings it back.
        assertTrue(abs(left.currentPageOffsetFraction) > 0.1f)
        assertEquals(0f, settled.currentPageOffsetFraction, 0.001f)
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Config(sdk = [37], qualifiers = "xhdpi")
    fun aTitleScrollingByFadesAtBothEnds() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            Box(Modifier.size(140.dp, 40.dp).redrawn().testTag("line"), contentAlignment = Alignment.Center) {
                PillLines("H".repeat(60), null, Color.White, Modifier.size(100.dp, 20.dp))
            }
        }
        // The brightest seen, over a few moments, on a strip of the line.
        fun brightest(from: Int, to: Int, times: Int): Float = (1..times).maxOf {
            compose.mainClock.advanceTimeBy(100)
            val image = compose.onNodeWithTag("line").captureToImage().toPixelMap()
            (from until to).maxOf { x -> (0 until image.height).maxOf { y -> image[x, y].red } }
        }
        // The text goes from 40 to 240 px, its fades 16 px wide around it. At rest, its first letter is whole.
        assertTrue(eventually { brightest(24, 38, 1) < 0.05f && brightest(40, 56, 1) > 0.9f })
        compose.mainClock.advanceTimeBy(3_000)
        for ((edge, inner) in listOf(24 to 32, 248 to 240)) {
            val far = brightest(edge, edge + 8, 6)
            val near = brightest(inner, inner + 8, 6)
            assertTrue("$far then $near", far in 0.05f..0.6f && near > far)
        }
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun aListFadesOnlyWhereThereIsMore() {
        val scroll = androidx.compose.foundation.ScrollState(0)
        compose.setContent {
            Box(Modifier.size(40.dp, 100.dp).redrawn().testTag("list")) {
                Box(Modifier.size(40.dp, 100.dp).fadeEnds(scroll).verticalScroll(scroll)) { Box(Modifier.size(40.dp, 300.dp).background(Color.White)) }
            }
        }
        fun ends() = compose.onNodeWithTag("list").captureToImage().toPixelMap().let { (it[it.width / 2, 1].red > 0.9f) to (it[it.width / 2, it.height - 2].red > 0.9f) }
        assertTrue(eventually { ends() == (true to false) })
        compose.runOnIdle { scroll.dispatchRawDelta(100f) }
        assertTrue(eventually { ends() == (false to false) })
        compose.runOnIdle { scroll.dispatchRawDelta(10_000f) }
        assertTrue(eventually { ends() == (false to true) })
    }

    @Test
    fun aCardCutByItsOutlineGivesItsCorner() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val root = FrameLayout(context)
        val card = View(context).apply {
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() { override fun getOutline(v: View, o: Outline) = o.setRoundRect(0, 0, v.width, v.height, 48f) }
        }
        root.addView(card)
        root.layout(0, 0, 600, 300)
        card.layout(20, 20, 580, 280)
        assertEquals(48f, outlineCorner(root, 20f, 20f, slack = 12f)!!, 0f)
        // Elsewhere than the card drawn, or cutting nothing: not its corner.
        assertNull(outlineCorner(root, 90f, 90f, slack = 12f))
        card.clipToOutline = false
        assertNull(outlineCorner(root, 20f, 20f, slack = 12f))
    }

    @Test
    fun aWidgetItsAppHidesIsNotInTheList() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        fun widget(name: String, features: Int) = android.appwidget.AppWidgetProviderInfo().apply {
            provider = ComponentName("p.notes", name)
            widgetFeatures = features
            org.robolectric.util.ReflectionHelpers.setField(this, "providerInfo", android.content.pm.ActivityInfo().apply {
                packageName = "p.notes"; this.name = name; nonLocalizedLabel = name
                applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = "p.notes"; uid = android.os.Process.myUid() }
            })
        }
        val hide = android.appwidget.AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER
        val setUpAgain = android.appwidget.AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE
        val shadow = Shadows.shadowOf(android.appwidget.AppWidgetManager.getInstance(context))
        for (w in listOf(widget("Now", setUpAgain), widget("Old", hide), widget("Older", hide or setUpAgain))) shadow.addInstalledProvidersForProfile(android.os.Process.myUserHandle(), w)
        assertEquals(listOf("Now"), app.untitledlauncher.system.Widgets(context).providers(context).map { it.provider.className })
    }

    @Test
    fun aWidgetLateToDrawIsNoticedWhenItDoes() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val view = app.untitledlauncher.system.WidgetView(context)
        compose.setContent { androidx.compose.material3.Text(if (view.drawn) "drawn" else "silent") }
        compose.onNode(hasText("silent")).assertExists()
        compose.runOnIdle { view.updateAppWidget(android.widget.RemoteViews(context.packageName, android.R.layout.simple_list_item_1)) }
        compose.onNode(hasText("drawn")).assertExists()
    }

    @Test
    fun theOpenCardsLogoIsTheAppsOwnWhateverHomesIcons() {
        val look = IconLook(IconStyle.Themed, IconShape.Circle, 100, 1, 2, pack = "round.pack")
        assertEquals(IconShape.Square, look.headLook().shape)
        assertNull(look.headLook().pack)
        assertEquals(IconStyle.Themed, look.headLook().style)
    }

    @Test
    fun theSearchBarIsSolidOnceHomePassesUnderIt() {
        assertEquals(0.86f, barAlpha(0.86f, 0f), 0.001f)
        assertEquals(1f, barAlpha(0.86f, 1f), 0.001f)
    }

    @Test
    fun confettiTakeTheTasksColor() {
        assertTrue(accentOf(null).isNone)
        assertTrue(accentOf(0xFF808080.toInt()).isNone)
        assertEquals(0f, accentOf(0xFFFF0000.toInt()).hue, 1f)
    }

    @Test
    fun thePillsMenuGoesAboveItWhereverItIs() {
        assertTrue(cardAbove(BlockKind.Music, top = 0f, need = 500f))
        assertTrue(cardAbove(BlockKind.Widget, top = 600f, need = 500f))
        assertTrue(!cardAbove(BlockKind.Widget, top = 300f, need = 500f))
    }
}

/** The notice of a newer version, over the real home. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class HomeNoticeTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun aSwipeUpSendsTheNoticeAwayAndTheDrawerHidesIt() {
        val app = ApplicationProvider.getApplicationContext<LauncherApp>()
        Shadows.shadowOf(app).grantPermissions("${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
        app.store.updateSettings { it.copy(tourDone = true, updatesAsked = true, checkUpdates = false, updateReminderAt = null, whatsNew = WhatsNewMode.Never) }
        val title = hasText(app.getString(io.github.untitledapps.kit.R.string.kit_update_old_title))
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntilAtLeastOneExists(title, 5_000)
            compose.waitForIdle()
            compose.onRoot().performTouchInput { swipeDown(startY = height * 0.5f, endY = height * 0.9f) }
            compose.waitUntilDoesNotExist(title, 5_000)
            compose.runOnUiThread { it.onActivity { a -> a.onBackPressedDispatcher.onBackPressed() } }
            compose.waitUntilAtLeastOneExists(title, 5_000)
            compose.waitForIdle()
            assertNull(app.store.settings.value.updateReminderAt)
            compose.onNode(title).performTouchInput { swipeUp(startY = centerY, endY = centerY - 400f, durationMillis = 100) }
            compose.waitUntil(5_000) { app.store.settings.value.updateReminderAt != null }
            compose.waitUntilDoesNotExist(title, 5_000)
        }
    }
}

/** The pill open on the real home, and a widget another app asks to add. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class PillAndPinTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val app = ApplicationProvider.getApplicationContext<LauncherApp>()

    @Test
    fun theFirstTapOffTheOpenPillOnlyFoldsIt() {
        Shadows.shadowOf(app).grantPermissions("${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
        val show = android.app.PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java), android.app.PendingIntent.FLAG_IMMUTABLE)
        app.getSystemService(android.app.AlarmManager::class.java).setAlarmClock(android.app.AlarmManager.AlarmClockInfo(System.currentTimeMillis() + 3_000_000, null), show)
        app.store.updateSettings { it.copy(tourDone = true, updatesAsked = true, updateReminderAt = Long.MAX_VALUE, whatsNew = WhatsNewMode.Never, stackAlarm = true, musicAutoFold = true) }
        val bar = hasText(app.getString(R.string.search_hint))
        fun closed() = compose.onAllNodes(hasTestTag("card_dot"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        val field = androidx.compose.ui.test.hasSetTextAction()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(5_000) { closed() }
            compose.onNodeWithTag("card_dot", useUnmergedTree = true).performClick()
            compose.waitUntil(5_000) { !closed() }
            compose.waitForIdle()
            compose.onNode(bar).performClick()
            compose.waitUntil(5_000) { closed() }
            compose.onAllNodes(field).assertCountEquals(0)
            // Folded, the bar answers again.
            compose.onNode(bar).performClick()
            compose.waitUntilAtLeastOneExists(field, 5_000)
        }
    }

    @Test
    fun anotherAppMayAskForItsWidget() {
        // What Android looks for before an app's "Add a widget" shows at all.
        val ask = Intent(android.content.pm.LauncherApps.ACTION_CONFIRM_PIN_APPWIDGET)
        val found = app.packageManager.resolveActivity(ask.setPackage(app.packageName), 0)
        assertEquals(PinWidgetActivity::class.java.name, found!!.activityInfo.name)
        assertTrue(found.activityInfo.exported)
        // Opened with no request in hand, it leaves without a word.
        val alone = org.robolectric.Robolectric.buildActivity(PinWidgetActivity::class.java).create().get()
        assertTrue(alone.isFinishing)
    }
}

/** On the real home, being edited. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class EditCardTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun thePillsMenuIsAboveIt() {
        val app = ApplicationProvider.getApplicationContext<LauncherApp>()
        Shadows.shadowOf(app).grantPermissions("${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
        app.store.updateSettings { it.copy(tourDone = true, updatesAsked = true, updateReminderAt = Long.MAX_VALUE, whatsNew = WhatsNewMode.Never) }
        val edit = Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_EDIT, true)
        ActivityScenario.launch<MainActivity>(edit).use {
            compose.waitUntilAtLeastOneExists(hasTestTag("block_Music"), 5_000)
            compose.onNodeWithTag("block_Music").performClick()
            compose.waitUntilAtLeastOneExists(hasText(app.getString(R.string.customize)), 5_000)
            val menu = compose.onNode(hasText(app.getString(R.string.home_remove))).fetchSemanticsNode().boundsInRoot
            val pill = compose.onNodeWithTag("block_Music").fetchSemanticsNode().boundsInRoot
            assertTrue("menu $menu, pill $pill", menu.bottom <= pill.bottom && menu.top < pill.top)
        }
    }
}
