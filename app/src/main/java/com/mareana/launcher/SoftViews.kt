package com.mareana.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.BatteryManager
import android.view.View
import android.widget.FrameLayout
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

fun Context.dpf(v: Number): Float = v.toFloat() * resources.displayMetrics.density
fun Context.dpi(v: Number): Int = dpf(v).toInt()

data class SoftPalette(
    val bg: Int, val light: Int, val shadow: Int,
    val text: Int, val sub: Int, val accent: Int, val dark: Boolean
) {
    companion object {
        val LIGHT = SoftPalette(0xFFE4E6EB.toInt(), 0xFFFFFFFF.toInt(), 0xFFBFC3CC.toInt(), 0xFF11131F.toInt(), 0xFF8A8F9C.toInt(), 0xFF4C9BFF.toInt(), false)
        val DARK = SoftPalette(0xFF23262E.toInt(), 0xFF303541.toInt(), 0xFF14161B.toInt(), 0xFFEDEFF5.toInt(), 0xFF8A8F9C.toInt(), 0xFF5CA8FF.toInt(), true)
    }
}

/** Raised "soft UI" card: a light highlight top-left and a dark shadow bottom-right. */
class SoftCard(context: Context, private val p: SoftPalette, cornerDp: Float) : FrameLayout(context) {
    private val inset = context.dpi(10)
    private val corner = context.dpf(cornerDp)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        setWillNotDraw(false)
        setLayerType(LAYER_TYPE_SOFTWARE, null)
        setPadding(inset, inset, inset, inset)
    }

    override fun onDraw(c: Canvas) {
        val r = RectF(inset.toFloat(), inset.toFloat(), width - inset.toFloat(), height - inset.toFloat())
        val blur = context.dpf(10); val off = context.dpf(5)
        paint.color = p.bg
        paint.setShadowLayer(blur, -off, -off, p.light)
        c.drawRoundRect(r, corner, corner, paint)
        paint.setShadowLayer(blur, off, off, p.shadow)
        c.drawRoundRect(r, corner, corner, paint)
        paint.clearShadowLayer()
    }
}

/** Vertical pill that fills up as the day passes. */
class DayProgressView(context: Context, private val p: SoftPalette) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tick = object : Runnable {
        override fun run() { invalidate(); postDelayed(this, 60_000) }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); post(tick) }
    override fun onDetachedFromWindow() { removeCallbacks(tick); super.onDetachedFromWindow() }

    override fun onDraw(c: Canvas) {
        val cal = Calendar.getInstance()
        val frac = (cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)) / 1440f
        val pad = context.dpf(8)
        val well = RectF(pad, pad, width - pad, height - pad)
        val rad = well.width() / 2
        paint.color = if (p.dark) 0xFF181A20.toInt() else 0xFFD3D6DD.toInt()
        c.drawRoundRect(well, rad, rad, paint)
        val inner = RectF(well.left + context.dpf(4), well.top + context.dpf(4), well.right - context.dpf(4), well.bottom - context.dpf(4))
        val top = inner.bottom - inner.height() * frac
        c.save()
        c.clipPath(Path().apply { addRoundRect(inner, inner.width() / 2, inner.width() / 2, Path.Direction.CW) })
        paint.color = p.text
        c.drawRect(inner.left, top, inner.right, inner.bottom, paint)
        c.restore()
        paint.color = p.accent
        paint.textAlign = Paint.Align.CENTER
        paint.isFakeBoldText = true
        paint.textSize = context.dpf(13)
        val cx = width / 2f
        val cy = height / 2f
        c.drawText("Timing", cx, cy, paint)
        c.drawText("${(frac * 100).toInt()}%", cx, cy + context.dpf(17), paint)
        paint.isFakeBoldText = false
    }
}

/** Dark pill with glowing blue planets; tapping it opens the app drawer. */
class NeonPillView(context: Context) : View(context) {
    private val blue = 0xFF4C9BFF.toInt()
    private val crisp = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = blue; strokeWidth = context.dpf(1.6) }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; color = blue; strokeWidth = context.dpf(3.5)
        maskFilter = BlurMaskFilter(context.dpf(6), BlurMaskFilter.Blur.NORMAL)
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0E1A33.toInt() }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = blue; textAlign = Paint.Align.CENTER; textSize = context.dpf(9); letterSpacing = 0.2f
    }

    init { setLayerType(LAYER_TYPE_SOFTWARE, null) }

    private fun both(c: Canvas, draw: (Paint) -> Unit) { draw(glow); draw(crisp) }

    override fun onDraw(c: Canvas) {
        val pad = context.dpf(10)
        val r = RectF(pad, pad, width - pad, height - pad)
        val corner = r.height() / 2.2f
        c.drawRoundRect(r, corner, corner, fill)
        both(c) { c.drawRoundRect(r, corner, corner, it) }

        val s = r.height() * 0.24f
        val cy = r.centerY() - context.dpf(5)
        // ball with seam
        val x1 = r.left + r.width() * 0.17f
        both(c) {
            c.drawCircle(x1, cy, s, it)
            c.drawArc(RectF(x1 - s * 1.6f, cy - s, x1 - s * 0.2f, cy + s), -60f, 120f, false, it)
        }
        // saucer
        val x2 = r.centerX()
        both(c) {
            c.drawOval(RectF(x2 - s * 1.3f, cy - s * 0.2f, x2 + s * 1.3f, cy + s * 0.6f), it)
            c.drawArc(RectF(x2 - s * 0.6f, cy - s * 0.9f, x2 + s * 0.6f, cy + s * 0.3f), 180f, 180f, false, it)
        }
        // ringed planet
        val x3 = r.left + r.width() * 0.83f
        both(c) {
            c.drawCircle(x3, cy, s * 0.9f, it)
            c.save(); c.rotate(-20f, x3, cy)
            c.drawOval(RectF(x3 - s * 1.7f, cy - s * 0.4f, x3 + s * 1.7f, cy + s * 0.4f), it)
            c.restore()
        }
        c.drawText("ALL APPS", r.centerX(), r.bottom - context.dpf(8), label)
    }
}

