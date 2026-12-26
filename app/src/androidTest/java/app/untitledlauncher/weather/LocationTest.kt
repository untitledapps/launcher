package app.untitledlauncher.weather

import android.Manifest
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.untitledlauncher.LauncherApp
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** An approximate location allowed, and none known: asking for one closed the launcher where only the GPS could answer. */
@RunWith(AndroidJUnit4::class)
class LocationTest {
    @Test
    fun askingWhereThePhoneIsNeverCloses() {
        val app = ApplicationProvider.getApplicationContext<LauncherApp>()
        // By the shell: UiAutomation only grants permissions itself since Android 9. Read to the end: granted by then.
        val done = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("pm grant ${app.packageName} ${Manifest.permission.ACCESS_COARSE_LOCATION}")
        android.os.ParcelFileDescriptor.AutoCloseInputStream(done).use { it.readBytes() }
        val before = app.store.settings.value
        try {
            app.weather.forget()
            app.store.updateSettings { it.copy(weather = true, weatherPlace = null) }
            app.weather.refresh(force = true)
            // Asked again at once (another place picked): the first one stops, the second answers.
            app.weather.refresh(force = true)
            val end = System.currentTimeMillis() + 25_000
            while (System.currentTimeMillis() < end && !app.weather.failed.value && app.weather.forecast.value == null) Thread.sleep(100)
            assertTrue(app.weather.failed.value || app.weather.forecast.value != null)
        } finally {
            app.store.updateSettings { before }
            app.weather.forget()
            app.store.flush()
        }
    }
}
