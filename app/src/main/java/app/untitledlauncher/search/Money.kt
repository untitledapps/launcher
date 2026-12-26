package app.untitledlauncher.search

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/**
 * Currency conversions in search ("100 usd to eur", "50 €"), opt-in: rates come from the
 * European Central Bank through Frankfurter (open source, no key), at most twice a day, and are
 * kept on the phone so answers work offline afterwards.
 */
object Money {
    @Serializable
    data class Rates(val at: Long, val date: String, val rates: Map<String, Double>)

    @Serializable
    private data class Answer(val date: String, val rates: Map<String, Double>)

    @Volatile var rates: Rates? = null
        private set

    private val json = Json { ignoreUnknownKeys = true }

    /** For tests: rates without the network. */
    internal fun use(r: Rates?) { rates = r }

    private val aliases: Map<String, String> = buildMap {
        put("$", "USD"); put("us$", "USD"); put("dollar", "USD"); put("dollars", "USD")
        put("€", "EUR"); put("euro", "EUR"); put("euros", "EUR")
        put("£", "GBP"); put("pound", "GBP"); put("pounds", "GBP"); put("livre", "GBP"); put("livres", "GBP")
        put("¥", "JPY"); put("yen", "JPY"); put("yens", "JPY")
        put("₹", "INR"); put("rupee", "INR"); put("rupees", "INR"); put("roupie", "INR"); put("roupies", "INR")
        put("₩", "KRW"); put("won", "KRW")
        put("fr", "CHF"); put("franc", "CHF"); put("francs", "CHF"); put("franc suisse", "CHF"); put("francs suisses", "CHF")
        put("c$", "CAD"); put("a$", "AUD"); put("r$", "BRL"); put("zł", "PLN"); put("kr", "SEK"); put("yuan", "CNY")
    }

    private fun code(word: String): String? {
        val w = word.trim().lowercase()
        if (w.isEmpty()) return null
        aliases[w]?.let { return it }
        val up = w.uppercase()
        return up.takeIf { up.length == 3 && (up == "EUR" || rates?.rates?.containsKey(up) == true) }
    }

    private const val UNIT = """([a-z$€£¥₹₩]{1,3}\$?|[a-zé]+(?: [a-z]+)?)"""
    private const val NUM = """(\d+(?:[.,]\d+)?)"""
    private const val JOIN = """\s+(?:to|in|en|vers|as|->|=)\s+"""
    // "100 usd", "100$", "$100", each optionally "to eur".
    private val after = Regex("""^$NUM\s*$UNIT(?:$JOIN$UNIT)?$""")
    private val before = Regex("""^([$€£¥₹₩])\s*$NUM(?:$JOIN$UNIT)?$""")

    class Conversion(val amount: Double, val from: String, val result: Double, val to: String, val date: String)

    fun convert(input: String): Conversion? {
        val r = rates ?: return null
        val t = input.trim().lowercase()
        val (num, fromWord, toWord) = after.matchEntire(t)?.destructured?.let { (a, b, c) -> Triple(a, b, c) }
            ?: before.matchEntire(t)?.destructured?.let { (b, a, c) -> Triple(a, b, c) }
            ?: return null
        val amount = num.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() } ?: return null
        val from = code(fromWord) ?: return null
        val to = if (toWord.isBlank()) local(from) else code(toWord) ?: return null
        if (from == to) return null
        val perEur = { c: String -> if (c == "EUR") 1.0 else r.rates[c] }
        val f = perEur(from) ?: return null
        val g = perEur(to) ?: return null
        val result = amount / f * g
        if (!result.isFinite()) return null
        return Conversion(amount, from, result, to, r.date)
    }

    /** No target given: the phone's own currency, or the dollar/euro when converting from it. */
    private fun local(from: String): String {
        val mine = runCatching { java.util.Currency.getInstance(Locale.getDefault()).currencyCode }.getOrNull()
        return when {
            mine != null && mine != from && (mine == "EUR" || rates?.rates?.containsKey(mine) == true) -> mine
            from == "USD" -> "EUR"
            else -> "USD"
        }
    }

    fun format(v: Double, code: String): String {
        val scale = if (v != 0.0 && kotlin.math.abs(v) < 1) 4 else 2
        return BigDecimal(v).setScale(scale, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString() + " " + code
    }

    private fun file(context: Context) = File(context.filesDir, "rates.json")

    /** The rates kept from last time, read once at startup when conversions are on. */
    fun load(context: Context) {
        if (loaded || rates != null) return
        rates = runCatching { json.decodeFromString(Rates.serializer(), file(context).readText()) }.getOrNull()
        loaded = true
    }

    /** The disk read once (none there is an answer too). */
    @Volatile private var loaded = false
    /** A fetch under way: another one doesn't start beside it. */
    private val refreshing = java.util.concurrent.atomic.AtomicBoolean(false)
    /** When the last fetch failed (time since boot): no new one for 15 minutes. */
    @Volatile private var failedAt = 0L
    /** Counts the times conversions were turned off: rates asked for before that aren't kept. */
    private val forgotten = java.util.concurrent.atomic.AtomicInteger()

    fun forget(context: Context) {
        forgotten.incrementAndGet()
        failedAt = 0L
        rates = null
        file(context).delete()
    }

    /** Fetches fresh rates if the kept ones are over 12 hours old. Call off the main thread. */
    fun refresh(context: Context) {
        load(context)
        val r = rates
        if (r != null && System.currentTimeMillis() - r.at < 12 * 3_600_000) return
        if (!app.untitledlauncher.weather.WeatherRepo.retryDue(failedAt, android.os.SystemClock.elapsedRealtime(), 15 * 60_000L)) return
        if (!refreshing.compareAndSet(false, true)) return
        try { fetch(context) } finally { refreshing.set(false) }
    }

    private fun fetch(context: Context) {
        val asked = forgotten.get()
        val done = runCatching {
            val c = URL("https://api.frankfurter.dev/v1/latest").openConnection() as HttpURLConnection
            c.connectTimeout = 8000
            c.readTimeout = 8000
            c.setRequestProperty("User-Agent", "UntitledLauncher")
            try {
                if (c.responseCode != 200) return@runCatching false
                val a = json.decodeFromString(Answer.serializer(), c.inputStream.bufferedReader().use { it.readText() })
                if (forgotten.get() != asked) return@runCatching true
                val fresh = Rates(System.currentTimeMillis(), a.date, a.rates)
                rates = fresh
                file(context).writeText(json.encodeToString(Rates.serializer(), fresh))
                true
            } finally {
                c.disconnect()
            }
        }.getOrDefault(false)
        failedAt = if (done) 0L else android.os.SystemClock.elapsedRealtime()
    }
}
