package app.untitledlauncher.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * How fast home opens and how smooth search and the drawer are, with the startup profile and
 * without it. A phone gives the real numbers; an emulator only compares one with the other.
 *   ./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest
 */
@RunWith(AndroidJUnit4::class)
class Speed {
    @get:Rule
    val rule = MacrobenchmarkRule()

    private val bare = CompilationMode.None()
    private val profiled = CompilationMode.Partial(BaselineProfileMode.Require)

    @Test fun openingWithoutTheProfile() = opening(bare)
    @Test fun openingWithTheProfile() = opening(profiled)
    @Test fun searchWithoutTheProfile() = frames(bare) { search() }
    @Test fun searchWithTheProfile() = frames(profiled) { search() }
    @Test fun drawerWithoutTheProfile() = frames(bare) { drawer() }
    @Test fun drawerWithTheProfile() = frames(profiled) { drawer() }

    private fun opening(mode: CompilationMode) = rule.measureRepeated(
        packageName = target, metrics = listOf(StartupTimingMetric()), compilationMode = mode,
        startupMode = StartupMode.COLD, iterations = 10, setupBlock = { pressHome() },
    ) { startActivityAndWait(launch()) }

    private fun frames(mode: CompilationMode, path: MacrobenchmarkScope.() -> Unit) = rule.measureRepeated(
        packageName = target, metrics = listOf(FrameTimingMetric()), compilationMode = mode,
        // Each time from a fresh process: code compiled on the way would hide the difference.
        startupMode = null, iterations = 5, setupBlock = { killProcess(); home() },
    ) { path() }
}
