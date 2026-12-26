package app.untitledlauncher.search

import app.untitledlauncher.data.WebEngine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Web suggestions as you type, opt-in, from the engine the user picked and only from it: what's
 * typed goes to that engine, as it would on its own page. Engines without an open suggestion
 * service (Startpage, Bing, the system's) suggest nothing.
 */
object Suggest {
    private val json = Json { ignoreUnknownKeys = true }

    fun supported(engine: WebEngine) = url(engine, "x") != null

    /**
     * Whether [query] may go to the engine at all. Not what the launcher answers itself: the text of
     * a note or a task, someone to call, a sum stay on the phone, as a bare number does (a phone
     * number, a code). A settings panel aside: its name is an everyday word.
     */
    fun mayAsk(query: String, results: List<Result>): Boolean =
        query.any { it.isLetter() } && results.none { it is Result.Answer && it.kind != AnswerKind.Panel }

    private fun url(engine: WebEngine, q: String): String? {
        val e = URLEncoder.encode(q, "UTF-8")
        val lang = Locale.getDefault().language
        return when (engine) {
            WebEngine.Google -> "https://suggestqueries.google.com/complete/search?client=firefox&hl=$lang&q=$e"
            WebEngine.DuckDuckGo -> "https://duckduckgo.com/ac/?type=list&q=$e"
            WebEngine.Brave -> "https://search.brave.com/api/suggest?q=$e"
            WebEngine.Qwant -> "https://api.qwant.com/v3/suggest?locale=${Locale.getDefault().toLanguageTag().replace('-', '_')}&q=$e"
            WebEngine.Ecosia -> "https://ac.ecosia.org/autocomplete?type=list&q=$e"
            else -> null
        }
    }

    /** Up to [max] suggestions other than the query itself; empty on any failure. Call off the main thread. */
    fun fetch(engine: WebEngine, query: String, max: Int = 4): List<String> {
        val u = url(engine, query) ?: return emptyList()
        return runCatching {
            val c = URL(u).openConnection() as HttpURLConnection
            c.connectTimeout = 2500
            c.readTimeout = 2500
            // Not the phone's model and Android version, which Android puts there by itself.
            c.setRequestProperty("User-Agent", "UntitledLauncher")
            c.setRequestProperty("Accept-Language", Locale.getDefault().toLanguageTag())
            try {
                if (c.responseCode != 200) return emptyList()
                val body = json.parseToJsonElement(c.inputStream.bufferedReader().use { it.readText() })
                val words = when (body) {
                    // The OpenSearch shape: ["query", ["suggestion", …], …]
                    is JsonArray -> body.getOrNull(1)?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()
                    // Qwant: {"data": {"items": [{"value": …}]}}
                    is JsonObject -> body["data"]?.jsonObject?.get("items")?.jsonArray?.mapNotNull { it.jsonObject["value"]?.jsonPrimitive?.content }.orEmpty()
                    else -> emptyList()
                }
                val q = query.trim().lowercase()
                words.map { it.trim() }.filter { it.isNotEmpty() && it.lowercase() != q }.distinct().take(max)
            } finally {
                c.disconnect()
            }
        }.getOrDefault(emptyList())
    }
}
