package app.untitledlauncher.system

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.untitledlauncher.data.IconShape
import app.untitledlauncher.data.IconStyle
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Not a check: a sheet of icons as drawn, to look at by eye. Run by hand with APKs pushed to
^ * the app's external files, in apks/ (their icons are read from the files, nothing installed); skipped
 * otherwise. For each app with no monochrome icon of its own: its icon, then themed on a light
 * and a dark plate; four apps a row.
 */
@RunWith(AndroidJUnit4::class)
class IconSheetTest {
    @Test
    fun sheet() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        // Read through the shell (the app can't list what the shell put there), into the cache.
        val ui = InstrumentationRegistry.getInstrumentation().uiAutomation
        fun shell(cmd: String) = android.os.ParcelFileDescriptor.AutoCloseInputStream(ui.executeShellCommand(cmd))
        val names = shell("ls /data/local/tmp/icons").use { it.readBytes().decodeToString() }.lines().filter { it.endsWith(".apk") }.sorted()
        assumeTrue(names.isNotEmpty())
        val apks = names.map { n -> File(context.cacheDir, n).also { f -> shell("cat /data/local/tmp/icons/$n").use { i -> f.outputStream().use { i.copyTo(it) } } } }
        val pm = context.packageManager
        val cache = IconCache(context)
        val s = 96
        val looks = listOf(
            IconLook(IconStyle.Original, IconShape.Circle, s, 0, 0),
            IconLook(IconStyle.Themed, IconShape.Circle, s, 0xFFE2DFFF.toInt(), 0xFF3F3A78.toInt()),
            IconLook(IconStyle.Themed, IconShape.Circle, s, 0xFF2F2B55.toInt(), 0xFFC6C0FF.toInt()),
        )
        val icons = apks.mapNotNull { f ->
            val info = runCatching { pm.getPackageArchiveInfo(f.path, 0)?.applicationInfo }.getOrNull() ?: return@mapNotNull null
            info.sourceDir = f.path; info.publicSourceDir = f.path
            val d = runCatching { info.loadIcon(pm) }.getOrNull() ?: return@mapNotNull null
            val mono = android.os.Build.VERSION.SDK_INT >= 33 && d is android.graphics.drawable.AdaptiveIconDrawable && d.monochrome != null
            if (mono) null else d
        }
        val pad = 8; val gap = 24; val per = 4
        val groupW = looks.size * (s + pad) + gap
        val rows = (icons.size + per - 1) / per
        val sheet = createBitmap(pad + per * groupW, pad + rows * (s + pad))
        val c = Canvas(sheet)
        c.drawColor(Color.rgb(128, 128, 128))
        icons.forEachIndexed { i, d ->
            looks.forEachIndexed { col, look ->
                val b: Bitmap = cache.render(d.constantState?.newDrawable()?.mutate() ?: d, look)
                c.drawBitmap(b, (pad + (i % per) * groupW + col * (s + pad)).toFloat(), (pad + (i / per) * (s + pad)).toFloat(), Paint(Paint.FILTER_BITMAP_FLAG))
            }
        }
        val out = File(context.getExternalFilesDir(null), "icons.png")
        out.outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        apks.forEach { it.delete() }
    }
}
