package com.mareana.launcher

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.MotionEvent
import androidx.core.graphics.PathParser
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws the "Soft Widgets" screen from avengers-launcher/soft.html.
 * Everything is laid out on a 370-wide design canvas and scaled to the real screen.
 * Static parts (shadows, icons, cards) are drawn once into a bitmap; live parts (time, wave, hands, astronaut) per frame.
 */
class SoftRenderer(var t: SoftTheme) {
    var s = 1f; var ox = 0f; var oy = 0f
    private val dy = FloatArray(4)           // extra vertical space handed to the 4 zones on tall screens
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    private val thin = Typeface.create("sans-serif-thin", Typeface.NORMAL)
    private val lightIt = Typeface.create("sans-serif-light", Typeface.ITALIC)
    private val italic = Typeface.create("sans-serif", Typeface.ITALIC)
    private val regular = Typeface.create("sans-serif", Typeface.NORMAL)
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val bold = Typeface.create("sans-serif", Typeface.BOLD)

    // ---- touch: astronaut hit test and chart scrubbing ----
    private var scrubbing = false
    private var scrubHour = -1f
    private var scrubEnd = 0L
    private var travelOrigin = 0L

    fun hitAstronaut(px: Float, py: Float): Boolean {
        val dx = (px - ox) / s; val dyy = (py - oy) / s - dy[1]
        return dx in 190f..360f && dyy in 394f..564f
    }

    private fun hourAt(dx: Float) = ((dx - 162f) / (332f - 162f) * 23f).coerceIn(0f, 23f)

    fun touch(action: Int, px: Float, py: Float, now: Long) {
        val dx = (px - ox) / s; val dyy = (py - oy) / s - dy[0]
        when (action) {
            MotionEvent.ACTION_DOWN -> if (dx in 146f..346f && dyy in 248f..340f) { scrubbing = true; scrubHour = hourAt(dx) }
            MotionEvent.ACTION_MOVE -> if (scrubbing) scrubHour = hourAt(dx)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (scrubbing) { scrubbing = false; scrubEnd = now; travelOrigin = now + 4000L }
        }
    }

    /** 0..1 while the astronaut is mid-jump, -1 otherwise (set by the scene). */
    var jumpT = -1f

    /** Name shown in the greeting (set from the app settings). Blank = greeting only. */
    var owner = "Fahad"

    val designW = 370f
    val designH = 798f  // 792 minus the 30px status area, which the system draws

    fun setLayout(viewW: Int, viewH: Int, top: Int, bottom: Int) {
        val availH = (viewH - top - bottom).toFloat()
        s = min(viewW / designW, availH / designH)
        val extra = max(0f, availH / s - designH)
        dy[0] = 0f; dy[1] = 36f + extra * 0.3f; dy[2] = 36f + extra * 0.65f; dy[3] = 36f + extra
        ox = (viewW - designW * s) / 2f
        oy = top - 30f * s
    }

    fun x(v: Float) = ox + v * s
    fun y(v: Float, g: Int = 0) = oy + (v + dy[g]) * s
    fun rect(l: Float, tp: Float, w: Float, h: Float, g: Int = 0) = RectF(x(l), y(tp, g), x(l + w), y(tp + h, g))
    private fun rr(r: RectF, rad: Float) = Path().apply { addRoundRect(r, rad * s, rad * s, Path.Direction.CW) }

    // ---------- soft-UI primitives ----------

    private fun resetPaint(): Paint { p.reset(); p.isAntiAlias = true; return p }

    private fun raisedPath(cv: Canvas, path: Path, d: Float = 7f, blur: Float = 14f) {
        resetPaint(); p.color = t.bg
        p.setShadowLayer(blur * s * 0.8f, -d * s, -d * s, t.s2); cv.drawPath(path, p)
        p.setShadowLayer(blur * s * 0.8f, d * s, d * s, t.s1); cv.drawPath(path, p)
        p.clearShadowLayer(); cv.drawPath(path, p)
    }

    fun raised(cv: Canvas, r: RectF, rad: Float, d: Float = 7f, blur: Float = 14f) = raisedPath(cv, rr(r, rad), d, blur)

    private fun insetWell(cv: Canvas, path: Path, bounds: RectF, d: Float, blur: Float) {
        resetPaint(); p.color = t.bg; cv.drawPath(path, p)
        cv.save(); cv.clipPath(path)
        val big = 200f * s
        val frame = Path().apply {
            addRect(bounds.left - big, bounds.top - big, bounds.right + big, bounds.bottom + big, Path.Direction.CW)
            addPath(path); fillType = Path.FillType.EVEN_ODD
        }
        resetPaint(); p.color = t.s1; p.setShadowLayer(blur * s * 0.8f, d * s, d * s, t.s1); cv.drawPath(frame, p)
        resetPaint(); p.color = t.s2; p.setShadowLayer(blur * s * 0.8f, -d * s, -d * s, t.s2); cv.drawPath(frame, p)
        cv.restore()
    }

    private fun darkCard(cv: Canvas, r: RectF, rad: Float) {
        val path = rr(r, rad)
        resetPaint(); p.color = t.dk
        p.setShadowLayer(13 * s * 0.8f, -6 * s, -6 * s, t.s2); cv.drawPath(path, p)
        p.setShadowLayer(13 * s * 0.8f, 6 * s, 6 * s, t.s1); cv.drawPath(path, p)
        resetPaint()
        p.shader = RadialGradient(r.left + r.width() * 0.3f, r.top + r.height() * 0.1f, max(r.width(), r.height()) * 1.1f, t.dk2, t.dk, Shader.TileMode.CLAMP)
        cv.drawPath(path, p)
        resetPaint(); p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * s; p.color = Color.argb(10, 255, 255, 255); cv.drawPath(path, p)
    }

    // ---------- svg helpers ----------

    private fun svg(d: String, left: Float, top: Float, k: Float): Path {
        val path = PathParser.createPathFromPathData(d)
        path.transform(Matrix().apply { setScale(k, k); postTranslate(left, top) })
        return path
    }

    /** Draws a 24x24 icon at design position (cx,cy) with design size `size`. */
    private fun icon(cv: Canvas, name: String, cx: Float, cy: Float, size: Float, g: Int = 0) {
        val k = size * s / 24f
        val l = x(cx) - size * s / 2f; val tp = y(cy, g) - size * s / 2f
        fun path(d: String) = svg(d, l, tp, k)
        fun fill(c: Int) { resetPaint(); p.color = c }
        fun stroke(c: Int, w: Float) { resetPaint(); p.style = Paint.Style.STROKE; p.color = c; p.strokeWidth = w * k; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND }
        fun circ(a: Float, b: Float, r: Float) = cv.drawCircle(l + a * k, tp + b * k, r * k, p)
        fun rrect(a: Float, b: Float, w: Float, h: Float, r: Float) = cv.drawRoundRect(RectF(l + a * k, tp + b * k, l + (a + w) * k, tp + (b + h) * k), r * k, r * k, p)
        when (name) {
            "msg" -> {
                fill(t.ink); cv.drawPath(path("M4 4h16a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H11l-5 4v-4H4a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z"), p)
                fill(t.bg); circ(8f, 10.5f, 1.3f); circ(12f, 10.5f, 1.3f); circ(16f, 10.5f, 1.3f)
            }
            "calc" -> {
                fill(t.ink); rrect(3f, 3f, 8f, 8f, 1.5f); rrect(13f, 3f, 8f, 8f, 1.5f); rrect(3f, 13f, 8f, 8f, 1.5f); rrect(13f, 13f, 8f, 8f, 1.5f)
                stroke(t.bg, 1.5f); cv.drawPath(path("M5 7h4M15 7h4M17 5v4M15.2 15.2l3.6 3.6M18.8 15.2l-3.6 3.6M5 16h4M5 18.5h4"), p)
            }
            "photo" -> {
                fill(t.ink); rrect(2.5f, 3.5f, 19f, 17f, 2.5f)
                fill(t.bg); circ(8.5f, 9f, 1.8f); cv.drawPath(path("M3 19l6-6 4 4 3-3 5 5z"), p)
            }
            "contact" -> {
                fill(t.ink); rrect(4f, 2.5f, 16f, 19f, 2.5f)
                fill(t.bg); circ(13f, 10f, 2.6f); cv.drawPath(path("M8.5 17.5c.6-2.4 2.3-3.4 4.5-3.4s3.9 1 4.5 3.4z"), p)
                stroke(t.ink, 1.7f); cv.drawPath(path("M2 7h3M2 12h3M2 17h3"), p)
            }
            "globe" -> {
                stroke(t.ink, 1.8f); circ(12f, 12f, 9f).also { p.style = Paint.Style.STROKE }
                cv.drawPath(path("M3 12h18M12 3c3 3 3 15 0 18M12 3c-3 3-3 15 0 18"), p)
            }
            "phone" -> {
                fill(t.ink); cv.drawPath(path("M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2z"), p)
                stroke(t.ink, 1.6f); cv.drawPath(path("M15 3.5a6 6 0 0 1 5.5 5.5M15 6.8a3 3 0 0 1 2.2 2.2"), p)
            }
            "camera" -> {
                fill(t.ink); cv.drawPath(path("M3 8h4l2-3h6l2 3h4v12H3z"), p)
                fill(t.bg); circ(12f, 13.5f, 4f); fill(t.ink); circ(12f, 13.5f, 2f)
            }
            "bolt" -> { fill(t.ne); cv.drawPath(path("M13 2L4 14h6l-1 8 9-12h-6z"), p) }
            "chev" -> { stroke(t.mu, 2f); cv.drawPath(path("M6 15l6-6 6 6"), p) }
        }
    }

