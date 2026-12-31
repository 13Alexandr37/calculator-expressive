package com.sanya.pixelcalc

import android.annotation.TargetApi
import android.content.Context
import android.graphics.*
import android.os.Build
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import androidx.appcompat.widget.AppCompatTextView
import com.google.android.material.R.attr
import kotlin.math.min

enum class KeyKind { NUMBER, FUNCTION, OPERATOR, PRIMARY, HEADER, SCIENCE, ACTION, CLEAR, BAR }

/** Draw glass below the label. Backdrop coordinates are in the same window as the keyboard. */
class GlassKey(
    context: Context, private val paper: BackdropPainter, val kind: KeyKind,
    label: String, description: String, size: Float, iconId: Int = 0
) : AppCompatTextView(context) {
    private val dp = resources.displayMetrics.density
    private val scene = paper.scenic
    private val dark = ThemeManager.isNight(context)
    private val whiteControl = scene && kind == KeyKind.PRIMARY
    private val ink = if (dark) 0xFFF3F8FF.toInt() else 0xFF0C1C3F.toInt()
    private val primary = ThemeManager.themeColor(context, attr.colorPrimary)
    private val accent = ThemeManager.themeColor(context, attr.colorPrimaryContainer)
    private val onAccent = ThemeManager.themeColor(context, attr.colorOnPrimaryContainer)
    private val onPrimary = ThemeManager.themeColor(context, attr.colorOnPrimary)
    private val glassBase = if (dark) 0xFF0A142F.toInt() else Color.WHITE
    private val custom = ThemeManager.accent(context) != "blue" || ThemeManager.dynamic(context)
    private val face = if (scene) when (kind) {
        KeyKind.PRIMARY -> if (custom) ThemeManager.blend(Color.WHITE,primary,.36f) else Color.WHITE
        KeyKind.OPERATOR -> if (custom) primary else 0xFF294263.toInt()
        else -> 0xFF142038.toInt()
    } else when (kind) {
        KeyKind.PRIMARY -> primary
        KeyKind.OPERATOR -> ThemeManager.blend(accent, primary, if (dark) .06f else .24f)
        KeyKind.CLEAR -> if (dark) 0xFF50243C.toInt() else 0xFFFFDBE4.toInt()
        KeyKind.FUNCTION, KeyKind.SCIENCE -> ThemeManager.blend(glassBase, accent, .56f)
        else -> glassBase
    }
    private val inkColor = if (scene) {
        if (whiteControl) 0xFF101522.toInt() else Color.WHITE
    } else when (kind) {
        KeyKind.PRIMARY -> onPrimary
        KeyKind.OPERATOR -> onAccent
        KeyKind.CLEAR -> if (dark) 0xFFFFC5D1.toInt() else 0xFF992242.toInt()
        else -> ink
    }
    private val rect = RectF()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var radius = 0f
    private var effect: Lens? = null
    private var source: Bitmap? = null
    private var fallback: Shader? = null
    private val matrix = Matrix()
    private var fallbackLight: Shader? = null
    private var edgeShader: Shader? = null
    private val position = IntArray(2)
    private var glow: Shader? = null
    private var pressedState = false
    private var glass = ThemeManager.glassOn(context)
    private var motion = ThemeManager.prefs(context).getBoolean("motion", true)
    private val action get() = kind == KeyKind.ACTION
    private var glyph = if (iconId != 0) androidx.appcompat.content.res.AppCompatResources.getDrawable(context,iconId)?.mutate() else null
    init {
        background = null
        text = label
        contentDescription = description
        gravity = Gravity.CENTER
        includeFontPadding = false
        setPadding(0,0,0,0)
        maxLines = 1
        val utility = kind == KeyKind.HEADER || action
        typeface = if (utility) Typeface.create("sans-serif-medium", Typeface.NORMAL)
            else ThemeManager.typeface(context, bold = kind != KeyKind.NUMBER)
        setTextColor(inkColor)
        if (scene && !whiteControl) setShadowLayer(dp*2.35f,0f,.7f*dp,0x62000000)
        androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(this, min(12, size.toInt()-1), size.toInt(), 1,
            android.util.TypedValue.COMPLEX_UNIT_SP)
        glyph?.setTint(inkColor)
        if (glyph != null && label.isNotEmpty()) {
            val side = (20 * dp).toInt()
            glyph?.setBounds(0,0,side,side)
            setCompoundDrawables(glyph, null, null, null)
            compoundDrawablePadding = (6 * dp).toInt()
            setPadding((14*dp).toInt(), 0, (14*dp).toInt(), 0)
        }
        isClickable = true
        isFocusable = true
        accessibilityDelegate = object : AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: android.view.accessibility.AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.className = "android.widget.Button"
            }
        }
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                outline.setRoundRect(0,0,width,height,radius)
                outline.alpha = .38f
            }
        }
        if (Build.VERSION.SDK_INT >= 28) {
            outlineAmbientShadowColor = if (dark) Color.BLACK else 0xFF18488B.toInt()
            outlineSpotShadowColor = outlineAmbientShadowColor
        }
        refresh()
    }

    fun refresh() {
        motion = ThemeManager.prefs(context).getBoolean("motion", true)
        isHapticFeedbackEnabled = ThemeManager.haptics(context)
        glass = ThemeManager.glassOn(context)
        elevation = when {
            !glass || action || kind == KeyKind.BAR -> 0f
            else -> dp * 2.4f
        }
        source = null
        if (!glass) {
            effect = null
            fallback = null
        }
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val short = min(w,h).toFloat()
        radius = short * .5f
        rect.set(0f,0f,w.toFloat(),h.toFloat())
        source = null
        fallbackLight = LinearGradient(0f,0f,0f,h.coerceAtLeast(1).toFloat(),
            intArrayOf(0x4CFFFFFF,0x04FFFFFF,0x1010284A,0x2EFFFFFF), null,Shader.TileMode.CLAMP)
        edgeShader = LinearGradient(0f,0f,w*.018f,h.toFloat(),
            intArrayOf(0xB5FFFFFF.toInt(), 0x34FFFFFF, 0x90020C1F.toInt(), 0x34FFFFFF, 0x9FFFFFFF.toInt()),
            floatArrayOf(0f,.20f,.5f,.8f,1f), Shader.TileMode.CLAMP)
        invalidateOutline()
    }

    // Super dispatches accessibility clicks. Only the highlight tracks the touch here.
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_MOVE) {
            glow = RadialGradient(event.x, event.y, width.coerceAtLeast(1)*.86f,
                if (dark) 0x62BDEAFF else 0xAEFFFFFF.toInt(), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            if (isPressed) invalidate()
        }
        return super.dispatchTouchEvent(event)
    }

    override fun drawableStateChanged() {
        super.drawableStateChanged()
        if (pressedState != isPressed) {
            pressedState = isPressed
            if (motion) {
                val scale = if (isPressed) .956f else 1f
                animate().scaleX(scale).scaleY(scale).setDuration(if (isPressed) 72 else 175)
                    .setInterpolator(if (isPressed) android.view.animation.DecelerateInterpolator()
                        else android.view.animation.OvershootInterpolator(1.65f)).start()
            }
        }
        invalidate()
    }

    private fun opacity(): Float = if (scene) {
        val extra = when (kind) {
            KeyKind.OPERATOR -> if (custom) .30f else .085f
            KeyKind.FUNCTION, KeyKind.CLEAR -> .038f
            else -> 0f
        }
        paper.style.tint + extra
    } else when (kind) {
        KeyKind.PRIMARY -> .91f
        KeyKind.OPERATOR -> .42f
        KeyKind.CLEAR -> .60f
        KeyKind.FUNCTION, KeyKind.HEADER, KeyKind.SCIENCE -> paper.style.tint + .10f
        else -> paper.style.tint
    }

    override fun onDraw(canvas: Canvas) {
        if (!action) {
            val bmp = paper.texture
            if (!glass || bmp == null || whiteControl) {
                p.shader = null
                p.color = face
                canvas.drawRoundRect(rect, radius, radius, p)
            } else {
                if (source !== bmp) {
                    source = bmp
                    val img = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                    if (Build.VERSION.SDK_INT >= 33 && canvas.isHardwareAccelerated) {
                        if (effect == null) effect = Lens.create()
                        effect?.bind(img,paper,face,opacity(),radius,width,height,dp)
                    }
                    fallback = img
                }
                getLocationInWindow(position)
                val x = position[0].toFloat()
                val y = position[1].toFloat()
                p.color = Color.WHITE
                val lens = effect
                if (Build.VERSION.SDK_INT >= 33 && lens != null && canvas.isHardwareAccelerated) {
                    p.shader = lens.shaderAt(x,y,if (isPressed) .84f else 1f)
                    canvas.drawRoundRect(rect,radius,radius,p)
                } else {
                    matrix.setScale(1f / paper.scaleX,1f / paper.scaleY)
                    matrix.postTranslate(-x,-y)
                    fallback?.setLocalMatrix(matrix)
                    p.shader = fallback
                    canvas.drawRoundRect(rect,radius,radius,p)
                    p.shader = null
                    p.color = face
                    p.alpha = (opacity()*255).toInt()
                    canvas.drawRoundRect(rect,radius,radius,p)
                    p.color = Color.WHITE
                    p.shader = fallbackLight
                    canvas.drawRoundRect(rect,radius,radius,p)
                    p.shader = edgeShader
                    p.style = Paint.Style.STROKE
                    p.strokeWidth = dp * .65f
                    val inset = p.strokeWidth / 2
                    rect.inset(inset, inset)
                    canvas.drawRoundRect(rect,radius-inset,radius-inset,p)
                    rect.inset(-inset,-inset)
                    p.style = Paint.Style.FILL
                }
                p.shader = null
            }
        }
        if (isPressed || isFocused) {
            p.color = if (dark) 0x33FFFFFF else 0x220D52A6
            if (glass && !action && isPressed && glow != null) {
                p.color = Color.WHITE
                p.shader = glow
            }
            canvas.drawRoundRect(rect,radius,radius,p)
            p.shader = null
        }
        super.onDraw(canvas)
        if (text.isEmpty()) glyph?.let {
            val r = (dp * if (action) 11.5f else 11f).toInt()
            it.setBounds(width/2-r,height/2-r,width/2+r,height/2+r)
            it.draw(canvas)
        }
    }
}

