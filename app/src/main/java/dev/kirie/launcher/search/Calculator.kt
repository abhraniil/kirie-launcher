package dev.kirie.launcher.search

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.pow

/**
 * The search box's calculator: + − × ÷, powers (^), percent, brackets and decimals.
 * Returns null for anything that isn't a sum, including a lone number (that's probably a
 * phone number or a search, not a calculation).
 */
object Calculator {

    fun evaluate(input: String): Double? {
        val text = input.trim()
            .replace('×', '*').replace('x', '*').replace('X', '*')
            .replace('÷', '/').replace('−', '-').replace(',', '.')
            .replace(" ", "")
        if (text.isEmpty() || text.none { it in "+-*/^%" } || text.any { it !in "0123456789.+-*/^%()" }) return null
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

        fun expression(): Double {
            var v = term()
            while (i < s.length && (s[i] == '+' || s[i] == '-')) {
                val op = s[i++]
                val r = term()
                v = if (op == '+') v + r else v - r
            }
            return v
        }

        private fun term(): Double {
            var v = power()
            while (i < s.length && (s[i] == '*' || s[i] == '/')) {
                val op = s[i++]
                val r = power()
                v = if (op == '*') v * r else {
                    require(r != 0.0) { "divide by zero" }
                    v / r
                }
            }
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
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            require(i > start) { "number expected" }
            return s.substring(start, i).toDoubleOrNull() ?: throw IllegalArgumentException("bad number")
        }
    }
}
