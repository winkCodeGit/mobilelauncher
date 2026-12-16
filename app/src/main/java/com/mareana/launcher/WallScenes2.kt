package com.mareana.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// ======================================================================================
// Avengers (Iron, Shield, Storm, Rage, Vibranium)
// ======================================================================================

class AvengersScene(private val ctx: Context, idx: Int) : WallScene {
    override val fps = 10
    private class Th(
        val name: String, val desc: String, val kind: String,
        val tx: Int, val mu: Int, val ac: Int, val ac2: Int, val onac: Int,
        val cd: Int, val ln: Int, val dk: Int, val ib1: Int, val ib2: Int, val ibd: Int, val ifc: Int,
        val quest: String, val title: String
    )
    companion object {
        private fun c(h: Long) = (0xFF000000L or h).toInt()
        private val T = listOf(
            Th("Iron", "Red & gold, arc glow", "iron", c(0xfff4ec), c(0xd9a99a), c(0xf7c948), c(0xff5a3c), c(0x2a0a05), 0x12FFFFFF, 0x29FFD696, 0x991E0608.toInt(), c(0xb3121f), c(0x5c0a12), 0x8CF7C948.toInt(), c(0xffe08a), "Suit online", "Workshop log"),
            Th("Shield", "Navy, red & white", "cap", c(0xf4f8ff), c(0xa6b9e6), c(0xff4a52), c(0x4c8dff), c(0xffffff), 0x14FFFFFF, 0x2EB4CDFF, 0x99081432.toInt(), c(0x1d4fb5), c(0x0b2a66), 0x66FFFFFF, c(0xffffff), "On duty", "Field report"),
            Th("Storm", "Steel blue lightning", "thor", c(0xeef6ff), c(0x9fb6d6), c(0x7fd2ff), c(0xc9a2ff), c(0x04162a), 0x12FFFFFF, 0x3396C8FF, 0x990A1224.toInt(), c(0x2b3d63), c(0x121a30), 0x8C7FD2FF.toInt(), c(0xbfe8ff), "Worthy", "Asgard watch"),
            Th("Rage", "Gamma green & purple", "hulk", c(0xf3ffe8), c(0xa7c796), c(0x9bea4a), c(0x9b6cff), c(0x0b1a03), 0x12FFFFFF, 0x2EAAF06E, 0x9E0E160A.toInt(), c(0x4f2f94), c(0x241049), 0x999BEA4A.toInt(), c(0xc8ff8f), "Smash mode", "Gamma lab"),
            Th("Vibranium", "Black with violet glow", "panther", c(0xf4eeff), c(0xb5a6d6), c(0xb98cff), c(0x6f8bff), c(0x14062b), 0x0FFFFFFF, 0x33B98CFF, 0x99120A22.toInt(), c(0x241442), c(0x0b0618), 0x8CB98CFF.toInt(), c(0xd9c0ff), "Wakanda forever", "Kingdom brief")
        )
        val NAMES = T.map { it.name to it.desc }
        private val HOME = listOf("Mail" to "mail", "Browser" to "web", "Music" to "music", "Maps" to "map", "Gallery" to "img", "Clock" to "clock", "Calendar" to "cal", "Files" to "file")
        private val DOCK = listOf("phone", "msg", "cam", "gear")
    }
    private val t = T[idx.coerceIn(0, T.size - 1)]
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var bg: Bitmap? = null; private var bgKey = ""
    private var sysT = 0L; private var bat = 100 to false

    private fun cssLinear(w: Int, h: Int, deg: Float, vararg stops: Pair<Float, Int>): Shader {
        val a = Math.toRadians(deg.toDouble()); val dx = sin(a).toFloat(); val dy = -cos(a).toFloat()
        val len = abs(w * dx) + abs(h * dy); val cx = w / 2f; val cy = h / 2f
        return LinearGradient(cx - dx * len / 2, cy - dy * len / 2, cx + dx * len / 2, cy + dy * len / 2, stops.map { it.second }.toIntArray(), stops.map { it.first }.toFloatArray(), Shader.TileMode.CLAMP)
    }

