package com.sanya.pixelcalc

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.*

/** Bounded, decimal expression grammar shared by keys, paste, history and live preview. */
internal class Expression(private val source: String, private val degrees: Boolean) {
    class Invalid(val reason: String) : IllegalArgumentException(reason)
    private var pos = 0
    private var depth = 0
    private var approximate = false
    private val mc = MathContext.DECIMAL128
    private val zero = BigDecimal.ZERO
    private val one = BigDecimal.ONE

    companion object {
        const val LIMIT = 512
        val names = listOf("asin", "acos", "atan", "sinh", "cosh", "tanh", "sin", "cos", "tan",
            "sqrt", "cbrt", "exp", "ln", "log", "abs", "√", "∛")
    }

    private fun fail(message: String = "Проверьте выражение"): Nothing = throw Invalid(message)
    private fun peek() = source.getOrNull(pos)
    private fun take(c: Char): Boolean {
        if (peek() != c) return false
        pos++
        return true
    }

    fun parse(): BigDecimal {
        if (source.length > LIMIT) fail("Слишком длинное выражение")
        val result = sum()
        if (pos != source.length) fail()
        return (if (approximate) result.round(MathContext(12, RoundingMode.HALF_UP)) else result)
            .stripTrailingZeros()
    }

    private fun safe(n: BigDecimal): BigDecimal {
        if (n.signum() != 0 && n.precision() - n.scale() !in -307..309) fail("Вне диапазона")
        return n
    }

    // Only a bare percentage on the right of + or − refers to the previous subtotal.
    private data class Term(val number: BigDecimal, val percent: Boolean = false)

    private fun sum(): BigDecimal {
        var value = product().number
        while (peek() == '+' || peek() == '-') {
            val add = source[pos++] == '+'
            val right = product()
            val n = if (right.percent) value.multiply(right.number, mc) else right.number
            value = safe(if (add) value.add(n, mc) else value.subtract(n, mc))
        }
        return value
    }

    private fun product(): Term {
        var left = signedPower()
        while (peek() == '×' || peek() == '÷') {
            val times = source[pos++] == '×'
            val right = signedPower().number
            left = Term(safe(if (times) left.number.multiply(right, mc) else divide(left.number, right)))
        }
        return left
    }

    private fun divide(a: BigDecimal, b: BigDecimal): BigDecimal {
        if (b.signum() == 0) fail("Деление на ноль")
        return a.divide(b, mc)
    }

    private fun signedPower(): Term {
        if (++depth > 48) fail("Слишком много вложений")
        val negative = take('-')
        var value = atom()
        var percent = false
        while (true) {
            when {
                take('%') -> { value = safe(value.movePointLeft(2)); percent = true; continue }
                take('²') -> value = safe(value.multiply(value, mc))
                take('³') -> value = safe(value.pow(3, mc))
                take('⁻') -> { if (!take('¹')) fail(); value = safe(divide(one, value)) }
                take('!') -> {
                    if (value < zero || value > BigDecimal(170) || value.stripTrailingZeros().scale() > 0)
                        fail("n! только для целых от 0 до 170")
                    var f = one
                    for (n in 2..value.toInt()) f = f.multiply(BigDecimal(n))
                    value = f
                }
                else -> break
            }
            percent = false
        }
        if (take('^')) {
            val y = signedPower().number
            if (value.signum() == 0 && y.signum() < 0) fail("Деление на ноль")
            value = if (y.abs() <= BigDecimal(10000) && y.stripTrailingZeros().scale() <= 0) {
                safe(value.pow(y.toInt(), mc))
            } else {
                val powered = value.toDouble().pow(y.toDouble())
                if (powered == 0.0 && value.signum() != 0) fail("Вне диапазона")
                decimal(powered)
            }
            percent = false
        }
        depth--
        return Term(if (negative) value.negate() else value, percent)
    }

    private fun atom(): BigDecimal {
        if (take('π')) return decimal(Math.PI)
        if (!source.startsWith("exp(", pos) && take('e')) return decimal(Math.E)
        if (take('(')) return group()
        val name = names.firstOrNull { source.startsWith(it, pos) }
        if (name != null) {
            pos += name.length
            if (!take('(')) fail()
            return function(name, group())
        }
        val start = pos
        while (peek()?.isDigit() == true) pos++
        if (take('.')) while (peek()?.isDigit() == true) pos++
        if (pos == start) fail("Не хватает числа")
        return safe(source.substring(start, pos).toBigDecimalOrNull() ?: fail())
    }

    private fun group(): BigDecimal {
        val x = sum()
        if (!take(')')) fail("Проверьте скобки")
        return x
    }

    private fun decimal(d: Double): BigDecimal {
        if (d.isNaN()) fail("Нет действительного значения")
        if (!d.isFinite()) fail("Вне диапазона")
        approximate = true
        return safe(BigDecimal.valueOf(d))
    }

    private fun function(name: String, n: BigDecimal): BigDecimal {
        if (name == "abs") return n.abs()
        val v = n.toDouble()
        val a = if (degrees) Math.toRadians(n.remainder(BigDecimal(360)).toDouble()) else v
        fun angle(x: Double) = if (degrees) Math.toDegrees(x) else x
        fun trig(x: Double) = if (abs(x) < 1e-14 && abs(a) > 1e-10) 0.0 else x
        return decimal(when (name) {
            "sin" -> trig(sin(a))
            "cos" -> trig(cos(a))
            "tan" -> if (abs(cos(a)) < 1e-14) fail("Тангенс не определён") else trig(tan(a))
            "asin" -> angle(asin(v))
            "acos" -> angle(acos(v))
            "atan" -> angle(atan(v))
            "sinh" -> sinh(v)
            "cosh" -> cosh(v)
            "tanh" -> tanh(v)
            "exp" -> exp(v).also { if (it == 0.0) fail("Вне диапазона") }
            "√", "sqrt" -> if (v < 0) fail("Корень из отрицательного числа") else sqrt(v)
            "∛", "cbrt" -> Math.cbrt(v)
            "ln", "log" -> if (v <= 0) fail("Логарифм определён при x > 0")
                else if (name == "ln") ln(v) else log10(v)
            else -> fail()
        })
    }
}
