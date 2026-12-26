package app.untitledlauncher.weather

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Fetches forecasts from Open-Meteo: free, no key, worldwide, and the best model for each
 * region. Plain HTTPS and JSON, no library: one small request every half hour at most, only
 * while weather is on.
 */
object Providers {
    private const val AGENT = "UntitledLauncher/1 (+https://github.com/untitledapps/launcher)"
    private val json = Json { ignoreUnknownKeys = true }

    fun fetch(lat: Double, lon: Double): Forecast = openMeteo(lat, lon)

    /** Places matching [name], for picking one by hand (Open-Meteo's free geocoding). */
    fun places(name: String, language: String = Locale.getDefault().language): List<Place> {
        val url = "https://geocoding-api.open-meteo.com/v1/search?count=6&language=$language&name=" + URLEncoder.encode(name, "UTF-8")
        val results = get(url).jsonObject["results"]?.jsonArray ?: return emptyList()
        return results.map { it.jsonObject }.map { r ->
            val label = listOfNotNull(r.str("name"), r.str("admin1"), r.str("country")).distinct().joinToString(", ")
            Place(label, r.num("latitude")!!, r.num("longitude")!!)
        }
    }

    private fun get(url: String): JsonElement {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 8000
        c.setRequestProperty("User-Agent", AGENT)
        c.setRequestProperty("Accept", "application/json")
        try {
            if (c.responseCode !in 200..299) error("HTTP ${c.responseCode}")
            return json.parseToJsonElement(c.inputStream.bufferedReader().use { it.readText() })
        } finally {
            c.disconnect()
        }
    }

    private fun JsonObject.str(k: String) = this[k]?.jsonPrimitive?.content
    private fun JsonObject.num(k: String) = this[k]?.jsonPrimitive?.doubleOrNull
    private fun JsonElement.nums() = (this as JsonArray).map { it.jsonPrimitive.doubleOrNull }
    private fun JsonElement.ints() = (this as JsonArray).map { it.jsonPrimitive.intOrNull }
    private fun JsonElement.longs() = (this as JsonArray).map { it.jsonPrimitive.longOrNull ?: 0L }

    // --- Open-Meteo: WMO weather codes. ---

    private fun wmo(code: Int?): Sky = when (code) {
        0 -> Sky.Clear
        1, 2 -> Sky.PartlyCloudy
        3 -> Sky.Cloudy
        45, 48 -> Sky.Fog
        in 51..57 -> Sky.Drizzle
        in 61..67, in 80..82 -> Sky.Rain
        in 71..77, 85, 86 -> Sky.Snow
        in 95..99 -> Sky.Storm
        else -> Sky.Cloudy
    }

    private fun openMeteo(lat: Double, lon: Double): Forecast {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,weather_code,is_day&hourly=temperature_2m,weather_code,precipitation_probability,is_day" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=7&timeformat=unixtime"
        val o = get(url).jsonObject
        val cur = o["current"]!!.jsonObject
        val h = o["hourly"]!!.jsonObject
        val d = o["daily"]!!.jsonObject
        val now = System.currentTimeMillis()
        val ht = h["time"]!!.longs(); val htemp = h["temperature_2m"]!!.nums(); val hcode = h["weather_code"]!!.ints()
        val hrain = h["precipitation_probability"]!!.ints(); val hday = h["is_day"]!!.ints()
        val hours = ht.indices.map { i -> Hour(ht[i] * 1000, htemp[i] ?: 0.0, wmo(hcode[i]), hday[i] != 0, hrain[i]) }
            .filter { it.time >= now - 3_600_000 }.take(24)
        val dt = d["time"]!!.longs(); val dmax = d["temperature_2m_max"]!!.nums(); val dmin = d["temperature_2m_min"]!!.nums(); val dcode = d["weather_code"]!!.ints()
        val days = dt.indices.map { i -> Day(dt[i] * 1000, dmin[i] ?: 0.0, dmax[i] ?: 0.0, wmo(dcode[i])) }
        return Forecast(now, lat, lon, cur.num("temperature_2m") ?: 0.0, wmo(cur["weather_code"]?.jsonPrimitive?.intOrNull), cur["is_day"]?.jsonPrimitive?.intOrNull != 0, hours, days)
    }

}
