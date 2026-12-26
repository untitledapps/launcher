package app.untitledlauncher.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.untitledlauncher.LauncherApp
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Exported, changed, imported: home comes back as it was saved. */
@RunWith(AndroidJUnit4::class)
class BackupHomeTest {
    private val store = ApplicationProvider.getApplicationContext<LauncherApp>().store
    private lateinit var settingsBefore: LauncherSettings
    private lateinit var homeBefore: List<HomeBlock>
    private lateinit var prefsBefore: String

    @Before
    fun keep() {
        settingsBefore = store.settings.value
        homeBefore = store.home.value
        prefsBefore = store.exportJson()
    }

    @After
    fun putBack() {
        store.readBackup(prefsBefore)?.let { store.restore(it.copy(home = null)) }
        store.saveHome(homeBefore)
        store.updateSettings { settingsBefore }
        store.flush()
    }

    @Test
    fun theLayoutComesBackWithTheBackup() {
        val saved = listOf(HomeBlock(BlockKind.Search), HomeBlock(BlockKind.Clock, scale = 1.4f), HomeBlock(BlockKind.Gap), HomeBlock(BlockKind.Music))
        store.saveHome(saved)
        val backup = store.exportJson()
        store.saveHome(listOf(HomeBlock(BlockKind.Clock), HomeBlock(BlockKind.Gap), HomeBlock(BlockKind.Music), HomeBlock(BlockKind.Search)))
        store.restore(store.readBackup(backup)!!)
        assertEquals(saved, store.home.value)
    }
}
