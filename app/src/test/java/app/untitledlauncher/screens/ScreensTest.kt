package app.untitledlauncher.screens

import android.content.Intent
import android.os.Build
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeDown
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.untitledlauncher.data.Source
import app.untitledlauncher.ui.home.TourSpot
import app.untitledlauncher.data.SwipeDistance
import app.untitledlauncher.data.LauncherSettings
import app.untitledlauncher.data.AppJson
import app.untitledlauncher.data.SwipeZone
import app.untitledlauncher.LauncherApp
import app.untitledlauncher.MainActivity
import app.untitledlauncher.R
import app.untitledlauncher.SettingsActivity
import app.untitledlauncher.search.CommandAction
import app.untitledlauncher.search.CommandGroup
import app.untitledlauncher.system.Notifications
import app.untitledlauncher.data.BlockKind
import app.untitledlauncher.data.HomeBlock
import app.untitledlauncher.data.WhatsNewMode
import app.untitledlauncher.ui.home.ClockTime
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers
import java.util.TimeZone

/**
 * The main screens on a small phone with large text (font 1.3), light and dark, on Android 8 and 17.
 * ./gradlew recordRoborazziDebug writes the reference images, verifyRoborazziDebug fails when a screen changes.
 * The clocks show a fixed time (Thursday, December 17, 9:41) so the images stay the same.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@Config(sdk = [26, 37])
class ScreensTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app get() = ApplicationProvider.getApplicationContext<LauncherApp>()
    private var zone: TimeZone? = null

    @Before
    fun fixTime() {
        zone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        ClockTime.fixed = 1_797_500_460_000L // 2026-12-17 09:41 UTC
        fakeApps()
    }

    /** A few apps for the drawer and search: Robolectric's phone has none. */
    private fun fakeApps() {
        val user = android.os.Process.myUserHandle()
        val launcher = Shadows.shadowOf(app.getSystemService(android.content.pm.LauncherApps::class.java))
        for (name in APPS) {
            val pkg = "test." + name.lowercase()
            val info = android.content.pm.ActivityInfo().apply {
                packageName = pkg; this.name = "$pkg.Main"; nonLocalizedLabel = name
                applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = pkg; nonLocalizedLabel = name }
            }
            Shadows.shadowOf(app.packageManager).installPackage(android.content.pm.PackageInfo().apply { packageName = pkg; applicationInfo = info.applicationInfo })
            launcher.addActivity(user, activityInfo(info, user))
        }
        app.apps.reload()
    }

    /** LauncherActivityInfo has no public constructor, and its hidden one changed in Android 12. */
    private fun activityInfo(info: android.content.pm.ActivityInfo, user: android.os.UserHandle): android.content.pm.LauncherActivityInfo =
        if (Build.VERSION.SDK_INT < 31) {
            ReflectionHelpers.callConstructor(
                android.content.pm.LauncherActivityInfo::class.java,
                ReflectionHelpers.ClassParameter.from(android.content.Context::class.java, app),
                ReflectionHelpers.ClassParameter.from(android.content.pm.ActivityInfo::class.java, info),
                ReflectionHelpers.ClassParameter.from(android.os.UserHandle::class.java, user),
            )
        } else {
            val internalClass = Class.forName("android.content.pm.LauncherActivityInfoInternal")
            val states = Class.forName("android.content.pm.IncrementalStatesInfo")
            val internal = ReflectionHelpers.callConstructor(
                internalClass,
                ReflectionHelpers.ClassParameter.from(android.content.pm.ActivityInfo::class.java, info),
                ReflectionHelpers.ClassParameter(states, null),
                ReflectionHelpers.ClassParameter.from(android.os.UserHandle::class.java, user),
                ReflectionHelpers.ClassParameter.from(Boolean::class.javaPrimitiveType, false),
            )
            ReflectionHelpers.callConstructor(
                android.content.pm.LauncherActivityInfo::class.java,
                ReflectionHelpers.ClassParameter.from(android.content.Context::class.java, app),
                ReflectionHelpers.ClassParameter(internalClass, internal),
            )
        }

    companion object {
        private val APPS = listOf(
            "Calculator", "Calendar", "Camera", "Clock", "Contacts", "Files", "Gallery", "Mail",
            "Maps", "Messages", "Music", "Phone", "Podcasts", "Wallet", "Weather",
        )
    }

    @After
    fun freeTime() {
        ClockTime.fixed = null
        zone?.let { TimeZone.setDefault(it) }
    }

    private fun prepare(dark: Boolean) {
        RuntimeEnvironment.setFontScale(1.3f)
        if (dark) RuntimeEnvironment.setQualifiers("+night")
        // Granted at install on a phone; Robolectric leaves it to the test (receivers below Android 13 need it).
        Shadows.shadowOf(app).grantPermissions("${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
        app.store.updateSettings { it.copy(tourDone = true, updatesAsked = true, updateReminderAt = Long.MAX_VALUE, whatsNew = WhatsNewMode.Never, drawerFavorites = emptyList(), sourceHintsOff = Source.entries.toSet()) }
        // The files outlive a test: home as it comes, whatever the one before did to it.
        app.store.updateHome { HomeBlock.defaults(app.store.settings.value, emptyList()) }
    }

    private fun shoot(name: String, dark: Boolean) {
        // Icons are drawn off the main thread: give them time to land, or the image changes run to run.
        repeat(10) { Thread.sleep(50); compose.waitForIdle() }
        compose.onRoot().captureRoboImage("src/test/screenshots/${name}_${if (dark) "dark" else "light"}_${Build.VERSION.SDK_INT}.png")
    }

    private fun text(res: Int) = app.getString(res)

    private fun home(dark: Boolean) {
        prepare(dark)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntilAtLeastOneExists(hasTestTag("block_Clock"), 5_000)
            shoot("home", dark)
            compose.onNode(hasText(text(R.string.search_hint)) and hasClickAction()).performClick()
            compose.waitUntilAtLeastOneExists(hasSetTextAction(), 5_000)
            compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("12*7")
            compose.waitUntilAtLeastOneExists(hasText("84", substring = true), 5_000)
            // The cursor moved starts its blinking over: lit in the picture, however long the answer took.
            for (at in listOf(0, 4)) compose.onAllNodes(hasSetTextAction()).onFirst().performTextInputSelection(androidx.compose.ui.text.TextRange(at))
            shoot("search", dark)
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntilAtLeastOneExists(hasTestTag("block_Clock"), 5_000)
            // A swipe down the home screen brings the apps (search's field ready).
            compose.onRoot().performTouchInput { swipeDown(startY = height * 0.3f, endY = height * 0.8f) }
            shoot("drawer", dark)
        }
        val edit = Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_EDIT, true)
        ActivityScenario.launch<MainActivity>(edit).use { shoot("edit", dark) }
        ActivityScenario.launch(SettingsActivity::class.java).use { shoot("settings", dark) }
    }

    @Test
    @Config(sdk = [37])
    fun aHoldOnlyOpensTheMenu() {
        prepare(dark = false)
        val before = app.store.home.value
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntilAtLeastOneExists(hasTestTag("block_Clock"), 5_000)
            val clock = compose.onNode(hasTestTag("block_Clock"))
            // Held, then carried well past where a block used to be picked up.
            clock.performTouchInput { down(center); advanceEventTime(900) }
            compose.mainClock.advanceTimeBy(900)
            clock.performTouchInput { repeat(8) { moveBy(androidx.compose.ui.geometry.Offset(0f, 40f)) } }
            compose.waitForIdle()
            compose.onNode(hasTestTag("home_menu")).assertExists()
            clock.performTouchInput { up() }
            compose.waitForIdle()
            compose.onNode(hasTestTag("home_menu")).assertExists()
            compose.onNode(hasText(text(R.string.home_remove))).assertExists()
            org.junit.Assert.assertEquals(before, app.store.home.value)
            shootScreen("menu")
        }
    }

    @Test
    @Config(sdk = [37])
    fun theAppSheet() {
        prepare(dark = false)
        compose.waitUntil(5_000) { app.apps.apps.value.any { it.label == "Maps" } }
        val key = app.apps.apps.value.first { it.label == "Maps" }.key
        app.store.updatePrefs(key) { it.copy(pinnedFor = listOf("ma")) }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntilAtLeastOneExists(hasTestTag("block_Clock"), 5_000)
            compose.onRoot().performTouchInput { swipeDown(startY = height * 0.3f, endY = height * 0.8f) }
            compose.waitUntilAtLeastOneExists(hasText("Maps"), 5_000)
            compose.onAllNodes(hasText("Maps")).onFirst().performTouchInput { longClick() }
            compose.waitUntilAtLeastOneExists(hasTestTag("app_sheet"), 5_000)
            shootScreen("app_sheet")
            compose.onNode(hasTestTag("app_favorite")).performClick()
            compose.waitForIdle()
            org.junit.Assert.assertEquals(listOf(key), app.store.settings.value.drawerFavorites)
            // A pin taken off keeps its row: tapped again, it's back.
            val pin = compose.onNode(hasText(app.getString(R.string.pin_for, "ma")))
            pin.performScrollTo().performClick(); compose.waitForIdle()
            org.junit.Assert.assertTrue(app.store.prefs.value[key]?.pinnedFor.orEmpty().isEmpty())
            pin.performClick(); compose.waitForIdle()
            org.junit.Assert.assertEquals(listOf("ma"), app.store.prefs.value[key]?.pinnedFor?.toList())
        }
    }

    @Test
    @Config(sdk = [37])
    fun theAddSheetOffersNoDateNorWeather() {
        prepare(dark = false)
        app.store.updateHome { h -> h.filterNot { it.kind == BlockKind.Clock } }
        ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_EDIT, true)).use {
            compose.waitUntilAtLeastOneExists(hasText(text(R.string.home_add)), 5_000)
            compose.onAllNodes(hasText(text(R.string.home_add))).onFirst().performClick()
            compose.waitUntilAtLeastOneExists(hasTestTag("add_sheet"), 5_000)
            compose.onNode(hasText(text(R.string.block_clock)) and hasClickAction()).assertExists()
            for (gone in listOf(R.string.block_date, R.string.block_weather)) compose.onAllNodes(hasText(text(gone)) and hasClickAction()).assertCountEquals(0)
            shootScreen("add_sheet")
        }
    }

    /** With the status bar shown, Android opens the notifications from the edge whatever is chosen. */
    @Test
    @Config(sdk = [37])
    fun theTopEdgeIsOnlyOfferedWithTheStatusBarHidden() {
        prepare(dark = false)
        app.store.updateSettings { it.copy(statusBar = true, topEdgeNotifications = false) }
        ActivityScenario.launch(SettingsActivity::class.java).use {
            compose.onAllNodes(hasText(text(R.string.page_home))).onFirst().performClick()
            val list = compose.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction()).onFirst()
            list.performScrollToNode(hasText(text(R.string.status_bar)))
            compose.onNode(hasText(text(R.string.top_edge))).assertDoesNotExist()
            compose.onNode(hasText(text(R.string.status_bar))).performClick()
            compose.waitForIdle()
            list.performScrollToNode(hasText(text(R.string.top_edge)))
            compose.onNode(hasText(text(R.string.top_edge))).assertExists()
            shootScreen("status_bar")
            // Hiding the bar turns the swipe on with it, showing it again turns both off.
            org.junit.Assert.assertEquals(false to true, app.store.settings.value.run { statusBar to topEdgeNotifications })
            list.performScrollToNode(hasText(text(R.string.status_bar)))
            compose.onNode(hasText(text(R.string.status_bar))).performClick()
            compose.waitForIdle()
            org.junit.Assert.assertEquals(true to false, app.store.settings.value.run { statusBar to topEdgeNotifications })
            compose.onNode(hasText(text(R.string.top_edge))).assertDoesNotExist()
        }
        app.store.updateSettings { it.copy(statusBar = true, topEdgeNotifications = false) }
    }

    /** The apps' preview held at the top of the settings: rounded there as the list is, square back in its place. */
    @Test
    @Config(sdk = [37])
    fun theAppsPreviewIsRoundedWhileHeldAtTheTop() {
        prepare(dark = false)
        ActivityScenario.launch(SettingsActivity::class.java).use {
            val list = compose.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction()).onFirst()
            list.performScrollToNode(hasText(text(R.string.page_drawer)))
            compose.onNode(hasText(text(R.string.page_drawer))).performClick()
            compose.waitForIdle()
            // Its corner shows the screen behind it once rounded, else its own color.
            fun rounded(): Boolean {
                val px = compose.onNode(hasTestTag("drawer_preview")).captureToImage().toPixelMap()
                // 3 dp in: past the small corner every row has.
                val at = (3 * app.resources.displayMetrics.density).toInt()
                return px[at, at] != px[px.width / 2, at]
            }
            list.performScrollToNode(hasText(text(R.string.page_drawer)))
            org.junit.Assert.assertFalse("square in its place", rounded())
            list.performScrollToNode(hasText(text(R.string.page_apps)))
            org.junit.Assert.assertTrue("rounded at the top", rounded())
            shootScreen("preview_held")
            list.performScrollToNode(hasText(text(R.string.page_drawer)))
            org.junit.Assert.assertFalse("square again", rounded())
        }
    }

    /** Everything about gestures in one menu: where the swipe starts and its length right under it. */
    @Test
    @Config(sdk = [37])
    fun theGesturesMenuHoldsTheSwipesOwnChoices() {
        prepare(dark = false)
        ActivityScenario.launch(SettingsActivity::class.java).use {
            val list = compose.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction()).onFirst()
            list.performScrollToNode(hasText(text(R.string.page_gestures)))
            compose.onNode(hasText(text(R.string.page_gestures))).performClick()
            compose.waitForIdle()
            for (row in listOf(R.string.swipe_down, R.string.swipe_zone, R.string.swipe_distance, R.string.double_tap, R.string.haptics)) {
                list.performScrollToNode(hasText(text(row)))
                compose.onNode(hasText(text(row))).assertExists()
            }
            shootScreen("gestures")
            list.performScrollToNode(hasText(text(R.string.zone_top_half)))
            compose.onNode(hasText(text(R.string.zone_top_half))).performClick()
            compose.waitForIdle()
            org.junit.Assert.assertEquals(SwipeZone.TopHalf, app.store.settings.value.swipeZone)
        }
        app.store.updateSettings { it.copy(swipeZone = SwipeZone.Anywhere) }
        // Saved by an older version, with the option since removed: read all the same.
        val old = AppJson.decodeFromString<LauncherSettings>("""{"followFinger":false,"swipeDistance":"Long"}""")
        org.junit.Assert.assertEquals(SwipeDistance.Long, old.swipeDistance)
    }

    /** On without the notification access, the dots' switch shows off: its count was offered all the same. */
    @Test
    @Config(sdk = [37])
    fun theCountIsOnlyOfferedWithTheDotsOn() {
        prepare(dark = false)
        app.store.updateSettings { it.copy(badges = true) }
        fun access(on: Boolean) = android.provider.Settings.Secure.putString(
            app.contentResolver, "enabled_notification_listeners",
            if (on) app.untitledLauncherListener() else "",
        )
        fun open(check: () -> Unit) = ActivityScenario.launch(SettingsActivity::class.java).use {
            val list = compose.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction()).onFirst()
            list.performScrollToNode(hasText(text(R.string.page_drawer)))
            compose.onNode(hasText(text(R.string.page_drawer))).performClick()
            compose.waitForIdle()
            list.performScrollToNode(hasText(text(R.string.page_apps)))
            check()
        }
        access(false)
        open { compose.onNode(hasText(text(R.string.badge_count))).assertDoesNotExist() }
        access(true)
        open {
            compose.onNode(hasText(text(R.string.badge_count))).assertExists()
            // Not a touch: the section's header stays over the list's top, where the row lands.
            compose.onNode(hasText(text(R.string.badges))).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            compose.waitForIdle()
            compose.onNode(hasText(text(R.string.badge_count))).assertDoesNotExist()
        }
        access(false)
        app.store.updateSettings { it.copy(badges = true) }
    }

    /** Note, Task and Groceries were offered as if they worked. */
    @Test
    @Config(sdk = [37])
    fun notesCommandsAreOnlyListedWithNotesInstalled() {
        prepare(dark = false)
        val pkg = io.github.untitledapps.contract.NotesContract.PACKAGE_DEBUG
        val packages = Shadows.shadowOf(app.packageManager)
        fun groups(): Set<CommandAction> {
            val seen = mutableSetOf<CommandAction>()
            ActivityScenario.launch(SettingsActivity::class.java).use {
                fun list() = compose.onAllNodes(androidx.compose.ui.test.hasScrollToNodeAction()).onFirst()
                for (row in listOf(R.string.page_search, R.string.search_commands)) {
                    list().performScrollToNode(hasText(text(row)))
                    compose.onNode(hasText(text(row))).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
                    compose.waitForIdle()
                }
                for (a in CommandAction.entries) {
                    if (runCatching { list().performScrollToNode(hasTestTag("command_${a.name}")) }.isSuccess) seen += a
                }
            }
            return seen
        }
        val all = CommandAction.entries.toSet()
        org.junit.Assert.assertEquals(all.filter { it.group != CommandGroup.Notes }.toSet(), groups())
        packages.installPackage(android.content.pm.PackageInfo().apply { packageName = pkg; applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = pkg } })
        try { org.junit.Assert.assertEquals(all, groups()) } finally { packages.deletePackage(pkg) }
    }

    private fun LauncherApp.untitledLauncherListener() = Notifications.component(this).flattenToString()

    /** Only Done, Back or the home gesture leave editing: a tap beside a block did too. */
    @Test
    @Config(sdk = [37])
    fun aTapOnTheFreeSpaceKeepsEditing() {
        prepare(dark = false)
        val done = hasText(text(R.string.home_done)) and hasClickAction()
        ActivityScenario.launch<MainActivity>(Intent(app, MainActivity::class.java).putExtra(MainActivity.EXTRA_EDIT, true)).use { s ->
            compose.waitUntilAtLeastOneExists(done, 5_000)
            compose.onNode(hasTestTag("free_space")).performTouchInput { down(center); up() }
            compose.waitForIdle()
            compose.onNode(done).assertExists()
            s.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            compose.waitForIdle()
            compose.onNode(done).assertDoesNotExist()
        }
    }

    /** The whole screen, sheets and menus included, for a look (SHOTS=folder): not compared. */
    /** A new phone: the first screen, the question, then every step, each gesture tried for real. */
    @Test
    @Config(sdk = [37])
    fun theFirstLaunch() {
        prepare(dark = false)
        RuntimeEnvironment.setFontScale(1f)
        app.store.updateSettings { it.copy(tourDone = false, onboarded = false, stackAlarm = true, stackBattery = true) }
        // Two cards in the pill: charging, and an alarm.
        app.sendStickyBroadcast(Intent(Intent.ACTION_BATTERY_CHANGED).putExtra("level", 60).putExtra("scale", 100).putExtra("status", 2).putExtra("plugged", 1))
        val show = android.app.PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java), android.app.PendingIntent.FLAG_IMMUTABLE)
        app.getSystemService(android.app.AlarmManager::class.java).setAlarmClock(android.app.AlarmManager.AlarmClockInfo(1_797_500_460_000L + 7_200_000, show), show)
        val kit = io.github.untitledapps.kit.R.string::class.java
        fun kit(name: String) = app.getString(kit.getField(name).getInt(null))
        fun step(title: Int) { compose.waitUntilAtLeastOneExists(hasText(text(title)), 10_000); shootScreen("tour_" + app.resources.getResourceEntryName(title)) }
        fun next() = compose.onNode(hasText(kit("kit_tour_next"))).performClick()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            /** A touch beside the card, then Back: only its buttons answer. */
            fun away(stays: String) {
                compose.onRoot().performTouchInput { click(androidx.compose.ui.geometry.Offset(centerX, height - 20f)) }
                scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
                compose.waitForIdle()
                compose.onNode(hasText(stays)).assertExists()
                org.junit.Assert.assertFalse(app.store.settings.value.tourDone)
            }
            compose.waitUntilAtLeastOneExists(hasText(text(R.string.welcome_home)), 5_000)
            shootScreen("welcome")
            compose.onNode(hasText(kit("kit_continue_anyway"))).performScrollTo().performClick()
            compose.waitUntilAtLeastOneExists(hasText(kit("kit_tour_invite_title")), 10_000)
            shootScreen("invite")
            away(kit("kit_tour_invite_title"))
            org.junit.Assert.assertTrue(app.store.settings.value.onboarded)
            compose.onNode(hasText(kit("kit_tour_start"))).performClick()
            step(R.string.tour_apps)
            // Not the gesture asked for: nothing opens.
            compose.onRoot().performTouchInput { down(center); advanceEventTime(900); up() }
            compose.waitForIdle()
            compose.onNode(hasText(text(R.string.tour_apps))).assertExists()
            compose.onRoot().performTouchInput { swipeDown(startY = height * 0.4f, endY = height * 0.8f) }
            step(R.string.tour_type); away(text(R.string.tour_type)); next()
            step(R.string.tour_more); next()
            step(R.string.tour_app)
            val hole = io.github.untitledapps.kit.tour.Tour.targets.getValue(TourSpot.APP)
            // Tapped, the app stays closed; held, its sheet comes, then the tour goes on.
            compose.onRoot().performTouchInput { click(hole.center) }
            compose.waitForIdle()
            org.junit.Assert.assertNull(Shadows.shadowOf(app).nextStartedActivity)
            compose.onAllNodes(androidx.compose.ui.test.isRoot()).onFirst().performTouchInput { longClick(hole.center) }
            step(R.string.tour_clock); away(text(R.string.tour_clock)); next()
            step(R.string.tour_pill)
            val pill = io.github.untitledapps.kit.tour.Tour.targets.getValue(TourSpot.PILL)
            compose.onRoot().performTouchInput { swipe(pill.center, pill.center - androidx.compose.ui.geometry.Offset(width * 0.4f, 0f), 200) }
            step(R.string.tour_hold)
            compose.onRoot().performTouchInput { longClick(androidx.compose.ui.geometry.Offset(centerX, height * 0.45f)) }
            step(R.string.tour_edit); next()
            step(R.string.tour_settings)
            compose.onNode(hasText(kit("kit_tour_done"))).performClick()
            compose.waitUntil(5_000) { app.store.settings.value.tourDone }
            compose.waitForIdle()
            compose.onNode(hasTestTag("home_menu")).assertDoesNotExist()
            compose.onNode(hasText(text(R.string.search_hint))).assertExists()
            shootScreen("tour_after")
        }
    }

    /** Several lines copied, then tapped in search: they're all there, on the field's one line. */
    @Test
    @Config(sdk = [37])
    fun aTextCopiedOnSeveralLinesFillsTheField() {
        prepare(dark = false)
        val clips = app.getSystemService(android.content.ClipboardManager::class.java)
        clips.setPrimaryClip(android.content.ClipData.newPlainText(null, "The first line\n\n- the second"))
        // Copied just now: Robolectric dates it from the phone's start.
        val copied = clips.primaryClipDescription!!
        copied.javaClass.getDeclaredMethod("setTimestamp", Long::class.javaPrimitiveType).apply { isAccessible = true }.invoke(copied, System.currentTimeMillis())
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntilAtLeastOneExists(hasTestTag("block_Clock"), 5_000)
            compose.onNode(hasText(text(R.string.search_hint)) and hasClickAction()).performClick()
            compose.waitUntilAtLeastOneExists(hasText(text(R.string.clipboard)), 5_000)
            compose.onNode(hasText(text(R.string.clipboard))).performClick()
            compose.waitUntilAtLeastOneExists(hasSetTextAction() and hasText("The first line - the second"), 5_000)
            // Pasted with the keyboard, and typed after.
            val field = compose.onAllNodes(hasSetTextAction()).onFirst()
            field.performTextInput(" a\nb")
            field.performTextInput("c")
            compose.onNode(hasSetTextAction() and hasText("The first line - the second a bc")).assertExists()
            shootScreen("paste")
        }
    }

    /** Under the results, one place search could also look in: closed, it's not there again. */
    @Test
    @Config(sdk = [37])
    fun searchRemindsOfWhatItCouldLookIn() {
        prepare(dark = false)
        RuntimeEnvironment.setFontScale(1f)
        app.store.updateSettings { it.copy(sources = emptySet(), sourceHintsOff = emptySet(), sourceHintAt = null) }
        val hint = hasTestTag("source_hint")
        fun search() {
            compose.waitUntilAtLeastOneExists(hasTestTag("block_Clock"), 5_000)
            compose.onNode(hasText(text(R.string.search_hint)) and hasClickAction()).performClick()
            compose.waitUntilAtLeastOneExists(hasSetTextAction(), 5_000)
            compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("ca")
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            search()
            compose.waitUntilAtLeastOneExists(hint, 5_000)
            compose.onNode(hasText(text(R.string.hint_files))).assertExists()
            shootScreen("source_hint")
            compose.onNode(androidx.compose.ui.test.hasContentDescription(text(R.string.hint_close))).performClick()
            compose.waitUntilDoesNotExist(hint, 5_000)
            org.junit.Assert.assertEquals(setOf(Source.Files), app.store.settings.value.sourceHintsOff)
        }
        // Another day, the next one; its access there already, "Allow" turns it on at once.
        app.store.updateSettings { it.copy(sourceHintAt = 0L) }
        Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.READ_CONTACTS)
        ActivityScenario.launch(MainActivity::class.java).use {
            search()
            compose.waitUntilAtLeastOneExists(hasText(text(R.string.hint_contacts)), 5_000)
            compose.onNode(hasText(app.getString(io.github.untitledapps.kit.R.string.kit_allow))).performClick()
            compose.waitUntil(5_000) { Source.Contacts in app.store.settings.value.sources }
            compose.waitUntilDoesNotExist(hint, 5_000)
        }
    }

    private fun shootScreen(name: String) {
        val dir = System.getenv("SHOTS") ?: return
        repeat(10) { Thread.sleep(30); compose.waitForIdle() }
        com.github.takahirom.roborazzi.captureScreenRoboImage("$dir/$name.png")
    }

    @Test fun light() = home(dark = false)

    @Test fun dark() = home(dark = true)
}
