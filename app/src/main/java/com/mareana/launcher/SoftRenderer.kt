package com.mareana.launcher

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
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

    val designW = 370f
    val designH = 762f  // 792 minus the 30px status area, which the system draws

    fun setLayout(viewW: Int, viewH: Int, top: Int, bottom: Int) {
        val availH = (viewH - top - bottom).toFloat()
        s = min(viewW / designW, availH / designH)
        val extra = max(0f, availH / s - designH)
        dy[0] = 0f; dy[1] = extra * 0.3f; dy[2] = extra * 0.65f; dy[3] = extra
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

    // ---------- neon (also used for lock wallpaper) ----------

    fun drawNeon(cv: Canvas, left: Float, top: Float, g: Int = 0) {
        darkCard(cv, rect(left, top, 172f, 76f, g), 34f)
        val l = x(left); val tp = y(top, g)
        fun path(d: String) = svg(d, l, tp, s)
        val ne = t.ne
        val shapes = listOf<(Canvas, Paint) -> Unit>(
            { c, q -> q.alpha = 153; c.drawRoundRect(RectF(l + 3 * s, tp + 3 * s, l + 169 * s, tp + 73 * s), 33 * s, 33 * s, q) },
            { c, q -> c.drawCircle(l + 30 * s, tp + 48 * s, 15 * s, q) },
            { c, q -> c.drawPath(path("M18 42c8 4 18 4 24 0M20 54c6-2 14-2 20 2"), q) },
            { c, q -> c.drawPath(path("M62 52c8-14 22-20 36-18l-4 8c-8 0-14 4-18 12z"), q) },
            { c, q -> c.save(); c.rotate(-24f, l + 86 * s, tp + 42 * s); c.drawOval(RectF(l + 72 * s, tp + 36 * s, l + 100 * s, tp + 48 * s), q); c.restore() },
            { c, q -> c.drawPath(path("M70 58l-10 6M76 60l-4 8M82 60l2 8"), q) },
            { c, q -> c.drawCircle(l + 140 * s, tp + 38 * s, 22 * s, q) },
            { c, q -> c.save(); c.rotate(-20f, l + 140 * s, tp + 38 * s); c.drawOval(RectF(l + 110 * s, tp + 31 * s, l + 170 * s, tp + 45 * s), q); c.restore() },
            { c, q -> q.alpha = 153; c.drawPath(path("M128 28c6 2 10 8 10 14M120 38c4 6 10 8 16 6"), q) },
            { c, q -> q.alpha = 128; c.drawPath(path("M26 14l8 8M118 12l6 6M50 16l3 3"), q) }
        )
        val layers = listOf(9f to 3.2f, 4f to 2.4f, 0f to 1.6f)   // glow radius to stroke width
        for ((blur, w) in layers) {
            shapes.forEach { draw ->
                resetPaint(); p.style = Paint.Style.STROKE; p.color = ne; p.strokeWidth = w * s
                p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
                if (blur > 0) p.maskFilter = BlurMaskFilter(blur * s, BlurMaskFilter.Blur.NORMAL)
                draw(cv, p)
            }
        }
        resetPaint(); p.color = ne
        cv.drawCircle(l + 154 * s, tp + 14 * s, 1.4f * s, p); cv.drawCircle(l + 60 * s, tp + 14 * s, 1.2f * s, p)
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

        txt(cv, "Hour", x(134f), y(98f) + 11 * s, 12f, t.mu, italic)
        txt(cv, "Min", x(62f), y(196f) + 11 * s, 12f, t.mu, italic)

        // timing pill (well only; fill is live)
        raised(cv, rect(200f, 46f, 70f, 168f), 36f)
        val well = rect(210f, 56f, 50f, 148f)
        insetWell(cv, rr(well, 28f), well, 4f, 9f)

        // messages + calculator
        raised(cv, rect(288f, 46f, 70f, 168f), 36f)
        icon(cv, "msg", 323f, 46f + 20.5f + 21f, 36f)
        resetPaint(); p.color = t.ink; p.alpha = 204
        cv.drawRoundRect(RectF(x(305f), y(46f + 83f), x(341f), y(46f + 85f)), s, s, p)
        icon(cv, "calc", 323f, 46f + 105.5f + 21f, 36f)

        drawNeon(cv, 14f, 236f)

        // photo + contact tiles
        for ((i, pair) in listOf("photo" to "Photo", "contact" to "The contact").withIndex()) {
            val left = if (i == 0) 200f else 288f
            raised(cv, rect(left, 236f, 74f, 74f), 26f)
            icon(cv, pair.first, left + 37f, 236f + 13f + 17f, 34f)
            txt(cv, pair.second, x(left + 37f), y(236f + 13f + 34f + 4f) + 8 * s, 8.5f, t.mu, regular, align = Paint.Align.CENTER)
        }

        drawCalendar(cv, st)

        // analog clock face
        val clk = rect(14f, 510f, 156f, 156f, 2)
        darkCard(cv, clk, 38f)
        drawFace(cv)

        // browser pill
        raised(cv, rect(200f, 606f, 158f, 66f, 2), 33f)
        txt(cv, "The browser", x(222f), y(606f + 33f, 2) + 3.5f * s, 9f, t.mu, regular)
        val gl = rect(304f, 618f, 42f, 42f, 2)
        insetWell(cv, Path().apply { addOval(gl, Path.Direction.CW) }, gl, 3f, 6f)
        icon(cv, "globe", 325f, 639f, 34f, 2)

        // dock
        val dockTop = 694f
        raised(cv, rect(14f, dockTop, 82f, 82f, 3), 28f); icon(cv, "phone", 55f, dockTop + 41f, 40f, 3)
        raised(cv, rect(274f, dockTop, 82f, 82f, 3), 28f); icon(cv, "camera", 315f, dockTop + 41f, 40f, 3)
        // "All apps" pill between the dock buttons
        raised(cv, rect(130f, dockTop + 19f, 110f, 44f, 3), 22f, 5f, 10f)
        icon(cv, "chev", 160f, dockTop + 41f, 18f, 3)
        txt(cv, "All apps", x(176f), y(dockTop + 41f, 3) + 4 * s, 11f, t.mu, medium)
    }

    private fun drawCalendar(cv: Canvas, st: State) {
        val card = rect(12f, 330f, 346f, 178f, 1)
        val body = rr(card, 28f)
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
                p.setShadowLayer(6 * s * 0.8f, 3 * s, 3 * s, t.s1); cv.drawRoundRect(pill, 13 * s, 13 * s, p)
                p.clearShadowLayer(); cv.drawRoundRect(pill, 13 * s, 13 * s, p)
            } else raised(cv, pill, 13f, 3f, 6f)
            txt(cv, cal.get(Calendar.DAY_OF_MONTH).toString(), x(cx), pill.centerY() + 4.4f * s, 12.5f,
                if (sel) Color.WHITE else t.ink, regular, align = Paint.Align.CENTER)
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }

        // battery row
        val cy = 330f + 178f - 26f - 15f
        val bz = rect(26f, cy - 15f, 30f, 30f, 1)
        resetPaint(); p.color = t.dk; cv.drawRoundRect(bz, 8 * s, 8 * s, p)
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

    // ---------- live layer ----------

    fun drawLive(cv: Canvas, now: Calendar, millis: Long, sprite: Bitmap?) {
        val h = now.get(Calendar.HOUR_OF_DAY); val m = now.get(Calendar.MINUTE); val sec = now.get(Calendar.SECOND)
        fun two(n: Int) = n.toString().padStart(2, '0')
        val days = arrayOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

        txt(cv, two(h), x(16f), y(34f) + 0.85f * 84 * s, 84f, t.ink, thin, ls = -0.04f)
        txt(cv, days[now.get(Calendar.DAY_OF_WEEK) - 1], x(24f), y(112f) + 0.93f * 32 * s, 32f, t.mu, lightIt, ls = 0.01f)
        txt(cv, "${now.get(Calendar.YEAR)}-${two(now.get(Calendar.MONTH) + 1)}-${two(now.get(Calendar.DAY_OF_MONTH))}",
            x(10f), y(150f) + 10.2f * s, 11f, t.ink, regular, ls = 0.08f, alpha = 204)
        txt(cv, two(m), x(82f), y(134f) + 0.85f * 84 * s, 84f, t.ink, thin, ls = -0.04f)

        // timing: share of the day gone, with an animated wave on top of the fill
        val pct = Math.round((h * 60 + m) / 14.4f)
        val well = rect(210f, 56f, 50f, 148f)
        val clip = rr(well, 28f)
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
        val ms = (millis % 1000L) / 1000f
        hand(((h % 12) * 30 + m / 2f), 0f, 30f, 5f, t.ne2)
        hand(m * 6f + sec / 10f, 0f, 46f, 3.2f, t.ne2)
        hand((sec + ms) * 6f, -8f, 50f, 1.2f, 0xFFFF6B8A.toInt())
        resetPaint(); p.color = t.ne2; cv.drawCircle(cx, cy, 4.5f * s, p)

        // astronaut floats up and tilts, 6s loop
        sprite?.let {
            val f = (0.5f - 0.5f * cos(2 * PI * ((millis % 6000L) / 6000f)).toFloat())
            val m0 = 24f * s
            val cxs = x(200f + 75f); val cys = y(404f + 75f, 1)
            cv.save()
            cv.translate(0f, -8f * s * f)
            cv.rotate(2f * f, cxs, cys)
            cv.drawBitmap(it, x(200f) - m0, y(404f, 1) - m0, null)
            cv.restore()
        }
    }

    // ---------- tap targets ----------

    fun hits(): List<Triple<RectF, String, Float>> = listOf(
        Triple(rect(288f, 46f + 20.5f, 70f, 42f), "messages", 36f),
        Triple(rect(288f, 46f + 105.5f, 70f, 42f), "calculator", 36f),
        Triple(rect(14f, 236f, 172f, 76f), "drawer", 34f),
        Triple(rect(200f, 236f, 74f, 74f), "photos", 26f),
        Triple(rect(288f, 236f, 74f, 74f), "contacts", 26f),
        Triple(rect(14f, 510f, 156f, 156f, 2), "clock", 38f),
        Triple(rect(200f, 606f, 158f, 66f, 2), "browser", 33f),
        Triple(rect(14f, 694f, 82f, 82f, 3), "phone", 28f),
        Triple(rect(274f, 694f, 82f, 82f, 3), "camera", 28f),
        Triple(rect(130f, 694f + 19f, 110f, 44f, 3), "drawer", 22f)
    ) + (0 until 7).map { Triple(rect(26f + it * 46f, 330f + 14f, 42f, 56f, 1), "day:$it", 14f) }

    // ---------- lock-screen wallpaper in the same theme ----------

    fun lockWallpaper(w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        s = w / designW; ox = 0f; oy = 0f; dy.fill(0f)
        cv.drawPaint(Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), t.bg, blend(t.bg, t.s1, 0.35f), Shader.TileMode.CLAMP)
        })
        // lower half: neon space widget, astronaut, and a soft raised pill, leaving the top free for the system clock
        val top = (h / s) * 0.60f
        drawNeon(cv, 14f, top)
        raised(cv, rect(200f, top, 74f, 76f), 26f)
        raised(cv, rect(288f, top, 70f, 76f), 26f)
        val sprite = buildAstronaut()
        cv.drawBitmap(sprite, x(200f) - 24f * s, y(top + 96f) - 24f * s, null)
        return bmp
    }

    private fun blend(a: Int, b: Int, f: Float): Int {
        fun ch(sh: Int) = ((a shr sh and 255) * (1 - f) + (b shr sh and 255) * f).toInt()
        return Color.rgb(ch(16), ch(8), ch(0))
    }
}
