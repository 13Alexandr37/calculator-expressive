package com.sanya.pixelcalc

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.example.liquidglass.LiquidGlassButton
import com.example.liquidglass.LiquidGlassFab
import com.example.liquidglass.LiquidGlassView
import com.google.android.material.color.MaterialColors
import com.sanya.pixelcalc.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private val engine = CalculatorEngine()
    private var errorState = false
    private var sciVisible = false

    private enum class KeyType { DIGIT, FN, OP, EQ }

    private data class Key(
        val label: String,
        val type: KeyType,
        val sizeSp: Float,
        val action: (View) -> Unit
    )

    private val wallpaperPicker =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                try {
                    contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: SecurityException) {
                }
                ThemeManager.prefs(this).edit()
                    .putString(ThemeManager.KEY_WALLPAPER, BackdropPainter.PHOTO)
                    .putString(ThemeManager.KEY_WALLPAPER_URI, uri.toString())
                    .apply()
                recreate()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager.apply(this)
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)

        sciVisible = ThemeManager.sciVisible(this)
        setupInsets()
        applyLook()

        savedInstanceState?.let { state ->
            engine.restore(
                CalculatorEngine.Snapshot(
                    raw = state.getString(KEY_RAW) ?: "",
                    displayExpression = state.getString(KEY_EXPRESSION) ?: "",
                    justEvaluated = state.getBoolean(KEY_EVALUATED, false)
                )
            )
            errorState = state.getBoolean(KEY_ERROR, false)
        }
        updateUi()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val snap = engine.snapshot()
        outState.putString(KEY_RAW, snap.raw)
        outState.putString(KEY_EXPRESSION, snap.displayExpression)
        outState.putBoolean(KEY_EVALUATED, snap.justEvaluated)
        outState.putBoolean(KEY_ERROR, errorState)
    }

    private companion object {
        const val KEY_RAW = "calc_raw"
        const val KEY_EXPRESSION = "calc_expression"
        const val KEY_EVALUATED = "calc_evaluated"
        const val KEY_ERROR = "calc_error"

        val SURFACE = com.google.android.material.R.attr.colorSurface
        val ON_SURFACE = com.google.android.material.R.attr.colorOnSurface
        val CONTAINER = com.google.android.material.R.attr.colorSurfaceContainer
        val CONTAINER_HIGH = com.google.android.material.R.attr.colorSurfaceContainerHigh
        val ON_SURFACE_VARIANT = com.google.android.material.R.attr.colorOnSurfaceVariant
        val PRIMARY = com.google.android.material.R.attr.colorPrimary
        val ON_PRIMARY = com.google.android.material.R.attr.colorOnPrimary
        val SECONDARY_CONTAINER = com.google.android.material.R.attr.colorSecondaryContainer
        val ON_SECONDARY_CONTAINER = com.google.android.material.R.attr.colorOnSecondaryContainer
    }

    /** Called from the settings sheet. */
    fun openWallpaperPicker() {
        wallpaperPicker.launch(arrayOf("image/*"))
    }

    // ------------------------------------------------------------------ setup

    private fun setupInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(b.content) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updatePadding(
                top = bars.top + dp(6),
                bottom = bars.bottom + dp(8)
            )
            insets
        }
    }

    /** Applies backdrop, fonts, top bar and keys for the current preferences. */
    private fun applyLook() {
        BackdropPainter.apply(this, b)
        setupDisplay()
        buildTopBar()
        buildSciPanel()
        setupKeypad()
        b.sciPanel.visibility = if (sciVisible) View.VISIBLE else View.GONE
    }

    private fun setupDisplay() {
        b.title.typeface = ThemeManager.typeface(this, bold = true)
        b.title.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurface))

        b.expression.typeface = ThemeManager.typeface(this, bold = false)
        b.expression.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant))

        b.result.typeface = ThemeManager.typeface(this, bold = false)
        b.result.setTextColor(themeColor(com.google.android.material.R.attr.colorOnSurface))
    }

    private fun buildTopBar() {
        b.topActions.removeAllViews()
        val glass = ThemeManager.glassOn(this)
        val look = GlassStyle.byKey(ThemeManager.glassStyle(this))

        val sciView: View = if (glass) {
            val btn = LiquidGlassButton(this)
            btn.text = "ƒx"
            btn.setTextSize(19f)
            btn.textView.setPadding(0, 0, 0, 0)
            btn.textView.typeface = ThemeManager.typeface(this, bold = true)
            val tint = if (sciVisible) themeColor(PRIMARY) else themeColor(CONTAINER_HIGH)
            val base = when {
                sciVisible && look.clear -> 0.86f * look.tintScale + 0.18f
                sciVisible -> 0.86f
                else -> 0.46f * look.tintScale
            }
            styleGlass(btn, tint, base, cornerDp = 24f)
            btn.setTextColor(if (sciVisible) eqTextColor() else themeColor(ON_SURFACE_VARIANT))
            btn.contentDescription = "Научные функции"
            btn
        } else {
            pillButton("ƒx", active = sciVisible, description = "Научные функции")
        }
        sciView.setOnClickListener {
            haptic(it)
            toggleSci()
        }
        b.topActions.addView(
            sciView,
            LinearLayout.LayoutParams(dp(56), dp(44)).apply { marginEnd = dp(8) }
        )

        val settingsView: View = if (glass) {
            val fab = LiquidGlassFab(this)
            fab.setIconResource(R.drawable.ic_settings)
            fab.imageView.scaleType = ImageView.ScaleType.FIT_CENTER
            fab.minimumWidth = dp(44)
            fab.minimumHeight = dp(44)
            styleGlass(fab, themeColor(CONTAINER_HIGH), 0.50f * look.tintScale, cornerDp = 22f)
            fab.setIconTint(
                if (look.clear) themeColor(com.google.android.material.R.attr.colorOnSurface)
                else themeColor(com.google.android.material.R.attr.colorOnSurfaceVariant)
            )
            fab.contentDescription = "Настройки"
            fab
        } else {
            roundIconButton(R.drawable.ic_settings, "Настройки")
        }
        settingsView.setOnClickListener {
            haptic(it)
            SettingsSheet.show(this)
        }
        b.topActions.addView(settingsView, LinearLayout.LayoutParams(dp(44), dp(44)))
    }

    private fun toggleSci() {
        sciVisible = !sciVisible
        ThemeManager.prefs(this).edit()
            .putBoolean(ThemeManager.KEY_SCI, sciVisible)
            .apply()
        b.sciPanel.visibility = if (sciVisible) View.VISIBLE else View.GONE
        buildTopBar()
    }

    private fun buildSciPanel() {
        b.sciPanel.removeAllViews()
        val entries: List<Triple<String, Float, (View) -> Unit>> = listOf(
            Triple("sin", 16.5f, { input { engine.function("sin") } }),
            Triple("cos", 16.5f, { input { engine.function("cos") } }),
            Triple("tan", 16.5f, { input { engine.function("tan") } }),
            Triple("ln", 17f, { input { engine.function("ln") } }),
            Triple("log", 17f, { input { engine.function("log") } }),
            Triple("√", 22f, { input { engine.function("√") } }),
            Triple("π", 22f, { input { engine.constant("π") } }),
            Triple("e", 21f, { input { engine.constant("e") } }),
            Triple("x²", 17f, { input { engine.square() } }),
            Triple("xʸ", 17f, { input { engine.power() } }),
            Triple("n!", 17f, { input { engine.factorial() } }),
            Triple("1/x", 16.5f, { input { engine.reciprocal() } })
        )
        val margin = dp(4)
        for ((label, size, action) in entries) {
            val v = makeKey(label, KeyType.FN, size, action)
            val lp = GridLayout.LayoutParams()
            lp.width = 0
            lp.height = 0
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            lp.rowSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            lp.setMargins(margin, margin, margin, margin)
            v.layoutParams = lp
            b.sciPanel.addView(v)
        }
    }

    private fun setupKeypad() {
        b.keypad.removeAllViews()
        val keys = listOf(
            Key("AC", KeyType.FN, 19f, { input { engine.clear() } }),
            Key("()", KeyType.FN, 21f, { input { engine.parenthesis() } }),
            Key("%", KeyType.FN, 22f, { input { engine.percent() } }),
            Key("⌫", KeyType.FN, 22f, { input { engine.backspace() } }),

            Key("7", KeyType.DIGIT, 26f, { input { engine.digit('7') } }),
            Key("8", KeyType.DIGIT, 26f, { input { engine.digit('8') } }),
            Key("9", KeyType.DIGIT, 26f, { input { engine.digit('9') } }),
            Key("÷", KeyType.OP, 28f, { input { engine.operator('÷') } }),

            Key("4", KeyType.DIGIT, 26f, { input { engine.digit('4') } }),
            Key("5", KeyType.DIGIT, 26f, { input { engine.digit('5') } }),
            Key("6", KeyType.DIGIT, 26f, { input { engine.digit('6') } }),
            Key("×", KeyType.OP, 28f, { input { engine.operator('×') } }),

            Key("1", KeyType.DIGIT, 26f, { input { engine.digit('1') } }),
            Key("2", KeyType.DIGIT, 26f, { input { engine.digit('2') } }),
            Key("3", KeyType.DIGIT, 26f, { input { engine.digit('3') } }),
            Key("−", KeyType.OP, 28f, { input { engine.operator('-') } }),

            Key("+/−", KeyType.FN, 17f, { input { engine.toggleSign() } }),
            Key("0", KeyType.DIGIT, 26f, { input { engine.digit('0') } }),
            Key(".", KeyType.DIGIT, 26f, { input { engine.dot() } }),
            Key("+", KeyType.OP, 28f, { input { engine.operator('+') } }),

            Key("=", KeyType.EQ, 30f, {
                errorState = !engine.equalsPressed()
                updateUi()
            })
        )

        val margin = dp(5)
        for (key in keys) {
            val v = makeKey(key.label, key.type, key.sizeSp, key.action)
            val lp = GridLayout.LayoutParams()
            lp.width = 0
            lp.height = 0
            lp.columnSpec = if (key.type == KeyType.EQ) {
                GridLayout.spec(GridLayout.UNDEFINED, 4, 1f)
            } else {
                GridLayout.spec(GridLayout.UNDEFINED, 1f)
            }
            lp.rowSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            lp.setMargins(margin, margin, margin, margin)
            v.layoutParams = lp
            b.keypad.addView(v)
        }
    }

    // ------------------------------------------------------------------ keys

    /** Builds a calculator key: liquid glass when enabled, flat Material pill otherwise. */
    private fun makeKey(
        label: String,
        kind: KeyType,
        sizeSp: Float,
        onClick: (View) -> Unit
    ): View {
        val font = ThemeManager.typeface(this, bold = true)
        val view: View = if (ThemeManager.glassOn(this)) {
            val look = GlassStyle.byKey(ThemeManager.glassStyle(this))
            val btn = LiquidGlassButton(this)
            btn.text = label
            btn.setTextSize(sizeSp)
            btn.textView.typeface = font
            btn.textView.setPadding(0, 0, 0, 0)
            btn.textView.letterSpacing = 0.02f
            styleGlass(btn, glassTint(kind), keyStrength(kind, look), cornerDp = 24f)
            btn.setTextColor(glassTextColor(kind))
            btn
        } else {
            val fill = flatFill(kind)
            val textColor = flatTextColor(kind)
            val shape = GradientDrawable().apply {
                cornerRadius = dpf(24f)
                setColor(fill)
                setStroke(dp(1), ThemeManager.blend(fill, textColor, 0.18f))
            }
            TextView(this).apply {
                text = label
                textSize = sizeSp
                gravity = Gravity.CENTER
                typeface = font
                includeFontPadding = false
                setTextColor(textColor)
                background = RippleDrawable(
                    ColorStateList.valueOf(ThemeManager.blend(fill, textColor, 0.20f)),
                    shape, null
                )
                isClickable = true
                isFocusable = true
            }
        }
        view.contentDescription = label
        view.isHapticFeedbackEnabled = true
        view.setOnClickListener {
            haptic(it)
            onClick(it)
        }
        return view
    }

    private fun styleGlass(
        btn: LiquidGlassView,
        tint: Int,
        strength: Float,
        cornerDp: Float
    ) {
        val look = GlassStyle.byKey(ThemeManager.glassStyle(this))
        btn.backdropSource = b.backdropLayer
        btn.enableDynamicBackground = false
        btn.enableAdaptiveTint = false
        btn.enableSensorHighlight = false
        btn.enablePressEffect = true
        btn.pressScale = 0.93f
        btn.cornerRadius = dpf(cornerDp)
        btn.material = look.material
        btn.enableBackdropBlur = look.blurAmount > 0f
        btn.blurAmount = look.blurAmount
        btn.saturation = look.saturation
        btn.enableChromaticDispersion = look.dispersionStrength > 0f
        btn.dispersionStrength = look.dispersionStrength
        btn.refractionHeight = dpf(look.refractionHeightDp)
        btn.bevelWidth = dpf(look.bevelWidthDp)
        btn.refractionFalloff = look.falloff
        btn.refractionNoFold = false
        btn.downsampleScale = 3
        btn.setGlassTint(tint, strength.coerceIn(0.02f, 0.97f))
    }

    private fun keyStrength(kind: KeyType, look: GlassStyle.Look): Float {
        if (look.clear) {
            // Clear glass stays transparent: accent dye only on operators and "=".
            return when (kind) {
                KeyType.DIGIT -> 0.38f * look.tintScale
                KeyType.FN -> 0.46f * look.tintScale
                KeyType.OP -> 0.62f * look.tintScale
                KeyType.EQ -> 0.86f * look.tintScale + 0.18f
            }
        }
        val base = when (kind) {
            KeyType.DIGIT -> 0.38f
            KeyType.FN -> 0.46f
            KeyType.OP -> 0.62f
            KeyType.EQ -> 0.86f
        }
        return base * look.tintScale
    }

    private fun glassTint(kind: KeyType): Int {
        val look = GlassStyle.byKey(ThemeManager.glassStyle(this))
        return if (look.clear) when (kind) {
            KeyType.DIGIT -> themeColor(SURFACE)
            KeyType.FN -> themeColor(CONTAINER_HIGH)
            KeyType.OP -> themeColor(PRIMARY)
            KeyType.EQ -> themeColor(PRIMARY)
        } else when (kind) {
            KeyType.DIGIT -> themeColor(CONTAINER)
            KeyType.FN -> themeColor(CONTAINER_HIGH)
            KeyType.OP -> themeColor(SECONDARY_CONTAINER)
            KeyType.EQ -> themeColor(PRIMARY)
        }
    }

    private fun glassTextColor(kind: KeyType): Int = when (kind) {
        KeyType.DIGIT -> themeColor(ON_SURFACE)
        KeyType.FN -> themeColor(ON_SURFACE_VARIANT)
        KeyType.OP -> themeColor(ON_SECONDARY_CONTAINER)
        KeyType.EQ -> eqTextColor()
    }

    /** Clear glass styles get onSurface text; regular (frosted) glass keeps onPrimary. */
    private fun eqTextColor(): Int {
        val look = GlassStyle.byKey(ThemeManager.glassStyle(this))
        return if (look.clear) themeColor(ON_SURFACE) else themeColor(ON_PRIMARY)
    }

    private fun flatFill(kind: KeyType): Int = when (kind) {
        KeyType.DIGIT -> themeColor(SURFACE)
        KeyType.FN -> themeColor(CONTAINER_HIGH)
        KeyType.OP -> themeColor(SECONDARY_CONTAINER)
        KeyType.EQ -> themeColor(PRIMARY)
    }

    private fun flatTextColor(kind: KeyType): Int = when (kind) {
        KeyType.DIGIT -> themeColor(ON_SURFACE)
        KeyType.FN -> themeColor(ON_SURFACE_VARIANT)
        KeyType.OP -> themeColor(ON_SECONDARY_CONTAINER)
        KeyType.EQ -> themeColor(ON_PRIMARY)
    }

    /** Flat "ƒx" pill used when the liquid glass effect is turned off. */
    private fun pillButton(label: String, active: Boolean, description: String): View {
        val fill = if (active) themeColor(PRIMARY) else themeColor(CONTAINER_HIGH)
        val textColor = if (active) themeColor(ON_PRIMARY) else themeColor(ON_SURFACE)
        val shape = GradientDrawable().apply {
            cornerRadius = dpf(22f)
            setColor(fill)
            setStroke(dp(1), ThemeManager.blend(fill, textColor, 0.18f))
        }
        return TextView(this).apply {
            text = label
            textSize = 19f
            gravity = Gravity.CENTER
            typeface = ThemeManager.typeface(this@MainActivity, bold = true)
            includeFontPadding = false
            setTextColor(textColor)
            background = RippleDrawable(
                ColorStateList.valueOf(ThemeManager.blend(fill, textColor, 0.20f)),
                shape, null
            )
            isClickable = true
            isFocusable = true
            contentDescription = description
        }
    }

    /** Flat round icon button used for the settings gear when glass is off. */
    private fun roundIconButton(iconRes: Int, description: String): View {
        val fill = themeColor(CONTAINER_HIGH)
        val iconColor = themeColor(ON_SURFACE)
        val shape = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(fill)
            setStroke(dp(1), ThemeManager.blend(fill, iconColor, 0.18f))
        }
        val frame = FrameLayout(this).apply {
            background = RippleDrawable(
                ColorStateList.valueOf(ThemeManager.blend(fill, iconColor, 0.20f)),
                shape, null
            )
            isClickable = true
            isFocusable = true
            contentDescription = description
        }
        val icon = ImageView(this).apply {
            setImageResource(iconRes)
            imageTintList = ColorStateList.valueOf(iconColor)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        frame.addView(icon, FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
        return frame
    }

    // ------------------------------------------------------------------ logic

    private fun input(block: () -> Unit) {
        errorState = false
        block()
        updateUi()
    }

    private fun updateUi() {
        b.expression.text = engine.displayExpression
        b.result.text = if (errorState) getString(R.string.error) else engine.displayResult()
    }

    private fun haptic(v: View) {
        if (!ThemeManager.haptics(this)) return
        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    private fun themeColor(attr: Int): Int = MaterialColors.getColor(this, attr, Color.WHITE)

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun dpf(v: Float): Float = v * resources.displayMetrics.density
}
