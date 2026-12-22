package com.mareana.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.SystemClock
import android.text.format.DateFormat
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Colour themes of the Robot Soft wallpaper (port of robot.html). Colours are 0xAARRGGBB. */
enum class RobotTheme(
    val label: String, val description: String,
    val bg: Int, val hi: Int, val lo: Int, val ink: Int, val mu: Int, val ac: Int, val body: Int, val body2: Int, val vis: Int, val card: Int
) {
    FROST("Frost Cyan", "Cool grey, white robot, cyan glow",
        0xFFE6E8EE.toInt(), 0xFFFFFFFF.toInt(), 0xFFBDC3D1.toInt(), 0xFF16171B.toInt(), 0xFF9AA0AE.toInt(), 0xFF5CE6F2.toInt(), 0xFFFFFFFF.toInt(), 0xFFD9DDE7.toInt(), 0xFF0B0C0F.toInt(), 0xFFEEF0F5.toInt()),
    CANDY("Candy Pink", "Blush background, pink glow",
        0xFFF2E7EB.toInt(), 0xFFFFFFFF.toInt(), 0xFFCDB7C0.toInt(), 0xFF2A1620.toInt(), 0xFFB096A1.toInt(), 0xFFFF7FB0.toInt(), 0xFFFFFFFF.toInt(), 0xFFE6D5DC.toInt(), 0xFF140A10.toInt(), 0xFFF7EEF1.toInt()),
    MINT("Mint Fresh", "Soft green, mint glow",
        0xFFE0EEE8.toInt(), 0xFFFFFFFF.toInt(), 0xFFB1C9BF.toInt(), 0xFF10201A.toInt(), 0xFF8FA89D.toInt(), 0xFF3FE0A6.toInt(), 0xFFFFFFFF.toInt(), 0xFFD3E3DC.toInt(), 0xFF08120E.toInt(), 0xFFEAF4EF.toInt()),
    NIGHT("Night Robot", "Dark soft-touch, cyan glow",
        0xFF20232B.toInt(), 0xFF2C303B.toInt(), 0xFF13151A.toInt(), 0xFFF2F4F8.toInt(), 0xFF7B8294.toInt(), 0xFF5CE6F2.toInt(), 0xFFF4F6FA.toInt(), 0xFFC3C9D6.toInt(), 0xFF07080A.toInt(), 0xFF262932.toInt())
}

/**
 * "Robot Soft": a friendly 3D robot head with three moods (it blinks and looks around), a vertical clock, three mood faces, a battery
 * buddy in a capsule, a glowing dial with a smooth second hand and a days-since-birthday counter. Tap the head, the faces or the tiles.
 * Static soft-UI bodies are drawn once into a bitmap; everything that moves is drawn per frame.
 */
class RobotScene(private val ctx: Context, private val th: RobotTheme) : WallScene {
    override val fps = 30