    // ---------- text ----------

    private fun txt(cv: Canvas, str: String, xx: Float, base: Float, size: Float, color: Int, tf: Typeface,
                    ls: Float = 0f, align: Paint.Align = Paint.Align.LEFT, alpha: Int = 255) {
        resetPaint(); p.typeface = tf; p.textSize = size * s; p.color = color; p.alpha = alpha
        p.letterSpacing = ls; p.textAlign = align
        cv.drawText(str, xx, base, p)
    }

    private fun textW(str: String, size: Float, tf: Typeface): Float {
        resetPaint(); p.typeface = tf; p.textSize = size * s; return p.measureText(str) / s
    }

    // ---------- astronaut sprite ----------

    private fun drawAstronaut(cv: Canvas, x0: Float, y0: Float, k: Float) {
        val grad = LinearGradient(0f, 0f, 160f, 160f, Color.WHITE, 0xFFD5D9E6.toInt(), Shader.TileMode.CLAMP)
        val navy = 0xFF0B0E22.toInt(); val blue = 0xFF4AA8FF.toInt(); val pale = 0xFF9AD2FF.toInt()
        cv.save(); cv.translate(x0, y0); cv.scale(k, k); cv.rotate(14f, 80f, 80f)
        fun fillG(d: String) { resetPaint(); p.shader = grad; cv.drawPath(PathParser.createPathFromPathData(d), p) }
        fun strokeG(d: String, w: Float) { resetPaint(); p.shader = grad; p.style = Paint.Style.STROKE; p.strokeWidth = w; p.strokeCap = Paint.Cap.ROUND; cv.drawPath(PathParser.createPathFromPathData(d), p) }
        fun strokeC(d: String, w: Float, c: Int, a: Int = 255) { resetPaint(); p.style = Paint.Style.STROKE; p.strokeWidth = w; p.strokeCap = Paint.Cap.ROUND; p.color = c; p.alpha = a; cv.drawPath(PathParser.createPathFromPathData(d), p) }
        fun rect(l: Float, tp: Float, w: Float, h: Float, r: Float, c: Int, a: Int = 255) { resetPaint(); p.color = c; p.alpha = a; cv.drawRoundRect(RectF(l, tp, l + w, tp + h), r, r, p) }
        fun circle(cx: Float, cy: Float, r: Float, c: Int?) { resetPaint(); if (c == null) p.shader = grad else p.color = c; cv.drawCircle(cx, cy, r, p) }

        fillG("M50 98c-4-18 10-30 30-30s36 14 30 36c-3 12-16 22-34 22s-22-12-26-28z")
        rect(62f, 104f, 46f, 16f, 5f, navy); rect(68f, 108f, 18f, 3f, 1.5f, blue); rect(90f, 108f, 10f, 3f, 1.5f, blue, 153)
        strokeG("M104 92c16-4 30-18 38-32", 15f); circle(145f, 56f, 9f, 0xFFE8EBF4.toInt())
        strokeG("M60 124c-8 8-24 12-34 8", 15f); strokeG("M82 128c4 8 12 14 22 17", 15f); strokeC("M98 142l14 6", 8f, navy)
        circle(60f, 52f, 38f, null); circle(60f, 52f, 29f, navy)
        strokeC("M44 36c6-8 18-10 28-4", 2f, blue, 230); strokeC("M52 66l18-26", 1.6f, blue, 204)
        strokeC("M72 58l2 6M70 61l6 0", 1.6f, pale)
        rect(17f, 40f, 9f, 24f, 4.5f, blue); rect(94f, 40f, 9f, 24f, 4.5f, blue)
        cv.restore()
    }

    /** Astronaut with its drop shadow, as one bitmap (design box 150x150 plus margins). */
    fun buildAstronaut(): Bitmap {
        val m = 24f * s
        val size = (150f * s + 2 * m).toInt()
        val sprite = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        drawAstronaut(Canvas(sprite), m, m, 150f * s / 160f)
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val off = IntArray(2)
        val shadow = sprite.extractAlpha(Paint().apply { maskFilter = BlurMaskFilter(8f * s, BlurMaskFilter.Blur.NORMAL) }, off)
        c.drawBitmap(shadow, off[0] + 6f * s, off[1] + 8f * s, Paint().apply { color = t.s1 })
        c.drawBitmap(sprite, 0f, 0f, null)
        return out
    }

    // ---------- static screen ----------

    class State(val weekStart: Calendar, val selIdx: Int, val battery: Int, val charging: Boolean)

    fun drawStatic(cv: Canvas, st: State) {
        cv.drawColor(t.bg)

        // time / weekday / date on soft raised pills (like the calendar day pills)
        raised(cv, rect(14f, 44f, 80f, 86f), 15f, 5f, 10f)
        raised(cv, rect(106f, 44f, 80f, 86f), 15f, 5f, 10f)
        raised(cv, rect(14f, 144f, 92f, 34f), 15f, 3f, 6f)
        raised(cv, rect(114f, 144f, 72f, 34f), 15f, 3f, 6f)
        raised(cv, rect(14f, 190f, 172f, 34f), 15f, 3f, 6f)          // greeting pill

        // timing pill (well only; fill is live)
        raised(cv, rect(200f, 46f, 70f, 168f), 15f)
        val well = rect(210f, 56f, 50f, 148f)
        insetWell(cv, rr(well, 15f), well, 4f, 9f)

        drawCalendar(cv, st)

        // forecast card where the neon pill used to be (content is live)
        raised(cv, rect(14f, 236f, 342f, 112f), 15f)
        val wxWell = rect(146f, 248f, 200f, 92f)
        insetWell(cv, rr(wxWell, 15f), wxWell, 4f, 9f)

        // analog clock face
        val clk = rect(14f, 510f, 156f, 156f, 2)
        darkCard(cv, clk, 15f)
        drawFace(cv)
    }

    private fun drawCalendar(cv: Canvas, st: State) {
        val card = rect(12f, 330f, 346f, 178f, 1)
        val body = rr(card, 15f)
        val hole = Path().apply { addCircle(x(12f + 316f), y(330f + 192f, 1), 72f * s, Path.Direction.CW) }
        body.op(hole, Path.Op.DIFFERENCE)
        raisedPath(cv, body)

        val names = arrayOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT")
        val cal = st.weekStart.clone() as Calendar
        for (i in 0 until 7) {
            val cx = 26f + i * 46f + 21f
            val pill = rect(cx - 18f, 330f + 38f, 36f, 26f, 1)
            val sel = i == st.selIdx
            txt(cv, names[i], x(cx), y(330f + 18f, 1) + 10.2f * s, 11f, t.mu, regular, align = Paint.Align.CENTER)
            if (sel) {
                resetPaint(); p.color = t.dk
                p.setShadowLayer(6 * s * 0.8f, 3 * s, 3 * s, t.s1); cv.drawRoundRect(pill, 15 * s, 15 * s, p)
                p.clearShadowLayer(); cv.drawRoundRect(pill, 15 * s, 15 * s, p)
            } else raised(cv, pill, 15f, 3f, 6f)
            txt(cv, cal.get(Calendar.DAY_OF_MONTH).toString(), x(cx), pill.centerY() + 4.4f * s, 12.5f,
                if (sel) Color.WHITE else t.ink, regular, align = Paint.Align.CENTER)
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }

        // battery row
        val cy = 330f + 178f - 26f - 15f
        val bz = rect(26f, cy - 15f, 30f, 30f, 1)
        resetPaint(); p.color = t.dk; cv.drawRoundRect(bz, 15 * s, 15 * s, p)
        icon(cv, "bolt", 41f, cy, 17f, 1)
        val label = if (st.charging) "charging" else "stable"
        txt(cv, label, x(64f), y(cy, 1) + 3 * s, 8f, t.mu, regular)
        var nx = 64f + textW(label, 8f, regular) + 8f
        txt(cv, st.battery.toString(), x(nx), y(cy, 1) + 4.4f * s, 12f, t.ink, bold)
        nx += textW(st.battery.toString(), 12f, bold) + 8f
        // cells: 51x22 box with 2px border, 5 segments
        val box = rect(nx, cy - 11f, 51f, 22f, 1)
        resetPaint(); p.style = Paint.Style.STROKE; p.strokeWidth = 2 * s; p.color = t.ink
        cv.drawRoundRect(RectF(box.left + s, box.top + s, box.right - s, box.bottom - s), 5 * s, 5 * s, p)
        resetPaint(); p.color = t.ink
        cv.drawRoundRect(RectF(box.right + 2 * s, cy.let { y(it, 1) } - 4 * s, box.right + 5 * s, y(cy, 1) + 4 * s), s, s, p)
        val filled = Math.ceil(st.battery / 20.0).toInt().coerceIn(0, 5)
        for (i in 0 until 5) {
            val l = box.left + 4 * s + i * 9 * s
            resetPaint(); p.color = t.ink; p.alpha = if (i < filled) 255 else 38
            cv.drawRoundRect(RectF(l, box.top + 4 * s, l + 7 * s, box.bottom - 4 * s), s, s, p)
        }
    }

