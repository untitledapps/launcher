package app.untitledlauncher.baselineprofile

import android.content.Intent
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import java.util.regex.Pattern

/** The app asked for by Gradle: the profile's build or the benchmark's. */
internal val target: String get() = InstrumentationRegistry.getArguments().getString("targetAppId") ?: "io.github.untitledapps.launcher"

/** Home on screen, past the first screen, the tour and the questions of a fresh install. */
internal fun MacrobenchmarkScope.home() {
    startActivityAndWait(launch())
    device.waitForIdle()
    // The first screen, "Take a quick tour?", "What's new", "Stay up to date?": one after the other, each in its own time.
    var quiet = 0
    while (quiet < 2) {
        val words = device.findObject(By.text(Pattern.compile("Continue anyway|Continuer quand même|Skip|Passer|No thanks|Non merci")))
        when {
            words != null -> { words.click(); quiet = 0 }
            // The first screen: its button is past the cards.
            device.hasObject(By.text(Pattern.compile("Type, find, open\\.|Tape, trouve, ouvre\\."))) -> {
                device.swipe(device.displayWidth / 2, device.displayHeight * 3 / 4, device.displayWidth / 2, device.displayHeight / 4, 10); quiet = 0
            }
            device.hasObject(By.desc(Pattern.compile("Close sheet|Fermer la feuille.*"))) -> { device.pressBack(); quiet = 0 }
            else -> quiet++
        }
        Thread.sleep(700)
        device.waitForIdle()
    }
}

internal fun MacrobenchmarkScope.launch(edit: Boolean = false) = Intent(Intent.ACTION_MAIN)
    .setClassName(packageName, "app.untitledlauncher.MainActivity")
    .putExtra("edit", edit)

/** The swipe down that brings all the apps, their field ready for typing. */
private fun MacrobenchmarkScope.open() {
    device.swipe(device.displayWidth / 2, device.displayHeight * 2 / 5, device.displayWidth / 2, device.displayHeight * 7 / 10, 15)
    checkNotNull(device.wait(Until.findObject(By.clazz("android.widget.EditText")), 3_000)) { "The drawer did not open" }
    device.waitForIdle()
}

/** Down to the apps, a few letters typed there (search takes over), and back home. */
internal fun MacrobenchmarkScope.search() {
    open()
    device.executeShellCommand("input text set")
    checkNotNull(device.wait(Until.findObject(By.text(Pattern.compile("Settings|Paramètres"))), 3_000)) { "Nothing found" }
    device.waitForIdle()
    back()
}

/** Down to the apps, through them, and back home. */
internal fun MacrobenchmarkScope.drawer() {
    open()
    // Down the middle, clear of the keyboard and of the letters at the edge.
    val x = device.displayWidth / 2
    repeat(3) { device.swipe(x, device.displayHeight / 2, x, device.displayHeight / 5, 8); device.waitForIdle() }
    repeat(2) { device.swipe(x, device.displayHeight / 4, x, device.displayHeight / 2, 8); device.waitForIdle() }
    back()
}

/** The keyboard first, when it's up, then what's open. */
private fun MacrobenchmarkScope.back() {
    repeat(3) {
        if (!device.hasObject(By.clazz("android.widget.EditText"))) return
        device.pressBack()
        device.waitForIdle()
    }
}
