package com.sanya.pixelcalc

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.view.View
import com.sanya.pixelcalc.databinding.ActivityMainBinding
import kotlin.math.max

/** Draws and applies the calculator backdrop (solid colour, blobs, gradient or user photo). */
object BackdropPainter {

    const val SOLID = "solid"
    const val SPOTS = "spots"
    const val GRADIENT = "gradient"
    const val PHOTO = "photo"

    val modes = listOf(SOLID, SPOTS, GRADIENT, PHOTO)

    fun label(mode: String): String = when (mode) {
        SPOTS -> "Пятна"
        GRADIENT -> "Градиент"
        PHOTO -> "Фото"
        else -> "Сплошной"
    }

    fun gradientDrawable(ctx: Context): GradientDrawable {
        val night = ThemeManager.isNight(ctx)
        val surface = ThemeManager.themeColor(ctx, com.google.android.material.R.attr.colorSurface)
        val primary = ThemeManager.themeColor(ctx, com.google.android.material.R.attr.colorPrimary)
        val container = ThemeManager.themeColor(ctx, com.google.android.material.R.attr.colorPrimaryContainer)
        val start = if (night) {
            ThemeManager.blend(surface, primary, 0.38f)
        } else {
            ThemeManager.blend(surface, primary, 0.24f)
        }
        val middle = if (night) {
            ThemeManager.blend(surface, container, 0.55f)
        } else {
            ThemeManager.blend(surface, container, 0.80f)
        }
        val end = if (night) {
            ThemeManager.blend(surface, primary, 0.10f)
        } else {
            ThemeManager.blend(surface, primary, 0.04f)
        }
        return GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(start, middle, end))
    }

    fun previewBitmap(ctx: Context, uriString: String?, maxDim: Int = 256): Bitmap? {
        if (uriString.isNullOrBlank()) return null
        return loadSampledBitmap(ctx, uriString, maxDim)
    }

    fun loadSampledBitmap(ctx: Context, uriString: String, maxDim: Int): Bitmap? {
        return try {
            val uri = Uri.parse(uriString)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val w = bounds.outWidth
            val h = bounds.outHeight
            if (w <= 0 || h <= 0) return null
            var sample = 1
            while (max(w, h) / sample > maxDim) sample *= 2
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        } catch (_: Throwable) {
            null
        }
    }

    fun apply(activity: MainActivity, b: ActivityMainBinding) {
        val mode = ThemeManager.wallpaper(activity)
        val night = ThemeManager.isNight(activity)
        b.backdropLayer.background = null

        when (mode) {
            GRADIENT -> {
                b.backdropLayer.background = gradientDrawable(activity)
                b.wallpaper.visibility = View.GONE
                b.wallpaper.setImageDrawable(null)
                b.scrim.setBackgroundColor(Color.TRANSPARENT)
            }
            PHOTO -> {
                val bitmap = ThemeManager.wallpaperUri(activity)?.let { loadSampledBitmap(activity, it, 2400) }
                if (bitmap != null) {
                    b.wallpaper.visibility = View.VISIBLE
                    b.wallpaper.setImageBitmap(bitmap)
                    // Keep onSurface text readable over the user's photo in both themes.
                    b.scrim.setBackgroundColor(if (night) 0xA6000000.toInt() else 0xB8FFFFFF.toInt())
                } else {
                    applySolid(activity, b)
                }
            }
            SPOTS -> {
                b.wallpaper.visibility = View.VISIBLE
                b.wallpaper.setImageResource(R.drawable.bg_pixel_wallpaper)
                b.scrim.setBackgroundColor(if (night) 0x99000000.toInt() else 0x40FFFFFF)
            }
            else -> applySolid(activity, b)
        }
    }

    private fun applySolid(activity: MainActivity, b: ActivityMainBinding) {
        b.wallpaper.visibility = View.GONE
        b.wallpaper.setImageDrawable(null)
        b.backdropLayer.setBackgroundColor(ThemeManager.solidBackdropColor(activity))
        b.scrim.setBackgroundColor(Color.TRANSPARENT)
    }
}
