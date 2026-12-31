package com.sanya.pixelcalc

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.SeekBar
import androidx.core.widget.NestedScrollView
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.color.MaterialColors
import com.google.android.material.materialswitch.MaterialSwitch

object SettingsSheet {

    fun show(activity: MainActivity) {
        val dialog = BottomSheetDialog(activity)
        dialog.setContentView(build(activity, dialog))
        dialog.setOnShowListener {
            dialog.behavior.skipCollapsed = true
            dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        }
        dialog.show()
    }

    private fun build(activity: MainActivity, dialog: BottomSheetDialog): View {
        val ctx = activity
        val prefs = ThemeManager.prefs(ctx)

        val scroll = NestedScrollView(ctx).apply {
            isFillViewport = true
            clipToPadding = false
        }
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 22), dp(ctx, 6), dp(ctx, 22), dp(ctx, 28))
        }
        scroll.addView(root, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT
        ))

        // Grabber
        val grab = View(ctx).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(ctx, 3).toFloat()
                setColor(themeColor(ctx, com.google.android.material.R.attr.colorOutline))
            }
            alpha = 0.5f
        }
        root.addView(grab, LinearLayout.LayoutParams(dp(ctx, 34), dp(ctx, 4)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = dp(ctx, 4)
            bottomMargin = dp(ctx, 14)
        })

        root.addView(title(ctx, "Настройки"))
        val glass = MaterialButton(ctx).apply {
            isAllCaps = false
            text = "Жидкое стекло   ·   " + if (ThemeManager.glassOn(ctx))
                GlassStyle.byKey(ThemeManager.glassStyle(ctx)).label else "Выкл."
            setOnClickListener {
                dialog.dismiss()
                glassEditor(activity)
            }
        }
        root.addView(glass,LinearLayout.LayoutParams(-1, dp(ctx,58)).apply { topMargin = dp(ctx,12) })

        // ---------------- Theme mode
        root.addView(section(ctx, "Тема"))
        val currentMode = ThemeManager.mode(ctx)
        val (modeGroup, _) = segmented(
            ctx,
            listOf("system" to "Системная", "light" to "Светлая", "dark" to "Тёмная"),
            currentMode,
            textSize = 13f
        ) { mode ->
            if (mode != ThemeManager.mode(ctx)) {
                prefs.edit().putString(ThemeManager.KEY_MODE, mode).apply()
                dialog.dismiss()
                ThemeManager.applyNightMode(ctx)
            }
        }
        root.addView(modeGroup)

        // ---------------- Accent
        val dynamic = ThemeManager.dynamic(ctx) && Build.VERSION.SDK_INT >= 31
        root.addView(section(ctx, "Акцент"))
        val grid = GridLayout(ctx).apply {
            columnCount = 4
            rowCount = 2
        }
        val selectedAccent = ThemeManager.accent(ctx)
        for (accent in ThemeManager.accents) {
            grid.addView(swatch(ctx, accent, accent == selectedAccent && !dynamic) {
                prefs.edit()
                    .putString(ThemeManager.KEY_ACCENT, accent)
                    .putBoolean(ThemeManager.KEY_DYNAMIC, false)
                    .apply()
                dialog.dismiss()
                activity.recreate()
            }, GridLayout.LayoutParams().apply {
                width = dp(ctx, 56)
                height = dp(ctx, 56)
                setMargins(dp(ctx, 2), dp(ctx, 2), dp(ctx, 2), dp(ctx, 2))
            })
        }
        grid.alpha = if (dynamic) 0.35f else 1f
        root.addView(grid)

        val dynamicSwitch = MaterialSwitch(ctx).apply {
            text = "Динамический цвет (Material You)"
            textSize = 14f
            isChecked = dynamic
            isEnabled = Build.VERSION.SDK_INT >= 31
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean(ThemeManager.KEY_DYNAMIC, checked).apply()
                dialog.dismiss()
                activity.recreate()
            }
        }
        root.addView(dynamicSwitch, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(ctx, 8) })
        if (Build.VERSION.SDK_INT < 31) {
            root.addView(hint(ctx, "Динамический цвет доступен на Android 12+"))
        }

        // ---------------- Wallpaper
        root.addView(section(ctx, "Обои"))
        val currentWp = ThemeManager.wallpaper(ctx)
        val (wpGroup, _) = segmented(
            ctx,
            BackdropPainter.modes.filterNot { it == BackdropPainter.PHOTO }.map { it to BackdropPainter.label(it) },
            currentWp,
            textSize = 13f
        ) { mode ->
            if (mode != ThemeManager.wallpaper(ctx)) {
                prefs.edit().putString(ThemeManager.KEY_WALLPAPER, mode).apply()
                dialog.dismiss()
                activity.recreate()
            }
        }
        root.addView(wpGroup)
        val pickPhoto = MaterialButton(
            ctx, null, com.google.android.material.R.attr.materialButtonOutlinedStyle
        ).apply {
            text = if (currentWp == BackdropPainter.PHOTO) "Заменить фото" else "Выбрать фото из галереи"
            textSize = 13.5f
            isAllCaps = false
            minWidth = 0
            minimumWidth = 0
            insetTop = 0
            insetBottom = 0
            setOnClickListener {
                dialog.dismiss()
                activity.openWallpaperPicker()
            }
        }
        root.addView(pickPhoto, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 46)
        ).apply { topMargin = dp(ctx, 10) })
        if (currentWp != BackdropPainter.PHOTO && ThemeManager.wallpaperUri(ctx) != null) {
            root.addView(MaterialButton(ctx,null,com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                text = "Вернуть выбранное фото"
                isAllCaps = false
                setOnClickListener {
                    prefs.edit().putString(ThemeManager.KEY_WALLPAPER,BackdropPainter.PHOTO).apply()
                    dialog.dismiss()
                    activity.recreate()
                }
            })
        }
        val wpHint = when {
            currentWp == BackdropPainter.PHOTO && ThemeManager.wallpaperUri(ctx) != null ->
                "Фото установлено. Выберите другое в галерее."
            currentWp == BackdropPainter.PHOTO ->
                "Фото ещё не выбрано — откройте галерею."
            currentWp == BackdropPainter.COAST -> "Мост на закате. Через стекло видны тросы и отражения на воде."
            currentWp == BackdropPainter.WAVES -> "Волны света с преломлением на краях клавиш."
            currentWp == BackdropPainter.SOLID ->
                "Сплошной цвет подстраивается под тему и акцент."
            currentWp == BackdropPainter.SPOTS ->
                "Цветные пятна и кольца — на них лучше всего видно преломление стекла."
            else ->
                "Плавный градиент из цветов темы и акцента."
        }
        root.addView(hint(ctx, wpHint))

        // ---------------- Font
        val currentFont = ThemeManager.font(ctx)
        root.addView(section(ctx, "Шрифт"))
        val fontGroup = MaterialButtonToggleGroup(ctx).apply {
            isSingleSelection = true
            isSelectionRequired = true
        }
        val fontIds = LinkedHashMap<String, Int>()
        for (opt in ThemeManager.fonts) {
            val id = View.generateViewId()
            fontIds[opt.key] = id
            val btn = MaterialButton(
                ctx, null, com.google.android.material.R.attr.materialButtonOutlinedStyle
            ).apply {
                this.id = id
                text = "123 × π"
                textSize = 18f
                isAllCaps = false
                minWidth = 0
                minimumWidth = 0
                insetTop = 0
                insetBottom = 0
                typeface = ThemeManager.typeface(ctx, opt.key, bold = true)
                contentDescription = "Шрифт ${opt.label}"
                setPadding(dp(ctx, 18), 0, dp(ctx, 18), 0)
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(ctx, 50)
            ).apply { marginEnd = dp(ctx, 6) }
            fontGroup.addView(btn, lp)
            if (opt.key == currentFont) fontGroup.check(id)
        }
        fontGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val key = fontIds.entries.firstOrNull { it.value == checkedId }?.key ?: return@addOnButtonCheckedListener
            if (key == ThemeManager.font(ctx)) return@addOnButtonCheckedListener
            prefs.edit().putString(ThemeManager.KEY_FONT, key).apply()
            dialog.dismiss()
            activity.recreate()
        }
        val fontScroll = HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            addView(fontGroup, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ))
        }
        root.addView(fontScroll)
        val fontLabel = ThemeManager.fonts.firstOrNull { it.key == currentFont }?.label ?: currentFont
        root.addView(hint(ctx, fontLabel))

        // ---------------- Haptics
        root.addView(section(ctx, "Отклик"))
        val hapticsSwitch = MaterialSwitch(ctx).apply {
            text = "Виброотклик при нажатии"
            textSize = 14f
            isChecked = ThemeManager.haptics(ctx)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean(ThemeManager.KEY_HAPTICS, checked).apply()
                ctx.refreshKeys()
            }
        }
        root.addView(hapticsSwitch,LinearLayout.LayoutParams(-1,-2))

        root.addView(MaterialSwitch(ctx).apply {
            text = "Анимация клавиш"
            textSize = 14f
            isChecked = prefs.getBoolean("motion",true)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("motion",checked).apply()
                activity.refreshKeys()
            }
        },LinearLayout.LayoutParams(-1,-2))
        root.addView(section(ctx,"Вычисления"))
        root.addView(MaterialSwitch(ctx).apply {
            text = "Сохранять историю"
            textSize = 14f
            isChecked = prefs.getBoolean("history_on",true)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("history_on",checked).apply()
            }
        },LinearLayout.LayoutParams(-1,-2))
        root.addView(hint(ctx,"После отключения новые расчёты не попадут в историю. Предыдущий ответ останется в Ans."))
        root.addView(section(ctx,"Быстрые действия"))
        root.addView(hint(ctx,"Коснитесь результата, чтобы скопировать число, или удерживайте его для просмотра всех цифр. Удержание формулы копирует выражение."))
        root.addView(hint(ctx,"В научном режиме кнопка RAD / DEG переключает радианы и градусы. Кнопка 2nd открывает второй набор функций."))
        root.addView(hint(ctx,"При сложении и вычитании процент берётся от текущей суммы. Например, 200 − 15% = 170."))
        // ---------------- About
        root.addView(section(ctx, "О приложении"))
        root.addView(hint(ctx, "Pixel Calculator · 2.0"))

        return scroll
    }

    /** Small separate sheet keeps the top rows of real glass keys visible during tuning. */
    private fun glassEditor(ctx: MainActivity) {
        val prefs = ThemeManager.prefs(ctx)
        val dialog = BottomSheetDialog(ctx)
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx,22),dp(ctx,14),dp(ctx,22),dp(ctx,22))
        }
        val enable = MaterialSwitch(ctx).apply {
            text = "Жидкое стекло"
            textSize = 20f
            isChecked = ThemeManager.glassOn(ctx)
            setOnCheckedChangeListener { _, on ->
                prefs.edit().putBoolean(ThemeManager.KEY_GLASS_ON,on).apply()
                ctx.refreshKeys(true)
            }
        }
        root.addView(enable, LinearLayout.LayoutParams(-1,dp(ctx,50)))
        fun activate() { enable.isChecked = true }
        val look = GlassStyle.byKey(ThemeManager.glassStyle(ctx))
        val info = hint(ctx, look.hint)
        val (group,_) = segmented(ctx,GlassStyle.looks.map { it.key to it.label },look.key,14f) { key ->
            prefs.edit().putString(ThemeManager.KEY_GLASS_STYLE,key).apply()
            info.text = GlassStyle.byKey(key).hint
            activate()
            ctx.refreshKeys(true)
        }
        root.addView(group,LinearLayout.LayoutParams(-1,-2))
        root.addView(info)
        fun slider(key: String, name: String, limit: Int): SeekBar {
            val text = section(ctx,"").apply { setPadding(0,dp(ctx,11),0,0) }
            root.addView(text)
            val bar = SeekBar(ctx).apply {
                contentDescription = name
                max = limit
                progress = prefs.getInt(key,100)
                text.text = "$name   $progress %"
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onStartTrackingTouch(bar: SeekBar) {}
                    override fun onProgressChanged(bar: SeekBar, value: Int, user: Boolean) {
                        text.text = "$name   $value %"
                        if (user && !bar.isPressed) onStopTrackingTouch(bar)
                    }
                    override fun onStopTrackingTouch(bar: SeekBar) {
                        prefs.edit().putInt(key,bar.progress).apply()
                        activate()
                        ctx.refreshKeys(true)
                    }
                })
            }
            root.addView(bar,LinearLayout.LayoutParams(-1,dp(ctx,40)))
            return bar
        }
        val refraction = slider("refraction","Преломление",160)
        val blur = slider("blur","Размытие",180)
        val spectrum = MaterialSwitch(ctx).apply {
            text = "Цветной край"
            isChecked = prefs.getBoolean("rainbow",true)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean("rainbow",checked).apply()
                activate()
                ctx.refreshKeys(true)
            }
        }
        if (Build.VERSION.SDK_INT >= 33) root.addView(spectrum, LinearLayout.LayoutParams(-1,-2))
        else {
            refraction.isEnabled = false
            root.addView(hint(ctx,"На Android 8–12 доступны тонировка, размытие и блики. Для преломления нужен Android 13 или новее."))
        }
        val controls = LinearLayout(ctx)
        controls.addView(MaterialButton(ctx,null,com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = "Сбросить"
            isAllCaps = false
            setOnClickListener {
                prefs.edit().putInt("refraction",100).putInt("blur",100).putBoolean("rainbow",true).apply()
                refraction.progress = 100
                blur.progress = 100
                spectrum.isChecked = true
                group.check(group.getChildAt(0).id)
                activate()
                ctx.refreshKeys(true)
            }
        },LinearLayout.LayoutParams(0,dp(ctx,54),1f))
        controls.addView(View(ctx),LinearLayout.LayoutParams(dp(ctx,10),1))
        controls.addView(MaterialButton(ctx).apply {
            text = "Готово"
            isAllCaps = false
            setOnClickListener { dialog.dismiss() }
        },LinearLayout.LayoutParams(0,dp(ctx,54),1f))
        root.addView(controls, LinearLayout.LayoutParams(-1,-2))
        val scroll = NestedScrollView(ctx).apply { addView(root,FrameLayout.LayoutParams(-1,-2)) }
        dialog.setContentView(scroll)
        dialog.setOnShowListener {
            dialog.behavior.skipCollapsed = true
            dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
            dialog.window?.setDimAmount(.04f)
        }
        dialog.show()
    }

    /** Builds a row of equal-width single-choice buttons. */
    private fun segmented(
        ctx: MainActivity,
        options: List<Pair<String, String>>,
        selected: String,
        textSize: Float,
        onSelect: (String) -> Unit
    ): Pair<MaterialButtonToggleGroup, Map<String, Int>> {
        val labelSize = textSize
        val group = MaterialButtonToggleGroup(ctx).apply {
            isSingleSelection = true
            isSelectionRequired = true
        }
        val ids = LinkedHashMap<String, Int>()
        for ((index, option) in options.withIndex()) {
            val (value, label) = option
            val id = View.generateViewId()
            ids[value] = id
            val btn = MaterialButton(
                ctx, null, com.google.android.material.R.attr.materialButtonOutlinedStyle
            ).apply {
                this.id = id
                text = label
                this.textSize = labelSize
                maxLines = 1
                androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(this, 9, labelSize.toInt(), 1, android.util.TypedValue.COMPLEX_UNIT_SP)
                isAllCaps = false
                minWidth = 0
                minimumWidth = 0
                insetTop = 0
                insetBottom = 0
                setPadding(dp(ctx, 2), 0, dp(ctx, 2), 0)
                contentDescription = label
            }
            val lp = LinearLayout.LayoutParams(0, dp(ctx, 44), 1f)
            if (index < options.size - 1) lp.marginEnd = dp(ctx, 6)
            group.addView(btn, lp)
            if (value == selected) group.check(id)
        }
        group.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val value = ids.entries.firstOrNull { it.value == checkedId }?.key
                ?: return@addOnButtonCheckedListener
            onSelect(value)
        }
        return group to ids
    }

    private fun swatch(ctx: MainActivity, accent: String, selected: Boolean, onClick: () -> Unit): View {
        val cell = FrameLayout(ctx)
        val circle = View(ctx)
        circle.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(ContextCompat.getColor(ctx, ThemeManager.accentColorRes(accent)))
        }
        cell.addView(circle, FrameLayout.LayoutParams(dp(ctx, 38), dp(ctx, 38), Gravity.CENTER))
        if (selected) {
            cell.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setStroke(
                    dp(ctx, 2),
                    themeColor(ctx, com.google.android.material.R.attr.colorOnSurface)
                )
                setColor(Color.TRANSPARENT)
            }
        }
        cell.setOnClickListener { onClick() }
        cell.contentDescription = accent
        return cell
    }

    private fun title(ctx: MainActivity, text: String): TextView = TextView(ctx).apply {
        this.text = text
        textSize = 20f
        typeface = ThemeManager.typeface(ctx, bold = true)
        setTextColor(themeColor(ctx, com.google.android.material.R.attr.colorOnSurface))
    }

    private fun section(ctx: MainActivity, text: String): TextView = TextView(ctx).apply {
        this.text = text
        textSize = 12.5f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(themeColor(ctx, com.google.android.material.R.attr.colorPrimary))
        setPadding(0, dp(ctx, 20), 0, dp(ctx, 8))
    }

    private fun hint(ctx: MainActivity, text: String): TextView = TextView(ctx).apply {
        this.text = text
        textSize = 12.5f
        setTextColor(themeColor(ctx, com.google.android.material.R.attr.colorOnSurfaceVariant))
        setPadding(0, dp(ctx, 6), 0, 0)
    }

    private fun themeColor(ctx: MainActivity, attr: Int): Int =
        MaterialColors.getColor(ctx, attr, Color.WHITE)

    private fun dp(ctx: MainActivity, v: Int): Int =
        (v * ctx.resources.displayMetrics.density).toInt()
}
