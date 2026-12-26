package app.untitledlauncher.search

import java.text.Normalizer

/**
 * Which letters of a name the query matched, as indexes into the name as shown, for drawing them
 * in bold. The name is folded the way [Text.normalize] folds it, one character at a time, keeping
 * where each folded letter came from.
 */
object Highlight {
    private val marks = Regex("\\p{Mn}+")

    fun positions(query: String, shown: String): IntArray? {
        val q = Text.normalize(query).replace(" ", "")
        if (q.isEmpty() || shown.isEmpty()) return null
        // Other scripts are spelled in Latin for search; their letters don't line up, so no bold.
        // Punctuation and emoji (’, •, 🎵) line up fine: only letters of other scripts stop it.
        if (shown.any { it.isLetter() && it.code > 0x24F }) return null
        val folded = StringBuilder()
        val origin = ArrayList<Int>()
        var space = true
        for ((i, ch) in shown.withIndex()) {
            val f = Normalizer.normalize(ch.lowercase(), Normalizer.Form.NFD).replace(marks, "")
            for (c in f) {
                if (c.isWhitespace() || c in "-_./:·•|") {
                    if (!space) { folded.append(' '); origin.add(-1); space = true }
                } else {
                    folded.append(c); origin.add(i); space = false
                }
            }
        }
        val name = folded.toString().trim()
        // Bold only what really matched the name: not a keyword hit, not a typo guess.
        if (Match.score(Text.normalize(query), name) < Match.SPREAD) return null
        // A word typed with spaces ("google ma") lines up with the name's own spaces dropped too.
        val compact = StringBuilder()
        val back = ArrayList<Int>()
        for ((k, c) in name.withIndex()) if (c != ' ') { compact.append(c); back.add(k) }
        val direct = if (query.contains(' ')) null else Match.align(q, name)
        val a = direct ?: Match.align(q, compact.toString())?.let { r -> Match.Alignment(r.points, IntArray(r.positions.size) { back[r.positions[it]] }) }
            ?: return null
        val out = a.positions.map { origin[it] }.filter { it >= 0 }.distinct().sorted().toIntArray()
        return out.takeIf { readable(it, shown) }
    }

    /**
     * Whether bold on [at] reads: one piece in one go ("note" in "Notes"), or pieces that each
     * start a word ("g" "m" in "Google Maps"). Letters picked here and there across a long name
     * looked like noise: the result still shows, without bold.
     */
    internal fun readable(at: IntArray, shown: String): Boolean {
        if (at.isEmpty()) return true
        val starts = at.filterIndexed { k, i -> k == 0 || at[k - 1] != i - 1 }
        if (starts.size == 1) return true
        return starts.all { i -> i == 0 || !shown[i - 1].isLetterOrDigit() }
    }
}
