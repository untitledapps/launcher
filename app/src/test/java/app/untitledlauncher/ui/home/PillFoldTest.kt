package app.untitledlauncher.ui.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** With « fold on a touch elsewhere » on, what folds the open pill. */
class PillFoldTest {
    @Test
    fun aTouchOnAWidgetFoldsIt() {
        // A widget takes the touch: the pill used to stay open then.
        assertTrue(touchFolds(true, touched = "widget-7", pill = "Music"))
        assertTrue(touchFolds(true, touched = null, pill = "Music"))
    }

    @Test
    fun aTouchOnThePillItselfDoesNot() {
        assertFalse(touchFolds(true, touched = "Music", pill = "Music"))
    }

    @Test
    fun settingOffNothingFolds() {
        assertFalse(touchFolds(false, touched = "widget-7", pill = "Music"))
    }
}
