package com.elegen.elegencashbook.core.money

import com.elegen.elegencashbook.core.money.AmountExpression.Error
import com.elegen.elegencashbook.core.money.AmountExpression.Result
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class AmountExpressionTest {

    private fun ok(paisa: Long) = Result.Ok(Money(paisa))
    private fun err(error: Error) = Result.Err(error)

    @Nested
    inner class Evaluates {

        @ParameterizedTest(name = "\"{0}\" -> {1} paisa")
        @CsvSource(
            "200,           20000",
            "12.5,          1250",
            "0.01,          1",
            "' 7.25 ',      725",
            "100+50,        15000",
            "100-30,        7000",
            "100*2,         20000",
            "100/4,         2500",
            "1234.56+0.44,  123500",
        )
        fun `plain numbers and single operations`(input: String, expected: Long) {
            assertEquals(ok(expected), AmountExpression.evaluate(input))
        }

        @ParameterizedTest(name = "\"{0}\" -> {1} paisa")
        @CsvSource(
            "100+50*2,      20000",  // × before +
            "100-50/2,      7500",   // ÷ before −
            "10*2+3*4,      3200",
            "100-20-30,     5000",   // left to right
            "100/5/2,       1000",
            "500+250*2,     100000",
        )
        fun `multiplication and division bind tighter than addition and subtraction`(input: String, expected: Long) {
            assertEquals(ok(expected), AmountExpression.evaluate(input))
        }

        @ParameterizedTest(name = "\"{0}\" -> {1} paisa")
        @CsvSource(
            "'100×2',   20000",
            "'100x2',   20000",
            "'100X2',   20000",
            "'100÷4',   2500",
            "'100−30',  7000",   // U+2212 minus
            "'100 + 50 × 2', 20000",
        )
        fun `accepts display operators and spaces`(input: String, expected: Long) {
            assertEquals(ok(expected), AmountExpression.evaluate(input))
        }
    }

    @Nested
    inner class Rounding {

        @ParameterizedTest(name = "\"{0}\" -> {1} paisa")
        @CsvSource(
            "100/3,     3333",   // 33.333… rounds down
            "2/3,       67",     // 0.666… rounds up
            "200/3,     6667",
            "0.05/2,    3",      // 0.025 is exactly half -> HALF_UP
            "100/3*3,   10000",  // intermediate kept precise, rounded once at the end
            "0.1+0.2,   30",
        )
        fun `result rounds HALF_UP to the paisa, once`(input: String, expected: Long) {
            assertEquals(ok(expected), AmountExpression.evaluate(input))
        }
    }

    @Nested
    inner class Errors {

        @ParameterizedTest(name = "\"{0}\" -> EMPTY")
        @CsvSource("''", "'   '")
        fun `blank is empty`(input: String) {
            assertEquals(err(Error.EMPTY), AmountExpression.evaluate(input))
        }

        @ParameterizedTest(name = "\"{0}\" -> MALFORMED")
        @CsvSource(
            "'100+'",      // trailing operator
            "'+100'",      // leading operator
            "'-50'",       // no unary minus
            "'*5'",
            "'100++50'",
            "'100+*50'",
            "'12.3.4'",
            "'abc'",
            "'12a'",
            "'.'",
            "'100.'",      // dangling decimal point
            "'12.345'",    // more than two decimals
            "'1.234+1'",
        )
        fun `incomplete or invalid input is malformed`(input: String) {
            assertEquals(err(Error.MALFORMED), AmountExpression.evaluate(input))
        }

        @ParameterizedTest(name = "\"{0}\" -> DIVIDE_BY_ZERO")
        @CsvSource("'100/0'", "'100/0.00'", "'5+100/0*3'")
        fun `division by zero`(input: String) {
            assertEquals(err(Error.DIVIDE_BY_ZERO), AmountExpression.evaluate(input))
        }

        @ParameterizedTest(name = "\"{0}\" -> NOT_POSITIVE")
        @CsvSource("'0'", "'0.00'", "'50-50'", "'50-100'", "'0*5'", "'1/300'")
        fun `zero or negative result is not positive`(input: String) {
            assertEquals(err(Error.NOT_POSITIVE), AmountExpression.evaluate(input))
        }

        @Test
        fun `result beyond Long paisa range is malformed, never wraps`() {
            assertEquals(err(Error.MALFORMED), AmountExpression.evaluate("92233720368547758*10"))
        }
    }
}
