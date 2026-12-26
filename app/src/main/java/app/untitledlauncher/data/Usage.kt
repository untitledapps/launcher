package app.untitledlauncher.data

import kotlinx.serialization.Serializable
import kotlin.math.exp
import kotlin.math.ln

/**
 * What was opened and when, kept on the phone only. [launches]: per app, the times of its last
 * launches. [picks]: per query typed (normalized, first 3 characters), how often each app was
 * picked after it, so "s" ends up meaning the app you always open after "s".
 */
@Serializable
data class Usage(
    val launches: Map<String, List<Long>> = emptyMap(),
    val picks: Map<String, Map<String, Int>> = emptyMap(),
) {
    fun withLaunch(key: String, query: String?, now: Long, days: Int): Usage {
        val horizon = now - days * DAY
        val times = ((launches[key] ?: emptyList()) + now).filter { it >= horizon }.takeLast(MAX_TIMES)
        var p = picks
        val q = query?.take(LEARNED_PREFIX)?.takeIf { it.isNotEmpty() }
        if (q != null) {
            val forQuery = p[q].orEmpty()
            p = p + (q to (forQuery + (key to (forQuery[key] ?: 0) + 1)))
        }
        val kept = launches.filterValues { l -> l.any { it >= horizon } } + (key to times)
        // An app gone from the history is gone from what was learned too: kept no longer than it.
        p = p.mapValues { (_, m) -> m.filterKeys { it in kept } }.filterValues { it.isNotEmpty() }
        return Usage(kept, p)
    }

    /**
     * How much [key] is used, between 0 and 1: recent launches count more (half-life of a week),
     * and launches around the same hour of the day count double.
     */
    fun weight(key: String, now: Long): Float {
        val times = launches[key] ?: return 0f
        val hour = hourOf(now)
        var sum = 0.0
        for (t in times) {
            val ageDays = (now - t).toDouble() / DAY
            var w = exp(-ageDays * ln(2.0) / 7.0)
            if (kotlin.math.abs(hourOf(t) - hour).let { minOf(it, 24 - it) } <= 1) w *= 2
            sum += w
        }
        // 10 recent launches is about "used all the time".
        return (1 - exp(-sum / 4)).toFloat()
    }

    /** Share of the picks after [query] that went to [key], between 0 and 1. */
    fun learned(query: String, key: String): Float {
        val q = query.take(LEARNED_PREFIX)
        val forQuery = picks[q] ?: return 0f
        val total = forQuery.values.sum().takeIf { it > 0 } ?: return 0f
        return (forQuery[key] ?: 0).toFloat() / total
    }

    /** Drops all it knows of [key]: its launches, and the letters it was picked after. */
    fun forget(key: String) = Usage(
        launches - key,
        picks.mapValues { (_, m) -> m - key }.filterValues { it.isNotEmpty() },
    )

    /** The hour it's usually opened, once it's been opened a few times around one. */
    fun usualHour(key: String): Int? {
        val times = launches[key] ?: return null
        if (times.size < 3) return null
        val (hour, count) = times.groupingBy { hourOf(it) }.eachCount().maxByOrNull { it.value } ?: return null
        return hour.takeIf { count * 3 >= times.size }
    }

    /** The letters typed before picking [key], most picked first. */
    fun typedFor(key: String, max: Int = 4): List<String> =
        picks.mapNotNull { (q, m) -> m[key]?.let { q to it } }.sortedByDescending { it.second }.take(max).map { it.first }

    companion object {
        const val DAY = 86_400_000L
        const val MAX_TIMES = 40
        const val LEARNED_PREFIX = 3
        private fun hourOf(t: Long): Int {
            val offset = java.util.TimeZone.getDefault().getOffset(t)
            return (((t + offset) / 3_600_000L) % 24).toInt()
        }
    }
}
