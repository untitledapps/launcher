package app.untitledlauncher.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Every card of the closed pill opens at a tap, not only the first: once swiped, the cards beside
 * took the taps, which then passed for a double tap on empty home.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [37])
class PillTapTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun everyCardOpensAtATap() {
        val soon = System.currentTimeMillis() + 3_000_000
        val cards = listOf(StackCard.Alarm(soon), StackCard.Battery(BatteryNow(60, true, -1)), StackCard.Alarm(soon + 1000))
        var open by mutableStateOf(false)
        compose.setContent {
            MaterialTheme {
                Box(Modifier.size(400.dp, 500.dp).testTag("all"), contentAlignment = Alignment.BottomCenter) {
                    MusicCard(null, open, { open = it }, cards = cards, smart = true)
                }
            }
        }
        val all = compose.onNodeWithTag("all")
        repeat(4) { i ->
            all.performTouchInput { click(Offset(centerX, height - 40.dp.toPx())) }
            compose.waitForIdle()
            assertTrue("after $i swipes", open)
            open = false
            compose.waitForIdle()
            all.performTouchInput {
                val y = height - 40.dp.toPx()
                swipe(Offset(centerX + 50.dp.toPx(), y), Offset(centerX - 60.dp.toPx(), y), 120)
            }
            compose.waitForIdle()
        }
    }
}
