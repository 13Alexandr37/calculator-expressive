package com.sanya.pixelcalc

import android.content.Context

/** Physical dimensions are in dp, independent of resolution. */
object GlassStyle {
    data class Look(
        val key: String, val label: String, val hint: String,
        val blur: Float, val bevel: Float, val offset: Float,
        val dispersion: Float, val tint: Float, val shine: Float
    )
    val looks = listOf(
        Look("water", "Вода", "Чистое стекло с мягкими бликами", 2.35f, 18f, 31f, .026f, .105f, 1f),
        Look("frost", "Мороз", "Матовое стекло с мягким рассеянием", 9f, 16f, 17f, .014f, .29f, .86f),
        Look("lens", "Линза", "Глубокая фаска с цветным краем", 1.55f, 21f, 38f, .047f, .064f, 1.04f)
    )
    fun byKey(key: String?) = looks.firstOrNull { it.key == key } ?: looks.first()
    fun active(ctx: Context): Look {
        val prefs = ThemeManager.prefs(ctx)
        val base = byKey(ThemeManager.glassStyle(ctx))
        val strength = prefs.getInt("refraction", 100).coerceIn(0, 160) / 100f
        val blur = prefs.getInt("blur", 100).coerceIn(0, 180) / 100f
        return base.copy(offset = base.offset * strength, blur = base.blur * blur,
            dispersion = if (prefs.getBoolean("rainbow", true)) base.dispersion else 0f)
    }
}
