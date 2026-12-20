package com.sanya.pixelcalc

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.res.ResourcesCompat
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.MaterialColors

object ThemeManager {

    const val PREFS = "calc_prefs"
    const val KEY_MODE = "mode"                // system | light | dark
    const val KEY_ACCENT = "accent"            // blue | orange | green | purple | pink | red | yellow | mono
    const val KEY_DYNAMIC = "dynamic"          // bool
    const val KEY_HAPTICS = "haptics"          // bool
    const val KEY_GLASS_ON = "glass_on"        // bool
    const val KEY_GLASS_STYLE = "glass_style"  // water | frost | lens
    const val KEY_WALLPAPER = "wallpaper"      // solid | spots | gradient | photo
    const val KEY_WALLPAPER_URI = "wallpaper_uri"
    const val KEY_FONT = "font"                // system | doto | grotesk | space_mono | orbitron | rubik | pixelify
    const val KEY_SCI = "sci_visible"          // bool

    val accents = listOf("blue", "orange", "green", "purple", "pink", "red", "yellow", "mono")

    data class GlassPreset(val key: String, val label: String, val description: String)

    val glassPresets = listOf(
        GlassPreset("water", "Вода", "прозрачное, лёгкое размытие"),
        GlassPreset("frost", "Мороз", "матовое, сильное размытие"),
        GlassPreset("lens", "Линза", "сильное преломление по краям")
    )

    data class FontOption(val key: String, val label: String, val res: Int)

    val fonts = listOf(
        FontOption("system", "Системный", 0),
        FontOption("doto", "Doto", R.font.doto),
        FontOption("grotesk", "Space Grotesk", R.font.space_grotesk),
        FontOption("orbitron", "Orbitron", R.font.orbitron),
        FontOption("rubik", "Rubik", R.font.rubik),
        FontOption("space_mono", "Space Mono", R.font.space_mono),
        FontOption("pixelify", "Pixelify", R.font.pixelify)
    )

    fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun accent(ctx: Context): String = prefs(ctx).getString(KEY_ACCENT, "blue") ?: "blue"
    fun mode(ctx: Context): String = prefs(ctx).getString(KEY_MODE, "system") ?: "system"
    fun dynamic(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_DYNAMIC, false)
    fun haptics(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_HAPTICS, true)
    fun glassOn(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_GLASS_ON, true)
    fun glassStyle(ctx: Context): String {
        val value = prefs(ctx).getString(KEY_GLASS_STYLE, "water") ?: "water"
        return if (glassPresets.any { it.key == value }) value else "water"
    }
    fun wallpaper(ctx: Context): String {
        val value = prefs(ctx).getString(KEY_WALLPAPER, "solid") ?: "solid"
        return if (value in listOf("solid", "spots", "gradient", "photo")) value else "solid"
    }
    fun wallpaperUri(ctx: Context): String? = prefs(ctx).getString(KEY_WALLPAPER_URI, null)
    fun font(ctx: Context): String {
        val value = prefs(ctx).getString(KEY_FONT, "system") ?: "system"
        return if (fonts.any { it.key == value }) value else "system"
    }
    fun sciVisible(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_SCI, false)

    fun accentOverlay(accent: String): Int = when (accent) {
        "orange" -> R.style.ThemeOverlay_PixelCalc_Orange
        "green" -> R.style.ThemeOverlay_PixelCalc_Green
        "purple" -> R.style.ThemeOverlay_PixelCalc_Purple
        "pink" -> R.style.ThemeOverlay_PixelCalc_Pink
        "red" -> R.style.ThemeOverlay_PixelCalc_Red
        "yellow" -> R.style.ThemeOverlay_PixelCalc_Yellow
        "mono" -> R.style.ThemeOverlay_PixelCalc_Mono
        else -> R.style.ThemeOverlay_PixelCalc_Blue
    }

    /** Accent swatch colour for the settings picker. */
    fun accentColorRes(accent: String): Int = when (accent) {
        "orange" -> R.color.a_orange
        "green" -> R.color.a_green
        "purple" -> R.color.a_purple
        "pink" -> R.color.a_pink
        "red" -> R.color.a_red
        "yellow" -> R.color.a_yellow
        "mono" -> R.color.a_mono
        else -> R.color.a_blue
    }

    fun apply(activity: Activity) {
        activity.setTheme(R.style.Theme_PixelCalc)
        activity.theme.applyStyle(accentOverlay(accent(activity)), true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dynamic(activity)) {
            DynamicColors.applyToActivityIfAvailable(activity)
        }
    }

    fun nightMode(mode: String): Int = when (mode) {
        "light" -> AppCompatDelegate.MODE_NIGHT_NO
        "dark" -> AppCompatDelegate.MODE_NIGHT_YES
        else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
    }

    fun applyNightMode(ctx: Context) {
        AppCompatDelegate.setDefaultNightMode(nightMode(mode(ctx)))
    }

    fun isNight(ctx: Context): Boolean =
        (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    // ------------------------------------------------------------------ fonts

    fun fontRes(key: String): Int = fonts.firstOrNull { it.key == key }?.res ?: 0

    fun typeface(ctx: Context, key: String = font(ctx), bold: Boolean = false, light: Boolean = false): Typeface {
        if (key == "system") {
            return when {
                light -> Typeface.create("sans-serif-light", Typeface.NORMAL)
                bold -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
                else -> Typeface.create("sans-serif", Typeface.NORMAL)
            }
        }
        val base = fontRes(key).takeIf { it != 0 }?.let { ResourcesCompat.getFont(ctx, it) }
            ?: Typeface.create("sans-serif", Typeface.NORMAL)
        // Variable fonts: pick the weight on API 28+; older versions fall back to synthetic bold.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val weight = when {
                bold -> 650
                light -> 350
                else -> 450
            }
            return Typeface.create(base, weight, false)
        }
        return if (bold) Typeface.create(base, Typeface.BOLD) else base
    }

    // ------------------------------------------------------------------ colour helpers

    fun themeColor(ctx: Context, attr: Int): Int = MaterialColors.getColor(ctx, attr, Color.WHITE)

    /** Opaque linear blend of two ARGB colours. */
    fun blend(from: Int, to: Int, ratio: Float): Int {
        val k = ratio.coerceIn(0f, 1f)
        fun mix(a: Int, b: Int) = (a + (b - a) * k).toInt().coerceIn(0, 255)
        return Color.argb(
            255,
            mix(Color.red(from), Color.red(to)),
            mix(Color.green(from), Color.green(to)),
            mix(Color.blue(from), Color.blue(to))
        )
    }

    /** Solid wallpaper colour derived from the active accent / dynamic palette. */
    fun solidBackdropColor(ctx: Context): Int {
        val surface = themeColor(ctx, com.google.android.material.R.attr.colorSurface)
        val primary = themeColor(ctx, com.google.android.material.R.attr.colorPrimary)
        return blend(surface, primary, if (isNight(ctx)) 0.17f else 0.14f)
    }
}
