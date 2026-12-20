package com.sanya.pixelcalc

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Expression-based calculator engine.
 *
 * Supported: digits, decimal point, + − × ÷, unary minus, parentheses, postfix %,
 * π, e, √, x², xʸ, n!, 1/x, sin, cos, tan, ln, log.
 * Trigonometry uses radians.
 */
class CalculatorEngine {

    /** Raw editable expression. Operators: + - × ÷ ^ and postfix % ² ! ⁻¹. */
    var raw: String = ""
        private set

    /** Pretty expression shown above the result. */
    var displayExpression: String = ""
        private set

    var justEvaluated: Boolean = false
        private set

    data class Snapshot(
        val raw: String,
        val displayExpression: String,
        val justEvaluated: Boolean
    )

    fun snapshot(): Snapshot = Snapshot(raw, displayExpression, justEvaluated)

    fun restore(snapshot: Snapshot) {
        raw = snapshot.raw
        displayExpression = snapshot.displayExpression
        justEvaluated = snapshot.justEvaluated
    }

    fun clear() {
        raw = ""
        displayExpression = ""
        justEvaluated = false
    }

    // ------------------------------------------------------------------ input

    fun digit(d: Char) {
        if (justEvaluated) clear()
        val last = raw.lastOrNull()
        if (last != null && isValueEnd() && !last.isDigit()) {
            raw += "×"
        }
        val start = numberStart(raw)
        val current = raw.substring(start)
        if (current == "0") {
            raw = raw.dropLast(1) + d
        } else {
            raw += d
        }
        syncExpression()
    }

    fun dot() {
        if (justEvaluated) clear()
        val last = raw.lastOrNull()
        when {
            last == null || last in "+-×÷^(" -> raw += "0."
            isValueEnd() && !last.isDigit() -> raw += "×0."
            else -> {
                val start = numberStart(raw)
                if (!raw.substring(start).contains('.')) raw += "."
            }
        }
        syncExpression()
    }

    fun operator(op: Char) {
        if (raw.isEmpty()) {
            if (op == '-') {
                raw = "-"
                syncExpression()
            }
            return
        }
        if (justEvaluated) {
            displayExpression = ""
            justEvaluated = false
        }
        val last = raw.last()
        when {
            last in "+-×÷^" -> {
                if (endsWithUnaryMinus()) {
                    val before = raw.dropLast(1)
                    when {
                        op == '-' -> Unit
                        before.isEmpty() || before.endsWith("(") -> Unit
                        else -> raw = raw.dropLast(2) + op
                    }
                } else if (op == '-' && last in "×÷^") {
                    raw += "-"
                } else {
                    raw = raw.dropLast(1) + op
                }
            }
            last == '(' -> if (op == '-' && !raw.endsWith("(-")) raw += "-"
            last == '.' -> raw += "0$op"
            else -> raw += op
        }
        syncExpression()
    }

    fun power() {
        if (raw.isEmpty()) return
        if (justEvaluated) {
            displayExpression = ""
            justEvaluated = false
        }
        when {
            raw.endsWith(".") -> raw += "0^"
            isValueEnd() -> raw += "^"
            else -> return
        }
        syncExpression()
    }

    fun percent() = postfix("%")

    fun square() = postfix("²")

    fun factorial() = postfix("!")

    fun reciprocal() = postfix("⁻¹")

    private fun postfix(token: String) {
        if (raw.isEmpty()) return
        if (justEvaluated) {
            displayExpression = ""
            justEvaluated = false
        }
        when {
            isValueEnd() -> raw += token
            raw.endsWith(".") -> raw += "0$token"
            else -> return
        }
        syncExpression()
    }

    fun constant(token: String) {
        if (justEvaluated) clear()
        when {
            raw.isEmpty() -> raw = token
            raw.endsWith(".") -> raw += "0×$token"
            isValueEnd() -> raw += "×$token"
            else -> raw += token
        }
        syncExpression()
    }

    /** [name] is one of sin, cos, tan, ln, log, √. */
    fun function(name: String) {
        if (justEvaluated) clear()
        when {
            raw.isEmpty() -> raw = "$name("
            raw.endsWith(".") -> raw += "0×$name("
            isValueEnd() -> raw += "×$name("
            else -> raw += "$name("
        }
        syncExpression()
    }

    fun parenthesis() {
        if (justEvaluated) clear()
        if (raw.endsWith(".")) raw += "0"
        val opens = raw.count { it == '(' }
        val closes = raw.count { it == ')' }
        raw += if (isValueEnd()) {
            if (opens > closes) ")" else "×("
        } else {
            "("
        }
        syncExpression()
    }

