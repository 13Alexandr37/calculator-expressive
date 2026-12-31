package com.sanya.pixelcalc

import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputFilter
import android.text.InputType
import android.text.method.DigitsKeyListener
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.core.view.isVisible
import androidx.core.widget.NestedScrollView
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.R.attr
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.math.BigDecimal
import java.math.MathContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class Panels(
    private val host: MainActivity, private val book: Notebook, private val engine: CalculatorEngine
) {
    private val main = ThemeManager.themeColor(host,attr.colorOnSurface)
    private val secondary = ThemeManager.themeColor(host,attr.colorOnSurfaceVariant)
    private val accent = ThemeManager.themeColor(host,attr.colorPrimary)
    private val surface = ThemeManager.themeColor(host,attr.colorSurface)
    private val tint = ThemeManager.blend(surface,accent,.09f)
    private val prefs = ThemeManager.prefs(host)
    private fun dp(value: Int) = host.dp(value)
    private fun column() = LinearLayout(host).apply { orientation = LinearLayout.VERTICAL }
    private fun row() = LinearLayout(host).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun fill() = LinearLayout.LayoutParams(0,-2,1f)
    private fun shape(color: Int, radius: Int) = GradientDrawable().apply {
        cornerRadius = dp(radius).toFloat(); setColor(color)
    }
    private fun label(value: String, size: Int = 15, color: Int = main, bold: Boolean = false) =
        TextView(host).apply {
            text = value; textSize = size.toFloat(); setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif-medium",Typeface.NORMAL)
        }
    private fun icon(res: Int, description: String, color: Int = secondary, onClick: () -> Unit) =
        ImageButton(host,null,android.R.attr.borderlessButtonStyle).apply {
            setImageResource(res); setColorFilter(color); contentDescription = description
            layoutParams = LinearLayout.LayoutParams(dp(46),dp(48))
            setOnClickListener { onClick() }
        }
    private fun button(title: String, solid: Boolean = false, onClick: () -> Unit) =
        MaterialButton(host,null,if (solid) attr.materialButtonStyle else attr.materialButtonOutlinedStyle).apply {
            text = title; isAllCaps = false; textSize = 15f; minWidth = 0; minimumWidth = 0
            setPadding(dp(9),0,dp(9),0)
            layoutParams = LinearLayout.LayoutParams(-1,dp(56))
            setOnClickListener { onClick() }
        }
    private fun LinearLayout.add(v: View, top: Int = 0, bottom: Int = 0) {
        addView(v,LinearLayout.LayoutParams(-1,-2).apply { topMargin = dp(top); bottomMargin = dp(bottom) })
    }

    private inner class Sheet(title: String) {
        val dialog = BottomSheetDialog(host)
        val root = column()
        val scroll = NestedScrollView(host)
        init {
            root.setPadding(dp(20),dp(9),dp(20),dp(30))
            root.addView(View(host).apply { background = shape(secondary,3); alpha = .38f },
                LinearLayout.LayoutParams(dp(36),dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL })
            root.add(row().apply {
                addView(label(title,24,main,true),fill())
                addView(icon(R.drawable.ic_close,"Закрыть") { dialog.dismiss() })
            },9,8)
            scroll.addView(root,FrameLayout.LayoutParams(-1,-2))
            dialog.setContentView(scroll)
            dialog.setOnShowListener {
                dialog.behavior.skipCollapsed = true
                dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
            }
        }
        fun show() = dialog.show()
    }

    fun detail() {
        val answer = engine.currentValue() ?: return host.toast("Нет результата")
        val sheet = Sheet("Результат")
        val string = answer.toPlainString()
        sheet.root.add(label(engine.displayExpression.replace('.',','),17,secondary),0,8)
        sheet.root.add(label(localized(string),27,accent,true).apply { setTextIsSelectable(true) },0,18)
        sheet.root.addView(button("Скопировать число",true) { host.copy(string); sheet.dialog.dismiss() })
        sheet.root.addView(button("Перевести в другие единицы") { sheet.dialog.dismiss(); tools() })
        sheet.show()
    }

    fun history() {
        val sheet = Sheet("История")
        val list = column()
        val date = SimpleDateFormat("d MMMM · HH:mm",Locale.forLanguageTag("ru"))
        val clear = button("Очистить историю") {
            MaterialAlertDialogBuilder(host).setTitle("Очистить историю?")
                .setMessage("Избранные расчёты останутся.")
                .setNegativeButton("Отмена",null)
                .setPositiveButton("Очистить") { _,_ -> book.clearHistory(); sheet.dialog.dismiss() }.show()
        }
        fun populate() {
            list.removeAllViews()
            val entries = book.history
            if (entries.isEmpty()) list.add(label("Здесь появятся расчёты после нажатия «=».",16,secondary),14,32)
            clear.isVisible = entries.any { !it.star }
            for (entry in entries) {
                val formula = engine.pretty(entry.formula).replace('.',',')
                val answer = localized(engine.displayValue(entry.answer.toBigDecimal()))
                val box = column().apply {
                    background = shape(tint,21); setPadding(dp(12),dp(2),dp(6),dp(7))
                }
                val time = date.format(Date(entry.time)) +
                    if (Regex("(sin|cos|tan)\\(").containsMatchIn(entry.formula)) {
                        if (entry.degrees) " · DEG" else " · RAD"
                    } else ""
                box.add(row().apply {
                    addView(label(time,13,secondary),fill())
                    addView(icon(R.drawable.ic_star, if (entry.star) "Из избранного" else "В избранное",
                        if (entry.star) accent else secondary) {
                        book.toggle(entry); populate()
                        sheet.scroll.post { sheet.scroll.smoothScrollTo(0,0) }
                    }.apply { if (entry.star) setImageResource(R.drawable.ic_star_filled) })
                    addView(icon(R.drawable.ic_delete,"Удалить расчёт") {
                        book.remove(entry); populate()
                    })
                })
                val editFormula = label(formula,17,main).apply {
                    contentDescription = "Открыть выражение $formula"
                    minHeight = dp(40); gravity = Gravity.CENTER_VERTICAL
                    setOnClickListener { host.recall(entry); sheet.dialog.dismiss() }
                }
                box.add(editFormula)
                box.add(row().apply {
                    addView(label(answer,25,accent,true).apply {
                        contentDescription = "Вставить ответ $answer"
                        setOnClickListener { host.insert(entry.answer.toBigDecimal()); sheet.dialog.dismiss() }
                    },fill())
                    addView(icon(R.drawable.ic_copy,"Скопировать ответ") { host.copy(entry.answer) })
                })
                list.add(box,0,10)
            }
        }
        if (!prefs.getBoolean("history_on",true)) sheet.root.add(label("Запись истории отключена",14,accent),0,8)
        if (book.history.isNotEmpty()) sheet.root.add(label("Нажмите на выражение, чтобы открыть его, или на ответ, чтобы вставить число.",14,secondary),0,14)
        sheet.root.add(list)
        sheet.root.addView(clear)
        populate()
        sheet.show()
    }

    fun memory() {
        val sheet = Sheet("Память")
        val current = engine.currentValue()
        val amount = label("",29,accent,true)
        val row = row()
        val recall = button("Вставить из памяти",true) {
            book.memory?.let { host.insert(it) }; sheet.dialog.dismiss()
        }
        fun refresh() {
            val m = book.memory
            amount.text = if (m == null) "Пусто" else localized(engine.displayValue(m))
            recall.isEnabled = m != null
            host.update()
        }
        sheet.root.add(amount,0,7)
        sheet.root.add(label("На экране   " + (current?.let { localized(engine.displayValue(it)) } ?: "—"),15,secondary),0,10)
        for ((i, title) in listOf("M+","M−","MC").withIndex()) {
            row.addView(button(title) {
                val old = book.memory ?: BigDecimal.ZERO
                val m = when (i) {
                    0 -> old.add(current ?: BigDecimal.ZERO,MathContext.DECIMAL128)
                    1 -> old.subtract(current ?: BigDecimal.ZERO,MathContext.DECIMAL128)
                    else -> null
                }
                if (m != null && m.precision()-m.scale() > 309) host.toast("Вне диапазона")
                else { book.memory = m; refresh() }
            }.apply {
                isEnabled = current != null || i == 2
                contentDescription = listOf("Прибавить к памяти","Вычесть из памяти","Очистить память")[i]
            },LinearLayout.LayoutParams(0,dp(56),1f).apply { if (i > 0) marginStart = dp(7) })
        }
        sheet.root.add(row,0,6)
        sheet.root.addView(recall)
        val last = book.last
        if (last != null) sheet.root.addView(button("Ans   ·   ${localized(engine.displayValue(last))}") {
            host.insert(last); sheet.dialog.dismiss()
        })
        refresh()
        sheet.show()
    }

    private fun numberField(value: String, name: String, integer: Boolean = false) = EditText(host).apply {
        isSingleLine = true
        inputType = if (integer) InputType.TYPE_CLASS_NUMBER else InputType.TYPE_CLASS_NUMBER or
            InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
        keyListener = DigitsKeyListener.getInstance(if (integer) "0123456789" else "0123456789-.,")
        setRawInputType(if (integer) InputType.TYPE_CLASS_NUMBER else InputType.TYPE_CLASS_NUMBER or
            InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED)
        filters = arrayOf(InputFilter.LengthFilter(350))
        textSize = 23f; setTextColor(main); background = shape(tint,15)
        setPadding(dp(15),dp(12),dp(15),dp(12))
        setText(value.replace('.',',')); setSelectAllOnFocus(true)
        contentDescription = name; hint = name
    }

    private fun EditText.number() = text.toString().replace(',','.').toBigDecimalOrNull()
    private fun spinner(name: String, values: List<String>, index: Int, changed: (Int) -> Unit): Spinner {
        return Spinner(host,Spinner.MODE_DROPDOWN).apply {
            adapter = ArrayAdapter(host,android.R.layout.simple_spinner_item,values).also {
                it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            contentDescription = name
            minimumHeight = dp(48)
            setSelection(index)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(p: AdapterView<*>?, v: View?, i: Int, id: Long) = changed(i)
                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
        }
    }

    fun tools() {
        val sheet = Sheet("Инструменты")
        val root = sheet.root
        val tabs = MaterialButtonToggleGroup(host).apply { isSingleSelection = true; isSelectionRequired = true }
        val choices = listOf("Единицы","Скидка","Чаевые").map { title ->
            val btn = button(title) {}
            btn.id = View.generateViewId()
            btn.setOnClickListener(null)
            tabs.addView(btn,LinearLayout.LayoutParams(0,dp(51),1f))
            btn.id
        }
        tabs.check(choices.first())
        root.add(tabs,0,14)
        val value = engine.currentValue() ?: BigDecimal.ONE
        val number = numberField(value.toPlainString(),"Число")
        root.add(number,0,6)
        val converter = column()
        root.add(converter)
        val extras = column()
        root.add(extras)
        val result = label("",29,accent,true).apply {
            maxLines = 2
            setAutoSizeTextTypeUniformWithConfiguration(13,29,1,android.util.TypedValue.COMPLEX_UNIT_SP)
        }
        val sub = label("",14,secondary)
        var output: BigDecimal? = null
        val accept = button("В калькулятор",true) {
            output?.let { host.insert(it,true); sheet.dialog.dismiss() }
        }
        var mode = 0
        var category = prefs.getInt("category",0).coerceIn(Conversions.categories.indices)
        var a = 0
        var b = 1
        val percent = numberField("10","Процент")
        val people = numberField("2","Число людей",true)
        val partyLabel = label("Человек",14,secondary)
        extras.add(label("Процент",14,secondary),8,5)
        extras.add(percent)
        extras.add(partyLabel,10,5)
        extras.add(people)
        fun update() {
            converter.isVisible = mode == 0
            extras.isVisible = mode != 0
            partyLabel.isVisible = mode == 2
            people.isVisible = mode == 2
            val n = number.number()
            var info = ""
            var problem = "Проверьте число"
            output = when {
                n == null -> null
                mode == 0 -> {
                    problem = "Ниже абсолютного нуля"
                    info = Conversions.categories[category].units[b].first
                    Conversions.convert(n,category,a,b)
                }
                else -> {
                    problem = if (mode == 1) "Проверьте цену и скидку (0–100 %)" else "Проверьте сумму, процент и число людей"
                    val p = percent.number()
                    val count = if (mode == 1) 1 else people.text.toString().toIntOrNull() ?: 0
                    val bill = p?.let { Conversions.bill(n,it,count,mode == 1) }
                    if (bill != null) {
                        val delta = localized(bill.delta.toPlainString())
                        info = if (mode == 1) "Экономия   $delta"
                            else "На человека   ·   Итого ${localized(bill.total.toPlainString())}   ·   Чаевые $delta"
                    }
                    bill?.share
                }
            }
            output?.let { if (it.precision()-it.scale() !in -307..309 || it.toPlainString().length > 350) {
                output = null; problem = "Вне диапазона"
            } }
            result.text = output?.let {
                val string = if (mode == 0) it.toPlainString() else it.setScale(2).toPlainString()
                localized(if (string.length > 23) engine.displayValue(it) else string)
            } ?: "—"
            sub.text = if (output == null) problem else info
            accept.isEnabled = output != null
            accept.text = if (mode == 2) "Вставить долю одного человека" else "В калькулятор"
        }
        val units = column()
        fun select(index: Int) {
            category = index
            prefs.edit().putInt("category",index).apply()
            val names = Conversions.categories[index].units.map { it.first }
            a = prefs.getInt("from$index",0).coerceIn(names.indices)
            b = prefs.getInt("to$index",1).coerceIn(names.indices)
            units.removeAllViews()
            val from = spinner("Из",names,a) { a = it; prefs.edit().putInt("from$index",it).apply(); update() }
            val to = spinner("В",names,b) { b = it; prefs.edit().putInt("to$index",it).apply(); update() }
            units.add(row().apply {
                addView(column().apply { add(from); add(to) },fill())
                addView(icon(R.drawable.ic_convert,"Поменять единицы местами",accent) {
                    val tmp = a; a = b; b = tmp
                    from.setSelection(a); to.setSelection(b); update()
                }.apply { rotation = 90f })
            })
            update()
        }
        converter.add(spinner("Величина",Conversions.categories.map { it.name },category) {
            if (it != category) select(it)
        })
        converter.add(units)
        val outputCard = column().apply {
            background = shape(tint,19); setPadding(dp(14),dp(9),dp(6),dp(13))
            add(row().apply {
                addView(result,fill())
                addView(icon(R.drawable.ic_copy,"Копировать значение") { output?.let { host.copy(it.toPlainString()) } })
            })
            add(sub)
        }
        root.add(outputCard,12,10)
        root.addView(accept)
        tabs.addOnButtonCheckedListener { _, id, on ->
            if (on) { mode = choices.indexOf(id); update() }
        }
        listOf(number,percent,people).forEach { field -> field.doAfterTextChanged { update() } }
        select(category)
        sheet.show()
    }
}
