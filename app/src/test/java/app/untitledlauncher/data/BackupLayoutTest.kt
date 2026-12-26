package app.untitledlauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Home's layout in a backup, and this phone's widgets put back into it. */
class BackupLayoutTest {
    private fun keys(l: List<HomeBlock>) = l.map { it.key }

    @Test
    fun widgetsGoBackAfterWhatTheyFollowed() {
        val now = listOf(
            HomeBlock(BlockKind.Search), HomeBlock(BlockKind.Clock), HomeBlock(BlockKind.Widget, 7), HomeBlock(BlockKind.Widget, 8),
            HomeBlock(BlockKind.Music), HomeBlock(BlockKind.Gap),
        )
        // An older backup's home: pill under search (it goes to the foot), clock grown, and a widget from the other phone.
        val saved = listOf(
            HomeBlock(BlockKind.Search), HomeBlock(BlockKind.Music), HomeBlock(BlockKind.Clock, scale = 1.5f),
            HomeBlock(BlockKind.Widget, 99), HomeBlock(BlockKind.Gap),
        )
        val out = HomeBlock.withWidgets(saved, now)
        assertEquals(listOf("Search", "Clock", "w7", "w8", "Gap", "Music"), keys(out))
        assertEquals(1.5f, out.first { it.kind == BlockKind.Clock }.scale)
    }

    @Test
    fun aWidgetWithNoNeighbourGoesBeforeTheFreeSpace() {
        val now = listOf(HomeBlock(BlockKind.Date), HomeBlock(BlockKind.Widget, 3), HomeBlock(BlockKind.Gap))
        val saved = listOf(HomeBlock(BlockKind.Clock), HomeBlock(BlockKind.Search))
        assertEquals(listOf("Search", "Clock", "w3", "Gap"), keys(HomeBlock.withWidgets(saved, now)))
    }

    @Test
    fun anOldBackupHasNoLayout() {
        val old = """{"app":"untitled-launcher","version":1,"settings":{}}"""
        assertNull(AppJson.decodeFromString(Backup.serializer(), old).home)
        val b = Backup(app = BACKUP_APP, settings = LauncherSettings(), home = listOf(HomeBlock(BlockKind.Clock, scale = 2f)))
        assertEquals(b.home, AppJson.decodeFromString(Backup.serializer(), AppJson.encodeToString(Backup.serializer(), b)).home)
    }
}
