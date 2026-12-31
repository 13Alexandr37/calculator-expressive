package com.sanya.pixelcalc

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal

/** All stored expressions are local. Starred calculations survive a history clear. */
class Notebook(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("calculations", Context.MODE_PRIVATE)
    data class Entry(
        val formula: String, val answer: String, val degrees: Boolean, val time: Long, var star: Boolean
    )
    private val entries = mutableListOf<Entry>()
    val history get() = entries.sortedByDescending { it.star }
    var memory: BigDecimal?
        get() = prefs.getString("memory", null)?.toBigDecimalOrNull()
        set(value) { prefs.edit().putString("memory", value?.stripTrailingZeros()?.toPlainString()).apply() }
    var last: BigDecimal?
        get() = prefs.getString("answer", null)?.toBigDecimalOrNull()
        private set(value) { prefs.edit().putString("answer", value?.toPlainString()).apply() }

    init {
        runCatching {
            val rows = JSONArray(prefs.getString("history","[]"))
            for (i in 0 until rows.length()) {
                val r = rows.getJSONObject(i)
                entries.add(Entry(r.getString("f"),r.getString("a"),r.getBoolean("d"),r.getLong("t"),r.getBoolean("s")))
            }
        }
    }

    fun add(formula: String, answer: String, degrees: Boolean, record: Boolean) {
        last = answer.toBigDecimal()
        if (!record) return
        val prev = entries.find { it.formula == formula && it.degrees == degrees }
        if (prev != null) entries.remove(prev)
        entries.add(0,Entry(formula,answer,degrees,System.currentTimeMillis(),prev?.star ?: false))
        if (entries.count { !it.star } > 100) entries.removeAt(entries.indexOfLast { !it.star })
        save()
    }

    fun remove(e: Entry) { entries.remove(e); save() }
    fun clearHistory() { entries.removeAll { !it.star }; save() }
    fun toggle(e: Entry) { e.star = !e.star; save() }

    private fun save() {
        val array = JSONArray()
        for (e in entries) array.put(JSONObject().put("f",e.formula).put("a",e.answer)
            .put("d",e.degrees).put("t",e.time).put("s",e.star))
        prefs.edit().putString("history",array.toString()).apply()
    }
}

fun localized(input: String): String {
    val result = input.replace('.', ',').replace('-', '−')
    val split = result.substringBefore(',').substringBefore('E')
    val digits = split.removePrefix("−")
    if (digits.length < 4 || digits.any { !it.isDigit() }) return result
    return split.removeSuffix(digits) + digits.reversed().chunked(3).joinToString(" ").reversed() +
        result.substring(split.length)
}
