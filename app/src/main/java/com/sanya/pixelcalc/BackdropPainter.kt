package com.sanya.pixelcalc

import android.content.Context
import android.graphics.*
import android.net.Uri
import android.widget.ImageView
import com.google.android.material.R.attr
import kotlin.math.*

/** One shared wallpaper and one shared, pre-filtered texture for every piece of glass. */
class BackdropPainter(private val view: ImageView) {
    companion object {
        const val COAST = "coast"
        const val SOLID = "solid"
        const val SPOTS = "spots"
        const val GRADIENT = "gradient"
        const val PHOTO = "photo"
        const val WAVES = "waves"
        val modes = listOf(COAST, WAVES, SOLID, SPOTS, GRADIENT, PHOTO)
        fun label(mode: String): String = when (mode) {
            COAST -> "Мост"
            WAVES -> "Волны"
            SPOTS -> "Пятна"
            GRADIENT -> "Градиент"
            PHOTO -> "Фото"
            else -> "Цвет"
        }
    }

    private val ctx = view.context
    val scenic = ThemeManager.wallpaper(ctx) in listOf(COAST, PHOTO)
    private val night = ThemeManager.isNight(ctx)
    private val primary = ThemeManager.themeColor(ctx, attr.colorPrimary)
    private val surface = ThemeManager.themeColor(ctx, attr.colorSurface)
    private val density = ctx.resources.displayMetrics.density
    var style = GlassStyle.active(ctx)
        private set
    var texture: Bitmap? = null
        private set
    private var original: Bitmap? = null
    var scaleX = 1f
        private set
    var scaleY = 1f
        private set

    fun render() {
        val w = view.width
        val h = view.height
        if (w == 0 || h == 0) return
        val scale = min(1f, 2300f / max(w, h))
        val paper = Bitmap.createBitmap((w * scale).roundToInt(), (h * scale).roundToInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(paper)
        val width = paper.width
        val height = paper.height
        c.drawColor(ThemeManager.solidBackdropColor(ctx))
        when (ThemeManager.wallpaper(ctx)) {
            WAVES -> waves(c, width.toFloat(), height.toFloat())
            SPOTS -> {
                androidx.appcompat.content.res.AppCompatResources.getDrawable(ctx,R.drawable.bg_pixel_wallpaper)?.apply {
                    setBounds(0, 0, width, height)
                    draw(c)
                }
                c.drawColor(if (night) 0xAD00091D.toInt() else 0x18FFFFFF)
            }
            GRADIENT -> {
                val gradient = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(),
                    intArrayOf(blend(surface, primary, .12f), blend(surface, primary, .45f),
                        blend(surface, primary, .08f)), null, Shader.TileMode.CLAMP)
                c.drawPaint(Paint().apply { shader = gradient })
            }
            COAST, PHOTO -> {
                val userPhoto = ThemeManager.wallpaper(ctx) == PHOTO
                val photo = (if (userPhoto) loadPhoto() else null)
                    ?: BitmapFactory.decodeResource(ctx.resources, R.drawable.coast)
                if (photo != null) {
                    val ratio = max(width.toFloat()/photo.width, height.toFloat()/photo.height)
                    val x = (width - photo.width * ratio) / 2f
                    val y = (height - photo.height * ratio) / 2f
                    if (!userPhoto && height > width) {
                        // Leave uninterrupted sky under the result, regardless of digit count.
                        val split = (photo.height * .18f).toInt()
                        val horizon = height * .305f
                        c.drawBitmap(photo, Rect(0,0,photo.width,split), RectF(x,0f,width-x,horizon),
                            Paint(Paint.FILTER_BITMAP_FLAG))
                        c.drawBitmap(photo, Rect(0,split,photo.width,photo.height),
                            RectF(x,horizon,width-x,horizon+(photo.height-split)*ratio),Paint(Paint.FILTER_BITMAP_FLAG))
                    } else c.drawBitmap(photo, null, RectF(x, y, width - x, height - y), Paint(Paint.FILTER_BITMAP_FLAG))
                    // Preserve the actual scene hues. Only the display area needs a stronger scrim.
                    val shade = if (userPhoto) 0x78041020 else 0x40031022
                    val low = if (userPhoto) 0x38000B18 else if (night) 0x24000C20 else 0x0C000A20
                    c.drawPaint(Paint().apply {
                        shader = LinearGradient(0f,0f,0f,height.toFloat(),
                            intArrayOf(shade,shade,low,low),floatArrayOf(0f,.26f,.51f,1f),Shader.TileMode.CLAMP)
                    })
                } else waves(c, width.toFloat(), height.toFloat())
            }
        }
        original = paper
        texture = null
        view.setImageBitmap(paper)
        refilter()
    }

    fun refilter() {
        val bitmap = original ?: return
        val previousBlur = style.blur
        style = GlassStyle.active(ctx)
        if (!ThemeManager.glassOn(ctx)) { texture = null; return }
        if (previousBlur == style.blur && texture != null) return
        // Filter only on a change of wallpaper, window size or blur, never on a key press.
        val shrink = if (style.blur == 0f) 1f else min(1f, 1.6f / (density * sqrt(style.blur)))
        val w = max(1, (bitmap.width * shrink).roundToInt())
        val h = max(1, (bitmap.height * shrink).roundToInt())
        val small = Bitmap.createScaledBitmap(bitmap, w, h, true)
        scaleX = w.toFloat() / view.width
        scaleY = h.toFloat() / view.height
        val r = (style.blur * density * scaleX * .70f).roundToInt()
        texture = if (r < 1 || ThemeManager.wallpaper(ctx) == SOLID) small else blur(small, r.coerceAtMost(32))
    }

