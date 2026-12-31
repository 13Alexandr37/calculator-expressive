package com.sanya.pixelcalc

import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal

class ExpressiveTest {
    private fun answer(s: String, deg: Boolean = false): String {
        val e = CalculatorEngine()
        e.degrees = deg
        assertTrue("Cannot parse $s",e.paste(s))
        assertTrue(e.equalsPressed())
        return e.raw
    }

    @Test fun exactDecimalMath() {
        assertEquals("0.3",answer("0,1 + 0.2"))
        assertEquals("0",answer("0.3-0.1-0.2"))
        assertEquals("111111110111111111010",answer("12345678901234567890*9"))
        assertEquals("9007199254740993",answer("9007199254740992+1"))
    }
    @Test fun contextPercent() {
        assertEquals("220",answer("200+10%"))
        assertEquals("170",answer("200−15%"))
        assertEquals("198",answer("200+10%-10%"))
        assertEquals("20",answer("200×10%"))
        assertEquals("2000",answer("200÷10%"))
        assertEquals("0.15",answer("15%"))
        assertEquals("60",answer("(25+25)+20%"))
    }
    @Test fun postfixSubtraction() {
        assertEquals("7",answer("3²-2"))
        assertEquals("21",answer("4!-3"))
        assertEquals("-0.75",answer("4⁻¹−1"))
    }
    @Test fun negativeAndPower() {
        assertEquals("512",answer("2^3^2"))
        assertEquals("-4",answer("-2^2"))
        assertEquals("0.25",answer("2^-2"))
        assertEquals("-0.125",answer("(-2)^-3"))
        val e = CalculatorEngine()
        e.paste("1-4"); e.equalsPressed(); e.square()
        assertEquals("9",e.displayResult())
    }
    @Test fun degreeMode() {
        assertEquals("0.5",answer("sin(30)",true))
        assertEquals("0",answer("cos(90)",true))
        assertEquals("-1",answer("sin(-90)",true))
        assertEquals("1",answer("tan(45)",true))
        assertEquals("0",answer("sin(π)"))
        assertEquals("1",answer("sin(pi/2)"))
        assertFalse(CalculatorEngine().apply { degrees = true }.paste("tan(90)"))
    }
    @Test fun inverseTrig() {
        assertEquals("30",answer("asin(0.5)",true))
        assertEquals("180",answer("acos(-1)",true))
        assertEquals("45",answer("atan(1)",true))
        assertFalse(CalculatorEngine().paste("asin(3)"))
    }
    @Test fun secondaryFunctions() {
        assertEquals("-3",answer("∛(-27)"))
        assertEquals("2",answer("abs(1-3)"))
        assertEquals("27",answer("3³"))
        assertEquals("1",answer("exp(0)"))
        assertEquals("1",answer("cosh(0)+sinh(0)+tanh(0)"))
        assertEquals("2",answer("ln(exp(2))"))
    }
    @Test fun clipboardSyntax() {
        assertEquals("25",answer("2(10+2,5)"))
        assertEquals("1250",answer("1 000 + 250 ="))
        assertEquals("0.000002",answer("2E-6"))
        assertEquals("6.28318530718",answer("2pi"))
        assertEquals("8",answer("2√(16)"))
    }
    @Test fun badPasteLeavesInputIntact() {
        val e = CalculatorEngine()
        e.paste("12+5")
        val s = e.snapshot()
        for (invalid in listOf("bogus()",".","()","1/0","1..2","1.2.3","1/(","1E2147483647","(".repeat(400)+"0"+")".repeat(400),"1".repeat(9999))) {
            assertFalse(invalid,e.paste(invalid))
            assertEquals(s,e.snapshot())
        }
    }
    @Test fun excessiveRecursionAndOverflow() {
        val e = CalculatorEngine()
        assertFalse(e.paste("(".repeat(80) + "0" + ")".repeat(80)))
        assertFalse(e.paste("2^".repeat(80) + "1"))
        assertFalse(e.paste("10^9999"))
        assertFalse(e.paste("171!"))
    }
    @Test fun scienceBackspace() {
        for (name in Expression.names) {
            val e = CalculatorEngine()
            e.function(name); e.backspace()
            assertEquals("",e.raw)
            e.function(name); e.digit('1'); e.parenthesis(); e.toggleSign()
            assertEquals("-$name(1)",e.raw)
        }
    }
    @Test fun memoryRecallOperand() {
        val e = CalculatorEngine()
        e.paste("2"); e.operator('×'); e.insertNumber(BigDecimal("-4"))
        assertEquals("-8",e.displayResult())
        e.equalsPressed(); e.insertNumber(BigDecimal("5.5"))
        assertEquals("5.5",e.raw)
    }
    @Test fun friendlyError() {
        val e = CalculatorEngine()
        e.digit('2'); e.operator('÷'); e.digit('0')
        assertFalse(e.equalsPressed())
        assertEquals("Деление на ноль",e.error)
        e.backspace(); e.digit('2')
        assertTrue(e.equalsPressed())
        assertEquals("1",e.raw)
    }
    @Test fun temperature() {
        fun convert(n: String,a: Int,b: Int) = Conversions.convert(n.toBigDecimal(),2,a,b)?.toPlainString()
        assertEquals("32",convert("0",0,1))
        assertEquals("0",convert("-273.15",0,2))
        assertEquals("100",convert("212",1,0))
        assertEquals("273.15",convert("32",1,2))
        assertEquals("-459.67",convert("0",2,1))
        assertNull(convert("-1",2,0))
    }
    @Test fun convertAllPairs() {
        for ((i,group) in Conversions.categories.withIndex()) {
            for (a in group.units.indices) for (b in group.units.indices) {
                val forward = Conversions.convert(100.toBigDecimal(),i,a,b)!!
                val back = Conversions.convert(forward,i,b,a)!!
                assertEquals(group.name,100.0,back.toDouble(),1e-10)
            }
        }
        assertEquals("100",Conversions.convert(BigDecimal.ONE,0,0,1)!!.toPlainString())
        assertEquals("1.8",Conversions.convert("0.5".toBigDecimal(),5,1,0)!!.toPlainString())
    }
    @Test fun discountsAndTips() {
        val ticket = Conversions.bill("2500".toBigDecimal(),"12".toBigDecimal(),4,false)!!
        assertEquals("700.00",ticket.share.toPlainString())
        val sale = Conversions.bill("899.99".toBigDecimal(),15.toBigDecimal(),1,true)!!
        assertEquals("764.99",sale.total.toPlainString())
        assertNull(Conversions.bill(BigDecimal.ONE,101.toBigDecimal(),1,true))
        assertNull(Conversions.bill(BigDecimal.ONE,BigDecimal.ZERO,0,false))
    }
}