    private fun background(c: Canvas, w: Int, h: Int) {
        p.reset(); p.isAntiAlias = true
        p.shader = when (t.kind) {
            "iron" -> RadialGradient(w / 2f, 0f, h * 0.95f, intArrayOf(0xFF5A0D12.toInt(), 0xFF1A0507.toInt(), 0xFF070203.toInt()), floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP)
            "cap" -> cssLinear(w, h, 170f, 0f to 0xFF0B2A66.toInt(), .55f to 0xFF0A1A40.toInt(), 1f to 0xFF050C20.toInt())
            "thor" -> cssLinear(w, h, 175f, 0f to 0xFF101A30.toInt(), .5f to 0xFF0A1020.toInt(), 1f to 0xFF04060F.toInt())
            "hulk" -> cssLinear(w, h, 165f, 0f to 0xFF1B0F35.toInt(), .6f to 0xFF10240F.toInt(), 1f to 0xFF050A05.toInt())
            else -> RadialGradient(w / 2f, h.toFloat(), h * 0.85f, intArrayOf(0xFF2B1250.toInt(), 0xFF0C0816.toInt(), 0xFF030206.toInt()), floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP)
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)

        val sc = max(w / 390f, h / 792f)
        c.save(); c.translate((w - 390 * sc) / 2f, (h - 792 * sc) / 2f); c.scale(sc, sc)
        fun st(col: Int, a: Float, wd: Float) { p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = wd; p.strokeCap = Paint.Cap.ROUND; p.color = withAlpha(col, a) }
        fun fl(col: Int, a: Float) { p.reset(); p.isAntiAlias = true; p.color = withAlpha(col, a) }
        when (t.kind) {
            "iron" -> {
                p.reset(); p.shader = RadialGradient(195f, 470f, 190f, intArrayOf(withAlpha(0xFF9FF3FF.toInt(), .315f), withAlpha(0xFF4FD3FF.toInt(), .12f), 0), floatArrayOf(0f, .35f, 1f), Shader.TileMode.CLAMP); c.drawCircle(195f, 470f, 190f, p)
                st(0xFFF7C948.toInt(), .28f, 1f); c.drawCircle(195f, 470f, 150f, p)
                st(0xFFF7C948.toInt(), .4f, 2f); c.drawCircle(195f, 470f, 112f, p)
                st(0xFF8FE9FF.toInt(), .5f, 3f); c.drawCircle(195f, 470f, 70f, p)
                fl(0xFFBFF6FF.toInt(), .5f); c.drawCircle(195f, 470f, 30f, p)
                c.save(); c.translate(195f, 470f); st(0xFFF7C948.toInt(), .18f, 10f)
                c.drawPath(SvgUtil.path("M0-150v38M0 112v38M-150 0h38M112 0h38M-106-106l27 27M79 79l27 27M106-106l-27 27M-79 79l-27 27"), p); c.restore()
                st(0xFFF7C948.toInt(), .08f, 2f); c.drawPath(SvgUtil.path("M0 120L390 90M0 640l390 40"), p)
            }
            "cap" -> {
                c.save(); c.translate(195f, 460f)
                fl(0xFFC8202B.toInt(), .38f); c.drawCircle(0f, 0f, 200f, p)
                fl(0xFFF2F6FF.toInt(), .14f); c.drawCircle(0f, 0f, 156f, p)
                fl(0xFFC8202B.toInt(), .38f); c.drawCircle(0f, 0f, 112f, p)
                fl(0xFF1A49A8.toInt(), .8f); c.drawCircle(0f, 0f, 70f, p)
                fl(Color.WHITE, .85f); c.drawPath(SvgUtil.path("M0-52l14 33 36 3-27 24 8 35-31-19-31 19 8-35-27-24 36-3z"), p)
                c.restore()
                st(Color.WHITE, .06f, 1f); c.drawPath(SvgUtil.path("M0 60h390M0 90h390M0 120h390"), p)
            }
            "thor" -> {
                val bolt = SvgUtil.path("M260 60l-90 250h70l-80 300 150-290h-80z")
                val sh = LinearGradient(0f, 60f, 0f, 610f, 0xFFBFE8FF.toInt(), withAlpha(0xFF7FD2FF.toInt(), .2f), Shader.TileMode.CLAMP)
                p.reset(); p.isAntiAlias = true; p.shader = sh; p.alpha = 178; p.maskFilter = BlurMaskFilter(6f, BlurMaskFilter.Blur.NORMAL); c.drawPath(bolt, p)
                p.reset(); p.isAntiAlias = true; p.shader = sh; p.alpha = 242; c.drawPath(bolt, p)
                st(0xFF7FD2FF.toInt(), .25f, 2f); c.drawPath(SvgUtil.path("M40 160l40 50-30 40 50 60M330 380l-40 40 30 40-40 50M90 560l30 40-20 40"), p)
                fl(0xFF7FD2FF.toInt(), .05f); c.drawCircle(80f, 110f, 90f, p)
            }
            "hulk" -> {
                p.reset(); p.shader = RadialGradient(195f, 470f, 220f, withAlpha(0xFF9BEA4A.toInt(), .65f), 0, Shader.TileMode.CLAMP); c.drawCircle(195f, 470f, 220f, p)
                st(0xFF9BEA4A.toInt(), .22f, 2f); c.drawPath(SvgUtil.path("M195 330l60 35v70l-60 35-60-35v-70z"), p)
                st(0xFF9BEA4A.toInt(), .14f, 2f); c.drawPath(SvgUtil.path("M195 290l95 55v110l-95 55-95-55V345z"), p)
                st(0xFF9BEA4A.toInt(), .08f, 2f); c.drawPath(SvgUtil.path("M195 250l130 75v150l-130 75-130-75V325z"), p)
                fl(0xFF9B6CFF.toInt(), .18f); c.drawCircle(60f, 650f, 40f, p); c.drawCircle(340f, 140f, 55f, p)
            }
            else -> {
                st(0xFFB98CFF.toInt(), .22f, 8f); c.drawPath(SvgUtil.path("M70 90c30 80 40 170 20 250"), p)
                st(0xFFB98CFF.toInt(), .16f, 8f); c.drawPath(SvgUtil.path("M120 70c34 90 46 190 22 280"), p)
                st(0xFFB98CFF.toInt(), .10f, 8f); c.drawPath(SvgUtil.path("M170 60c36 96 48 200 24 296"), p)
                st(0xFFB98CFF.toInt(), .18f, 1.5f); c.drawPath(SvgUtil.path("M0 560l130-70 120 60 140-80"), p)
                st(0xFFB98CFF.toInt(), .10f, 1.5f); c.drawPath(SvgUtil.path("M0 610l130-70 120 60 140-80"), p); c.drawCircle(270f, 470f, 120f, p)
                st(0xFFB98CFF.toInt(), .08f, 1.5f); c.drawPath(SvgUtil.path("M270 350v240M150 470h240"), p)
                fl(0xFFB98CFF.toInt(), .07f); c.drawCircle(195f, 640f, 130f, p)
            }
        }
        c.restore()
    }

