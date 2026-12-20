package com.elegen.elegencashbook.core.money

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Amount-field calculator: expression text ("100+50×2") → [Money], or a typed [Error].
 * The only arithmetic behind every Calculator Style (Inline, Keypad, Tally).
 *
 * Grammar: number (op number)*, op ∈ + − × ÷ (also - x X * /), usual ×÷-before-+− precedence,
 * no unary sign. Numbers take up to 2 decimals. Intermediates stay in BigDecimal (division at
 * DECIMAL128) and the result is rounded HALF_UP to the paisa exactly once, at the end.
 */
object AmountExpression {

    enum class Error { EMPTY, MALFORMED, DIVIDE_BY_ZERO, NOT_POSITIVE }

    sealed interface Result {
        data class Ok(val amount: Money) : Result
        data class Err(val error: Error) : Result
    }

    private val NUMBER = Regex("""\d+(\.\d{1,2})?|\.\d{1,2}""")

    fun evaluate(text: String): Result {
        if (text.isBlank()) return Result.Err(Error.EMPTY)
        val (numbers, ops) = tokenize(text) ?: return Result.Err(Error.MALFORMED)

        // Collapse ×/÷ runs into terms, then add/subtract the terms left to right.
        val terms = mutableListOf(numbers[0])
        val termOps = mutableListOf<Char>()
        for (i in ops.indices) {
            val rhs = numbers[i + 1]
            when (val op = ops[i]) {
                '×' -> terms[terms.lastIndex] = terms.last().multiply(rhs)
                '÷' -> {
                    if (rhs.signum() == 0) return Result.Err(Error.DIVIDE_BY_ZERO)
                    terms[terms.lastIndex] = terms.last().divide(rhs, MathContext.DECIMAL128)
                }
                else -> { termOps += op; terms += rhs }
            }
        }
        var total = terms[0]
        termOps.forEachIndexed { i, op -> total = if (op == '+') total.add(terms[i + 1]) else total.subtract(terms[i + 1]) }

        val paisa = try {
            total.setScale(2, RoundingMode.HALF_UP).movePointRight(2).longValueExact()
        } catch (_: ArithmeticException) {
            return Result.Err(Error.MALFORMED)
        }
        return if (paisa > 0) Result.Ok(Money(paisa)) else Result.Err(Error.NOT_POSITIVE)
    }

    /** Splits into alternating numbers and canonical ops ('+', '−', '×', '÷'); null if not number (op number)*. */
    private fun tokenize(text: String): Pair<List<BigDecimal>, List<Char>>? {
        val numbers = mutableListOf<BigDecimal>()
        val ops = mutableListOf<Char>()
        val src = text.filterNot { it.isWhitespace() }
        var i = 0
        while (i < src.length) {
            val match = NUMBER.matchAt(src, i) ?: return null
            numbers += BigDecimal(match.value)
            i = match.range.last + 1
            if (i == src.length) break
            ops += canonicalOp(src[i]) ?: return null
            i++
            if (i == src.length) return null // trailing operator
        }
        return if (numbers.isEmpty()) null else numbers to ops
    }

    private fun canonicalOp(c: Char): Char? = when (c) {
        '+' -> '+'
        '-', '−' -> '−'
        '*', 'x', 'X', '×' -> '×'
        '/', '÷' -> '÷'
        else -> null
    }
}