    private fun faceCenter() = x(14f + 78f) to y(510f + 78f, 2)

    private fun drawFace(cv: Canvas) {
        val (cx, cy) = faceCenter()
        for (layer in 0..1) {
            for (i in 0 until 60) {
                val a = i * 6 * PI / 180
                val major = i % 5 == 0
                val r1 = (if (major) 62f else 66f) * s; val r2 = 70f * s
                resetPaint(); p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.color = t.ne
                p.alpha = if (major) 255 else 153
                p.strokeWidth = (if (major) 2.4f else 1f) * s * (if (layer == 0) 2.2f else 1f)
                if (layer == 0) { p.alpha = 70; p.maskFilter = BlurMaskFilter(2.5f * s, BlurMaskFilter.Blur.NORMAL) }
                cv.drawLine(cx + (sin(a) * r1).toFloat(), cy - (cos(a) * r1).toFloat(), cx + (sin(a) * r2).toFloat(), cy - (cos(a) * r2).toFloat(), p)
            }
        }
        for (n in 1..12) {
            val a = n * 30 * PI / 180
            txt(cv, n.toString(), cx + (sin(a) * 50 * s).toFloat(), cy - (cos(a) * 50 * s).toFloat() + 3.6f * s, 10.5f, t.ne, regular, align = Paint.Align.CENTER)
        }
    }



    // ---------- rocket flying up into the sky beside the timing bar ----------

    private fun drawRocket(cv: Canvas, millis: Long) {
        val u = (millis % 5600L) / 5600f
        val px = 304f + 39f * u; val py = 205f - 185f * u                       // design coordinates, loops forever
        val fade = min(u / 0.1f, (1f - u) / 0.15f).coerceIn(0f, 1f)
        val navyD = 0xFF0B0E1C.toInt(); val blue = t.ne
        cv.saveLayerAlpha(null, (fade * 255).toInt())
        cv.save(); cv.translate(x(px), y(py)); cv.scale(s * 1.4f, s * 1.4f); cv.rotate(12f)

        fun glowStroke(w: Float, color: Int, blur: Float = 1.6f, draw: () -> Unit) {
            resetPaint(); p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = w * 2.2f; p.color = color; p.alpha = 110
            p.maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL); draw()
            resetPaint(); p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = w; p.color = color; draw()
        }
        // exhaust smoke
        for (i in 0 until 4) {
            resetPaint(); p.color = t.s1; p.alpha = (100 - i * 24).coerceAtLeast(0)
            p.maskFilter = BlurMaskFilter(2f, BlurMaskFilter.Blur.NORMAL)
            cv.drawCircle(sin(i * 1.9f + millis / 280f) * (1f + i * 0.5f), 36f + i * 11f, 3f + i * 1.1f, p)
        }
        // flame: glow, orange body, pale core, flickering, with sparkles drifting down
        val fl = 16f + 6f * sin(millis / 50f) + 2f * sin(millis / 23f)
        resetPaint(); p.color = 0xFFFFA63D.toInt(); p.alpha = 150; p.maskFilter = BlurMaskFilter(7f, BlurMaskFilter.Blur.NORMAL)
        cv.drawOval(RectF(-7f, 29f, 7f, 29f + fl * 1.7f), p)
        resetPaint(); p.color = 0xFFFF9A2B.toInt()
        cv.drawPath(Path().apply { moveTo(-5.5f, 29f); cubicTo(-7f, 29f + fl * 0.8f, -1.5f, 29f + fl * 1.5f, 0f, 29f + fl * 2f); cubicTo(1.5f, 29f + fl * 1.5f, 7f, 29f + fl * 0.8f, 5.5f, 29f); close() }, p)
        resetPaint(); p.color = 0xFFFFE08A.toInt()
        cv.drawPath(Path().apply { moveTo(-2.8f, 29f); cubicTo(-3.2f, 29f + fl * 0.6f, -0.6f, 29f + fl * 1.0f, 0f, 29f + fl * 1.2f); cubicTo(0.6f, 29f + fl * 1.0f, 3.2f, 29f + fl * 0.6f, 2.8f, 29f); close() }, p)
        for (i in 0 until 4) {
            val ph = ((millis + i * 260L) % 1100L) / 1100f
            resetPaint(); p.color = 0xFFFFD36B.toInt(); p.alpha = (255 * sin(PI * ph)).toInt().coerceIn(0, 255)
            cv.drawCircle(-9f + i * 5.5f + sin(i * 2f) * 2f, 38f + ph * 26f, 0.8f + (i % 2) * 0.5f, p)
        }

        // orbit swoosh behind the hull
        cv.save(); cv.rotate(-28f, 0f, -2f)
        val orbit = RectF(-27f, -11.5f, 27f, 7.5f)
        glowStroke(0.8f, blue, 2.2f) { cv.drawArc(orbit, 200f, 250f, false, p) }
        resetPaint(); p.style = Paint.Style.STROKE; p.strokeWidth = 0.7f; p.color = Color.WHITE; p.alpha = 230; p.strokeCap = Paint.Cap.ROUND
        cv.drawArc(orbit, 200f, 250f, false, p)
        cv.restore()
        // twinkling four-point stars
        fun star(cx: Float, cy: Float, r: Float, a: Int) {
            resetPaint(); p.color = Color.WHITE; p.alpha = a.coerceIn(0, 255)
            cv.drawPath(Path().apply { moveTo(cx, cy - r); quadTo(cx, cy, cx + r, cy); quadTo(cx, cy, cx, cy + r); quadTo(cx, cy, cx - r, cy); quadTo(cx, cy, cx, cy - r); close() }, p)
        }
        star(-21f, -20f, 2.6f, (140 + 115 * sin(millis / 380f)).toInt())
        star(22f, -29f, 2.1f, (140 - 115 * sin(millis / 470f)).toInt())
        star(24f, 14f, 1.8f, 170)