/** Dark rounded-square analog clock with blue ticks, white-blue hands and a red second hand. */
class AnalogClockView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tick = object : Runnable {
        override fun run() { invalidate(); postDelayed(this, 1000) }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); post(tick) }
    override fun onDetachedFromWindow() { removeCallbacks(tick); super.onDetachedFromWindow() }

    private fun Canvas.hand(cx: Float, cy: Float, angleDeg: Float, len: Float, w: Float, color: Int) {
        val a = Math.toRadians(angleDeg.toDouble())
        paint.color = color; paint.strokeWidth = w; paint.strokeCap = Paint.Cap.ROUND
        drawLine(cx, cy, cx + len * sin(a).toFloat(), cy - len * cos(a).toFloat(), paint)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val corner = context.dpf(26)
        paint.shader = LinearGradient(0f, 0f, w, h, 0xFF1C2244.toInt(), 0xFF0B0F24.toInt(), Shader.TileMode.CLAMP)
        paint.style = Paint.Style.FILL
        c.drawRoundRect(RectF(0f, 0f, w, h), corner, corner, paint)
        paint.shader = null

        val cx = w / 2; val cy = h / 2; val R = min(w, h) / 2
        val blue = 0xFF6FB3FF.toInt()
        paint.style = Paint.Style.STROKE; paint.strokeCap = Paint.Cap.ROUND
        for (i in 0 until 60) {
            val major = i % 5 == 0
            val a = Math.toRadians(i * 6.0)
            val outer = R * 0.93f
            val inner = outer - R * (if (major) 0.11f else 0.05f)
            paint.color = blue
            paint.strokeWidth = context.dpf(if (major) 2.6 else 1.0)
            c.drawLine(
                cx + inner * sin(a).toFloat(), cy - inner * cos(a).toFloat(),
                cx + outer * sin(a).toFloat(), cy - outer * cos(a).toFloat(), paint
            )
        }
        paint.style = Paint.Style.FILL
        paint.color = 0xFF9CCBFF.toInt()
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = R * 0.15f
        for (n in 1..12) {
            val a = Math.toRadians(n * 30.0)
            val rr = R * 0.66f
            c.drawText(n.toString(), cx + rr * sin(a).toFloat(), cy - rr * cos(a).toFloat() + paint.textSize / 3, paint)
        }

        val now = Calendar.getInstance()
        val sec = now.get(Calendar.SECOND)
        val min = now.get(Calendar.MINUTE) + sec / 60f
        val hr = (now.get(Calendar.HOUR) % 12) + min / 60f
        paint.style = Paint.Style.STROKE
        c.hand(cx, cy, hr * 30f, R * 0.42f, context.dpf(4), 0xFFA9D2FF.toInt())
        c.hand(cx, cy, min * 6f, R * 0.62f, context.dpf(3), 0xFFA9D2FF.toInt())
        c.hand(cx, cy, sec * 6f, R * 0.7f, context.dpf(1.4), 0xFFFF5C6C.toInt())
        paint.style = Paint.Style.FILL
        paint.color = 0xFF6FB3FF.toInt()
        c.drawCircle(cx, cy, context.dpf(5), paint)
    }
}

/** Segmented battery that follows the real battery level. */
class BatteryView(context: Context, private val p: SoftPalette) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    var level = 100
    var charging = false
    var onChange: ((Int, Boolean) -> Unit)? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, i: Intent?) { read(i) }
    }

    private fun read(i: Intent?) {
        i ?: return
        val lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (lvl >= 0) level = lvl * 100 / scale
        charging = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        onChange?.invoke(level, charging)
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        read(context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
    }

    override fun onDetachedFromWindow() {
        runCatching { context.unregisterReceiver(receiver) }
        super.onDetachedFromWindow()
    }

    override fun onDraw(c: Canvas) {
        val stroke = context.dpf(2.5)
        val nub = context.dpf(4)
        val body = RectF(stroke, stroke, width - nub - stroke, height - stroke)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = stroke; paint.color = p.text
        c.drawRoundRect(body, context.dpf(6), context.dpf(6), paint)
        paint.style = Paint.Style.FILL
        c.drawRoundRect(RectF(width - nub, height * 0.32f, width.toFloat(), height * 0.68f), 2f, 2f, paint)
        val segs = 5
        val filled = Math.ceil(level / 20.0).toInt().coerceIn(0, segs)
        val gap = context.dpf(2.5)
        val segW = (body.width() - stroke * 2 - gap * (segs + 1)) / segs
        for (i in 0 until filled) {
            val l = body.left + stroke + gap + i * (segW + gap)
            c.drawRoundRect(RectF(l, body.top + stroke + gap, l + segW, body.bottom - stroke - gap), 2f, 2f, paint)
        }
    }
}
