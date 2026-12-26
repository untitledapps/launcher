package app.untitledlauncher

import android.content.ComponentName
import android.os.Process
import android.os.UserHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.untitledlauncher.data.AppPrefs
import app.untitledlauncher.data.Usage
import app.untitledlauncher.data.Visibility
import app.untitledlauncher.search.AppEntry
import app.untitledlauncher.search.Result
import app.untitledlauncher.search.Search
import app.untitledlauncher.search.SearchIndex
import app.untitledlauncher.search.WorkProfile
import app.untitledlauncher.search.ofPackage
import app.untitledlauncher.search.profileKey
import app.untitledlauncher.system.Launch
import app.untitledlauncher.system.Notifications
import app.untitledlauncher.ui.home.familyMark
import app.untitledlauncher.ui.home.notesCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/** The work profile: the same app twice, never mixed up. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class WorkProfileTest {
    private val workUser = UserHandle.getUserHandleForUid(10 * 100_000)
    private fun app(name: String, work: Boolean = false, paused: Boolean = false, pkg: String = "p." + name.lowercase()) = AppEntry(
        profileKey("$pkg/.Main", work), ComponentName(pkg, "$pkg.Main"), if (work) workUser else Process.myUserHandle(), name, 0, work = work, paused = paused,
    )
    private val mail = app("Gmail")
    private val workMail = app("Gmail", work = true)
    private fun index(vararg apps: AppEntry, prefs: Map<String, AppPrefs> = emptyMap()) = SearchIndex(apps.toList(), prefs, emptyList(), { "" })
    private fun find(q: String, i: SearchIndex) = Search.run(q, i, Usage(), 0L, Search.Options(settings = false, answers = false, inApps = false, web = null)).filterIsInstance<Result.App>().map { it.app }

    @Test
    fun onlyAWorkProfileIsWork() {
        assertTrue(WorkProfile.isWork("android.os.usertype.profile.MANAGED", 10))
        assertFalse(WorkProfile.isWork("android.os.usertype.profile.CLONE", 10))
        assertFalse(WorkProfile.isWork("android.os.usertype.profile.PRIVATE", 10))
        // Before Android 15 it's not said: a second WhatsApp (999, 95) or a locked folder (150) isn't work.
        assertTrue(WorkProfile.isWork(null, 10))
        for (id in listOf(95, 96, 128, 999, 150)) assertFalse("$id", WorkProfile.isWork(null, id))
        // From Android 15, what it won't say isn't guessed.
        assertFalse(WorkProfile.isWork("", 10))
        assertNull(WorkProfile.of(ApplicationProvider.getApplicationContext()))
    }

    @Test
    fun bothCopiesAreFoundThePersonalOneFirst() {
        assertNotEquals(mail.key, workMail.key)
        assertEquals(listOf(mail, workMail), find("gma", index(workMail, mail)))
        assertEquals(2, index(mail, workMail).drawer(emptyMap()).map { it.id }.toSet().size)
    }

    @Test
    fun eachCopyHasItsOwnNameAndVisibility() {
        val hidden = mapOf(workMail.key to AppPrefs(visibility = Visibility.Hidden))
        assertEquals(listOf(mail), find("gmail", index(mail, workMail, prefs = hidden)))
        val named = mapOf(workMail.key to AppPrefs(name = "Office"))
        assertEquals(listOf(workMail), find("office", index(mail, workMail, prefs = named)))
    }

    @Test
    fun aPausedAppIsFoundButNotSuggested() {
        val paused = app("Gmail", work = true, paused = true)
        val i = index(mail, paused)
        assertTrue(paused in find("gmail", i))
        val used = Usage().let { u -> listOf(mail.key, paused.key).fold(u) { a, k -> a.withLaunch(k, null, 0L, 90) } }
        assertEquals(listOf(mail), Search.suggestions(i, used, 0L, 5).map { it.app })
        // However often it was opened, it goes after the copy that opens.
        val often = (1..5).fold(Usage()) { u, _ -> u.withLaunch(paused.key, "gmail", 0L, 90) }
        val found = Search.run("gmail", i, often, 0L, Search.Options(settings = false, answers = false, inApps = false, web = null)).filterIsInstance<Result.App>()
        assertEquals(listOf(mail, paused), found.map { it.app })
    }

    @Test
    fun aNotificationGoesWithItsOwnCopy() {
        fun entry(key: String, mine: Boolean) = Notifications.Entry(key, mail.packageName, "t", "x", 0, null, work = !mine)
        val card = notesCard(listOf(entry("a", true), entry("b", false)), listOf(mail, workMail), "own")!!
        assertEquals(listOf(mail, workMail), card.entries.map { card.apps[it.profileKey] })
        assertEquals(mail, listOf(workMail, mail).ofPackage(mail.packageName))
        // From a second copy or a private space: neither the personal app's nor work's.
        val other = Notifications.Entry("c", mail.packageName, "t", "x", 0, null, known = false)
        assertFalse(other.profileKey in setOf(mail.profileKey, workMail.profileKey))
    }

    @Test
    fun hidingOneCopyHidesOnlyThatOne() {
        val hidden = app.untitledlauncher.search.hiddenPackages(mapOf(workMail.key to AppPrefs(visibility = Visibility.Hidden)))
        assertEquals(setOf(workMail.profileKey), hidden)
        val notes = listOf(false, true).map { Notifications.Entry("$it", mail.packageName, "Hello", "x", 0, null, work = it) }
        assertEquals(listOf("notif:false"), app.untitledlauncher.search.Content.notifications("hello", hidden, notes).map { it.key })
        // The history page: the hidden copy's shortcuts are locked with it, the other's show.
        fun of(key: String) = app.untitledlauncher.search.profileKeyOf(key)
        assertTrue(of(workMail.key) in hidden)
        assertTrue(of("sc:${workMail.profileKey}/compose") in hidden)
        assertFalse(of(mail.key) in hidden)
        assertFalse(of("sc:${mail.packageName}/compose") in hidden)
    }

    @Test
    fun uninstallingTheWorkCopyLeavesTheOther() {
        val app = ApplicationProvider.getApplicationContext<LauncherApp>()
        Launch.uninstall(app, workMail)
        assertEquals(workUser, Shadows.shadowOf(app).nextStartedActivity.getParcelableExtra(android.content.Intent.EXTRA_USER, UserHandle::class.java))
        Launch.uninstall(app, mail)
        assertFalse(Shadows.shadowOf(app).nextStartedActivity.hasExtra(android.content.Intent.EXTRA_USER))
    }

    @Test
    fun onlyUntitledWidgetsWearTheirLogo() {
        assertEquals(io.github.untitledapps.kit.R.drawable.kit_app_notes, familyMark("io.github.untitledapps.notes"))
        assertEquals(io.github.untitledapps.kit.R.drawable.kit_app_notes, familyMark("io.github.untitledapps.notes.debug"))
        assertNull(familyMark("com.spotify.music"))
        assertNull(familyMark(null))
    }

    @Test
    fun aWidePreviewKeepsItsShape() {
        // Notes' own, 1020 x 582: each side capped apart, it came out 720 x 582, squashed.
        val (w, h) = app.untitledlauncher.ui.home.previewSize(1020, 582)
        assertEquals(720, w)
        assertEquals(1020f / 582f, w.toFloat() / h, 0.01f)
        assertEquals(300 to 200, app.untitledlauncher.ui.home.previewSize(300, 200))
        assertEquals(1 to 1, app.untitledlauncher.ui.home.previewSize(-1, -1))
    }
}