        // fins: dark navy with a neon edge
        val finFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(-23f, 3f, -9f, 28f, 0xFF2A3150.toInt(), navyD, Shader.TileMode.CLAMP) }
        cv.drawPath(Path().apply { moveTo(-9f, 3f); lineTo(-23f, 19f); lineTo(-23f, 28f); lineTo(-9f, 21f); close() }, finFill)
        val finFill2 = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(23f, 3f, 9f, 28f, 0xFF2A3150.toInt(), navyD, Shader.TileMode.CLAMP) }
        cv.drawPath(Path().apply { moveTo(9f, 3f); lineTo(23f, 19f); lineTo(23f, 28f); lineTo(9f, 21f); close() }, finFill2)
        glowStroke(1f, blue) { cv.drawLine(-22f, 27f, -10f, 20.5f, p) }
        glowStroke(1f, blue) { cv.drawLine(22f, 27f, 10f, 20.5f, p) }

        // engine bell with a neon ring
        resetPaint(); p.color = 0xFF0D1124.toInt()
        cv.drawPath(Path().apply { moveTo(-6f, 22f); lineTo(6f, 22f); lineTo(8f, 29f); lineTo(-8f, 29f); close() }, p)
        glowStroke(1f, blue) { cv.drawOval(RectF(-8f, 26.9f, 8f, 31.1f), p) }

        // hull: ogive silhouette with a white body and a dark nose cone
        val hull = Path().apply { moveTo(0f, -38f); cubicTo(5f, -31f, 9f, -22f, 9f, -9f); lineTo(9f, 23f); lineTo(-9f, 23f); lineTo(-9f, -9f); cubicTo(-9f, -22f, -5f, -31f, 0f, -38f); close() }
        resetPaint(); p.shader = LinearGradient(-9f, 0f, 9f, 0f, intArrayOf(0xFFFFFFFF.toInt(), 0xFFEEF1F8.toInt(), 0xFFA9B3CC.toInt()), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        p.setShadowLayer(5f, 2f, 3f, t.s1); cv.drawPath(hull, p)
        cv.save(); cv.clipRect(-12f, -40f, 12f, -17f)
        resetPaint(); p.shader = LinearGradient(-9f, 0f, 9f, 0f, intArrayOf(0xFF2C3354.toInt(), 0xFF12162A.toInt(), 0xFF05070F.toInt()), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        cv.drawPath(hull, p); cv.restore()
        glowStroke(0.9f, blue) { cv.drawPath(Path().apply { moveTo(-8.9f, -17.4f); quadTo(0f, -14.6f, 8.9f, -17.4f) }, p) }
        // panel seams, slit and vent
        resetPaint(); p.style = Paint.Style.STROKE; p.strokeWidth = 0.5f; p.color = 0xFF9AA3BD.toInt(); p.alpha = 140
        cv.drawPath(Path().apply { moveTo(-9f, -13f); quadTo(0f, -11f, 9f, -13f); moveTo(-9f, 5f); lineTo(9f, 5f); moveTo(-6f, 5f); lineTo(-6f, 16f); moveTo(6f, -13f); lineTo(6f, 5f) }, p)
        resetPaint(); p.color = blue; p.alpha = 230; cv.drawRoundRect(RectF(-3.5f, 7.8f, 3.5f, 9.1f), 0.65f, 0.65f, p)
        resetPaint(); p.color = 0xFF12172A.toInt(); cv.drawRoundRect(RectF(-8f, 14f, 8f, 16.8f), 1.2f, 1.2f, p)

        // porthole: neon ring, deep-space glass with stars, reflection
        glowStroke(1.7f, blue, 2f) { cv.drawCircle(0f, -5f, 7.4f, p) }
        resetPaint(); p.shader = RadialGradient(-2.3f, -6.7f, 7.5f, 0xFF27346B.toInt(), 0xFF070A1C.toInt(), Shader.TileMode.CLAMP); cv.drawCircle(0f, -5f, 5.8f, p)
        resetPaint(); p.color = 0xFFA8E6FF.toInt(); cv.drawCircle(-1.5f, -3f, 0.3f, p); cv.drawCircle(1.8f, -4.5f, 0.25f, p); cv.drawCircle(0.4f, -1.5f, 0.3f, p)
        resetPaint(); p.style = Paint.Style.STROKE; p.strokeWidth = 1f; p.color = Color.WHITE; p.alpha = 150; p.strokeCap = Paint.Cap.ROUND
        cv.drawArc(RectF(-4.6f, -9.6f, 4.6f, -0.4f), 205f, 65f, false, p)
        cv.restore(); cv.restore()
    }

    // ---------- floating neon planet with an orbiting satellite (fills the empty lower right) ----------

    private fun drawPlanet(cv: Canvas, millis: Long) {
        val cx = x(282f)
        val cy = y(668f, 2) + sin(2 * PI * (millis % 5000L) / 5000f).toFloat() * 4f * s
        val r = 38f * s
        val ring = RectF(cx - 70f * s, cy - 16f * s, cx + 70f * s, cy + 16f * s)
        fun ringArc(start: Float, sweep: Float) {
            for ((blur, w) in listOf(6f to 3.2f, 0f to 1.7f)) {
                resetPaint(); p.style = Paint.Style.STROKE; p.color = t.ne; p.strokeWidth = w * s; p.strokeCap = Paint.Cap.ROUND
                if (blur > 0) p.maskFilter = BlurMaskFilter(blur * s, BlurMaskFilter.Blur.NORMAL)
                cv.drawArc(ring, start, sweep, false, p)
            }
        }
        val ang = 2 * PI * (millis % 7000L) / 7000f
        val ex = (cos(ang) * 70f * s).toFloat(); val ey = (sin(ang) * 16f * s).toFloat()
        fun satellite() {
            cv.save(); cv.rotate(-20f, cx, cy)
            for ((blur, rad) in listOf(7f to 5f, 0f to 3f)) {
                resetPaint(); p.color = t.ne2; if (blur > 0) p.maskFilter = BlurMaskFilter(blur * s, BlurMaskFilter.Blur.NORMAL)
                cv.drawCircle(cx + ex, cy + ey, rad * s, p)
            }
            cv.restore()
        }
        cv.save(); cv.rotate(-20f, cx, cy); ringArc(180f, 180f); cv.restore()
        if (ey < 0) satellite()
        resetPaint(); p.color = t.dk
        p.setShadowLayer(13 * s * 0.8f, -6 * s, -6 * s, t.s2); cv.drawCircle(cx, cy, r, p)
        p.setShadowLayer(13 * s * 0.8f, 6 * s, 6 * s, t.s1); cv.drawCircle(cx, cy, r, p)
        resetPaint(); p.shader = RadialGradient(cx - r * 0.4f, cy - r * 0.5f, r * 1.6f, t.dk2, t.dk, Shader.TileMode.CLAMP); cv.drawCircle(cx, cy, r, p)
        cv.save(); cv.clipPath(Path().apply { addCircle(cx, cy, r, Path.Direction.CW) })
        for ((dyy, a) in listOf(-14f to 70, 2f to 110, 17f to 60)) {
            resetPaint(); p.style = Paint.Style.STROKE; p.color = t.ne; p.alpha = a; p.strokeWidth = 1.4f * s; p.strokeCap = Paint.Cap.ROUND
            cv.drawPath(Path().apply { moveTo(cx - r, cy + dyy * s); quadTo(cx, cy + (dyy + 10f) * s, cx + r, cy + dyy * s) }, p)
        }
        cv.restore()
        cv.save(); cv.rotate(-20f, cx, cy); ringArc(0f, 180f); cv.restore()
        if (ey >= 0) satellite()
    }

    // ---------- 3D forecast: current temperature + the whole day's curve ----------

    private fun mix(a: Int, b: Int, f: Float): Int {
        fun ch(sh: Int) = ((a shr sh and 255) * (1 - f) + (b shr sh and 255) * f).toInt()
        return Color.rgb(ch(16), ch(8), ch(0))
    }

    private var skyCur: Sky? = null
    private var skyPrev: Sky? = null
    private var skyChangeAt = 0L

    private fun wxName(code: Int) = when (code) {
        0 -> "Clear"; 1 -> "Mostly clear"; 2 -> "Partly cloudy"; 3 -> "Cloudy"; 45, 48 -> "Fog"
        in 51..57 -> "Drizzle"; in 61..67, in 80..82 -> "Rain"; in 71..77, 85, 86 -> "Snow"; in 95..99 -> "Thunderstorm"; else -> ""
    }

    private fun fmtClock(minute: Int): String {
        val h = (minute / 60) % 24; val m = minute % 60
        return "%d:%02d %s".format(if (h % 12 == 0) 12 else h % 12, m, if (h < 12) "AM" else "PM")
    }

    private fun drawForecast(cv: Canvas, now: Calendar, millis: Long, wx: WeatherRepo.Data?) {
        if (wx == null) {
            txt(cv, "Forecast", x(30f), y(288f), 12f, t.ink, medium)
            txt(cv, "Open the app once", x(30f), y(304f), 8.5f, t.mu, regular)
            txt(cv, "and allow location", x(30f), y(316f), 8.5f, t.mu, regular)
            return
        }
        val temps = wx.temps
        val hi = temps.maxOrNull()!!; val lo = temps.minOrNull()!!
        val span = max(1f, hi - lo)
        val nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val isDay = nowMin in wx.sunrise until wx.sunset

        // left: city, 3D icon, temperature, condition, high / low
        txt(cv, wx.city.uppercase().take(12), x(28f), y(256f), 7f, t.mu, medium, ls = 0.12f)
        drawWxIcon(cv, wx.code, isDay, x(46f), y(292f), 14f * s, millis)
        txt(cv, "${Math.round(wx.cur)}°", x(68f), y(304f), 30f, t.ink, thin, ls = -0.02f)
        txt(cv, wxName(wx.code), x(70f), y(318f), 8f, t.mu, regular)
        txt(cv, "H ${Math.round(hi)}°  L ${Math.round(lo)}°", x(28f), y(334f), 7.5f, t.mu, regular, ls = 0.03f)

        // the ball travels very slowly from 12am to now (90 s), rests there (15 s), then starts over.
        // Press and drag on the chart to scrub it yourself; it resumes 4 s after you let go.
        val scrubActive = scrubbing || (scrubHour >= 0f && millis - scrubEnd < 4000L)
        if (!scrubActive) scrubHour = -1f
        val cyc = (max(0L, millis - travelOrigin) % 105000L) / 90000f
        val prog = cyc.coerceIn(0f, 1f)                              // steady pace, no fast middle
        val hfNow = (now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60f).coerceIn(0f, 23f)
        val hb = if (scrubActive) scrubHour else hfNow * prog
        val ballMin = (hb * 60f).toInt()
        val codeAt = if (wx.codes.size >= 24) wx.codes[hb.toInt().coerceIn(0, 23)] else wx.code

        // scene behind the chart follows the time under the ball (cross-fades when it changes)
        val wellR = rect(146f, 248f, 200f, 92f)
        val wellPath = rr(wellR, 15f)
        val sky = skyFor(codeAt, ballMin, wx.sunrise, wx.sunset)
        if (sky != skyCur) { skyPrev = skyCur; skyCur = sky; skyChangeAt = millis }
        val fa = ((millis - skyChangeAt) / 600f).coerceIn(0f, 1f)
        cv.save(); cv.clipPath(wellPath)
        val pv = skyPrev
        if (pv != null && fa < 1f) {
            drawSky(cv, wellR, pv, codeAt, ballMin, wx.sunrise, wx.sunset, millis)
            cv.saveLayerAlpha(wellR, (fa * 255).toInt()); drawSky(cv, wellR, sky, codeAt, ballMin, wx.sunrise, wx.sunset, millis); cv.restore()
        } else drawSky(cv, wellR, sky, codeAt, ballMin, wx.sunrise, wx.sunset, millis)
        cv.restore()
        insetShade(cv, wellPath, wellR, 4f, 9f)
        val lightText = sky == Sky.NIGHT || sky == Sky.RAIN || sky == Sky.THUNDER || sky == Sky.SUNSET
        val txMain = if (lightText) Color.WHITE else t.ink
        val txSoft = if (lightText) 0xCCFFFFFF.toInt() else t.mu

        val hrs = intArrayOf(0, 3, 6, 9, 12, 15, 18, 21, 23)
        val vals = FloatArray(hrs.size) { temps[hrs[it]] }
        val vHi = vals.maxOrNull()!!; val vLo = vals.minOrNull()!!; val vSpan = max(1f, vHi - vLo)
        val x0 = 162f; val x1 = 332f; val top = 276f; val bot = 316f
        fun px(hour: Float) = x(x0 + (x1 - x0) * hour / 23f)
        fun py(v: Float) = y(bot - (v - vLo) / vSpan * (bot - top))
        val pts = hrs.indices.map { px(hrs[it].toFloat()) to py(vals[it]) }
        fun ctl(i: Int): List<Float> {       // cubic control points for segment i -> i+1 (Catmull-Rom)
            val p0 = pts[max(i - 1, 0)]; val p1 = pts[i]; val p2 = pts[i + 1]; val p3 = pts[min(i + 2, pts.size - 1)]
            return listOf(p1.first + (p2.first - p0.first) / 6f, p1.second + (p2.second - p0.second) / 6f,
                p2.first - (p3.first - p1.first) / 6f, p2.second - (p3.second - p1.second) / 6f)
        }
        val line = Path().apply {
            moveTo(pts[0].first, pts[0].second)
            for (i in 0 until pts.size - 1) { val c = ctl(i); cubicTo(c[0], c[1], c[2], c[3], pts[i + 1].first, pts[i + 1].second) }
        }
        fun stroke(w: Float, col: Int, dx: Float = 0f, dy: Float = 0f, blur: Float = 0f, alpha: Int = 255) {
            cv.save(); cv.translate(dx * s, dy * s)
            resetPaint(); p.style = Paint.Style.STROKE; p.strokeWidth = w * s; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND; p.color = col; p.alpha = alpha
            if (blur > 0) p.maskFilter = BlurMaskFilter(blur * s, BlurMaskFilter.Blur.NORMAL)
            cv.drawPath(line, p); cv.restore()
        }
        fun tube() {
            stroke(6.4f, t.s1, 2.4f, 3f, 2.6f, 200)      // shadow, bottom-right
            stroke(6.4f, t.s2, -1.8f, -1.8f, 1.6f)       // highlight, top-left
            stroke(5.4f, t.bg)                           // the raised tube
            stroke(5.4f, t.s1, 0f, 0.9f, 1.4f, 70)       // underside shading
            stroke(1.1f, t.s1, 0f, 0.3f, 0f, 120)        // groove along the centre
            stroke(1.2f, t.s2, 0f, -1.3f, 0f, 200)       // glint on top
        }
        var seg = 0; for (i in 0 until hrs.size - 1) if (hb >= hrs[i]) seg = i
        val u = (hb - hrs[seg]) / (hrs[seg + 1] - hrs[seg]).toFloat()
        val c = ctl(seg); val a0 = pts[seg]; val a1 = pts[seg + 1]; val iu = 1 - u
        val mx = iu * iu * iu * a0.first + 3 * iu * iu * u * c[0] + 3 * iu * u * u * c[2] + u * u * u * a1.first
        val my = iu * iu * iu * a0.second + 3 * iu * iu * u * c[1] + 3 * iu * u * u * c[3] + u * u * u * a1.second

        for ((h6, lbl) in listOf(0 to "12a", 6 to "6a", 12 to "12p", 18 to "6p")) {
            resetPaint(); p.style = Paint.Style.STROKE; p.strokeWidth = s; p.color = txSoft; p.alpha = 50
            cv.drawLine(px(h6.toFloat()), y(top - 14f), px(h6.toFloat()), y(bot + 4f), p)
            txt(cv, lbl, px(h6.toFloat()), y(334f), 6.5f, txSoft, regular, align = Paint.Align.CENTER)
        }
        cv.save(); cv.clipPath(wellPath)
        cv.save(); cv.clipRect(wellR.left, wellR.top, mx, wellR.bottom); tube(); cv.restore()                      // travelled: solid
        cv.save(); cv.clipRect(mx, wellR.top, wellR.right, wellR.bottom); cv.saveLayerAlpha(null, 80); tube(); cv.restore(); cv.restore()   // ahead: faint
        cv.restore()
        for (i in hrs.indices) {
            val past = hrs[i] <= hb
            resetPaint(); p.color = t.bg; p.alpha = if (past) 255 else 110; p.setShadowLayer(3f * s, 1.5f * s, 2f * s, t.s1); cv.drawCircle(pts[i].first, pts[i].second, 3.2f * s, p)
            if (hrs[i] % 6 == 0 || hrs[i] == 23) txt(cv, "${Math.round(vals[i])}°", pts[i].first, pts[i].second + 11f * s, 7.5f, txMain, medium, align = Paint.Align.CENTER, alpha = if (past) 255 else 150)
        }
        // the ball
        resetPaint(); p.color = t.dk; p.setShadowLayer(4f * s, 2f * s, 2.5f * s, t.s1); cv.drawCircle(mx, my, 5.2f * s, p)
        resetPaint(); p.shader = RadialGradient(mx - 1.6f * s, my - 2f * s, 7f * s, t.ne2, t.dk, Shader.TileMode.CLAMP); cv.drawCircle(mx, my, 4.5f * s, p)
        // time + temperature bubble that rides with it
        val i0 = hb.toInt().coerceIn(0, 22); val fr = hb - i0
        val vAt = temps[i0] * (1 - fr) + temps[i0 + 1] * fr
        val label = "${fmtClock(ballMin)}  ${Math.round(vAt)}°"
        val bw = (textW(label, 7.5f, medium) + 12f) * s; val bh = 14f * s
        val bx = mx.coerceIn(wellR.left + bw / 2 + 4 * s, wellR.right - bw / 2 - 4 * s)
        var btop = my - 9f * s - bh
        if (btop < wellR.top + 3 * s) btop = my + 10f * s
        val br = RectF(bx - bw / 2, btop, bx + bw / 2, btop + bh)
        resetPaint(); p.color = t.dk; p.setShadowLayer(3f * s, 1.5f * s, 2f * s, t.s1); cv.drawRoundRect(br, 7f * s, 7f * s, p)
        txt(cv, label, bx, btop + bh - 4f * s, 7.5f, t.ne2, medium, align = Paint.Align.CENTER)
    }

    // ---------- weather scene behind the chart ----------

    private enum class Sky { SUNRISE, DAY, SUNSET, NIGHT, CLOUD, RAIN, THUNDER, SNOW, FOG }

    private fun skyFor(code: Int, nowMin: Int, rise: Int, set: Int): Sky = when {
        code in 95..99 -> Sky.THUNDER
        code in 51..67 || code in 80..82 -> Sky.RAIN
        code in 71..77 || code == 85 || code == 86 -> Sky.SNOW
        code == 45 || code == 48 -> Sky.FOG
        Math.abs(nowMin - rise) <= 50 -> Sky.SUNRISE
        Math.abs(nowMin - set) <= 50 -> Sky.SUNSET
        nowMin < rise || nowMin >= set -> Sky.NIGHT
        code == 3 -> Sky.CLOUD
        else -> Sky.DAY
    }

    private fun insetShade(cv: Canvas, path: Path, bounds: RectF, d: Float, blur: Float) {
        cv.save(); cv.clipPath(path)
        val big = 200f * s
        val frame = Path().apply {
            addRect(bounds.left - big, bounds.top - big, bounds.right + big, bounds.bottom + big, Path.Direction.CW)
            addPath(path); fillType = Path.FillType.EVEN_ODD
        }
        resetPaint(); p.color = t.s1; p.setShadowLayer(blur * s * 0.8f, d * s, d * s, t.s1); cv.drawPath(frame, p)
        resetPaint(); p.color = t.s2; p.setShadowLayer(blur * s * 0.8f, -d * s, -d * s, t.s2); cv.drawPath(frame, p)
        cv.restore()
    }

    private fun drawSky(cv: Canvas, r: RectF, sky: Sky, code: Int, nowMin: Int, rise: Int, set: Int, millis: Long) {
        val w = r.width(); val h = r.height()
        val (c1, c2) = when (sky) {
            Sky.SUNRISE -> 0xFFFFD9A8.toInt() to 0xFFFF8F6B.toInt()
            Sky.DAY -> 0xFF9CD3FF.toInt() to 0xFFE6F5FF.toInt()
            Sky.SUNSET -> 0xFF5B4FA8.toInt() to 0xFFFF8A5C.toInt()
            Sky.NIGHT -> 0xFF0A0D24.toInt() to 0xFF1D2552.toInt()
            Sky.CLOUD -> 0xFFB4BCCB.toInt() to 0xFFDDE2EB.toInt()
            Sky.RAIN -> 0xFF5E6881.toInt() to 0xFF8C97AD.toInt()
            Sky.THUNDER -> 0xFF2A3040.toInt() to 0xFF4C566C.toInt()
            Sky.SNOW -> 0xFFC8D3E4.toInt() to 0xFFEEF3FA.toInt()
            Sky.FOG -> 0xFFC3C9D4.toInt() to 0xFFE3E6EC.toInt()
        }
        resetPaint(); p.shader = LinearGradient(0f, r.top, 0f, r.bottom, c1, c2, Shader.TileMode.CLAMP); cv.drawRect(r, p)

        fun glowSun(cx: Float, cy: Float, rad: Float, core: Int) {
            resetPaint(); p.color = 0xFFFFC46B.toInt(); p.alpha = 130; p.maskFilter = BlurMaskFilter(rad * 1.1f, BlurMaskFilter.Blur.NORMAL); cv.drawCircle(cx, cy, rad * 1.7f, p)
            resetPaint(); p.shader = RadialGradient(cx - rad * .3f, cy - rad * .3f, rad * 1.4f, 0xFFFFF3C4.toInt(), core, Shader.TileMode.CLAMP); cv.drawCircle(cx, cy, rad, p)
        }
        fun cloudBlob(cx: Float, cy: Float, rad: Float, col: Int, a: Int) {
            resetPaint(); p.color = col; p.alpha = a
            cv.drawCircle(cx - rad * .6f, cy + rad * .1f, rad * .5f, p); cv.drawCircle(cx, cy - rad * .15f, rad * .65f, p)
            cv.drawCircle(cx + rad * .65f, cy + rad * .08f, rad * .48f, p); cv.drawRoundRect(RectF(cx - rad * 1.1f, cy + rad * .05f, cx + rad * 1.15f, cy + rad * .6f), rad * .3f, rad * .3f, p)
        }
        fun drift(i: Int, speed: Float) = r.left - 30 * s + ((millis * speed / 1000f * s + i * w * .45f) % (w + 60 * s))
        fun rain(n: Int, alpha: Int) {
            for (i in 0 until n) {
                val ph = ((millis / 650f) + i * 0.137f) % 1f
                val rx = r.left + ((i * 53) % 100) / 100f * (w + 14 * s) - ph * 7 * s
                val ry = r.top + ph * (h + 8 * s) - 4 * s
                resetPaint(); p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f * s; p.strokeCap = Paint.Cap.ROUND; p.color = Color.WHITE; p.alpha = alpha
                cv.drawLine(rx, ry, rx - 2.5f * s, ry + 7 * s, p)
            }
        }
        when (sky) {
            Sky.SUNRISE -> {
                val k = ((nowMin - (rise - 50)) / 100f).coerceIn(0f, 1f)                 // sun climbs over the horizon
                glowSun(r.left + w * 0.2f, r.bottom + 8 * s - k * 24 * s, 11 * s, 0xFFFFA24A.toInt())
                resetPaint(); p.color = 0xFFC9603E.toInt(); p.alpha = 90; cv.drawRect(r.left, r.bottom - 7 * s, r.right, r.bottom, p)
            }
            Sky.SUNSET -> {
                val k = ((nowMin - (set - 50)) / 100f).coerceIn(0f, 1f)                  // sun sinks
                glowSun(r.right - w * 0.2f, r.bottom - 18 * s + k * 24 * s, 11 * s, 0xFFFF7A3D.toInt())
                resetPaint(); p.color = 0xFF2B1F4F.toInt(); p.alpha = 110; cv.drawRect(r.left, r.bottom - 7 * s, r.right, r.bottom, p)
            }
            Sky.DAY -> {
                glowSun(r.right - 26 * s, r.top + 17 * s, 10 * s, 0xFFFFB347.toInt())
                if (code == 2) { cloudBlob(drift(0, 7f), r.top + h * .26f, 9 * s, Color.WHITE, 230); cloudBlob(drift(1, 5f), r.top + h * .6f, 7 * s, Color.WHITE, 200) }
            }
            Sky.NIGHT -> {
                for (i in 0 until 16) {
                    val sx = r.left + ((i * 71) % 100) / 100f * w; val sy = r.top + ((i * 37) % 80) / 100f * h
                    val a = (0.3f + 0.7f * sin(millis / (400f + i * 37f) + i)).coerceIn(0f, 1f)
                    resetPaint(); p.color = 0xFFFFF6D0.toInt(); p.alpha = (a * 230).toInt(); cv.drawCircle(sx, sy, (0.7f + (i % 3) * 0.4f) * s, p)
                }
                val mx0 = r.right - 22 * s; val my0 = r.top + 14 * s
                val cres = Path().apply { addCircle(mx0, my0, 7 * s, Path.Direction.CW) }
                cres.op(Path().apply { addCircle(mx0 + 3 * s, my0 - 2.5f * s, 6 * s, Path.Direction.CW) }, Path.Op.DIFFERENCE)
                resetPaint(); p.color = 0xFFFFF0B8.toInt(); cv.drawPath(cres, p)
                if (code >= 2) { cloudBlob(drift(0, 5f), r.top + h * .24f, 9 * s, 0xFF2C3568.toInt(), 200); cloudBlob(drift(1, 4f), r.top + h * .62f, 7 * s, 0xFF232B58.toInt(), 190) }
            }
            Sky.CLOUD -> { for (i in 0 until 5) cloudBlob(drift(i, 6f + i * 2f), r.top + h * (0.14f + (i * 0.21f) % 0.72f), (8 + i % 2 * 3) * s, Color.WHITE, 215) }
            Sky.FOG -> {
                for (i in 0 until 4) {
                    resetPaint(); p.color = Color.WHITE; p.alpha = 150; p.maskFilter = BlurMaskFilter(5 * s, BlurMaskFilter.Blur.NORMAL)
                    val off = ((millis / 60f * s + i * 40 * s) % (w * 0.6f))
                    cv.drawRoundRect(RectF(r.left - 30 * s + off, r.top + (12 + i * 20) * s, r.left + w * 0.7f + off, r.top + (24 + i * 20) * s), 5 * s, 5 * s, p)
                }
            }
            Sky.RAIN -> { for (i in 0 until 3) cloudBlob(drift(i, 4f), r.top + 4 * s, 11 * s, 0xFF4A5368.toInt(), 235); rain(26, 150) }
            Sky.THUNDER -> {
                for (i in 0 until 3) cloudBlob(drift(i, 4f), r.top + 4 * s, 11 * s, 0xFF1E2330.toInt(), 245)
                rain(30, 120)
                val cyc = millis / 4200L; val ph = millis % 4200L
                val flash = when { ph < 90 -> 1f - ph / 90f; ph in 200..290 -> 0.8f * (1f - (ph - 200) / 90f); else -> 0f }
                if (flash > 0f) {
                    resetPaint(); p.color = Color.WHITE; p.alpha = (flash * 140).toInt(); cv.drawRect(r, p)
                    val bx = r.left + (((cyc * 37) % 60) + 20) / 100f * w
                    val bolt = Path().apply {
                        val k = h / 56f
                        moveTo(bx, r.top + 6 * s * k); lineTo(bx - 5 * s, r.top + 22 * s * k); lineTo(bx + 1 * s, r.top + 22 * s * k)
                        lineTo(bx - 7 * s, r.top + 44 * s * k); lineTo(bx + 4 * s, r.top + 27 * s * k); lineTo(bx - 2 * s, r.top + 27 * s * k); lineTo(bx + 5 * s, r.top + 6 * s * k); close()
                    }
                    resetPaint(); p.color = 0xFFFFF3A0.toInt(); p.alpha = (flash * 255).toInt(); p.maskFilter = BlurMaskFilter(3 * s, BlurMaskFilter.Blur.NORMAL); cv.drawPath(bolt, p)
                    resetPaint(); p.color = Color.WHITE; p.alpha = (flash * 255).toInt(); cv.drawPath(bolt, p)
                }
            }
            Sky.SNOW -> {
                for (i in 0 until 22) {
                    val ph = ((millis / 2600f) + i * 0.173f) % 1f
                    val fx = r.left + ((i * 47) % 100) / 100f * w + sin(millis / 500f + i) * 3 * s
                    val fy = r.top + ph * (h + 6 * s) - 3 * s
                    resetPaint(); p.color = Color.WHITE; p.alpha = 230; cv.drawCircle(fx, fy, (1f + (i % 3) * 0.5f) * s, p)
                }
            }
        }
    }

    /** Small 3D weather glyphs: shaded spheres and layered clouds. r is the icon radius in pixels. */
    private fun drawWxIcon(cv: Canvas, code: Int, isDay: Boolean, cx: Float, cy: Float, r: Float, millis: Long) {
        fun sphere(x0: Float, y0: Float, rad: Float, c1: Int, c2: Int) {
            resetPaint(); p.shader = RadialGradient(x0 - rad * .35f, y0 - rad * .4f, rad * 1.5f, c1, c2, Shader.TileMode.CLAMP); cv.drawCircle(x0, y0, rad, p)
        }
        fun sun(x0: Float, y0: Float, rad: Float) {
            resetPaint(); p.color = 0xFFFFB347.toInt(); p.alpha = 120; p.maskFilter = BlurMaskFilter(rad * .6f, BlurMaskFilter.Blur.NORMAL); cv.drawCircle(x0, y0, rad * 1.3f, p)
            val rot = (millis % 12000L) / 12000f * 360f
            for (i in 0 until 8) {
                val a = Math.toRadians((i * 45f + rot).toDouble())
                resetPaint(); p.style = Paint.Style.STROKE; p.strokeWidth = rad * .16f; p.strokeCap = Paint.Cap.ROUND; p.color = 0xFFFFD36B.toInt()
                cv.drawLine(x0 + (cos(a) * rad * 1.3f).toFloat(), y0 + (sin(a) * rad * 1.3f).toFloat(), x0 + (cos(a) * rad * 1.65f).toFloat(), y0 + (sin(a) * rad * 1.65f).toFloat(), p)
            }
            sphere(x0, y0, rad, 0xFFFFE9A0.toInt(), 0xFFFF9A3D.toInt())
        }
        fun moon(x0: Float, y0: Float, rad: Float) {
            sphere(x0, y0, rad, 0xFFFBF8EE.toInt(), 0xFF9C98B4.toInt())
            resetPaint(); p.color = 0xFF7E7A98.toInt(); p.alpha = 70
            cv.drawCircle(x0 + rad * .3f, y0 - rad * .2f, rad * .22f, p); cv.drawCircle(x0 - rad * .25f, y0 + rad * .3f, rad * .3f, p); cv.drawCircle(x0 + rad * .35f, y0 + rad * .4f, rad * .14f, p)
        }
        fun cloud(x0: Float, y0: Float, rad: Float) {
            val c = Path().apply {
                addCircle(x0 - rad * .55f, y0 + rad * .1f, rad * .5f, Path.Direction.CW); addCircle(x0 + rad * .05f, y0 - rad * .22f, rad * .66f, Path.Direction.CW)
                addCircle(x0 + rad * .66f, y0 + rad * .06f, rad * .46f, Path.Direction.CW)
                addRoundRect(RectF(x0 - rad * 1.05f, y0 + rad * .02f, x0 + rad * 1.12f, y0 + rad * .56f), rad * .27f, rad * .27f, Path.Direction.CW)
            }
            resetPaint(); p.shader = LinearGradient(0f, y0 - rad * .9f, 0f, y0 + rad * .6f, Color.WHITE, 0xFFB7BFD8.toInt(), Shader.TileMode.CLAMP)
            p.setShadowLayer(rad * .4f, 0f, rad * .25f, 0x66000000); cv.drawPath(c, p)
        }
        fun night(x0: Float, y0: Float, rad: Float, withCloud: Boolean) {
            val br = rad * 1.0f
            resetPaint(); p.shader = RadialGradient(x0 - br * .3f, y0 - br * .4f, br * 1.5f, 0xFF222B5C.toInt(), 0xFF0B0E22.toInt(), Shader.TileMode.CLAMP)
            p.setShadowLayer(br * .3f, br * .1f, br * .16f, t.s1); cv.drawCircle(x0, y0, br, p)
            val mr = if (withCloud) br * .42f else br * .5f
            val mx0 = x0 - br * (if (withCloud) .3f else .12f); val my0 = y0 - br * (if (withCloud) .22f else -.02f)
            val crescent = Path().apply { addCircle(mx0, my0, mr, Path.Direction.CW) }
            crescent.op(Path().apply { addCircle(mx0 + mr * .55f, my0 - mr * .4f, mr * .85f, Path.Direction.CW) }, Path.Op.DIFFERENCE)
            resetPaint(); p.shader = RadialGradient(mx0 - mr * .4f, my0 - mr * .2f, mr * 1.8f, 0xFFFFF6D0.toInt(), 0xFFE2C46E.toInt(), Shader.TileMode.CLAMP); cv.drawPath(crescent, p)
            val stars = listOf(Triple(.52f, -.5f, .12f), Triple(.64f, .1f, .08f), Triple(-.55f, -.55f, .08f), Triple(.12f, .62f, .07f))
            for ((i, st) in stars.withIndex()) {
                if (withCloud && i > 1) continue
                val a = (0.45f + 0.55f * sin(millis / 330f + i * 2.1f)).coerceIn(0f, 1f)
                val sx = x0 + st.first * br; val sy = y0 + st.second * br; val sz = st.third * br
                resetPaint(); p.style = Paint.Style.STROKE; p.strokeWidth = sz * .38f; p.strokeCap = Paint.Cap.ROUND; p.color = 0xFFFFF6D0.toInt(); p.alpha = (a * 255).toInt()
                cv.drawLine(sx - sz, sy, sx + sz, sy, p); cv.drawLine(sx, sy - sz, sx, sy + sz, p)
            }
            if (withCloud) cloud(x0 + br * .22f, y0 + br * .3f, br * .58f)
        }
        fun drops(snow: Boolean) {
            for (i in 0 until 3) {
                val ph = ((millis / (if (snow) 22f else 9f) + i * 37f) % 40f) / 40f
                val dx = cx + (i - 1) * r * .6f + if (snow) sin(millis / 400f + i) * r * .1f else 0f
                val dy = cy + r * .7f + ph * r * .8f
                resetPaint(); p.color = if (snow) Color.WHITE else t.ne; p.alpha = ((1f - ph) * 255).toInt()
                if (snow) cv.drawCircle(dx, dy, r * .1f, p)
                else { p.style = Paint.Style.STROKE; p.strokeWidth = r * .1f; p.strokeCap = Paint.Cap.ROUND; cv.drawLine(dx, dy, dx - r * .1f, dy + r * .22f, p) }
            }
        }
        when (code) {
            0, 1 -> if (isDay) sun(cx, cy, r * .62f) else night(cx, cy, r, false)
            2 -> if (isDay) { sun(cx - r * .35f, cy - r * .3f, r * .45f); cloud(cx + r * .2f, cy + r * .2f, r * .62f) } else night(cx, cy, r, true)
            3 -> cloud(cx, cy, r * .75f)
            45, 48 -> { cloud(cx, cy - r * .2f, r * .7f)
                for (i in 0 until 2) { resetPaint(); p.style = Paint.Style.STROKE; p.strokeWidth = r * .1f; p.strokeCap = Paint.Cap.ROUND; p.color = 0xFFB7BFD8.toInt(); cv.drawLine(cx - r * .7f, cy + r * (.55f + i * .25f), cx + r * .7f, cy + r * (.55f + i * .25f), p) } }
            in 51..67, in 80..82 -> { cloud(cx, cy - r * .25f, r * .7f); drops(false) }
            in 71..77, 85, 86 -> { cloud(cx, cy - r * .25f, r * .7f); drops(true) }
            else -> { cloud(cx, cy - r * .25f, r * .7f)
                resetPaint(); p.color = 0xFFFFD36B.toInt()
                cv.drawPath(Path().apply { moveTo(cx + r * .1f, cy + r * .25f); lineTo(cx - r * .25f, cy + r * .75f); lineTo(cx, cy + r * .75f); lineTo(cx - r * .15f, cy + r * 1.2f); lineTo(cx + r * .35f, cy + r * .6f); lineTo(cx + r * .1f, cy + r * .6f); close() }, p) }
        }
    }

    // ---------- live layer ----------

    fun drawLive(cv: Canvas, now: Calendar, millis: Long, sprite: Bitmap?, wx: WeatherRepo.Data? = null) {
        val h = now.get(Calendar.HOUR_OF_DAY); val m = now.get(Calendar.MINUTE); val sec = now.get(Calendar.SECOND)
        fun two(n: Int) = n.toString().padStart(2, '0')
        val days = arrayOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

        // digits inside the two big pills, blinking colon dots between them
        val bigSize = 58f
        txt(cv, two(h), x(54f), y(108f), bigSize, t.ink, thin, ls = -0.02f, align = Paint.Align.CENTER)
        txt(cv, two(m), x(146f), y(108f), bigSize, t.ink, thin, ls = -0.02f, align = Paint.Align.CENTER)
        resetPaint(); p.color = t.ink; p.alpha = if (sec % 2 == 0) 255 else 70
        cv.drawCircle(x(100f), y(78f), 2.6f * s, p); cv.drawCircle(x(100f), y(98f), 2.6f * s, p)
        val mon = arrayOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")
        txt(cv, days[now.get(Calendar.DAY_OF_WEEK) - 1], x(60f), y(166f), 15f, t.ink, lightIt, align = Paint.Align.CENTER, alpha = 225)
        txt(cv, "${now.get(Calendar.DAY_OF_MONTH)} ${mon[now.get(Calendar.MONTH)]} ${now.get(Calendar.YEAR)}",
            x(150f), y(164.5f), 8.5f, t.ink, medium, ls = 0.08f, align = Paint.Align.CENTER, alpha = 225)

        // greeting with the owner's name, in the free space under the date pills
        val gh = now.get(Calendar.HOUR_OF_DAY)
        val greet = (if (gh < 12) "Good morning" else if (gh < 17) "Good afternoon" else if (gh < 21) "Good evening" else "Good night") + ", "
        val name = owner.trim()
        val greetFull = if (name.isEmpty()) greet.removeSuffix(", ") else greet
        val gw = textW(greetFull, 12f, lightIt) + (if (name.isEmpty()) 0f else textW(name, 12f, medium))
        val boxL = 14f; val boxW = 176f            // free space left of the timing pill
        fun greetAt(gx: Float) {
            txt(cv, greetFull, x(gx), y(211.5f), 12f, t.mu, lightIt)
            if (name.isNotEmpty()) txt(cv, name, x(gx + textW(greetFull, 12f, lightIt)), y(211.5f), 12f, t.ink, medium)
        }
        if (gw <= boxW) greetAt(100f - gw / 2f)
        else {
            // long name: scroll the greeting inside the box instead of spilling out of it
            val gap = 36f; val loop = gw + gap
            val hold = 1500L; val run = (loop / 0.03f).toLong()   // 30 px/s, pause at the start of each lap
            val c = millis % (hold + run)
            val off = if (c < hold) 0f else (c - hold) * 0.03f
            cv.save(); cv.clipRect(x(boxL), y(194f), x(boxL + boxW), y(220f))
            greetAt(boxL - off); greetAt(boxL - off + loop)
            cv.restore()
        }

        // timing: share of the day gone, with an animated wave on top of the fill
        val pct = Math.round((h * 60 + m) / 14.4f)
        val well = rect(210f, 56f, 50f, 148f)
        val clip = rr(well, 15f)
        val fillH = well.height() * (max(14f, pct * 1.2f).coerceAtMost(100f) / 100f)
        val surface = well.bottom - fillH
        cv.save(); cv.clipPath(clip)
        val phase = (millis % 5000L) / 5000f
        val wave = Path()
        val lam = 50f * s; val amp = 4.5f * s
        wave.moveTo(well.left - lam, well.bottom + 2 * s)
        var xx = well.left - lam
        while (xx <= well.right + lam) {
            wave.lineTo(xx, surface + amp * sin(2 * PI * ((xx - well.left) / lam - phase)).toFloat())
            xx += 2 * s
        }
        wave.lineTo(well.right + lam, well.bottom + 2 * s); wave.close()
        resetPaint(); p.color = t.dk; cv.drawPath(wave, p)
        cv.restore()
        val lx = well.centerX()
        txt(cv, "Timing", lx, well.bottom - 14 * s - 14.3f * s - 3 * s, 11f, t.ne, medium, align = Paint.Align.CENTER)
        txt(cv, "$pct%", lx, well.bottom - 14 * s - 3 * s, 11f, t.ne, medium, align = Paint.Align.CENTER)

        // clock hands
        val (cx, cy) = faceCenter()
        fun hand(deg: Float, from: Float, to: Float, w: Float, color: Int) {
            val a = Math.toRadians(deg.toDouble())
            val sx = cx + (sin(a) * from * s).toFloat(); val sy = cy - (cos(a) * from * s).toFloat()
            val ex = cx + (sin(a) * to * s).toFloat(); val ey = cy - (cos(a) * to * s).toFloat()
            for ((mul, alpha) in listOf(3f to 50, 1.8f to 90, 1f to 255)) {
                resetPaint(); p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.color = color
                p.strokeWidth = w * s * mul; p.alpha = alpha; cv.drawLine(sx, sy, ex, ey, p)
            }
        }
        val ms = now.get(Calendar.MILLISECOND) / 1000f   // wall-clock ms, so the sweep never jumps back at a second boundary
        hand(((h % 12) * 30 + m / 2f), 0f, 30f, 5f, t.ne2)
        hand(m * 6f + sec / 10f, 0f, 46f, 3.2f, t.ne2)
        hand((sec + ms) * 6f, -8f, 50f, 1.2f, 0xFFFF6B8A.toInt())
        resetPaint(); p.color = t.ne2; cv.drawCircle(cx, cy, 4.5f * s, p)

        // faint twinkling stars in the empty space
        for (i in 0 until 18) {
            val sx = 20f + (i * 97 % 330); val sy = 580f + (i * 53 % 190)
            if (sx > 170f && sy < 600f) continue
            val tw = 0.5f + 0.5f * sin(2 * PI * ((millis % (2600L + i * 170L)) / (2600f + i * 170f))).toFloat()
            resetPaint(); p.color = t.ne; p.alpha = (30 + 110 * tw).toInt()
            cv.drawCircle(x(sx), y(sy, 2), (0.9f + (i % 3) * 0.5f) * s, p)
        }

        drawRocket(cv, millis)
        drawPlanet(cv, millis)
        drawForecast(cv, now, millis, wx)

        // astronaut floats up and tilts, 6s loop
        sprite?.let {
            val f = (0.5f - 0.5f * cos(2 * PI * ((millis % 6000L) / 6000f)).toFloat())
            val m0 = 24f * s
            val cxs = x(200f + 75f); val cys = y(404f + 75f, 1)
            cv.save()
            val jt = jumpT
            val jy = if (jt in 0f..1f) 4f * jt * (1f - jt) * 120f else 0f      // parabola, 120 design px high
            val spin = if (jt in 0f..1f) 360f * jt else 0f                      // one full flip in the air
            cv.translate(0f, -8f * s * f - jy * s)
            cv.rotate(2f * f + spin, cxs, cys)
            cv.drawBitmap(it, x(200f) - m0, y(404f, 1) - m0, null)
            cv.restore()
        }
    }
}