    private fun txt(cv: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, tf: Typeface, ls: Float = 0f, align: Paint.Align = Paint.Align.LEFT) {
        p.reset(); p.isAntiAlias = true; p.typeface = tf; p.textSize = size; p.color = color; p.letterSpacing = ls; p.textAlign = align
        cv.drawText(s, x, y, p)
    }

    private fun appIcon(cv: Canvas, icon: String, cx: Float, cy: Float) {
        val r = RectF(cx - 29f, cy - 29f, cx + 29f, cy + 29f)
        p.reset(); p.isAntiAlias = true; p.shader = LinearGradient(r.left, r.top, r.right, r.bottom, t.ib1, t.ib2, Shader.TileMode.CLAMP)
        cv.drawRoundRect(r, 17.4f, 17.4f, p)
        p.reset(); p.isAntiAlias = true; p.shader = LinearGradient(r.left, r.top, r.centerX() + 10f, r.centerY() + 10f, 0x29FFFFFF, 0, Shader.TileMode.CLAMP)
        cv.drawRoundRect(r, 17.4f, 17.4f, p)
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f; p.color = t.ibd; cv.drawRoundRect(r, 17.4f, 17.4f, p)
        p.strokeWidth = 1.8f; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND; p.color = t.ifc
        Icons.draw(cv, icon, cx, cy, 27f, p)
    }

