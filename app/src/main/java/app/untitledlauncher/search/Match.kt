package app.untitledlauncher.search

import kotlin.math.max
import kotlin.math.min

/**
 * How well a typed query matches a name, between 0 (no match) and 1 (the name itself).
 * Both strings come from [Text.normalize]. Three bands, so the kind of match decides the order
 * before the details do:
 *
 * - 0.95 to 1: the query is the name, its start, a word's start, the word initials, or a
 *   continuous part of it.
 * - 0.90 to 0.95: its letters are all there in order, but spread out ("ytm" in "yt music").
 * - 0.80 to 0.90: probably a typo ("settimgs"), from 3 letters on.
 */
object Match {
    const val STRONG = 0.95f
    const val SPREAD = 0.90f
    const val TYPO = 0.80f

    fun score(query: String, name: String, initials: String = Text.initials(name)): Float {
        if (query.isEmpty()) return 1f
        if (name.isEmpty()) return 0f
        if (name == query) return 1f
        if (name.startsWith(query)) return 0.99f - 0.01f * shortness(query, name)
        if (initials.length > 1 && initials.startsWith(query.replace(" ", ""))) return 0.975f
        val at = name.indexOf(query)
        if (at > 0) {
            return if (name[at - 1] == ' ') 0.97f - 0.01f * shortness(query, name) else 0.955f
        }
        val spread = spread(query, name)
        if (spread > 0f) return SPREAD + (STRONG - SPREAD) * spread
        if (query.length >= 3) {
            var best = similarity(query, name)
            for (word in name.split(' ')) if (word.length >= 2) best = max(best, similarity(query, word))
            if (best >= TYPO_MIN) return TYPO + (SPREAD - TYPO - 0.001f) * (best - TYPO_MIN) / (1 - TYPO_MIN)
        }
        return 0f
    }

    /** 0 when the query fills the name, towards 1 when the name is much longer. */
    private fun shortness(query: String, name: String) = 1f - query.length.toFloat() / name.length

    /**
     * Letters of [query] found in order in [name]: 0 if some are missing, else how good the best
     * placement is, in (0, 1]. See [align].
     */
    fun spread(query: String, name: String): Float {
        val a = align(query, name) ?: return 0f
        return (a.points / (query.length * PERFECT)).coerceIn(0.01f, 1f)
    }

    /** Where the query's letters landed in the name, and what that placement is worth. */
    class Alignment(val points: Float, val positions: IntArray)

    // What a placement earns. A letter is worth BASE; more where a word starts, most on the name's
    // first letter; a letter right after the previous one keeps part of its run's start bonus.
    // Gaps cost to open, then a little per letter skipped.
    private const val BASE = 10f
    private const val WORD_START = 7f
    private const val NAME_START = 10f
    private const val RUN = 4f
    private const val GAP_OPEN = 3f
    private const val GAP_EACH = 0.6f
    /** A letter at the best place it could be: the bar [spread] measures against. */
    private const val PERFECT = BASE + NAME_START

    /**
     * The best way to place [query]'s letters, in order, in [name]; null if they aren't all there.
     * Every placement is weighed, not just the first one found: one row per query letter, one
     * column per name letter, each cell the best score of a placement ending there. A running
     * "best so far, minus the gap" keeps it to one pass per row. Names are short, so this stays
     * cheap even for every app at every keystroke.
     */
    fun align(query: String, name: String): Alignment? {
        val m = query.length
        val n = name.length
        if (m == 0 || n < m) return null
        val none = Float.NEGATIVE_INFINITY
        val score = Array(m) { FloatArray(n) { none } }
        // The bonus the cell's run started with, and where the letter before it was placed.
        val runBonus = Array(m) { FloatArray(n) }
        val from = Array(m) { IntArray(n) { -1 } }

        fun bonus(j: Int) = when {
            j == 0 -> NAME_START
            name[j - 1] == ' ' -> WORD_START
            name[j - 1].isDigit() != name[j].isDigit() -> WORD_START / 2
            else -> 0f
        }

        for (i in 0 until m) {
            val c = query[i]
            var carry = none
            var carryFrom = -1
            for (j in i until n) {
                // Best earlier placement of the previous letter with at least one letter skipped.
                if (i > 0 && j >= 2) {
                    val k = j - 2
                    carry -= GAP_EACH
                    val opened = score[i - 1][k] - GAP_OPEN
                    if (opened > carry) { carry = opened; carryFrom = k }
                }
                if (name[j] != c) continue
                val b = bonus(j)
                if (i == 0) {
                    // Leading letters skipped cost a little too, so earlier matches win ties.
                    score[0][j] = BASE + b - GAP_EACH * 0.25f * j
                    runBonus[0][j] = b
                    continue
                }
                var best = none
                var bestRun = 0f
                var bestFrom = -1
                val prev = score[i - 1][j - 1]
                if (prev > none) {
                    val inherited = maxOf(RUN, runBonus[i - 1][j - 1] * 0.5f)
                    best = prev + BASE + maxOf(b, inherited)
                    bestRun = maxOf(b, runBonus[i - 1][j - 1])
                    bestFrom = j - 1
                }
                if (carry > none && carry + BASE + b > best) {
                    best = carry + BASE + b
                    bestRun = b
                    bestFrom = carryFrom
                }
                score[i][j] = best
                runBonus[i][j] = bestRun
                from[i][j] = bestFrom
            }
        }
        var end = -1
        for (j in m - 1 until n) if (score[m - 1][j] > none && (end < 0 || score[m - 1][j] > score[m - 1][end])) end = j
        if (end < 0) return null
        val positions = IntArray(m)
        var j = end
        for (i in m - 1 downTo 0) {
            positions[i] = j
            j = from[i][j]
        }
        return Alignment(score[m - 1][end], positions)
    }

    private const val TYPO_MIN = 0.86f

    /** Jaro-Winkler similarity, 0 to 1. */
    fun similarity(a: String, b: String): Float {
        if (a == b) return 1f
        if (a.isEmpty() || b.isEmpty()) return 0f
        val range = max(0, max(a.length, b.length) / 2 - 1)
        val aHit = BooleanArray(a.length)
        val bHit = BooleanArray(b.length)
        var matches = 0
        for (i in a.indices) {
            val lo = max(0, i - range)
            val hi = min(b.length - 1, i + range)
            for (j in lo..hi) {
                if (!bHit[j] && a[i] == b[j]) { aHit[i] = true; bHit[j] = true; matches++; break }
            }
        }
        if (matches == 0) return 0f
        var k = 0
        var transpositions = 0
        for (i in a.indices) {
            if (!aHit[i]) continue
            while (!bHit[k]) k++
            if (a[i] != b[k]) transpositions++
            k++
        }
        val m = matches.toFloat()
        val jaro = (m / a.length + m / b.length + (m - transpositions / 2f) / m) / 3f
        var prefix = 0
        while (prefix < min(4, min(a.length, b.length)) && a[prefix] == b[prefix]) prefix++
        return jaro + prefix * 0.1f * (1 - jaro)
    }
}