    fun toggleSign() {
        if (raw.isEmpty()) {
            raw = "-"
            syncExpression()
            return
        }
        if (justEvaluated) {
            justEvaluated = false
            raw = if (raw.startsWith("-")) raw.drop(1) else "-$raw"
            syncExpression()
            return
        }
        if (!isValueEnd()) {
            if (raw.lastOrNull() == '(') raw += "-"
            syncExpression()
            return
        }
        val start = terminalTermStart(raw)
        val before = raw.substring(0, start)
        val term = raw.substring(start)
        val unaryMinus = before.endsWith("-") &&
            (before.length == 1 || before[before.length - 2] in "+-×÷^(")
        raw = if (unaryMinus) before.dropLast(1) + term else before + "-" + term
        syncExpression()
    }

    fun backspace() {
        if (justEvaluated) {
            clear()
            return
        }
        if (raw.isEmpty()) return
        raw = if (raw.endsWith("⁻¹")) raw.dropLast(2) else raw.dropLast(1)
        raw = stripDanglingFunction(raw)
        syncExpression()
    }

    /** @return true when evaluation succeeded. */
    fun equalsPressed(): Boolean {
        if (raw.isEmpty()) return false
        val expr = prepareExpression(raw)
        if (expr.isEmpty()) return false
        val value = evaluate(expr) ?: return false
        displayExpression = pretty(expr) + " ="
        raw = plain(value)
        justEvaluated = true
        return true
    }

    /** Live preview shown big while typing. */
    fun displayResult(): String {
        if (raw.isEmpty()) return "0"
        if (justEvaluated) {
            val v = raw.toDoubleOrNull() ?: return raw
            return format(v)
        }
        val value = evaluate(prepareExpression(raw))
        if (value != null) return format(value)
        return currentNumber(raw) ?: "0"
    }

    // ---------------------------------------------------------------- evaluation

    private sealed class Tok {
        data class Num(val v: Double) : Tok()
        data class Op(val c: Char) : Tok()
        data class Func(val name: String) : Tok()
        object L : Tok()
        object R : Tok()
    }

    private fun tokenize(s: String): List<Tok>? {
        if (s.isEmpty()) return null
        val out = ArrayList<Tok>()
        var i = 0
        var prev: Tok? = null
        while (i < s.length) {
            val c = s[i]
            when {
                c.isWhitespace() -> i++
                c.isDigit() || c == '.' -> {
                    val start = i
                    var dots = 0
                    while (i < s.length && (s[i].isDigit() || s[i] == '.')) {
                        if (s[i] == '.') dots++
                        i++
                    }
                    if (dots > 1) return null
                    val text = s.substring(start, i)
                    if (text == ".") return null
                    val v = text.toDoubleOrNull() ?: return null
                    out += Tok.Num(v)
                    prev = out.last()
                    continue
                }
                c == 'π' -> { out += Tok.Num(Math.PI); prev = out.last() }
                c == 'e' -> { out += Tok.Num(Math.E); prev = out.last() }
                c.isLetter() -> {
                    val start = i
                    while (i < s.length && s[i].isLetter()) i++
                    val name = s.substring(start, i)
                    if (name != "sin" && name != "cos" && name != "tan" && name != "ln" && name != "log") {
                        return null
                    }
                    if (i >= s.length || s[i] != '(') return null
                    out += Tok.Func(name)
                    prev = out.last()
                    continue
                }
                c == '√' -> {
                    if (i + 1 >= s.length || s[i + 1] != '(') return null
                    out += Tok.Func("sqrt")
                    prev = out.last()
                }
                c == '(' -> { out += Tok.L; prev = out.last() }
                c == ')' -> { out += Tok.R; prev = out.last() }
                c == '²' -> { out += Tok.Op('2'); prev = out.last() }
                c == '!' -> { out += Tok.Op('!'); prev = out.last() }
                c == '%' -> { out += Tok.Op('%'); prev = out.last() }
                c == '⁻' -> {
                    if (i + 1 >= s.length || s[i + 1] != '¹') return null
                    out += Tok.Op('r')
                    prev = out.last()
                    i += 2
                    continue
                }
                c == '^' -> { out += Tok.Op('^'); prev = out.last() }
                c == '+' || c == '-' || c == '×' || c == '÷' -> {
                    val unary = c == '-' && (prev == null || prev is Tok.Op || prev is Tok.L)
                    out += Tok.Op(if (unary) 'u' else c)
                    prev = out.last()
                }
                else -> return null
            }
            i++
        }
        return out
    }

