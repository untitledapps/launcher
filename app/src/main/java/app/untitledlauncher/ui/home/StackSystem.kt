package app.untitledlauncher.ui.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp

/*
 * What the pill reads from the phone itself: the battery, the flashlight. And the open cards'
 * own scrolling, which home's gesture has to leave alone.
 */

/**
 * The battery: its level, whether it charges, and when it will be full (-1: unknown); its
 * temperature and the power coming in, when the phone says.
 */
data class BatteryNow(val level: Int, val charging: Boolean, val fullInMs: Long, val tempC: Float? = null, val watts: Float? = null)

/**
 * How long until full, worked out here when Android doesn't say (many phones never do, the
 * others not right after plugging in): from how fast the level rises, timed from the first
 * step up seen (the level it was plugged in at may have been about to change). Slower past 80 %,
 * as phones ease off there.
 */
internal object ChargeEstimate {
    private var seen = -1
    private var baseLevel = -1
    private var baseAt = 0L

    /**
     * Each reading: the time left in ms, or -1 while there's not enough to go on. [now] is time
     * since boot (it doesn't jump when the clock is set). A level gone down starts over: the
     * phone was unplugged meanwhile, unseen while home was away.
     */
    fun read(level: Int, charging: Boolean, now: Long): Long {
        if (!charging) { seen = -1; baseLevel = -1; return -1 }
        if ((seen >= 0 && level < seen) || (baseLevel >= 0 && level < baseLevel)) { seen = -1; baseLevel = -1 }
        if (seen < 0) { seen = level; return -1 }
        if (baseLevel < 0) {
            if (level > seen) { baseLevel = level; baseAt = now }
            return -1
        }
        val gained = level - baseLevel
        val took = now - baseAt
        if (gained < 2 || took < 60_000L) return -1
        val perPoint = took.toDouble() / gained
        val fast = (minOf(level, 80).let { 80 - it }).coerceAtLeast(0)
        val slow = 100 - maxOf(level, 80)
        return ((fast + slow * 2) * perPoint).toLong()
    }
}

/**
 * The power coming in, in watts, from the current (in µA, though some phones give mA) and the
 * voltage (mV). Null when it makes no sense.
 */
internal fun chargeWatts(current: Int, millivolts: Int): Float? {
    if (current == Int.MIN_VALUE || current == 0 || millivolts <= 0) return null
    val amps = kotlin.math.abs(current.toLong()).let { if (it < 20_000) it / 1_000f else it / 1_000_000f }
    return (amps * millivolts / 1_000f).takeIf { it in 0.3f..150f }
}

/**
 * The battery as it changes (Android tells each time it does), while the screen is shown: away,
 * nothing wakes the launcher for it, and the sticky reading brings it up to date on the way back.
 */
@Composable
fun rememberBattery(): State<BatteryNow?> {
    val context = LocalContext.current
    val state = remember { mutableStateOf<BatteryNow?>(null) }
    androidx.lifecycle.compose.LifecycleStartEffect(context) {
        val manager = context.getSystemService(BatteryManager::class.java)
        fun read(i: Intent?) {
            if (i == null) return
            val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) * 100 / scale
            if (level < 0) return
            val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING
            val said = if (charging && Build.VERSION.SDK_INT >= 28) manager?.computeChargeTimeRemaining() ?: -1L else -1L
            // Android's own guess first; else the launcher's, from the pace so far.
            val ours = ChargeEstimate.read(level, charging, android.os.SystemClock.elapsedRealtime())
            val fullIn = if (said > 0) said else ours
            val temp = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE).takeIf { it != Int.MIN_VALUE }?.let { it / 10f }
            // Rounded: the card shows whole watts and tenths of a degree, and a reading that
            // looks the same mustn't redraw anything.
            val watts = if (charging) chargeWatts(manager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0, i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0))?.let { kotlin.math.round(it) } else null
            val next = BatteryNow(level, charging, fullIn, temp?.let { kotlin.math.round(it * 10f) / 10f }, watts)
            if (next != state.value) state.value = next
            // Read here, not by the card: unplugged, the card may be gone, and the next plug
            // wouldn't play the wave.
            ChargeWave.read(charging)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) = read(i)
        }
        // Sticky: the current state comes back at once.
        read(context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
        onStopOrDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    return state
}

