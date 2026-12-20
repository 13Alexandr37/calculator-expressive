package com.sanya.pixelcalc

import com.example.liquidglass.GlassMaterial

/**
 * Visual presets for the liquid glass keys.
 *
 * [tintScale] multiplies the per-key tint strength stored in the layout code, so the
 * "water" preset stays mostly clear, "frost" keeps the classic milky look and "lens"
 * pushes the refractive rim.
 */
object GlassStyle {

    data class Look(
        val key: String,
        val label: String,
        val hint: String,
        val material: GlassMaterial,
        val blurAmount: Float,
        val saturation: Float,
        val refractionHeightDp: Float,
        val bevelWidthDp: Float,
        val dispersionStrength: Float,
        val falloff: Float,
        val tintScale: Float,
        val clear: Boolean
    )

    val looks = listOf(
        Look(
            key = "water",
            label = "Вода",
            hint = "прозрачное, лёгкое размытие, видны обои",
            material = GlassMaterial.CLEAR,
            blurAmount = 0.022f,
            saturation = 116f,
            refractionHeightDp = 12f,
            bevelWidthDp = 14f,
            dispersionStrength = 0.10f,
            falloff = 2.2f,
            tintScale = 0.46f,
            clear = true
        ),
        Look(
            key = "frost",
            label = "Мороз",
            hint = "матовое, сильное размытие",
            material = GlassMaterial.REGULAR,
            blurAmount = 0.18f,
            saturation = 150f,
            refractionHeightDp = 10f,
            bevelWidthDp = 18f,
            dispersionStrength = 0.06f,
            falloff = 2.2f,
            tintScale = 1.0f,
            clear = false
        ),
        Look(
            key = "lens",
            label = "Линза",
            hint = "сильное преломление и спектр по краям",
            material = GlassMaterial.CLEAR,
            blurAmount = 0.08f,
            saturation = 148f,
            refractionHeightDp = 58f,
            bevelWidthDp = 38f,
            dispersionStrength = 0.7f,
            falloff = 1.05f,
            tintScale = 0.56f,
            clear = true
        )
    )

    fun byKey(key: String?): Look = looks.firstOrNull { it.key == key } ?: looks[0]
}