    private fun prec(c: Char): Int = when (c) {
        '^', 'u' -> 4
        '×', '÷' -> 2
        '+', '-' -> 1
        else -> 0
    }

    private fun isPostfix(c: Char): Boolean = c == '2' || c == '!' || c == '%' || c == 'r'

    private fun evaluate(s: String): Double? {
        val tokens = tokenize(s) ?: return null
        val output = ArrayList<Tok>()
        val stack = ArrayDeque<Tok>()
        for (t in tokens) {
            when (t) {
                is Tok.Num -> output += t
                is Tok.Func -> stack.addLast(t)
                is Tok.L -> stack.addLast(t)
                is Tok.R -> {
                    var found = false
                    while (stack.isNotEmpty()) {
                        val top = stack.removeLast()
                        if (top is Tok.L) {
                            found = true
                            break
                        }
                        if (top is Tok.Op || top is Tok.Func) output += top
                    }
                    if (!found) return null
                    if (stack.lastOrNull() is Tok.Func) output += stack.removeLast()
                }
                is Tok.Op -> {
                    if (isPostfix(t.c)) {
                        output += t
                    } else {
                        val rightAssoc = t.c == '^' || t.c == 'u'
                        while (stack.isNotEmpty()) {
                            val top = stack.last()
                            if (top !is Tok.Op) break
                            val topPrec = prec(top.c)
                            if (topPrec > prec(t.c) || (!rightAssoc && topPrec == prec(t.c))) {
                                output += stack.removeLast()
                            } else break
                        }
                        stack.addLast(t)
                    }
                }
                else -> return null
            }
        }
        while (stack.isNotEmpty()) {
            val top = stack.removeLast()
            if (top is Tok.L || top is Tok.Func) return null
            output += top
        }

        val values = ArrayDeque<Double>()
        for (t in output) {
            when (t) {
                is Tok.Num -> values.addLast(t.v)
                is Tok.Func -> {
                    if (values.isEmpty()) return null
                    val x = values.removeLast()
                    val r = when (t.name) {
                        "sin" -> sin(x)
                        "cos" -> cos(x)
                        "tan" -> if (abs(cos(x)) < 1e-12) return null else tan(x)
                        "sqrt" -> if (x < 0) return null else sqrt(x)
                        "ln" -> if (x <= 0) return null else ln(x)
                        "log" -> if (x <= 0) return null else log10(x)
                        else -> return null
                    }
                    if (!r.isFinite()) return null
                    values.addLast(r)
                }
                is Tok.Op -> {
                    when (t.c) {
                        'u' -> {
                            if (values.isEmpty()) return null
                            values.addLast(-values.removeLast())
                        }
                        '2' -> {
                            if (values.isEmpty()) return null
                            val v = values.removeLast()
                            val r = v * v
                            if (!r.isFinite()) return null
                            values.addLast(r)
                        }
                        '%' -> {
                            if (values.isEmpty()) return null
                            values.addLast(values.removeLast() / 100.0)
                        }
                        'r' -> {
                            if (values.isEmpty()) return null
                            val v = values.removeLast()
                            if (v == 0.0) return null
                            values.addLast(1.0 / v)
                        }
                        '!' -> {
                            if (values.isEmpty()) return null
                            val v = values.removeLast()
                            if (v < 0 || v > 170 || v != floor(v)) return null
                            var fac = 1.0
                            var k = 2
                            while (k <= v.toInt()) {
                                fac *= k
                                k++
                            }
                            if (!fac.isFinite()) return null
                            values.addLast(fac)
                        }
                        else -> {
                            if (values.size < 2) return null
                            val b = values.removeLast()
                            val a = values.removeLast()
                            val r = when (t.c) {
                                '+' -> a + b
                                '-' -> a - b
                                '×' -> a * b
                                '÷' -> if (b == 0.0) return null else a / b
                                '^' -> Math.pow(a, b)
                                else -> return null
                            }
                            if (!r.isFinite()) return null
                            values.addLast(r)
                        }
                    }
                }
                else -> return null
            }
        }
        if (values.size != 1) return null
        val v = values.removeLast()
        return if (v.isFinite()) v else null
    }

    // ---------------------------------------------------------------- helpers

    private fun syncExpression() {
        displayExpression = pretty(raw)
    }