    override fun draw(cv: Canvas, w: Int, h: Int, now: Long) {
        if (now - sysT > 5000) { sysT = now; bat = Sys.battery(ctx) }
        val key = "$w $h"
        if (bg == null || bgKey != key) { bg = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { background(Canvas(it), w, h) }; bgKey = key }
        cv.drawBitmap(bg!!, 0f, 0f, null)

        // gentle pulse on the hero emblem
        val pulse = 0.5f + 0.5f * sin(now / 900.0).toFloat()
        val sc0 = max(w / 390f, h / 792f)
        val ex = (w - 390 * sc0) / 2f + 195f * sc0; val ey = (h - 792 * sc0) / 2f + (if (t.kind == "iron" || t.kind == "hulk") 470f else if (t.kind == "cap") 460f else 400f) * sc0
        p.reset(); p.shader = RadialGradient(ex, ey, 130f * sc0, withAlpha(t.ac, 0.22f * pulse), 0, Shader.TileMode.CLAMP); cv.drawCircle(ex, ey, 130f * sc0, p)

        val s = min(w / 370f, h / 792f); val H = h / s
        cv.save(); cv.translate((w - 370 * s) / 2f, 0f); cv.scale(s, s)
        val cal = Calendar.getInstance(); val hr = cal.get(Calendar.HOUR_OF_DAY); val mi = cal.get(Calendar.MINUTE)
        val light = Typeface.create("sans-serif-light", Typeface.NORMAL); val reg = Typeface.create("sans-serif", Typeface.NORMAL)
        val bold = Typeface.create("sans-serif", Typeface.BOLD); val heavy = Typeface.create("sans-serif-black", Typeface.NORMAL)

        // clock
        val hh = (if (hr % 12 == 0) 12 else hr % 12).toString()
        p.reset(); p.isAntiAlias = true; p.textSize = 68f; p.letterSpacing = -0.03f
        p.typeface = light; val hw = p.measureText(hh); p.typeface = heavy; val cw = p.measureText(":")
        txt(cv, hh, 24f, 118f, 68f, t.tx, light, -0.03f); txt(cv, ":", 24f + hw, 118f, 68f, t.ac, heavy, -0.03f); txt(cv, two(mi), 24f + hw + cw, 118f, 68f, t.tx, light, -0.03f)
        txt(cv, "${DAYS[cal.get(Calendar.DAY_OF_WEEK) - 1]}, ${cal.get(Calendar.DAY_OF_MONTH)} ${MONTHS[cal.get(Calendar.MONTH)]}", 24f, 147f, 14f, t.mu, reg)
        val q = t.quest.uppercase(); p.reset(); p.textSize = 12f; p.letterSpacing = 0.06f; p.typeface = bold
        val qw = p.measureText(q) + 24f
        p.reset(); p.isAntiAlias = true; p.color = t.cd; cv.drawRoundRect(RectF(24f, 158f, 24f + qw, 181f), 12f, 12f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1f; p.color = t.ln; cv.drawRoundRect(RectF(24f, 158f, 24f + qw, 181f), 12f, 12f, p)
        txt(cv, q, 36f, 174f, 12f, t.ac, bold, 0.06f)

        // mission card with live rows
        val card = RectF(18f, 195f, 352f, 339f)
        p.reset(); p.isAntiAlias = true; p.color = t.cd; cv.drawRoundRect(card, 22f, 22f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1f; p.color = t.ln; cv.drawRoundRect(card, 22f, 22f, p)
        txt(cv, t.title.uppercase(), 34f, 219f, 11f, t.ac, reg, 0.12f)
        val pct = Math.round((hr * 60 + mi) / 14.4f)
        fun row(i: Int, label: String, mid: Float?, midText: String?, value: String) {
            val y = 232f + i * 31f
            if (i > 0) { p.reset(); p.color = t.ln; cv.drawRect(34f, y, 336f, y + 1f, p) }
            txt(cv, label, 34f, y + 21f, 13.5f, t.tx, reg)
            if (mid != null) {
                p.reset(); p.textSize = 13.5f; val lw = p.measureText(label)
                val bx = 34f + lw + 12f
                p.reset(); p.isAntiAlias = true; p.color = t.ln; cv.drawRoundRect(RectF(bx, y + 15f, bx + 90f, y + 21f), 3f, 3f, p)
                p.shader = LinearGradient(bx, 0f, bx + 90f, 0f, t.ac, t.ac2, Shader.TileMode.CLAMP); cv.drawRoundRect(RectF(bx, y + 15f, bx + 90f * mid, y + 21f), 3f, 3f, p)
            }
            if (midText != null) txt(cv, midText, 112f, y + 21f, 12f, t.mu, reg)
            txt(cv, value, 336f, y + 21f, 13.5f, t.tx, bold, 0f, Paint.Align.RIGHT)
        }
        row(0, "Battery", bat.first / 100f, null, "${bat.first}%")
        row(1, "Day passed", pct / 100f, null, "$pct%")
        row(2, "Date", null, DAYS[cal.get(Calendar.DAY_OF_WEEK) - 1], "${cal.get(Calendar.DAY_OF_MONTH)} ${MONTHS[cal.get(Calendar.MONTH)]}")

        // app grid
        HOME.forEachIndexed { i, (name, icon) ->
            val cx = 18f + (i % 4) * 85f + 39.5f; val cy = 353f + (i / 4) * 94f + 29f
            appIcon(cv, icon, cx, cy)
            txt(cv, name, cx, cy + 29f + 6f + 11f, 11.5f, t.tx, reg, 0f, Paint.Align.CENTER)
        }

        // dots + dock
        p.reset(); p.isAntiAlias = true; p.color = t.ac; cv.drawRoundRect(RectF(185f - 17f, H - 157f, 185f + 3f, H - 150f), 3.5f, 3.5f, p)
        p.color = withAlpha(t.mu, .5f); cv.drawRoundRect(RectF(185f + 10f, H - 157f, 185f + 17f, H - 150f), 3.5f, 3.5f, p)
        val dock = RectF(14f, H - 34f - 82f, 356f, H - 34f)
        p.reset(); p.isAntiAlias = true; p.color = t.dk; cv.drawRoundRect(dock, 30f, 30f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1f; p.color = t.ln; cv.drawRoundRect(dock, 30f, 30f, p)
        DOCK.forEachIndexed { i, icon -> appIcon(cv, icon, 14f + 10f + 29f + i * ((342f - 20f - 58f) / 3f), dock.centerY()) }
        cv.restore()
    }
}

// ======================================================================================
// Soft Widgets (reuses the home-screen renderer, including the live astronaut and wave)
// ======================================================================================

class SoftScene(private val ctx: Context, theme: SoftTheme) : WallScene {
    override val fps = 30
    companion object {
        val NAMES = SoftTheme.values().map { it.label to it.description }
    }
    private val r = SoftRenderer(theme)
    private var bmp: Bitmap? = null
    private var sprite: Bitmap? = null
    private var key = ""
    private var spriteS = 0f

    override fun draw(cv: Canvas, w: Int, h: Int, now: Long) {
        val cal = Calendar.getInstance()
        val (bat, chg) = Sys.battery(ctx)
        val top = Sys.statusBarHeight(ctx)
        val k = "$w $h ${cal.get(Calendar.DAY_OF_YEAR)} $bat $chg"
        r.setLayout(w, h, top, (24 * ctx.resources.displayMetrics.density).toInt())
        if (k != key || bmp == null) {
            key = k
            val b = bmp?.takeIf { it.width == w && it.height == h } ?: Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { bmp = it }
            val week = cal.clone() as Calendar
            week.add(Calendar.DAY_OF_YEAR, -(cal.get(Calendar.DAY_OF_WEEK) - 1))
            r.drawStatic(Canvas(b), SoftRenderer.State(week, cal.get(Calendar.DAY_OF_WEEK) - 1, bat, chg))
        }
        if (sprite == null || spriteS != r.s) { sprite = r.buildAstronaut(); spriteS = r.s }
        cv.drawBitmap(bmp!!, 0f, 0f, null)
        r.drawLive(cv, cal, now, sprite)
    }
}
