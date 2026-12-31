package com.sanya.pixelcalc

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/** Edits keypad tokens separately from the expression parser. */
class CalculatorEngine {
    var degrees = false
    var error: String? = null
        private set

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
        error = null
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
            if (raw.startsWith("-") && op == '^') raw = "($raw)"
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
        if (justEvaluated && raw.startsWith("-")) raw = "($raw)"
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
    fun cube() = postfix("³")

    fun factorial() = postfix("!")

    fun reciprocal() = postfix("⁻¹")

    private fun postfix(token: String) {
        if (raw.isEmpty()) return
        if (justEvaluated && raw.startsWith("-")) raw = "($raw)"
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

    fun function(name: String) {
        if (name !in Expression.names) return
        if (justEvaluated) {
            raw = "$name($raw)"
            justEvaluated = false
            syncExpression()
            return
        }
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
            if (endsWithUnaryMinus()) raw = raw.dropLast(1)
            else if (raw.last() in "+-×÷^(") raw += "-"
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

    fun equalsPressed(): Boolean {
        if (justEvaluated) return true
        val expr = prepareExpression(raw)
        val value = evaluate(expr) ?: return false
        displayExpression = pretty(expr) + " ="
        raw = value.toPlainString()
        justEvaluated = true
        return true
    }

    fun displayResult(): String {
        if (raw.isEmpty()) return "0"
        val value = currentValue() ?: return if (raw.last() in "+-×÷^(") "…" else "—"
        return displayValue(value)
    }

    fun currentValue(): BigDecimal? = if (justEvaluated) raw.toBigDecimalOrNull()
        else evaluate(prepareExpression(raw))

    fun displayValue(value: BigDecimal): String {
        val n = value.stripTrailingZeros()
        val p = n.precision() - n.scale()
        if (n.signum() != 0 && (p >= 14 || p < -8)) {
            val r = n.round(MathContext(12, RoundingMode.HALF_UP)).stripTrailingZeros()
            val exp = r.precision() - r.scale() - 1
            return r.movePointLeft(exp).stripTrailingZeros().toPlainString() + "E" + exp
        }
        val s = n.toPlainString()
        if (s.length <= 13 || n.scale() <= 0) return s
        return n.setScale((12 - maxOf(p, 1) - if (n.signum() < 0) 1 else 0).coerceAtLeast(0),
            RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    }

    /** Insert a recalled value as one operand. Never re-evaluate text as code. */
    fun insertNumber(number: BigDecimal) {
        val s = number.stripTrailingZeros().toPlainString()
        if (justEvaluated) clear()
        constant(if (number.signum() < 0 && raw.isNotEmpty()) "($s)" else s)
    }

    /** Validate before replacing the current calculation. Accept common clipboard notation. */
    fun paste(text: String): Boolean {
        if (text.isBlank() || text.length > 1024) return false
        var s = text.trim().removeSuffix("=").replace(Regex("\\s+"), "")
            .replace(',', '.').replace('−', '-').replace('*', '×').replace('/', '÷')
            .replace("pi", "π", true)
        if (s.length > Expression.LIMIT) return false
        if (s.contains('E') || s.contains('e')) {
            val number = s.toBigDecimalOrNull()
            if (number != null) {
                if (number.scale() !in -308..340) return false
                s = number.stripTrailingZeros().toPlainString()
            }
        }
        s = s.replace(Regex("(?<=[0-9)π])(?=[πe(√∛a-z])"), "×")
        if (evaluate(s) == null) return false
        raw = s
        justEvaluated = false
        syncExpression()
        return true
    }

    private fun evaluate(expr: String): BigDecimal? {
        error = null
        return try {
            Expression(expr, degrees).parse()
        } catch (e: Expression.Invalid) {
            error = e.reason
            null
        } catch (_: ArithmeticException) {
            error = "Вне диапазона"
            null
        }
    }

    // ---------------------------------------------------------------- helpers

    private fun syncExpression() {
        displayExpression = pretty(raw)
    }

    private fun isValueEnd(s: String = raw): Boolean {
        if (s.isEmpty()) return false
        val last = s.last()
        return last.isDigit() || last == ')' || last == 'π' || last == 'e' ||
            last == '%' || last == '³' || last == '²' || last == '!' || s.endsWith("⁻¹")
    }

    private fun endsWithUnaryMinus(): Boolean {
        if (!raw.endsWith("-")) return false
        val before = raw.dropLast(1)
        return before.isEmpty() || before.last() in "+-×÷^("
    }

    private fun stripDanglingFunction(s: String): String {
        var t = s
        val names = Expression.names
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

    /** Start index of the trailing operand, including functions, parens and postfixes. */
    private fun terminalTermStart(s: String): Int {
        var i = s.length
        while (i > 0) {
            if (i >= 2 && s.regionMatches(i - 2, "⁻¹", 0, 2)) {
                i -= 2
                continue
            }
            val c = s[i - 1]
            if (c == '³' || c == '²' || c == '!' || c == '%') {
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
            for (name in Expression.names) {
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

    private fun trimTrailingOperators(s: String): String = s.trimEnd { it in "+-×÷^" }

    private fun prepareExpression(s: String): String {
        var t = trimTrailingOperators(s)
        val opens = t.count { it == '(' }
        val closes = t.count { it == ')' }
        if (opens > closes) t += ")".repeat(opens - closes)
        return t
    }

    fun pretty(s: String): String = buildString {
        for ((i, c) in s.withIndex()) {
            when {
                c == '-' && (i == 0 || s[i - 1] in "+-×÷^(") -> append('−')
                c in "+-×÷^" -> append(' ').append(if (c == '-') '−' else c).append(' ')
                else -> append(c)
            }
        }
    }.trim()

}
