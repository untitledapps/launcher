package app.untitledlauncher.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import app.untitledlauncher.data.Store
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/**
 * The forecast shown under the clock: fetched when home shows and the last one is over half an
 * hour old, kept between launches. Places are rounded to about a kilometer before they're sent.
 */
class WeatherRepo(private val context: Context, private val store: Store, private val scope: CoroutineScope) {
    val forecast: StateFlow<Forecast?> = store.weather
    private val _failed = MutableStateFlow(false)
    /** The last try didn't work (no network, no location, a wrong key). */
    val failed: StateFlow<Boolean> = _failed
    private var job: Job? = null
    /** When the last try failed (time since boot): no new try for a while, unless asked. */
    @Volatile private var failedAt = 0L

    fun refresh(force: Boolean = false) {
        val s = store.settings.value
        if (!s.weather) return
        // Asked for (another place, say): the one under way was for before.
        if (job?.isActive == true) { if (force) job?.cancel() else return }
        val last = forecast.value
        if (!force && last != null && System.currentTimeMillis() - last.at < 30 * 60_000) return
        // Offline or without a location fix, coming back home doesn't ask again each time.
        if (!force && failedAt != 0L && !retryDue(failedAt, android.os.SystemClock.elapsedRealtime(), RETRY_WEATHER)) return
        job = scope.launch(Dispatchers.IO) {
            val where = s.weatherPlace?.let { it.lat to it.lon } ?: location()?.let { it.latitude to it.longitude }
            if (where == null) { _failed.value = true; failedAt = android.os.SystemClock.elapsedRealtime(); return@launch }
            val lat = (where.first * 100).roundToInt() / 100.0
            val lon = (where.second * 100).roundToInt() / 100.0
            runCatching { Providers.fetch(lat, lon) }
                .also { ensureActive() }
                .onSuccess { store.setWeather(it); _failed.value = false; failedAt = 0L }
                .onFailure { _failed.value = true; failedAt = android.os.SystemClock.elapsedRealtime() }
        }
    }

    /** Turned off, or its place changed: nothing kept, nothing still on its way. */
    fun forget() {
        job?.cancel()
        failedAt = 0L
        store.setWeather(null)
    }

    fun hasLocationPermission() = context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    private suspend fun location(): Location? {
        if (!hasLocationPermission()) return null
        val lm = context.getSystemService(LocationManager::class.java)
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= 31) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER); add(LocationManager.PASSIVE_PROVIDER); add(LocationManager.GPS_PROVIDER)
        }
        val known = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
        if (known != null && System.currentTimeMillis() - known.time < 6 * 3_600_000) return known
        // Not the passive one: it only hears of other apps' fixes, and never answers by itself.
        val fresh = withTimeoutOrNull(10_000) {
            providers.filter { it != LocationManager.PASSIVE_PROVIDER && runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
                .firstNotNullOfOrNull { fix(lm, it) }
        }
        return fresh ?: known
    }

    /** One fix from [provider]; null if it has none, or if an approximate location isn't enough for it (the GPS before Android 12). */
    @SuppressLint("MissingPermission")
    private suspend fun fix(lm: LocationManager, provider: String): Location? = suspendCancellableCoroutine { cont ->
        // Given up on (the time ran out): the system stops looking too.
        if (Build.VERSION.SDK_INT >= 30) {
            val cancel = android.os.CancellationSignal()
            cont.invokeOnCancellation { cancel.cancel() }
            runCatching { lm.getCurrentLocation(provider, cancel, context.mainExecutor) { if (cont.isActive) cont.resume(it) } }
                .onFailure { if (cont.isActive) cont.resume(null) }
        } else {
            val listener = object : android.location.LocationListener {
                override fun onLocationChanged(location: Location) { if (cont.isActive) cont.resume(location) }
                override fun onProviderDisabled(provider: String) { if (cont.isActive) cont.resume(null) }
                override fun onProviderEnabled(provider: String) {}
                @Deprecated("Called before Android 10") override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
            }
            cont.invokeOnCancellation { runCatching { lm.removeUpdates(listener) } }
            @Suppress("DEPRECATION")
            runCatching { lm.requestSingleUpdate(provider, listener, android.os.Looper.getMainLooper()) }
                .onFailure { if (cont.isActive) cont.resume(null) }
        }
    }

    companion object {
        /** After a failed try, the next one waits this long (unless asked for). */
        const val RETRY_WEATHER = 5 * 60_000L

        /** Whether a new try may go, [failedAt] and [now] being times since boot. */
        internal fun retryDue(failedAt: Long, now: Long, wait: Long): Boolean = failedAt == 0L || now - failedAt >= wait || now < failedAt

        /** Fahrenheit where people use it, when the unit is left on Auto. */
        fun fahrenheit(unit: TempUnit): Boolean = when (unit) {
            TempUnit.Celsius -> false
            TempUnit.Fahrenheit -> true
            TempUnit.Auto -> Locale.getDefault().country in setOf("US", "LR", "MM", "BS", "BZ", "KY", "PW", "FM", "MH")
        }

        fun format(c: Double, f: Boolean): String = "${(if (f) c * 9 / 5 + 32 else c).roundToInt()}°"
    }
}
