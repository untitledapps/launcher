package app.untitledlauncher

import android.app.Activity
import android.view.WindowManager
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

/**
 * Home and settings have to follow the finger during back. A window that asks to follow it by
 * itself gets no progress at all on ColorOS 17: ours must not ask.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class BackProgressTest {
    @Test fun homeIsSentTheProgress() = asksNothing(MainActivity::class.java)

    @Test fun settingsAreSentTheProgress() = asksNothing(SettingsActivity::class.java)

    private fun <T : Activity> asksNothing(screen: Class<T>) {
        val app = ApplicationProvider.getApplicationContext<LauncherApp>()
        Shadows.shadowOf(app).grantPermissions("${app.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
        ActivityScenario.launch(screen).use { scenario ->
            scenario.onActivity { activity ->
                val shown: WindowManager.LayoutParams = ReflectionHelpers.getField(activity.window.decorView.parent, "mWindowAttributes")
                val flags: Int = ReflectionHelpers.getField(shown, "privateFlags")
                assertEquals(0, flags and FOLLOWS_BY_ITSELF)
            }
        }
    }

    /** WindowManager.LayoutParams.PRIVATE_FLAG_APP_PROGRESS_GENERATION_ALLOWED, hidden. */
    private companion object { const val FOLLOWS_BY_ITSELF = 0x80 }
}
