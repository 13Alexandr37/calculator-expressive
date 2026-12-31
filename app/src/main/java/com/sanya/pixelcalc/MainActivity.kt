package com.sanya.pixelcalc

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.*
import com.sanya.pixelcalc.KeyKind.*
import com.sanya.pixelcalc.databinding.ActivityMainBinding
import java.math.BigDecimal
import kotlin.math.min
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {
    private lateinit var b: ActivityMainBinding
    private lateinit var paper: BackdropPainter
    private lateinit var undoKey: GlassKey
    private lateinit var redoKey: GlassKey
    private lateinit var memoryKey: GlassKey
    private lateinit var deleteKey: GlassKey
    private lateinit var notebook: Notebook
    private val engine = CalculatorEngine()
    private val prefs by lazy { ThemeManager.prefs(this) }
    private var scientific = false
    private var second = false
    private var error: String? = null
    private data class Step(val snapshot: CalculatorEngine.Snapshot, val degrees: Boolean)
    private val past = ArrayDeque<Step>()
    private val future = ArrayDeque<Step>()
    private val panels by lazy { Panels(this, notebook, engine) }

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) { }
            prefs.edit().putString(ThemeManager.KEY_WALLPAPER, BackdropPainter.PHOTO)
                .putString(ThemeManager.KEY_WALLPAPER_URI, uri.toString()).apply()
            recreate()
        }
    }
    fun openWallpaperPicker() = picker.launch(arrayOf("image/*"))

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager.apply(this)
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window,false)
        val light = !ThemeManager.isNight(this) && ThemeManager.wallpaper(this) !in
            listOf(BackdropPainter.COAST, BackdropPainter.PHOTO)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightNavigationBars = light
            isAppearanceLightStatusBars = light
        }
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)
        notebook = Notebook(this)
        paper = BackdropPainter(b.wallpaper)
        b.wallpaper.addOnLayoutChangeListener { _, l,t,r,bot,ol,ot,or,ob ->
            if (r-l != or-ol || bot-t != ob-ot) {
                paper.render()
                refreshKeys()
            }
        }
        scientific = ThemeManager.sciVisible(this)
        engine.degrees = prefs.getBoolean("degrees", false)
        if (savedInstanceState != null) {
            engine.restore(CalculatorEngine.Snapshot(savedInstanceState.getString("raw",""),
                savedInstanceState.getString("formula",""),savedInstanceState.getBoolean("done")))
            error = savedInstanceState.getString("problem")
            second = savedInstanceState.getBoolean("second")
            for ((name, stack) in listOf("past" to past, "future" to future)) {
                savedInstanceState.getStringArrayList(name)?.chunked(4)?.forEach {
                    if (it.size == 4) stack.addLast(Step(CalculatorEngine.Snapshot(it[0],it[1],it[2].toBoolean()),it[3].toBoolean()))
                }
            }
        }
        ViewCompat.setOnApplyWindowInsetsListener(b.content) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val compact = resources.configuration.screenHeightDp < 700
            v.updatePadding(top = bars.top + dp(if (compact) 2 else 10),bottom = bars.bottom + dp(if (compact) 5 else 14),
                left = bars.left + dp(14), right = bars.right + dp(14))
            insets
        }
        arrangeWindow()
        b.expression.typeface = ThemeManager.typeface(this)
        if (paper.scenic) {
            b.expression.setShadowLayer(dp(4).toFloat(),0f,dp(1).toFloat(),0x80000000.toInt())
            b.result.setShadowLayer(dp(8).toFloat(),0f,dp(1).toFloat(),0x78000000)
        }
        b.expression.setTextColor(if (paper.scenic || ThemeManager.isNight(this)) 0xFFDCE7FF.toInt() else 0xFF344A6E.toInt())
        b.result.typeface = ThemeManager.typeface(this, light = true)
        b.result.setOnClickListener { copyResult() }
        b.result.setOnLongClickListener { panels.detail(); true }
        b.expression.setOnLongClickListener {
            if (engine.displayExpression.isNotEmpty()) copy(engine.displayExpression.removeSuffix(" ="))
            true
        }
        buildHeader()
        buildActions()
        buildScience()
        buildKeypad()
        update()
    }

    private val wide: Boolean get() = with(resources.configuration) {
        screenWidthDp > screenHeightDp && screenWidthDp >= 480
    }

    private fun arrangeWindow() {
        b.content.layoutParams = (b.content.layoutParams as FrameLayout.LayoutParams).apply {
            width = min(resources.displayMetrics.widthPixels,dp(if (wide) 1100 else 540))
            height = min(resources.displayMetrics.heightPixels,dp(if (wide) 740 else 1050))
        }
        if (wide) {
            val left = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                clipChildren = false
                setPadding(0,0,dp(8),0)
            }
            b.content.removeAllViews()
            b.content.orientation = LinearLayout.HORIZONTAL
            b.content.addView(left,LinearLayout.LayoutParams(0,-1,1f))
            b.content.addView(b.keypad,LinearLayout.LayoutParams(0,-1,.91f))
            left.addView(b.topActions,LinearLayout.LayoutParams(-1,dp(49)))
            left.addView(b.displayPanel,LinearLayout.LayoutParams(-1,0,1f))
            left.addView(b.toolBar,LinearLayout.LayoutParams(-1,dp(43)).apply { bottomMargin = dp(4) })
            left.addView(b.sciPanel,LinearLayout.LayoutParams(-1,0,1.02f))
        } else if (resources.configuration.screenHeightDp < 690) {
            b.displayPanel.updateLayoutParams<LinearLayout.LayoutParams> { weight = .84f }
            b.sciPanel.updateLayoutParams<LinearLayout.LayoutParams> { weight = .74f }
        }
        if (resources.configuration.screenHeightDp < 600) b.expression.textSize = 17f
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("raw",engine.raw)
        outState.putString("formula",engine.displayExpression)
        outState.putBoolean("done",engine.justEvaluated)
        outState.putString("problem",error)
        outState.putBoolean("second",second)
        for ((name, stack) in listOf("past" to past, "future" to future)) {
            val encoded = ArrayList<String>()
            for ((s, degrees) in stack.takeLast(35)) {
                encoded.addAll(listOf(s.raw,s.displayExpression,s.justEvaluated.toString(),degrees.toString()))
            }
            outState.putStringArrayList(name,encoded)
        }
        super.onSaveInstanceState(outState)
    }

    fun refreshKeys(refilter: Boolean = false) {
        if (refilter) paper.refilter()
        b.content.descendants.filterIsInstance<GlassKey>().forEach(GlassKey::refresh)
    }

    fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()
    private fun key(label: String, kind: KeyKind, sp: Int, description: String = label,
                    icon: Int = 0, onClick: () -> Unit): GlassKey {
        return GlassKey(this,paper,kind,label,description,sp.toFloat(),icon).apply {
            isHapticFeedbackEnabled = ThemeManager.haptics(this@MainActivity)
            setOnClickListener {
                if (ThemeManager.haptics(this@MainActivity)) performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                onClick()
            }
        }
    }
    private fun LinearLayout.space() { addView(Space(this@MainActivity),LinearLayout.LayoutParams(0,1,1f)) }

    private fun buildHeader(): Unit = with(b.topActions) {
        removeAllViews()
        val available = resources.configuration.screenWidthDp / if (wide) 2 else 1
        val small = available < 366 || wide
        val compact = available < 330
        val h = dp(if (available < 270) 40 else if (small) 44 else 48)
        addView(key(if (compact) "" else "История",HEADER,15,"История",R.drawable.ic_history) { panels.history() },
            LinearLayout.LayoutParams(if (compact) h else dp(if (small) 111 else 118),h))
        space()
        fun icon(id: Int, label: String, active: Boolean = false, click: () -> Unit) {
            addView(key("",if (active) PRIMARY else HEADER,18,label,id,click),
                LinearLayout.LayoutParams(h,h).apply { marginStart = dp(if (small) 6 else 9) })
        }
        icon(R.drawable.ic_convert,"Конвертер и проценты") { panels.tools() }
        icon(R.drawable.ic_fx,"Научные функции",scientific) {
            scientific = !scientific
            prefs.edit().putBoolean(ThemeManager.KEY_SCI,scientific).apply()
            buildScience()
            buildHeader()
        }
        icon(R.drawable.ic_settings,"Настройки") { SettingsSheet.show(this@MainActivity) }
    }

    private fun buildActions() = with(b.toolRow) {
        val strip = GlassKey(this@MainActivity,paper,BAR,"","",14f).apply {
            isClickable = false
            isFocusable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        b.toolBar.addView(strip,0,FrameLayout.LayoutParams(-1,-1))
        fun action(id: Int, description: String, label: String = "", click: () -> Unit): GlassKey {
            val view = key(label,ACTION,17,description,id,click)
            addView(view,LinearLayout.LayoutParams(0,-1,1f))
            return view
        }
        undoKey = action(R.drawable.ic_undo,"Отменить ввод") { move(past,future) }
        redoKey = action(R.drawable.ic_redo,"Повторить ввод") { move(future,past) }
        action(R.drawable.ic_paste,"Вставить выражение") { paste() }
        action(R.drawable.ic_copy,"Скопировать результат") { copyResult() }
        memoryKey = action(0,"Память","M") { panels.memory() }
        addView(Space(this@MainActivity),LinearLayout.LayoutParams(0,1,.54f))
        deleteKey = action(R.drawable.ic_backspace,"Удалить символ") { edit { backspace() } }
        deleteKey.setOnLongClickListener { edit { clear() }; true }
    }

    private fun row(parent: LinearLayout, small: Boolean = false, keys: List<GlassKey>) {
        val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; clipChildren = false }
        parent.addView(line,LinearLayout.LayoutParams(-1,0,1f))
        // The entire cell accepts touches, but the glass, highlight and shadow always
        // use the same square bounds. Excess space goes into the gutters.
        val gap = dp(if (small) 5 else if (wide || scientific) 7 else 9)
        for (key in keys) {
            val cell = object : FrameLayout(this) {
                override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                    val w = MeasureSpec.getSize(widthMeasureSpec)
                    val h = MeasureSpec.getSize(heightMeasureSpec)
                    val diameter = (min(w,h) - gap).coerceAtLeast(1)
                    val exact = MeasureSpec.makeMeasureSpec(diameter,MeasureSpec.EXACTLY)
                    key.measure(exact,exact)
                    setMeasuredDimension(w,h)
                }
                override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
                    val x = (width - key.measuredWidth) / 2
                    val y = (height - key.measuredHeight) / 2
                    key.layout(x,y,x+key.measuredWidth,y+key.measuredHeight)
                    if (changed || touchDelegate == null) {
                        touchDelegate = TouchDelegate(android.graphics.Rect(0,0,width,height),key)
                    }
                }
            }
            cell.clipChildren = false
            cell.addView(key,FrameLayout.LayoutParams(-1,-1,Gravity.CENTER))
            line.addView(cell,LinearLayout.LayoutParams(0,-1,1f))
        }
    }

    private fun buildKeypad() {
        b.keypad.tag = scientific
        val labels = listOf("AC","( )","%","÷", "7","8","9","×", "4","5","6","−",
            "1","2","3","+", "±","0",",","=")
        val descriptions = mapOf("AC" to "Очистить", "( )" to "Скобки", "%" to "Процент", "÷" to "Разделить",
            "×" to "Умножить","−" to "Вычесть","+" to "Сложить","±" to "Изменить знак",
            "," to "Запятая","=" to "Равно")
        for (line in labels.chunked(4)) row(b.keypad,keys = line.map { s ->
            val type = when (s) {
                "AC" -> CLEAR
                "( )", "%" -> FUNCTION
                "÷","×","−","+" -> OPERATOR
                "=" -> PRIMARY
                else -> NUMBER
            }
            val sp = when (s) {
                "AC","( )" -> 25
                "÷","×","−","+","=" -> 38
                "%","±" -> 29
                else -> 33
            }
            key(s,type,sp,descriptions[s] ?: s) { press(s) }
        })
    }

    private fun press(s: String) {
        if (s == "=") {
            if (engine.raw.isBlank() || engine.justEvaluated) return
            val formula = engine.raw
            edit {
                if (!equalsPressed()) this@MainActivity.error = this.error
                else notebook.add(formula,raw,degrees,prefs.getBoolean("history_on",true))
            }
            return
        }
        edit {
            when (s) {
                "AC" -> clear()
                "( )" -> parenthesis()
                "%" -> percent()
                "±" -> toggleSign()
                "," -> dot()
                "−" -> operator('-')
                "+","×","÷" -> operator(s[0])
                else -> digit(s[0])
            }
        }
    }

    private fun buildScience(): Unit = with(b.sciPanel) {
        removeAllViews()
        isVisible = scientific
        if (b.keypad.childCount != 0 && b.keypad.tag != scientific) {
            b.keypad.removeAllViews()
            buildKeypad()
        }
        if (!scientific) return@with
        val mode = if (engine.degrees) "DEG" else "RAD"
        val labels = if (!second)
            listOf(mode,"2nd","sin","cos","tan","ln","log", "π","e","√","x²","xʸ","n!","1/x")
        else listOf(mode,"2nd","asin","acos","atan","sinh","cosh", "π","Ans","∛","x³","|x|","exp","tanh")
        for (line in labels.chunked(7)) row(this,true,line.map { label ->
            val kind = when (label) { mode -> OPERATOR; "2nd" -> if (second) PRIMARY else FUNCTION; else -> SCIENCE }
            key(label,kind,if (label.length == 1) 21 else 16,when (label) {
                mode -> if (engine.degrees) "Градусы" else "Радианы"
                "2nd" -> "Дополнительные функции"
                "Ans" -> "Прошлый ответ"
                else -> label
            }) {
                when (label) {
                    mode -> { setDegrees(!engine.degrees); error = null; update() }
                    "2nd" -> { second = !second; buildScience() }
                    "Ans" -> notebook.last?.let { insert(it) } ?: toast("Сначала выполните расчёт")
                    else -> edit {
                        when (label) {
                            "π","e" -> constant(label)
                            "x²" -> square()
                            "x³" -> cube()
                            "xʸ" -> power()
                            "n!" -> factorial()
                            "1/x" -> reciprocal()
                            "|x|" -> function("abs")
                            else -> function(label)
                        }
                    }
                }
            }
        })
    }

    private fun setDegrees(degrees: Boolean) {
        engine.degrees = degrees
        prefs.edit().putBoolean("degrees",degrees).apply()
        if (scientific) buildScience()
    }

    private fun step() = Step(engine.snapshot(),engine.degrees)
    private fun edit(block: CalculatorEngine.() -> Unit) {
        val previous = step()
        error = null
        engine.block()
        if (engine.raw.length > Expression.LIMIT) {
            engine.restore(previous.snapshot)
            toast("Слишком длинное выражение")
        } else if (step() != previous) {
            past.addLast(previous)
            if (past.size > 80) past.removeFirst()
            future.clear()
        }
        update()
    }

    private fun move(from: ArrayDeque<Step>, to: ArrayDeque<Step>) {
        val back = from.removeLastOrNull() ?: return
        to.addLast(step())
        engine.restore(back.snapshot)
        if (engine.degrees != back.degrees) setDegrees(back.degrees)
        error = null
        update()
    }

    fun insert(number: BigDecimal, replace: Boolean = false) {
        edit { if (replace) clear(); insertNumber(number) }
    }

    fun recall(entry: Notebook.Entry) = edit {
        if (entry.degrees != degrees) setDegrees(entry.degrees)
        restore(CalculatorEngine.Snapshot(entry.formula,pretty(entry.formula),false))
    }

    private fun paste() {
        val data = getSystemService(ClipboardManager::class.java).primaryClip
        val text = data?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
        if (text.isNullOrBlank()) { toast("В буфере нет выражения"); return }
        edit { if (!paste(text)) toast("Не удалось прочитать выражение") }
    }

    fun copy(text: String) {
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Калькулятор",text))
        if (Build.VERSION.SDK_INT < 33) toast("Скопировано")
    }
    private fun copyResult() {
        if (error != null) { toast("Исправьте выражение"); return }
        val value = engine.currentValue()
        if (value != null || engine.raw.isEmpty()) copy(value?.toPlainString() ?: "0")
        else toast("Нет результата")
    }
    fun toast(message: String) = Toast.makeText(this,message,Toast.LENGTH_SHORT).show()

    fun update() {
        b.expression.text = engine.displayExpression.replace('.',',')
        b.scroll.post { b.scroll.scrollTo(b.expression.width,0) }
        b.result.text = error ?: localized(engine.displayResult())
        b.result.setTextColor(when {
            error != null -> if (paper.scenic || ThemeManager.isNight(this)) 0xFFFFB5C9.toInt() else 0xFFA11239.toInt()
            paper.scenic -> android.graphics.Color.WHITE
            ThemeManager.isNight(this) -> 0xFFF6F9FF.toInt()
            else -> 0xFF0A1B3C.toInt()
        })
        b.result.contentDescription = "${b.result.text}. Нажмите, чтобы скопировать. Удерживайте для подробностей"
        fun available(key: GlassKey, enabled: Boolean) {
            key.isEnabled = enabled
            key.alpha = if (enabled) 1f else .38f
        }
        available(undoKey,past.isNotEmpty())
        available(redoKey,future.isNotEmpty())
        available(deleteKey,engine.raw.isNotEmpty())
        memoryKey.text = if (notebook.memory != null) "M•" else "M"
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (event.isCtrlPressed) {
            when (keyCode) {
                KeyEvent.KEYCODE_Z -> if (event.isShiftPressed) move(future,past) else move(past,future)
                KeyEvent.KEYCODE_Y -> move(future,past)
                KeyEvent.KEYCODE_C -> copyResult()
                KeyEvent.KEYCODE_V -> paste()
                else -> return super.onKeyDown(keyCode,event)
            }
            return true
        }
        when (keyCode) {
            KeyEvent.KEYCODE_ENTER,KeyEvent.KEYCODE_NUMPAD_ENTER -> press("=")
            KeyEvent.KEYCODE_DEL -> edit { backspace() }
            KeyEvent.KEYCODE_ESCAPE,KeyEvent.KEYCODE_CLEAR -> press("AC")
            else -> when (val c = event.unicodeChar.toChar()) {
                in '0'..'9','+','%','=' -> press(c.toString())
                '.' ,',' -> press(",")
                '-' -> press("−")
                '/' -> press("÷")
                '*' -> press("×")
                '(',')' -> press("( )")
                '^' -> edit { power() }
                '!' -> edit { factorial() }
                else -> return super.onKeyDown(keyCode,event)
            }
        }
        return true
    }
}