    private fun blur(input: Bitmap, radius: Int): Bitmap {
        val w = input.width
        val h = input.height
        val pixels = IntArray(w*h)
        input.getPixels(pixels, 0, w, 0, 0, w, h)
        val scratch = IntArray(w*h)
        val count = radius*2 + 1
        fun pass(src: IntArray, dst: IntArray, width: Int, height: Int) {
            for (y in 0 until height) {
                val start = y * width
                var red = 0; var green = 0; var blue = 0
                for (i in -radius..radius) {
                    val p = src[start + i.coerceIn(0, width-1)]
                    red += p shr 16 and 255; green += p shr 8 and 255; blue += p and 255
                }
                for (x in 0 until width) {
                    dst[x*height+y] = Color.rgb(red/count, green/count, blue/count)
                    val a = src[start + min(width-1, x+radius+1)]
                    val b = src[start + max(0, x-radius)]
                    red += (a shr 16 and 255) - (b shr 16 and 255)
                    green += (a shr 8 and 255) - (b shr 8 and 255)
                    blue += (a and 255) - (b and 255)
                }
            }
        }
        repeat(2) { pass(pixels, scratch, w, h); pass(scratch, pixels, h, w) }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun blend(a: Int, b: Int, k: Float) = ThemeManager.blend(a, b, k)

    // An asymmetric set of folded, translucent ribbons. The quiet upper-right area holds the result.
    private fun waves(canvas: Canvas, width: Float, height: Float) {
        canvas.save()
        canvas.scale(width / 420f, height / 900f)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isDither = true }
        val custom = ThemeManager.dynamic(ctx) || ThemeManager.accent(ctx) != "blue"
        fun col(day: String, dark: String, amount: Float = 0f): Int {
            val value = Color.parseColor(if (night) dark else day)
            return if (custom) blend(value, primary, amount * if (night) .53f else 1f) else value
        }
        fun gradient(x: Float, y: Float, xx: Float, yy: Float, vararg colors: Int) {
            paint.shader = LinearGradient(x,y,xx,yy,colors,null,Shader.TileMode.CLAMP)
        }
        fun ribbon(path: Path, rim: Int, weight: Float = 1.3f) {
            paint.style = Paint.Style.FILL
            canvas.drawPath(path, paint)
            paint.shader = null
            paint.style = Paint.Style.STROKE
            paint.color = rim
            paint.strokeWidth = weight
            canvas.drawPath(path, paint)
            paint.color = Color.WHITE
            paint.style = Paint.Style.FILL
        }
        val ice = col("#F1F8FF","#101831",.10f)
        val blue = col("#508AFF","#203B9C",.56f)
        val foam = col("#C3F7FC","#137593",.30f)
        val pale = col("#C2D6FF","#192E65",.34f)
        val rim = if (night) 0x777FBFFF else 0xEEFFFFFF.toInt()
        gradient(110f,0f,300f,900f, pale,ice,foam,blue)
        canvas.drawRect(0f,0f,420f,900f,paint)
        gradient(-20f,55f,275f,345f, col("#8AABFF","#263283",.43f),foam,ice)
        ribbon(Path().apply {
            moveTo(-30f,-30f); lineTo(490f,-30f)
            cubicTo(225f,70f,160f,287f,-30f,331f); close()
        },rim)
        gradient(0f,160f,155f,240f, col("#64B5FE","#0A426B",.35f),foam,ice)
        ribbon(Path().apply {
            moveTo(-35f,-100f); lineTo(220f,-100f)
            cubicTo(14f,26f,208f,194f,-35f,281f); close()
        },rim,2f)
        gradient(36f,343f,226f,666f,ice,col("#91DEFF","#074C87",.4f),blue, pale)
        ribbon(Path().apply {
            moveTo(-25f,380f); cubicTo(154f,284f,245f,630f,480f,310f)
            lineTo(480f,960f); lineTo(-25f,960f); close()
        },rim)
        gradient(88f,445f,285f,837f,foam,col("#7BBFFF","#274EAE",.48f),blue,
            col("#B1B6FE","#442884",.55f))
        ribbon(Path().apply {
            moveTo(-30f,572f); cubicTo(126f,492f,280f,583f,366f,353f)
            cubicTo(388f,297f,413f,290f,455f,252f); lineTo(460f,960f); lineTo(-30f,960f); close()
        },rim,2.1f)
        gradient(150f,516f,320f,820f,ice,col("#7EE0FF","#116B94",.32f),
            col("#648AFF","#153FA4",.5f),pale)
        ribbon(Path().apply {
            moveTo(-50f,810f); cubicTo(18f,557f,340f,625f,446f,303f)
            lineTo(460f,960f); lineTo(-50f,960f); close()
        },rim)
        gradient(192f,659f,355f,902f, col("#5185F6","#231C68",.56f),pale,foam)
        ribbon(Path().apply {
            moveTo(-10f,930f); cubicTo(125f,723f,326f,805f,460f,504f)
            lineTo(460f,960f); lineTo(-10f,960f); close()
        },rim,1.8f)
        canvas.restore()
    }

    private fun loadPhoto(): Bitmap? {
        val uri = ThemeManager.wallpaperUri(ctx)?.let(Uri::parse) ?: return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (max(bounds.outWidth,bounds.outHeight) / sample > 2600) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        } catch (_: Exception) { null }
    }
}