@TargetApi(33)
private class Lens private constructor() {
    private val shader = RuntimeShader(SOURCE)
    private var x0 = Float.NaN
    private var y0 = Float.NaN
    private var press0 = Float.NaN

    fun bind(bitmap: BitmapShader, paper: BackdropPainter, color: Int, opacity: Float, radius: Float,
             w: Int, h: Int, density: Float) {
        bitmap.setFilterMode(BitmapShader.FILTER_MODE_LINEAR)
        shader.setInputShader("wall",bitmap)
        shader.setFloatUniform("factor",paper.scaleX,paper.scaleY)
        shader.setFloatUniform("box", w/2f,h/2f)
        shader.setFloatUniform("radius",radius)
        shader.setFloatUniform("bevel",min(paper.style.bevel*density,radius*.56f))
        shader.setFloatUniform("offsetPx",min(paper.style.offset*density,radius*1.15f))
        shader.setFloatUniform("px",density)
        shader.setFloatUniform("scene",if (paper.scenic) 1f else 0f)
        shader.setFloatUniform("spread",paper.style.dispersion)
        shader.setFloatUniform("shine",paper.style.shine)
        shader.setFloatUniform("dye",Color.red(color)/255f,Color.green(color)/255f,Color.blue(color)/255f,opacity)
    }

