package dev.kirie.launcher.search

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.pow

/**
 * The search box's calculator: + − × ÷, powers (^), percent, brackets and decimals,
 * plus the shortcuts phone calculators and Google's answer box understand:
 * "15% of 80" (= 12), "200 + 10%" (= 220, percent of the running total),
 * "√16" or "sqrt 16", "π" or "pi", and "2(3+4)" (implicit ×).
 * Returns null for anything that isn't a sum, including a lone number (that's probably a
 * phone number or a search, not a calculation).
 */
object Calculator {
    private const val MAX_LENGTH = 200


    fun evaluate(input: String, locale: Locale = Locale.getDefault()): Double? {
        // Before the spaces go, which would run "5, 000" together.
        val text = plainNumbers(input.trim().lowercase(), locale)
            .replace("sqrt", "√").replace("pi", "π")
            .replace(" of ", "of").replace(" ", "")
            .replace("%of", "%*")
            .replace('×', '*').replace('x', '*')
            .replace('÷', '/').replace('−', '-')
        // Far longer than any sum typed by hand; thousands of brackets would overflow the stack.
        if (text.length > MAX_LENGTH) return null
        if (text.isEmpty() || text.none { it in "+-*/^%√π" } || text.any { it !in "0123456789.+-*/^%()√π" }) return null
        // "5" or "-5" alone is not a calculation.
        if (text.trimStart('-', '+').all { it.isDigit() || it == '.' }) return null
        return try {
            val p = Parser(text)
            val v = p.expression()
            if (!p.done()) null else v.takeIf { it.isFinite() }
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    /** Up to 10 significant digits, without a trailing ".0". */
    fun format(value: Double): String {
        if (value == Math.rint(value) && kotlin.math.abs(value) < 1e15) return value.toLong().toString()
        return BigDecimal(value).round(MathContext(10, RoundingMode.HALF_UP)).stripTrailingZeros().toPlainString()
    }

    private class Parser(private val s: String) {
        private var i = 0

        fun done() = i == s.length

        /** Set by [term] when the term it just read was a bare percentage such as "10%". */
        private var termWasPercent = false

        fun expression(): Double {
            var v = term()
            while (i < s.length && (s[i] == '+' || s[i] == '-')) {
                val op = s[i++]
                var r = term()
                // "200 + 10%" means ten percent of 200, as on every phone calculator.
                if (termWasPercent) r *= v
                v = if (op == '+') v + r else v - r
            }
            return v
        }

        private fun term(): Double {
            val start = i
            var v = power()
            var factors = 1
            while (i < s.length && (s[i] == '*' || s[i] == '/' || s[i] == '(' || s[i] == '√' || s[i] == 'π')) {
                // A bracket, root or π straight after a value multiplies: 2(3+4), 3π, 2√9.
                val op = if (s[i] == '*' || s[i] == '/') s[i++] else '*'
                factors++
                val r = power()
                v = if (op == '*') v * r else {
                    require(r != 0.0) { "divide by zero" }
                    v / r
                }
            }
            termWasPercent = factors == 1 && i > start && s[i - 1] == '%' && s[start] != '('
            return v
        }

        private fun power(): Double {
            val base = unary()
            if (i < s.length && s[i] == '^') {
                i++
                return base.pow(power())
            }
            return base
        }

        private fun unary(): Double {
            if (i < s.length && s[i] == '-') { i++; return -unary() }
            if (i < s.length && s[i] == '+') { i++; return unary() }
            if (i < s.length && s[i] == '√') {
                i++
                val r = unary()
                require(r >= 0) { "root of a negative" }
                return kotlin.math.sqrt(r)
            }
            var v = atom()
            while (i < s.length && s[i] == '%') { i++; v /= 100.0 }
            return v
        }

        private fun atom(): Double {
            require(i < s.length) { "unexpected end" }
            if (s[i] == '(') {
                i++
                val v = expression()
                require(i < s.length && s[i] == ')') { "missing )" }
                i++
                return v
            }
            if (s[i] == 'π') { i++; return Math.PI }
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            require(i > start) { "number expected" }
            return s.substring(start, i).toDoubleOrNull() ?: throw IllegalArgumentException("bad number")
        }
    }
}
