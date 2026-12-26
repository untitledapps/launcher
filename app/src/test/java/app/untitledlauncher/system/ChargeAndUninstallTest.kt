package app.untitledlauncher.system

import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.untitledlauncher.ui.home.ChargeWave
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class ChargeAndUninstallTest {
    @Test
    fun uninstallIsAllowed() {
        // Without it, the system ignored "Uninstall" from the drawer and from settings.
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val asked = ctx.packageManager.getPackageInfo(ctx.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty()
        assertTrue(android.Manifest.permission.REQUEST_DELETE_PACKAGES in asked)
    }

    @Test
    fun theWavePlaysAtEachPlug() {
        ChargeWave.read(false)
        assertTrue(ChargeWave.play(true))
        assertFalse(ChargeWave.play(true))
        // Unplugged while the card is gone: only the battery reading sees it.
        ChargeWave.read(false)
        assertTrue(ChargeWave.play(true))
    }

    @Test
    fun timeLeftWorkedOutFromThePace() {
        // Android gave nothing: "Left" stayed at "—" for the whole charge.
        val e = app.untitledlauncher.ui.home.ChargeEstimate
        e.read(0, false, 0)
        val min = 60_000L
        org.junit.Assert.assertEquals(-1L, e.read(50, true, 0))
        org.junit.Assert.assertEquals(-1L, e.read(51, true, 1 * min))
        // 1 % a minute from 51 to 61: 19 points to 80, 20 slower ones after.
        org.junit.Assert.assertEquals((19 + 40) * min, e.read(61, true, 11 * min))
        // Unplugged: starts again.
        org.junit.Assert.assertEquals(-1L, e.read(61, false, 12 * min))
        org.junit.Assert.assertEquals(-1L, e.read(61, true, 13 * min))
    }
}
