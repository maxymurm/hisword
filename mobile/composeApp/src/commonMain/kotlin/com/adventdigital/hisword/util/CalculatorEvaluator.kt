package com.adventdigital.hisword.util

import kotlin.math.floor

/**
 * Pure-Kotlin safe arithmetic expression evaluator & PIN unlock checker (AN.13 — AndBible CalculatorActivity parity).
 * - Evaluates `+`, `-`, `*` (`×`), `/` (`÷`), `%`, unary minus, decimals, and parentheses.
 * - Matches AndBible's stealth rule: ONLY bare numeric input (no operators) matching the configured PIN
 *   (leading zeros stripped) triggers unlock, so ordinary calculations like `1200+34` never accidentally unlock.
 */
object CalculatorEvaluator {

    private val OPERATOR_CHARS = setOf('+', '-', '*', '/', '×', '÷', '%', '(', ')')

    fun isPinMatch(rawInput: String, configuredPin: String): Boolean {
        val trimmed = rawInput.trim()
        val pin = configuredPin.trim()
        if (trimmed.isEmpty() || pin.isEmpty()) return false
        if (trimmed.any { it in OPERATOR_CHARS }) return false
        if (!trimmed.all { it.isDigit() }) return false
        val normInput = trimmed.trimStart('0').ifEmpty { "0" }
        val normPin = pin.trimStart('0').ifEmpty { "0" }
        return normInput == normPin
    }

    fun evaluate(expression: String): String {
        val normalized = expression
            .replace('×', '*')
            .replace('x', '*')
            .replace('÷', '/')
            .replace(" ", "")
        if (normalized.isEmpty()) return "0"
        return try {
            val parser = ExprParser(normalized)
            val value = parser.parseExpression()
            if (value.isNaN() || value.isInfinite()) "Error"
            else if (floor(value) == value && value in -9e14..9e14) value.toLong().toString()
            else {
                val rounded = ((value * 1_000_000.0).toLong() / 1_000_000.0).toString()
                rounded.trimEnd('0').trimEnd('.')
            }
        } catch (_: Exception) {
            "Error"
        }
    }

    private class ExprParser(private val s: String) {
        private var pos = 0

        fun parseExpression(): Double {
            var x = parseTerm()
            while (pos < s.length) {
                x = when (s[pos]) {
                    '+' -> { pos++; x + parseTerm() }
                    '-' -> { pos++; x - parseTerm() }
                    else -> break
                }
            }
            return x
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (pos < s.length) {
                x = when (s[pos]) {
                    '*' -> { pos++; x * parseFactor() }
                    '/' -> {
                        pos++
                        val d = parseFactor()
                        if (d == 0.0) throw ArithmeticException("Division by zero")
                        x / d
                    }
                    '%' -> { pos++; x % parseFactor() }
                    else -> break
                }
            }
            return x
        }

        private fun parseFactor(): Double {
            if (pos < s.length && s[pos] == '+') {
                pos++
                return parseFactor()
            }
            if (pos < s.length && s[pos] == '-') {
                pos++
                return -parseFactor()
            }
            if (pos < s.length && s[pos] == '(') {
                pos++
                val x = parseExpression()
                if (pos < s.length && s[pos] == ')') pos++
                return x
            }
            val start = pos
            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
            if (start == pos) throw IllegalArgumentException("Unexpected token at $pos")
            return s.substring(start, pos).toDouble()
        }
    }
}
