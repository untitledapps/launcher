package app.untitledlauncher.weather

import androidx.annotation.StringRes
import app.untitledlauncher.R
import kotlinx.serialization.Serializable

/** The sky, in the few kinds a home screen needs to show. */
@Serializable
enum class Sky(@StringRes val label: Int) {
    Clear(R.string.sky_clear), PartlyCloudy(R.string.sky_partly), Cloudy(R.string.sky_cloudy), Fog(R.string.sky_fog),
    Drizzle(R.string.sky_drizzle), Rain(R.string.sky_rain), Snow(R.string.sky_snow), Storm(R.string.sky_storm),
}

@Serializable
data class Hour(val time: Long, val tempC: Double, val sky: Sky, val isDay: Boolean = true, val rainChance: Int? = null)

@Serializable
data class Day(val date: Long, val minC: Double, val maxC: Double, val sky: Sky)

/** A forecast as fetched: [at] when, for where. */
@Serializable
data class Forecast(
    val at: Long,
    val lat: Double,
    val lon: Double,
    val tempC: Double,
    val sky: Sky,
    val isDay: Boolean,
    val hours: List<Hour>,
    val days: List<Day>,
)

/** A place picked by name, instead of the phone's location. */
@Serializable
data class Place(val name: String, val lat: Double, val lon: Double)

@Serializable
enum class TempUnit(@StringRes val label: Int) { Auto(R.string.unit_auto), Celsius(R.string.unit_celsius), Fahrenheit(R.string.unit_fahrenheit) }