    companion object {
        val NAMES = RobotTheme.values().map { it.label to it.description }
        private const val HX = 122f
        private const val HY = 128f
        private const val CLX = 91.5f
        private const val CLY = 507f
        private val DAYS = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private lateinit var cv: Canvas
    private var s = 1f
    private val dy = FloatArray(4)
    private var tx = 0f; private var ty = 0f      // row 2 (faces, birthday, battery) is drawn smaller and higher
    private val K2 = 0.86f
    private var bmp: Bitmap? = null
    private var key = ""

    private var mood = 0
    private var moodAt = -100000L
    private var jumpAt = -100000L
    private var sysT = 0L
    private var bat = 100 to false

    // ---------- touch ----------

    override fun onTap(x: Float, y: Float) {
        if (s <= 0f) return
        val t = SystemClock.uptimeMillis()
        val dx = x / s
        fun ly(g: Int) = y / s - dy[g]
        fun setMood(m: Int) { mood = m; moodAt = t }
        val xl = (dx - tx) / K2; val yl = ((y / s - ty) / K2) - dy[1]
        val ex = (dx - HX) / 98f; val ey = (ly(0) - HY) / 77f
        when {
            ex * ex + ey * ey <= 1f -> setMood((mood + 1) % 3)
            xl in 18f..62f && yl in 212f..246f -> setMood((mood + 1) % 3)
            xl in 22f..158f && yl in 240f..296f -> setMood(((xl - 29f) / 40.5f).toInt().coerceIn(0, 2))
            xl in 198f..340f && yl in 214f..420f -> jumpAt = t
        }
    }

    // ---------- geometry helpers (design units -> pixels) ----------

    private fun X(v: Float) = v * s
    private fun Y(v: Float, g: Int) = (v + dy[g]) * s

    private fun rr(x: Float, y: Float, w: Float, h: Float, r: Float, g: Int = 0) =
        Path().apply { addRoundRect(RectF(X(x), Y(y, g), X(x + w), Y(y + h, g)), r * s, r * s, Path.Direction.CW) }

    private fun ell(cx: Float, cy: Float, rx: Float, ry: Float, g: Int = 0) =
        Path().apply { addOval(RectF(X(cx - rx), Y(cy - ry, g), X(cx + rx), Y(cy + ry, g)), Path.Direction.CW) }

    private fun lg(x0: Float, y0: Float, x1: Float, y1: Float, g: Int, c0: Int, c1: Int): Shader =
        LinearGradient(X(x0), Y(y0, g), X(x1), Y(y1, g), c0, c1, Shader.TileMode.CLAMP)

    private fun lg3(x0: Float, y0: Float, x1: Float, y1: Float, g: Int, c0: Int, c1: Int, c2: Int, mid: Float): Shader =
        LinearGradient(X(x0), Y(y0, g), X(x1), Y(y1, g), intArrayOf(c0, c1, c2), floatArrayOf(0f, mid, 1f), Shader.TileMode.CLAMP)

    private fun reset(): Paint { p.reset(); p.isAntiAlias = true; return p }

    private fun fill(path: Path, color: Int = 0, shader: Shader? = null, glowC: Int = 0, glowB: Float = 0f) {
        reset(); if (shader != null) p.shader = shader else p.color = color
        if (glowB > 0f) p.setShadowLayer(glowB * s, 0f, 0f, glowC)
        cv.drawPath(path, p)
    }

    private fun dot(cx: Float, cy: Float, r: Float, color: Int, g: Int = 0, glowC: Int = 0, glowB: Float = 0f) = fill(ell(cx, cy, r, r, g), color, null, glowC, glowB)

    /** The soft-UI "pressed out of the surface" look: a dark shadow bottom-right, a light one top-left, then the fill itself. */
    private fun raised(path: Path, color: Int = 0, shader: Shader? = null, d: Float = 6f, bl: Float = 12f, lo: Int = th.lo, hi: Int = th.hi) {
        fun pass(ox: Float, oy: Float, sc: Int, blur: Float) {
            reset(); if (shader != null) p.shader = shader else p.color = color
            if (blur > 0f) p.setShadowLayer(blur * s * 0.8f, ox, oy, sc)
            cv.drawPath(path, p)
        }
        pass(d * s, d * s, lo, bl); pass(-d * s, -d * s, hi, bl); pass(0f, 0f, 0, 0f)
    }

    private fun txt(str: String, x: Float, y: Float, size: Float, color: Int, weight: Int = 500, align: Paint.Align = Paint.Align.LEFT, ls: Float = 0f, g: Int = 0) {
        reset()
        p.typeface = when {
            weight >= 800 -> Typeface.create("sans-serif-black", Typeface.NORMAL)
            weight >= 700 -> Typeface.create("sans-serif", Typeface.BOLD)
            weight >= 500 -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
            else -> Typeface.create("sans-serif", Typeface.NORMAL)
        }
        p.textSize = size * s; p.color = color; p.textAlign = align; p.letterSpacing = ls / size
        cv.drawText(str, X(x), Y(y, g), p)
    }

    // ---------- the robot face: three moods ----------

    private fun face(cx: Float, cy: Float, k: Float, m: Int, blink: Float, gx: Float, gl: Float, g: Int = 0) {
        val ex = 27f * k; val er = 8.5f * k; val lw = 3.3f * k * s
        fun arc(acx: Float, acy: Float, r: Float, start: Float, sweep: Float) {
            reset(); p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = lw; p.color = th.ac; p.setShadowLayer(gl * k * s, 0f, 0f, th.ac)
            cv.drawArc(RectF(X(acx - r), Y(acy - r, g), X(acx + r), Y(acy + r, g)), start, sweep, false, p)
        }
        fun line(x0: Float, y0: Float, x1: Float, y1: Float) {
            reset(); p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = lw; p.color = th.ac; p.setShadowLayer(gl * k * s, 0f, 0f, th.ac)
            cv.drawLine(X(x0), Y(y0, g), X(x1), Y(y1, g), p)
        }
        when (m) {
            0 -> {
                for (sx in intArrayOf(-1, 1)) fill(ell(cx + sx * ex + gx * k, cy, er, max(0.6f * k, er * blink), g), th.ac, null, th.ac, gl * k)
                arc(cx + gx * k * 0.5f, cy + 4f * k, 7f * k, 32.4f, 115.2f)
            }
            1 -> {
                for (sx in intArrayOf(-1, 1)) arc(cx + sx * ex + gx * k, cy + 3f * k, er * 0.9f, 180f, 180f)
                arc(cx + gx * k * 0.5f, cy + 4f * k, 7f * k, 32.4f, 115.2f)
            }
            else -> {
                for (sx in intArrayOf(-1, 1)) line(cx + sx * ex + gx * k - er, cy, cx + sx * ex + gx * k + er, cy)
                line(cx - 3f * k, cy + 9f * k, cx + 3f * k, cy + 9f * k)
            }
        }
    }

    // ---------- static layer ----------

    private fun drawStatic(c: Canvas) {
        cv = c
        c.drawColor(th.bg)
        val dark = 0xFF2A2D33.toInt()

        // robot head: antenna, ears, rim, glossy visor
        fill(rr(108f, 50f, 22f, 9f, 4f), th.ac, null, th.ac, 8f)
        raised(rr(106f, 55f, 26f, 10f, 5f), dark, null, 2f, 4f, 0x66000000, 0x33FFFFFF)
        for (sx in floatArrayOf(14f, 218f)) {
            raised(rr(sx, 118f, 14f, 34f, 6f), dark, null, 2f, 4f, 0x66000000, 0x33FFFFFF)
            fill(rr(sx + (if (sx < 100f) 0f else 7f), 122f, 7f, 26f, 3f), th.ac, null, th.ac, 6f)
        }
        raised(ell(HX, HY, 98f, 77f), 0, lg(40f, 60f, 200f, 200f, 0, th.body, th.body2), 8f, 18f)
        fill(ell(HX, HY, 86f, 66f), 0, lg(60f, 70f, 190f, 190f, 0, th.body2, th.body))
        fill(ell(HX, HY, 82f, 62f), 0, lg(60f, 70f, 190f, 190f, 0, th.body, th.body2))
        fill(rr(58f, 94f, 128f, 84f, 38f), Color.BLACK)
        fill(rr(62f, 98f, 120f, 76f, 34f), 0, lg3(62f, 98f, 62f, 174f, 0, 0xFF1B1D22.toInt(), th.vis, Color.BLACK, 0.5f))
        fill(ell(108f, 108f, 40f, 9f), 0x1AFFFFFF)

        // row 2 (faces, birthday, battery) is drawn smaller and higher
        cv.save(); cv.translate(tx * s, ty * s); cv.scale(K2, K2)

        // mood card with its tab and the refresh arrows
        val card = rr(22f, 226f, 136f, 70f, 24f, 1)
        card.op(rr(22f, 214f, 40f, 40f, 16f, 1), Path.Op.UNION)
        raised(card, th.card)
        reset(); p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = 2f * s; p.color = th.mu
        cv.drawArc(RectF(X(31f), Y(225f, 1), X(43f), Y(237f, 1)), 36f, 187f, false, p)
        cv.drawArc(RectF(X(31f), Y(225f, 1), X(43f), Y(237f, 1)), 216f, 187f, false, p)

        // battery capsule, moved up into the freed space
        cv.save(); cv.translate(0f, -48f * s)
        raised(rr(191f, 306f, 8f, 66f, 4f, 1), th.body, null, 1f, 3f)
        raised(rr(339f, 306f, 8f, 66f, 4f, 1), th.body, null, 1f, 3f)
        raised(rr(198f, 262f, 142f, 206f, 34f, 1), 0, lg(198f, 262f, 340f, 468f, 1, th.body, th.body2), 8f, 16f)
        fill(rr(208f, 274f, 122f, 146f, 44f, 1), 0xFF050607.toInt())
        fill(rr(212f, 278f, 114f, 138f, 40f, 1), 0, lg3(212f, 278f, 212f, 416f, 1, 0xFF10161A.toInt(), 0xFF1D3D43.toInt(), 0xFF58BFC3.toInt(), 0.55f))
        fill(rr(237f, 426f, 62f, 13f, 6.5f, 1), 0xFF17181C.toInt())
        cv.restore()

        // birthday card: left column under the mood card, as tall as the capsule beside it
        raised(rr(22f, 316f, 139f, 104f, 28f, 1), th.card)
        for (i in 0 until 3) raised(rr(44.5f + i * 33f, 350f, 28f, 40f, 8f, 1), 0xFF17181C.toInt(), null, 2f, 4f)

        cv.restore()

        // weather: a full-width strip under the battery row
        raised(rr(22f, 415f, 318f, 86f, 32f, 2), th.card)

        // day-progress card, right of the dial
        raised(rr(198f, 521f, 142f, 139f, 32f, 3), th.card)
        raised(ell(269f, 583f, 47f, 47f, 3), 0, lg(225f, 539f, 313f, 627f, 3, 0xFF26272C.toInt(), 0xFF07070A.toInt()), 3f, 8f)

        // dial: row 4, left
        cv.save(); cv.translate(0f, 83f * s)
        raised(rr(22f, 438f, 139f, 139f, 32f, 3), th.card)
        raised(ell(CLX, CLY, 64f, 64f, 3), 0, lg(CLX - 60f, CLY - 60f, CLX + 60f, CLY + 60f, 3, 0xFF26272C.toInt(), 0xFF07070A.toInt()), 3f, 8f)
        cv.save(); cv.clipPath(ell(CLX, CLY, 60f, 60f, 3))
        fill(Path().apply { moveTo(X(CLX), Y(CLY, 3)); arcTo(RectF(X(CLX - 62f), Y(CLY - 62f, 3), X(CLX + 62f), Y(CLY + 62f, 3)), 201.6f, 64.8f); close() }, 0x12FFFFFF)
        cv.restore()
        for (i in 0 until 60) {
            val a = i / 60f * 2f * PI.toFloat(); val big = i % 5 == 0
            dot(CLX + sin(a) * 54f, CLY - cos(a) * 54f, if (big) 1.9f else 0.9f, th.ac, 3, th.ac, 4f)
        }

        cv.restore()
    }

    // ---------- live layer ----------

    private fun daysSinceBirthday(now: Calendar): Int {
        val raw = ctx.getSharedPreferences("wallpaper_prefs", Context.MODE_PRIVATE).getString("robot_birthday", "01-01") ?: "01-01"
        val m = Regex("^(\\d{1,2})-(\\d{1,2})$").matchEntire(raw.trim())
        var mo = m?.groupValues?.get(1)?.toInt() ?: 1; var da = m?.groupValues?.get(2)?.toInt() ?: 1
        if (mo !in 1..12 || da !in 1..31) { mo = 1; da = 1 }
        val today = (now.clone() as Calendar).apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        val bd = (today.clone() as Calendar).apply { set(Calendar.MONTH, mo - 1); set(Calendar.DAY_OF_MONTH, da) }
        if (bd.after(today)) bd.add(Calendar.YEAR, -1)
        return Math.round((today.timeInMillis - bd.timeInMillis) / 86400000.0).toInt().coerceIn(0, 999)
    }

    private fun drawLive(c: Canvas, t: Long, now: Calendar) {
        cv = c
        val idle = t / 1000f
        val sec = now.get(Calendar.SECOND) + now.get(Calendar.MILLISECOND) / 1000f     // wall-clock ms: the sweep never jumps back
        val mn = now.get(Calendar.MINUTE) + sec / 60f
        val hr = (now.get(Calendar.HOUR) % 12) + mn / 60f

        // face: blinks every few seconds, looks around, squints briefly when the mood changes
        val bph = idle % 4.4f
        val blink = if (bph < 0.16f) 1f - sin(bph / 0.16f * PI.toFloat()) * 0.9f else 1f
        val sq = ((1f - (t - moodAt) / 260f)).coerceIn(0f, 1f)
        val gz = sin(idle * 0.7f) * 3f * (if (sin(idle * 0.31f) > 0f) 1f else 0.3f)
        face(HX, 137f, 1f, mood, min(blink, 1f - sq * 0.8f), gz, 10f + 3f * sin(idle * 2.2f))

        // time (vertical) and date
        val is24 = DateFormat.is24HourFormat(ctx)
        var h = now.get(Calendar.HOUR_OF_DAY); if (!is24) h = if (h % 12 == 0) 12 else h % 12
        fun two(n: Int) = n.toString().padStart(2, '0')
        for ((str, y) in listOf(two(h) to 122f, two(now.get(Calendar.MINUTE)) to 182f)) {
            reset(); p.typeface = Typeface.create("sans-serif-black", Typeface.NORMAL); p.textSize = 66f * s; p.color = th.ink
            p.textAlign = Paint.Align.CENTER; p.letterSpacing = -1f / 66f; p.setShadowLayer(4f * s, 2f * s, 3f * s, th.lo)
            cv.drawText(str, X(289f), Y(y, 0), p)
        }
        txt("${two(now.get(Calendar.MONTH) + 1)}-${two(now.get(Calendar.DAY_OF_MONTH))}", 263f, 206f, 12.5f, th.ink, 500, Paint.Align.CENTER)
        txt(DAYS[now.get(Calendar.DAY_OF_WEEK) - 1], 310f, 206f, 12.5f, th.ink, 500, Paint.Align.CENTER)

        cv.save(); cv.translate(tx * s, ty * s); cv.scale(K2, K2)

        // mood faces
        for (i in 0 until 3) {
            val cx = 49f + i * 40.5f; val on = i == mood
            dot(cx, 268f, 18f, 0xFF0E0F12.toInt(), 1)
            if (on) {
                reset(); p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f * s; p.color = th.ac; p.setShadowLayer(8f * s, 0f, 0f, th.ac)
                cv.drawPath(ell(cx, 268f, 19.5f, 19.5f, 1), p)
            }
            face(cx, 268f, 0.4f, i, if (on) blink else 1f, 0f, if (on) 5f else 2f, 1)
        }

        // capsule: the little robot bobs (and jumps when touched); battery segments and level
        val jp = ((t - jumpAt) / 700f).coerceIn(0f, 1f)
        val jy = if (jp < 1f) -14f * sin(jp * PI.toFloat()) else 0f
        cv.save(); cv.translate(0f, -48f * s)
        cv.save(); cv.clipPath(rr(212f, 278f, 114f, 138f, 40f, 1))
        val rx = 269f; val ry = 337f + sin(idle * 2.1f) * 3f + jy
        for (sx in intArrayOf(-1, 1))
            fill(Path().apply { moveTo(X(rx + sx * 13f), Y(ry - 12f, 1)); lineTo(X(rx + sx * 19f), Y(ry - 30f, 1)); lineTo(X(rx + sx * 5f), Y(ry - 17f, 1)); close() }, 0xFFE3E8EF.toInt())
        fill(rr(rx - 18f, ry + 18f, 36f, 40f, 15f, 1), 0, lg(rx - 18f, ry + 18f, rx + 18f, ry + 58f, 1, 0xFFF2F5F9.toInt(), 0xFFAEB9C6.toInt()))
        fill(rr(rx - 8f, ry + 32f, 16f, 8f, 3f, 1), 0xFF2B3138.toInt())
        for (dx in floatArrayOf(-4f, 0f, 4f)) dot(rx + dx, ry + 36f, 1.2f, th.ac, 1)
        for (sx in intArrayOf(-1, 1)) fill(rr(rx + sx * 22f - 4f, ry + 22f + (if (jp < 1f && sx > 0) -8f * sin(jp * PI.toFloat()) else 0f), 8f, 24f, 4f, 1), 0xFFD5DCE5.toInt())
        fill(ell(rx, ry, 26f, 21f, 1), 0, lg(rx - 26f, ry - 21f, rx + 26f, ry + 21f, 1, 0xFFFFFFFF.toInt(), 0xFFC0CAD6.toInt()))
        fill(rr(rx - 19f, ry - 10f, 38f, 20f, 10f, 1), 0xFF14181C.toInt())
        dot(rx - 7f, ry, 3.2f, th.ac, 1); dot(rx + 7f, ry, 3.2f, th.ac, 1)
        cv.restore()
        fill(ell(236f, 296f, 30f, 16f, 1), 0x12FFFFFF)

        val (lvl, charging) = bat
        val lit = ceil(lvl / 20f).toInt()
        for (i in 0 until 5) {
            val on = i < lit && !(charging && i == lit - 1 && (t / 500) % 2 == 1L)
            if (on) fill(rr(241f + i * 11.6f, 429f, 9f, 7f, 3f, 1), th.ac, null, th.ac, 5f) else fill(rr(241f + i * 11.6f, 429f, 9f, 7f, 3f, 1), 0xFF33353C.toInt())
        }
        txt("Battery", 228f, 458f, 11f, th.mu, 700, ls = 0.6f, g = 1)
        txt("$lvl%", 282f, 458f, 12.5f, th.ink, 800, g = 1)
        cv.restore()
        cv.restore()

        // dial hands (the second hand sweeps smoothly), row 4
        cv.save(); cv.translate(0f, 83f * s)
        fun hand(deg: Float, from: Float, to: Float, w: Float, color: Int, glow: Float = 0f) {
            val a = Math.toRadians(deg.toDouble())
            reset(); p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = w * s; p.color = color
            if (glow > 0f) p.setShadowLayer(glow * s, 0f, 0f, th.ac)
            cv.drawLine(X(CLX + (sin(a) * from).toFloat()), Y(CLY - (cos(a) * from).toFloat(), 3), X(CLX + (sin(a) * to).toFloat()), Y(CLY - (cos(a) * to).toFloat(), 3), p)
        }
        hand(hr * 30f, 0f, 27f, 4f, th.ac, 6f)
        hand(mn * 6f, 0f, 43f, 2f, 0xFFEEF2F8.toInt())
        hand(sec * 6f, -11f, 47f, 1.1f, 0xFFB9BEC9.toInt())
        dot(CLX, CLY, 3.6f, th.ac, 3); dot(CLX, CLY, 1.4f, 0xFF0B0C0F.toInt(), 3)
        cv.restore()

        // birthday counter (row 2, scaled with the faces and the battery)
        cv.save(); cv.translate(tx * s, ty * s); cv.scale(K2, K2)
        txt("From birthday:", 91.5f, 340f, 11f, th.ink, 500, Paint.Align.CENTER, 0.7f, 1)
        val ds = daysSinceBirthday(now).toString().padStart(3, '0')
        for (i in 0 until 3) txt(ds[i].toString(), 44.5f + i * 33f + 14f, 380f, 27f, th.ac, 800, Paint.Align.CENTER, 0f, 1)
        txt("Days", 91.5f, 410f, 10.5f, th.mu, 700, Paint.Align.CENTER, g = 1)
        cv.restore()

        drawWeather(t, now)
        drawDay(t, now)
    }

    // ---------- weather: icon, temperature, condition, city, high/low and a 24-hour curve ----------

    private fun wname(c: Int) = when {
        c == 0 -> "Clear"; c <= 2 -> "Partly cloudy"; c == 3 -> "Cloudy"; c < 50 -> "Fog"; c < 60 -> "Drizzle"
        c < 70 -> "Rain"; c < 80 -> "Snow"; c < 83 -> "Showers"; c < 90 -> "Snow showers"; else -> "Thunderstorm"
    }

    private fun wsun(x: Float, y: Float, k: Float, t: Long) {
        for (i in 0 until 8) {
            val a = i * PI.toFloat() / 4f + t / 4000f
            reset(); p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = 1.6f * s; p.color = 0xFFFFC94D.toInt(); p.setShadowLayer(6f * s, 0f, 0f, 0xFFFFB02E.toInt())
            cv.drawLine(X(x + cos(a) * k * 0.78f), Y(y + sin(a) * k * 0.78f, 2), X(x + cos(a) * k * 1.05f), Y(y + sin(a) * k * 1.05f, 2), p)
        }
        dot(x, y, k * 0.55f, 0xFFFFC94D.toInt(), 2, 0xFFFFB02E.toInt(), 6f)
    }

    private fun wmoon(x: Float, y: Float, k: Float) {
        dot(x, y, k * 0.62f, 0xFFFFF1B8.toInt(), 2, 0xFFFFF1B8.toInt(), 6f)
        dot(x + k * 0.32f, y - k * 0.2f, k * 0.52f, th.card, 2)
    }

    private fun wcloud(x: Float, y: Float, k: Float, col: Int) {
        reset(); p.color = col; p.setShadowLayer(4f * s, 0f, 2f * s, th.lo)
        for ((a, b, q) in listOf(Triple(-0.5f, 0.12f, 0.42f), Triple(0.02f, -0.18f, 0.55f), Triple(0.58f, 0.08f, 0.38f))) cv.drawCircle(X(x + a * k), Y(y + b * k, 2), q * k * s, p)
        cv.drawPath(rr(x - 0.92f * k, y + 0.04f * k, 1.9f * k, 0.5f * k, 0.25f * k, 2), p)
    }

    private fun wicon(code: Int, day: Boolean, cx: Float, cy: Float, k: Float, t: Long) {
        when {
            code <= 1 -> if (day) wsun(cx, cy, k, t) else wmoon(cx, cy, k)
            code == 2 -> { if (day) wsun(cx - k * 0.45f, cy - k * 0.35f, k * 0.7f, t) else wmoon(cx - k * 0.4f, cy - k * 0.3f, k * 0.7f); wcloud(cx + k * 0.1f, cy + k * 0.15f, k * 0.85f, th.body) }
            code == 3 -> wcloud(cx, cy, k, th.body)
            code < 50 -> {
                wcloud(cx, cy - k * 0.2f, k * 0.85f, th.body)
                for (i in 0 until 2) { reset(); p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = 1.5f * s; p.color = th.mu
                    cv.drawLine(X(cx - k * 0.7f), Y(cy + k * 0.55f + i * k * 0.28f, 2), X(cx + k * 0.7f), Y(cy + k * 0.55f + i * k * 0.28f, 2), p) }
            }
            code >= 95 -> {
                wcloud(cx, cy - k * 0.25f, k * 0.9f, 0xFFC9CEDB.toInt())
                reset(); p.color = 0xFFFFC94D.toInt(); p.setShadowLayer(5f * s, 0f, 0f, 0xFFFFB02E.toInt())
                cv.drawPath(Path().apply { moveTo(X(cx + k * 0.1f), Y(cy + k * 0.1f, 2)); lineTo(X(cx - k * 0.3f), Y(cy + k * 0.75f, 2)); lineTo(X(cx), Y(cy + k * 0.75f, 2)); lineTo(X(cx - k * 0.15f), Y(cy + k * 1.2f, 2)); lineTo(X(cx + k * 0.35f), Y(cy + k * 0.55f, 2)); lineTo(X(cx + k * 0.1f), Y(cy + k * 0.55f, 2)); close() }, p)
            }
            else -> {
                val snow = code in 71..77 || code >= 85
                wcloud(cx, cy - k * 0.25f, k * 0.9f, th.body)
                for (i in 0 until 3) {
                    val ph = (t / 700f + i * 0.33f) % 1f; val x = cx - k * 0.45f + i * k * 0.45f; val y = cy + k * 0.5f + ph * k * 0.7f
                    val a = ((1f - ph * 0.7f) * 255).toInt()
                    if (snow) { reset(); p.color = 0xFF9FD3FF.toInt(); p.alpha = a; cv.drawCircle(X(x), Y(y, 2), 1.3f * s, p) }
                    else { reset(); p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = 1.6f * s; p.color = 0xFF4AA8FF.toInt(); p.alpha = a; cv.drawLine(X(x), Y(y, 2), X(x - 1.2f), Y(y + 3.6f, 2), p) }
                }
            }
        }
    }

    private fun drawWeather(t: Long, now: Calendar) {
        val wx = WeatherRepo.get(ctx)
        val t0 = 415f; val wh = 86f
        if (wx == null || wx.temps.isEmpty()) { txt("Weather", 181f, t0 + wh / 2f + 4f, 12f, th.mu, 500, Paint.Align.CENTER, g = 2); return }
        wicon(wx.code, wx.isDay, 54f, t0 + 44f, 16f, t)
        txt(wx.city.uppercase().take(14), 82f, t0 + 26f, 8.5f, th.mu, 700, ls = 0.8f, g = 2)
        txt("${Math.round(wx.cur)}°", 80f, t0 + 62f, 34f, th.ink, 800, ls = -0.5f, g = 2)
        val day = wx.temps.take(24)
        val mn = day.minOrNull() ?: 0f; val mx = day.maxOrNull() ?: 0f; val rg = max(1f, mx - mn)
        txt(wname(wx.code), 148f, t0 + 44f, 12f, th.ink, 500, g = 2)
        txt("H ${Math.round(mx)}°  L ${Math.round(mn)}°", 148f, t0 + 61f, 10f, th.mu, 500, g = 2)
        // 24-hour curve with a dot at the current hour
        val top = t0 + 20f; val bot = t0 + wh - 20f
        fun px(i: Float) = 238f + i / 23f * 88f
        fun py(v: Float) = bot - (v - mn) / rg * (bot - top)
        val curve = Path()
        day.forEachIndexed { i, v -> if (i == 0) curve.moveTo(X(px(0f)), Y(py(v), 2)) else curve.lineTo(X(px(i.toFloat())), Y(py(v), 2)) }
        reset(); p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND; p.strokeWidth = 1.8f * s; p.color = th.ac; p.setShadowLayer(4f * s, 0f, 0f, th.ac)
        cv.drawPath(curve, p)
        val hf = min(23f, now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60f); val i0 = hf.toInt().coerceAtMost(day.size - 1)
        val v = day[i0] + (day[min(i0 + 1, day.size - 1)] - day[i0]) * (hf - i0)
        dot(px(hf), py(v), 3.6f, th.ink, 2, th.ac, 6f); dot(px(hf), py(v), 2f, th.ac, 2)
    }

    // ---------- day progress: how much of today is gone, with sunrise and sunset ----------

    private fun hhmm(min: Int) = "%02d:%02d".format(Math.floorMod(min, 1440) / 60, Math.floorMod(min, 1440) % 60)

    private fun drawDay(t: Long, now: Calendar) {
        val wx = WeatherRepo.get(ctx)
        val t0 = 521f; val cx = 269f; val cy = t0 + 62f
        val pct = (now.get(Calendar.HOUR_OF_DAY) * 60f + now.get(Calendar.MINUTE) + now.get(Calendar.SECOND) / 60f) / 1440f
        val ring = RectF(X(cx - 37f), Y(cy - 37f, 3), X(cx + 37f), Y(cy + 37f, 3))
        reset(); p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = 5f * s; p.color = 0xFF2C2E35.toInt()
        cv.drawOval(ring, p)
        reset(); p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = 5f * s; p.color = th.ac; p.setShadowLayer(6f * s, 0f, 0f, th.ac)
        cv.drawArc(ring, 270f, max(0.02f, pct) * 360f, false, p)
        txt("${Math.round(pct * 100f)}%", cx, cy + 6f, 20f, 0xFFEEF2F8.toInt(), 800, Paint.Align.CENTER, g = 3)
        txt("of today", cx, cy + 19f, 8f, 0xFF8B90A0.toInt(), 500, Paint.Align.CENTER, 0.5f, 3)
        txt("Sunrise", 214f, t0 + 121f, 8f, th.mu, 600, g = 3)
        txt(if (wx != null) hhmm(wx.sunrise) else "--:--", 214f, t0 + 132f, 10.5f, th.ink, 700, g = 3)
        txt("Sunset", 326f, t0 + 121f, 8f, th.mu, 600, Paint.Align.RIGHT, g = 3)
        txt(if (wx != null) hhmm(wx.sunset) else "--:--", 326f, t0 + 132f, 10.5f, th.ink, 700, Paint.Align.RIGHT, g = 3)
    }

    override fun draw(cv0: Canvas, w: Int, h: Int, now: Long) {
        s = w / 370f
        val extra = max(0f, h / s - 690f)
        dy[0] = extra * 0.1f; dy[1] = extra * 0.3f; dy[2] = extra * 0.5f; dy[3] = extra * 0.7f
        tx = 185f - 181f * K2; ty = 222f - 214f * K2 + dy[1] * (1f - K2)
        if (now - sysT > 5000L) { sysT = now; bat = Sys.battery(ctx) }
        val k = "$w $h"
        if (k != key || bmp == null) {
            key = k
            val b = bmp?.takeIf { it.width == w && it.height == h } ?: Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { bmp = it }
            drawStatic(Canvas(b))
        }
        cv0.drawBitmap(bmp!!, 0f, 0f, null)
        drawLive(cv0, now, Calendar.getInstance())
    }
}