    fun shaderAt(x: Float, y: Float, press: Float): Shader {
        if (x != x0 || y != y0 || press != press0) {
            shader.setFloatUniform("origin",x,y)
            shader.setFloatUniform("press",press)
            x0=x; y0=y; press0=press
        }
        return shader
    }

    companion object {
        private var unsupported = false
        fun create(): Lens? = if (unsupported) null else try { Lens() } catch (e: IllegalArgumentException) {
            unsupported = true
            Log.w("PixelGlass","AGSL unavailable, switching to canvas",e)
            null
        }
        private const val SOURCE = """
            uniform shader wall;
            uniform float2 origin, factor, box;
            uniform float radius, bevel, offsetPx, spread, shine, press;
            uniform float4 dye;
            uniform float px, scene;
            half4 main(float2 xy) {
                float2 p = xy - box;
                float2 q = abs(p) - box + radius;
                float2 v = max(q, float2(0.0));
                float dst = radius - length(v) - min(max(q.x, q.y), 0.0);
                float2 n = sign(p) * v / max(length(v), 0.0001);
                float t = clamp(dst / bevel, 0.0, 1.0);
                // The local normal folds the scene back into the perimeter. The centre
                // remains parallel to the wallpaper, with no displacement of the label.
                float profile = (1.0 - t) * (1.0 - t) * (1.0 - .18*t);
                float2 delta = n * (profile * offsetPx * press);
                float2 uv = (origin + xy - delta) * factor;
                float3 base = wall.eval(uv).rgb;
                if (t < 1.0 && spread > 0.0) {
                    base.r = wall.eval(uv - delta * factor * spread).r;
                    base.b = wall.eval(uv + delta * factor * spread).b;
                }
                float brightness = dot(base, float3(.2126,.7152,.0722));
                float3 saturated = mix(float3(brightness),base,1.08 + .12*profile);
                float3 color = mix(saturated, dye.rgb, dye.a);
                // Balance transient bright patches behind white glyphs, keep the edges colourful.
                color *= 1.0 - scene * smoothstep(.36,.88,brightness) * (.28 - .18*profile);
                color += (1.0-color) * scene * (.061 + .038 * (1.0 - brightness));
                // A hairline reflection depends on the optical normal, not a uniform white stroke.
                float d = max(dst,0.0) / px;
                float ny = abs(dot(n, float2(.055, .998486)));
                float cap = ny*ny;
                float line = 1.0 - smoothstep(.30,.87,d);
                float aura = exp(-d * .47);
                float3 reflected = mix(color, base * 1.32 + .054, aura*.43);
                reflected += cap * aura * (.069 + .032*profile) * shine;
                float3 glint = min(float3(1.0), base * 1.63 + float3(.29,.30,.31));
                float3 side = mix(float3(.012,.025,.048), base, .20);
                float3 edgeColor = mix(side,glint,smoothstep(.03,.91,cap));
                color = mix(reflected,edgeColor,line*.86*shine);
                return half4(clamp(color, 0.0, 1.0),1.0);
            }
        """
    }
}
