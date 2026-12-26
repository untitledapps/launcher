package app.untitledlauncher.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The code Android compiles ahead at install: the opening of the home screen, then what's done
 * there every day (search, all the apps) and the first time home is edited.
 */
@RunWith(AndroidJUnit4::class)
class StartupProfile {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun startup() = rule.collect(packageName = target, includeInStartupProfile = true) {
        startActivityAndWait(launch())
        device.waitForIdle()
    }

    @Test
    fun everyday() = rule.collect(packageName = target) {
        home()
        search()
        drawer()
        startActivityAndWait(launch(edit = true))
        device.waitForIdle()
        device.pressBack()
        device.waitForIdle()
    }
}
