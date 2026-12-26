package app.untitledlauncher.search

import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * The calculator in the search field: "12*4.5", "2^10", "15% * 80", "sqrt(2)", "(3+4)/2".
 * Answers only what is clearly a calculation: at least one operator or function, the whole text
 * understood, a finite result. Angles are in degrees, like a phone's calculator.
 */
object Calc {
    private val times = Regex("(?<=[\\d).\\s])[x×](?=[\\d(.\\s])")

    fun eval(input: String): Double? {
        var s = input.trim().removeSuffix("=").trim().lowercase()
        if (s.isEmpty() || s.length > 200) return null
        s = s.replace(times, "*").replace('÷', '/').replace('−', '-').replace('–', '-').replace("√", "sqrt").replace("π", "pi")
        // A decimal comma, when there's no dot: "2,5*4".
        if ('.' !in s) s = s.replace(',', '.')
        s = s.replace(" ", "")
        if (s.none { it.isDigit() }) return null
        if (!worthAnswering(s)) return null
        return runCatching {
            val p = Parser(s)
            val v = p.expr()
            if (p.pos != s.length) null else v.takeIf { it.isFinite() }
        }.getOrNull()
    }

    /** An operator between two operands, a function, a percent or a factorial: not "-5" or "06-12-34-56-78". */
    private fun worthAnswering(s: String): Boolean {
        if (s.matches(Regex("\\+?[\\d()-]+")) && s.count { it.isDigit() } >= 6) return false
        val body = s.trimStart('-', '+')
        return body.any { it in "+-*/^%!" } || Regex("[a-z]{2,}").containsMatchIn(s)
    }

    /** "1234.5", "0.333333333333", "1.5e-9": 12 significant digits, no trailing zeros. */
    fun format(v: Double): String {
        if (v == 0.0) return "0"
        if (abs(v) >= 1e15 || abs(v) < 1e-9) return "%.6e".format(java.util.Locale.ROOT, v).replace(Regex("\\.?0+e"), "e")
        return BigDecimal(v).round(MathContext(12)).stripTrailingZeros().toPlainString()
    }

    private class Parser(val s: String) {
        var pos = 0

        fun expr(): Double {
            var v = term()
            while (pos < s.length) {
                when (s[pos]) {
                    '+' -> { pos++; v += term() }
                    '-' -> { pos++; v -= term() }
                    else -> return v
                }
            }
            return v
        }

        private fun term(): Double {
            var v = power()
            while (pos < s.length) {
                when (s[pos]) {
                    '*' -> { pos++; v *= power() }
                    '/' -> { pos++; v /= power() }
                    else -> return v
                }
            }
            return v
        }

        private fun power(): Double {
            val base = unary()
            if (pos < s.length && s[pos] == '^') { pos++; return base.pow(power()) }
            return base
        }

        private fun unary(): Double = when {
            pos < s.length && s[pos] == '-' -> { pos++; -unary() }
            pos < s.length && s[pos] == '+' -> { pos++; unary() }
            else -> postfix()
        }

        private fun postfix(): Double {
            var v = primary()
            while (pos < s.length) {
                when (s[pos]) {
                    '%' -> { pos++; v /= 100 }
                    '!' -> { pos++; v = factorial(v) }
                    else -> return v
                }
            }
            return v
        }

        private fun primary(): Double {
            if (pos >= s.length) error("end")
            val c = s[pos]
            if (c == '(') {
                pos++
                val v = expr()
                if (pos < s.length && s[pos] == ')') pos++
                return v
            }
            if (c.isDigit() || c == '.') {
                val start = pos
                while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
                if (pos < s.length && s[pos] == 'e' && pos + 1 < s.length && (s[pos + 1].isDigit() || s[pos + 1] == '-')) {
                    pos += 2
                    while (pos < s.length && s[pos].isDigit()) pos++
                }
                return s.substring(start, pos).toDouble()
            }
            if (c.isLetter()) {
                val start = pos
                while (pos < s.length && s[pos].isLetter()) pos++
                val name = s.substring(start, pos)
                when (name) {
                    "pi" -> return Math.PI
                    "e" -> return Math.E
                }
                val arg = if (pos < s.length && s[pos] == '(') primary() else postfix()
                return when (name) {
                    "sqrt" -> sqrt(arg)
                    "sin" -> kotlin.math.sin(Math.toRadians(arg))
                    "cos" -> kotlin.math.cos(Math.toRadians(arg))
                    "tan" -> kotlin.math.tan(Math.toRadians(arg))
                    "ln" -> ln(arg)
                    "log" -> log10(arg)
                    "abs" -> abs(arg)
                    else -> error(name)
                }
            }
            error("at $pos")
        }

        private fun factorial(v: Double): Double {
            if (v < 0 || v > 170 || v != Math.floor(v)) error("factorial")
            var r = 1.0
            for (i in 2..v.toInt()) r *= i
            return r
        }
    }
}
