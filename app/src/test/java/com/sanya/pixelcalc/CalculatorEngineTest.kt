package com.sanya.pixelcalc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorEngineTest {

    private fun eval(input: String): String {
        val e = CalculatorEngine()
        for (c in input) {
            when {
                c.isDigit() -> e.digit(c)
                c == '.' -> e.dot()
                c in "+-×÷" -> e.operator(c)
                c == '(' || c == ')' -> e.parenthesis()
                c == '%' -> e.percent()
            }
        }
        assertTrue("eval failed: $input", e.equalsPressed())
        return e.raw
    }

    @Test fun precedence() {
        assertEquals("24", eval("12+3×4"))
    }

    @Test fun parentheses() {
        assertEquals("20", eval("(2+3)×4"))
    }

    @Test fun divisionByZero() {
        val e = CalculatorEngine()
        e.digit('2'); e.operator('÷'); e.digit('0')
        assertFalse(e.equalsPressed())
    }

    @Test fun decimal() {
        assertEquals("8.5", eval("2.5+6"))
    }

    @Test fun percent() {
        assertEquals("0.5", eval("50%"))
    }

    @Test fun unaryMinus() {
        assertEquals("-3", eval("-5+2"))
    }

    @Test fun flowEqualsThenOperator() {
        val e = CalculatorEngine()
        e.digit('1'); e.digit('2'); e.operator('+'); e.digit('3')
        assertEquals("15", e.displayResult())
        assertTrue(e.equalsPressed())
        assertEquals("12 + 3 =", e.displayExpression)
        assertEquals("15", e.raw)
        e.operator('×'); e.digit('2')
        assertEquals("30", e.displayResult())
    }

    @Test fun afterEqualsDigitStartsFresh() {
        val e = CalculatorEngine()
        e.digit('7'); e.operator('×'); e.digit('7')
        assertTrue(e.equalsPressed())
        assertEquals("49", e.raw)
        e.digit('1')
        assertEquals("1", e.raw)
    }

    @Test fun toggleSign() {
        val e = CalculatorEngine()
        e.digit('5'); e.toggleSign()
        assertEquals("-5", e.raw)
        e.toggleSign()
        assertEquals("5", e.raw)
        e.operator('+'); e.digit('7'); e.toggleSign()
        assertEquals("5+-7", e.raw)
        assertEquals("-2", e.displayResult())
    }

    @Test fun snapshotRoundTrip() {
        val e = CalculatorEngine()
        e.digit('8'); e.operator('×'); e.digit('8')
        assertTrue(e.equalsPressed())
        val restored = CalculatorEngine()
        restored.restore(e.snapshot())
        assertEquals("64", restored.raw)
        assertEquals("8 × 8 =", restored.displayExpression)
        assertTrue(restored.justEvaluated)
        restored.operator('+'); restored.digit('1')
        assertEquals("65", restored.displayResult())
    }

    @Test fun backspace() {
        val e = CalculatorEngine()
        e.digit('1'); e.digit('2'); e.digit('3')
        e.backspace()
        assertEquals("12", e.raw)
    }

    // ------------------------------------------------------------ scientific

    @Test fun piConstant() {
        val e = CalculatorEngine()
        e.constant("π")
        assertEquals("3.14159265359", e.displayResult())
        assertTrue(e.equalsPressed())
        assertEquals("π =", e.displayExpression)
        assertEquals("3.14159265359", e.raw)
    }

    @Test fun sqrtFunction() {
        val e = CalculatorEngine()
        e.function("√"); e.digit('9')
        assertTrue(e.equalsPressed())
        assertEquals("√(9) =", e.displayExpression)
        assertEquals("3", e.raw)
    }

    @Test fun cosZero() {
        val e = CalculatorEngine()
        e.function("cos"); e.digit('0')
        assertTrue(e.equalsPressed())
        assertEquals("cos(0) =", e.displayExpression)
        assertEquals("1", e.raw)
    }

    @Test fun unbalancedParenAutoCloses() {
        val e = CalculatorEngine()
        e.function("sin"); e.digit('0')
        assertEquals("0", e.displayResult())
        assertTrue(e.equalsPressed())
        assertEquals("sin(0) =", e.displayExpression)
        assertEquals("0", e.raw)
    }

    @Test fun powerAndSquare() {
        val e = CalculatorEngine()
        e.digit('2'); e.power(); e.digit('1'); e.digit('0')
        assertEquals("1024", e.displayResult())
        assertTrue(e.equalsPressed())
        assertEquals("1024", e.raw)

        val s = CalculatorEngine()
        s.digit('5'); s.square()
        assertTrue(s.equalsPressed())
        assertEquals("25", s.raw)
    }

    @Test fun negativeExponentAndUnaryPrecedence() {
        val a = CalculatorEngine()
        a.digit('2'); a.power(); a.operator('-'); a.digit('2')
        assertTrue(a.equalsPressed())
        assertEquals("0.25", a.raw)

        val b = CalculatorEngine()
        b.operator('-'); b.digit('2'); b.power(); b.digit('2')
        assertTrue(b.equalsPressed())
        assertEquals("-4", b.raw)
    }

    @Test fun factorial() {
        val e = CalculatorEngine()
        e.digit('5'); e.factorial()
        assertTrue(e.equalsPressed())
        assertEquals("120", e.raw)

        val bad = CalculatorEngine()
        bad.digit('3'); bad.dot(); bad.digit('5'); bad.factorial()
        assertFalse(bad.equalsPressed())
    }

    @Test fun reciprocal() {
        val e = CalculatorEngine()
        e.digit('4'); e.reciprocal()
        assertTrue(e.equalsPressed())
        assertEquals("0.25", e.raw)

        val zero = CalculatorEngine()
        zero.digit('0'); zero.reciprocal()
        assertFalse(zero.equalsPressed())
    }

    @Test fun naturalLogAndImplicitMultiply() {
        val e = CalculatorEngine()
        e.function("ln"); e.constant("e")
        assertTrue(e.equalsPressed())
        assertEquals("ln(e) =", e.displayExpression)
        assertEquals("1", e.raw)

        val m = CalculatorEngine()
        m.digit('2'); m.constant("π")
        assertEquals("2×π", m.raw)
        assertEquals("6.28318530718", m.displayResult())
    }

    @Test fun constantsWithFunctions() {
        val e = CalculatorEngine()
        e.function("cos"); e.constant("π")
        assertTrue(e.equalsPressed())
        assertEquals("cos(π) =", e.displayExpression)
        assertEquals("-1", e.raw)

        val s = CalculatorEngine()
        s.digit('2'); s.function("√"); s.digit('1'); s.digit('6')
        assertEquals("2×√(16", s.raw)
        assertTrue(s.equalsPressed())
        assertEquals("8", s.raw)
    }

    @Test fun toggleSignOnTerminalTerm() {
        val e = CalculatorEngine()
        e.constant("π"); e.toggleSign()
        assertEquals("-π", e.raw)
        assertTrue(e.equalsPressed())
        assertEquals("-3.14159265359", e.raw)

        val c = CalculatorEngine()
        c.digit('2'); c.operator('+'); c.constant("π"); c.toggleSign()
        assertEquals("2+-π", c.raw)
        assertTrue(evalSignDisplay(c))
    }

    @Test fun backspaceRemovesFunctionName() {
        val e = CalculatorEngine()
        e.function("sin"); e.digit('3')
        e.backspace()
        assertEquals("sin(", e.raw)
        e.backspace()
        assertEquals("", e.raw)
    }

    private fun evalSignDisplay(e: CalculatorEngine): Boolean =
        e.displayResult() == "-1.1415926536"

    @Test fun domainErrors() {
        val a = CalculatorEngine()
        a.operator('-'); a.digit('1'); a.function("√")
        assertFalse(a.equalsPressed())

        val b = CalculatorEngine()
        b.function("√"); b.operator('-'); b.digit('1'); b.parenthesis()
        assertFalse(b.equalsPressed())

        val c = CalculatorEngine()
        c.function("ln"); c.digit('0')
        assertFalse(c.equalsPressed())
    }

    @Test fun scientificDisplayFormatting() {
        val e = CalculatorEngine()
        e.digit('1'); e.digit('0'); e.power(); e.digit('2'); e.digit('0')
        assertTrue(e.equalsPressed())
        assertEquals("100000000000000000000", e.raw)
        assertEquals("1E20", e.displayResult())
        // continue from a huge result
        e.operator('÷'); e.digit('1'); e.digit('0'); e.digit('0'); e.digit('0'); e.digit('0'); e.digit('0'); e.digit('0'); e.digit('0'); e.digit('0'); e.digit('0'); e.digit('0'); e.digit('0'); e.digit('0'); e.digit('0'); e.digit('0'); e.digit('0'); e.digit('0'); e.digit('0'); e.digit('0'); e.digit('0')
        assertEquals("10", e.displayResult())
    }
}