/** The flashlight: which camera has it, whether it's on, its brightness steps (1: on or off only). */
class Torch(private val manager: CameraManager?, val id: String?, val steps: Int = 1) {
    val on = mutableStateOf(false)
    /** The current brightness step. */
    val level = mutableStateOf(steps)

    fun off() {
        val m = manager ?: return
        val i = id ?: return
        runCatching { m.setTorchMode(i, false) }
    }

    fun strength(to: Int) {
        val m = manager ?: return
        val i = id ?: return
        if (Build.VERSION.SDK_INT >= 33) runCatching { m.turnOnTorchWithStrengthLevel(i, to.coerceIn(1, steps)) }
    }

    internal fun readLevel() {
        val m = manager ?: return
        val i = id ?: return
        if (Build.VERSION.SDK_INT >= 33 && steps > 1) runCatching { level.value = m.getTorchStrengthLevel(i) }
    }
}

/** The camera with a flash, and its brightness steps: one look at each camera, no more. */
internal fun findTorch(manager: CameraManager?): Torch {
    if (manager == null) return Torch(null, null)
    return runCatching {
        for (id in manager.cameraIdList) {
            val c = manager.getCameraCharacteristics(id)
            if (c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) != true) continue
            val steps = if (Build.VERSION.SDK_INT >= 33) c.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1 else 1
            return@runCatching Torch(manager, id, steps)
        }
        Torch(manager, null)
    }.getOrDefault(Torch(manager, null))
}

/**
 * The flashlight, followed as it's turned on and off (from the quick settings, say), while the
 * screen is shown. The cameras are only looked at once it's wanted ([enabled]).
 */
@Composable
fun rememberTorch(enabled: Boolean = true): Torch {
    val context = LocalContext.current
    val torch = remember(context, enabled) {
        if (enabled) findTorch(context.getSystemService(CameraManager::class.java)) else Torch(null, null)
    }
    androidx.lifecycle.compose.LifecycleStartEffect(torch, enabled) {
        if (!enabled) return@LifecycleStartEffect onStopOrDispose { }
        val manager = context.getSystemService(CameraManager::class.java)
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId != torch.id) return
                torch.on.value = enabled
                if (enabled) torch.readLevel()
            }
            // The camera took it: off.
            override fun onTorchModeUnavailable(cameraId: String) { if (cameraId == torch.id) torch.on.value = false }
            override fun onTorchStrengthLevelChanged(cameraId: String, newStrengthLevel: Int) {
                if (cameraId == torch.id) torch.level.value = newStrengthLevel
            }
        }
        if (torch.id != null) runCatching { manager?.registerTorchCallback(callback, Handler(Looper.getMainLooper())) }
        onStopOrDispose { runCatching { manager?.unregisterTorchCallback(callback) } }
    }
    return torch
}

/**
 * The battery in its shape (a circle on the closed pill, a rounded square on the open card, as
 * the other cards' icons): filled up to its level, still; the icon over it in two inks, each
 * reading on what's under it. The movement is the bar's, on the open card.
 */
@Composable
fun BatteryGlyph(b: BatteryNow, fill: Color, ground: Color, ink: Color, size: Dp, modifier: Modifier = Modifier, shape: androidx.compose.ui.graphics.Shape = CircleShape) {
    val bolt = androidx.compose.ui.graphics.vector.rememberVectorPainter(if (b.charging) Icons.Rounded.Bolt else Icons.Rounded.BatteryAlert)
    Box(
        modifier
            .size(size)
            .clip(shape)
            .drawBehind {
                drawRect(ground)
                val top = this.size.height * (1f - b.level / 100f)
                drawRect(fill, topLeft = Offset(0f, top), size = this.size.copy(height = this.size.height - top))
                val s = this.size.minDimension * 0.5f
                val corner = Offset((this.size.width - s) / 2f, (this.size.height - s) / 2f)
                val onFill = inkOn(fill)
                for ((from, to, color) in listOf(Triple(0f, top, ink), Triple(top, this.size.height, onFill))) {
                    clipRect(top = from, bottom = to) {
                        translate(corner.x, corner.y) {
                            with(bolt) { draw(androidx.compose.ui.geometry.Size(s, s), colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(color)) }
                        }
                    }
                }
            },
    )
}

/** Whether the wallpaper is light: widgets then use their dark text, when they have one. */
val LocalLightWallpaper = staticCompositionLocalOf { false }