    private fun isValueEnd(s: String = raw): Boolean {
        if (s.isEmpty()) return false
        val last = s.last()
        return last.isDigit() || last == ')' || last == 'π' || last == 'e' ||
            last == '%' || last == '²' || last == '!' || s.endsWith("⁻¹")
    }

    private fun endsWithUnaryMinus(): Boolean {
        if (!raw.endsWith("-")) return false
        val before = raw.dropLast(1)
        return before.isEmpty() || before.last() in "+-×÷^("
    }

    private fun stripDanglingFunction(s: String): String {
        var t = s
        val names = listOf("sin", "cos", "tan", "ln", "log", "√")
        var changed = true
        while (changed) {
            changed = false
            for (n in names) {
                if (t.endsWith(n)) {
                    t = t.dropLast(n.length)
                    changed = true
                    break
                }
            }
        }
        return t
    }

    private fun numberStart(s: String): Int {
        var i = s.length - 1
        while (i >= 0 && (s[i].isDigit() || s[i] == '.')) i--
        return i + 1
    }

    private fun currentNumber(s: String): String? {
        val start = numberStart(s)
        val n = s.substring(start)
        return n.ifEmpty { null }
    }

    /** Start index of the trailing operand, including functions, parens and postfixes. */
    private fun terminalTermStart(s: String): Int {
        var i = s.length
        while (i > 0) {
            if (i >= 2 && s.regionMatches(i - 2, "⁻¹", 0, 2)) {
                i -= 2
                continue
            }
            val c = s[i - 1]
            if (c == '²' || c == '!' || c == '%') {
                i--
                continue
            }
            break
        }
        if (i == 0) return 0
        val c = s[i - 1]
        if (c == ')') {
            var depth = 0
            var j = i - 1
            while (j >= 0) {
                if (s[j] == ')') depth++
                else if (s[j] == '(') {
                    depth--
                    if (depth == 0) {
                        j--
                        break
                    }
                }
                j--
            }
            if (j < 0) return 0
            for (name in listOf("sin", "cos", "tan", "ln", "log", "√")) {
                val start = j - name.length + 1
                if (start >= 0 && s.regionMatches(start, name, 0, name.length)) {
                    j -= name.length
                    break
                }
            }
            return j + 1
        }
        if (c == 'π' || c == 'e') return i - 1
        if (c.isDigit() || c == '.') {
            var j = i
            while (j > 0 && (s[j - 1].isDigit() || s[j - 1] == '.')) j--
            return j
        }
        return i
    }

    private fun trimTrailingOperators(s: String): String {
        var t = s
        while (t.isNotEmpty() && t.last() in "+-×÷^") t = t.dropLast(1)
        return t
    }

    private fun prepareExpression(s: String): String {
        var t = trimTrailingOperators(s)
        val opens = t.count { it == '(' }
        val closes = t.count { it == ')' }
        if (opens > closes) t += ")".repeat(opens - closes)
        return t
    }

    fun pretty(s: String): String = s
        .replace("+", " + ")
        .replace("-", " − ")
        .replace("×", " × ")
        .replace("÷", " ÷ ")
        .replace("^", " ^ ")
        .replace(Regex("\\s+"), " ")
        .trim()

    fun format(v: Double): String {
        if (v == 0.0) return "0"
        val a = abs(v)
        if (a >= 1e13 || a < 1e-9) return scientific(v)
        val p = plain(v)
        if (p.length <= 13) return p
        val intDigits = if (a >= 1.0) floor(log10(a)).toInt() + 1 else 1
        val sign = if (v < 0) 1 else 0
        val decimals = (13 - sign - intDigits - 1).coerceAtLeast(0)
        val rounded = BigDecimal(v).setScale(decimals, RoundingMode.HALF_UP).stripTrailingZeros()
        val out = rounded.toPlainString()
        return if (out == "-0") "0" else out
    }

    private fun plain(v: Double): String {
        if (v == 0.0) return "0"
        val bd = BigDecimal(v).round(MathContext(12, RoundingMode.HALF_UP)).stripTrailingZeros()
        return bd.toPlainString()
    }

    private fun scientific(v: Double): String {
        val s = String.format(Locale.US, "%.6e", v)
        val parts = s.split("e")
        val mantissa = parts[0].trimEnd('0').trimEnd('.')
        val exp = parts.getOrNull(1)?.trimStart('+')?.toIntOrNull() ?: 0
        return "${mantissa}E$exp"
    }
}
