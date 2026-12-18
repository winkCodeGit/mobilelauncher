package com.mareana.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// Avengers and Aurora Dial live wallpapers (wallpaper only: no app icons or launcher grid).

class AvengersScene(private val ctx: Context, idx: Int) : WallScene {
    override val fps = 24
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

        // slow rotating rings around the hero emblem (replaces the old app grid)
        val ang = (now % 60000L) / 60000f * 360f
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = 1.2f; p.color = withAlpha(t.ac, .35f)
        p.pathEffect = android.graphics.DashPathEffect(floatArrayOf(7f, 9f), 0f)
        val cy0 = if (t.kind == "iron" || t.kind == "hulk") 470f else if (t.kind == "cap") 460f else 400f
        cv.save(); cv.rotate(ang, 185f, cy0); cv.drawCircle(185f, cy0, 178f, p); cv.restore()
        cv.save(); cv.rotate(-ang * 1.6f, 185f, cy0); p.color = withAlpha(t.ac2, .3f); cv.drawCircle(185f, cy0, 205f, p); cv.restore()
        for (k in 0 until 3) {
            val a2 = Math.toRadians((ang * 2 + k * 120).toDouble()); p.reset(); p.isAntiAlias = true; p.color = withAlpha(t.ac, .8f)
            cv.drawCircle(185f + 178f * cos(a2).toFloat(), cy0 + 178f * sin(a2).toFloat(), 3.2f, p)
        }
        cv.restore()
    }
}


class AuroraScene(private val ctx: Context, idx: Int) : WallScene {
    override val fps = 24
    private class Mood(val name: String, val c1: Int, val c2: Int, val c3: Int, val ac: Int, val onac: Int)
    companion object {
        val NAMES = listOf("Aurora" to "Teal, violet & pink glow", "Ember" to "Orange, crimson & gold", "Tide" to "Deep blue to cyan", "Mono" to "Calm grey, no colour")
        private val MOODS = listOf(
            Mood("Aurora", 0xFF2DE2C3.toInt(), 0xFF7A5CFF.toInt(), 0xFFFF5FA8.toInt(), 0xFF7FF3DC.toInt(), 0xFF04201A.toInt()),
            Mood("Ember", 0xFFFF7A1A.toInt(), 0xFFE8243C.toInt(), 0xFFFFC14D.toInt(), 0xFFFFB066.toInt(), 0xFF2A0F00.toInt()),
            Mood("Tide", 0xFF1E7BFF.toInt(), 0xFF19D4FF.toInt(), 0xFF6A5CFF.toInt(), 0xFF8AD0FF.toInt(), 0xFF021A33.toInt()),
            Mood("Mono", 0xFF9AA0B4.toInt(), 0xFF4B5068.toInt(), 0xFFE8EAF2.toInt(), 0xFFF2F3F8.toInt(), 0xFF101218.toInt())
        )
    }
    private val m = MOODS[idx.coerceIn(0, MOODS.size - 1)]
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var sysT = 0L; private var bat = 100 to false; private var sto = 0f to 1f

    private fun ownerSuffix(): String {
        val n = ctx.getSharedPreferences("wallpaper_prefs", Context.MODE_PRIVATE).getString("owner_name", "Fahad")?.trim().orEmpty()
        return if (n.isEmpty()) "" else ", " + n.uppercase()
    }

    private fun blob(cv: Canvas, cx: Float, cy: Float, r: Float, c: Int, a: Float) {
        p.reset(); p.isAntiAlias = true
        p.shader = RadialGradient(cx, cy, r, intArrayOf(withAlpha(c, a), withAlpha(c, a * 0.9f), withAlpha(c, 0f)), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        cv.drawCircle(cx, cy, r, p)
    }

    private fun txt(cv: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, tf: Typeface, ls: Float = 0f, align: Paint.Align = Paint.Align.LEFT) {
        p.reset(); p.isAntiAlias = true; p.typeface = tf; p.textSize = size; p.color = color; p.letterSpacing = ls; p.textAlign = align
        cv.drawText(s, x, y, p)
    }

    override fun draw(cv: Canvas, w: Int, h: Int, now: Long) {
        if (now - sysT > 5000) { sysT = now; bat = Sys.battery(ctx); sto = Sys.storage() }
        val s = min(w / 370f, h / 792f); val H = h / s
        cv.drawColor(0xFF05060D.toInt())
        cv.save(); cv.translate((w - 370 * s) / 2f, 0f); cv.scale(s, s)

        // drifting colour blobs
        val f1 = alt(now, 14000); val f2 = alt(now, 17000); val f3 = 1f - alt(now, 19000)
        blob(cv, 75f + 70f * f1, 105f + 90f * f1, 165f * (1f + 0.15f * f1), m.c1, 0.75f)
        blob(cv, 330f - 80f * f2, 390f - 70f * f2, 150f * (1f - 0.1f * f2), m.c2, 0.75f)
        blob(cv, 140f + 70f * f3, H - 20f + 90f * f3, 130f * (1f + 0.15f * f3), m.c3, 0.5f)
        p.reset(); p.shader = RadialGradient(185f, 0f, H * 0.95f, intArrayOf(0, 0, 0x8C000000.toInt()), floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP)
        cv.drawRect(-200f, 0f, 570f, H, p)

        val cal = Calendar.getInstance(); val hr = cal.get(Calendar.HOUR_OF_DAY); val mi = cal.get(Calendar.MINUTE)
        val thin = Typeface.create("sans-serif-thin", Typeface.NORMAL); val reg = Typeface.create("sans-serif", Typeface.NORMAL)
        val light = Typeface.create("sans-serif-light", Typeface.NORMAL); val semi = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        txt(cv, (if (hr < 12) "GOOD MORNING" else if (hr < 17) "GOOD AFTERNOON" else "GOOD EVENING") + ownerSuffix(), 24f, 67f, 13f, withAlpha(Color.WHITE, .7f), reg, 0.14f)
        p.reset(); p.isAntiAlias = true; p.typeface = thin; p.textSize = 96f; p.letterSpacing = -0.05f
        p.shader = LinearGradient(0f, 71f, 0f, 167f, intArrayOf(Color.WHITE, Color.WHITE, m.ac), floatArrayOf(0f, 0.3f, 1f), Shader.TileMode.CLAMP)
        cv.drawText("${if (hr % 12 == 0) 12 else hr % 12}:${two(mi)}", 24f, 153f, p)
        txt(cv, "${DAYS[cal.get(Calendar.DAY_OF_WEEK) - 1]}, ${cal.get(Calendar.DAY_OF_MONTH)} ${MONTHS[cal.get(Calendar.MONTH)]}", 24f, 183f, 15f, withAlpha(Color.WHITE, .8f), reg)

        // glass cards
        fun glass(x: Float, y: Float, w2: Float, h2: Float) {
            p.reset(); p.isAntiAlias = true; p.color = 0x14FFFFFF; cv.drawRoundRect(RectF(x, y, x + w2, y + h2), 24f, 24f, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1f; p.color = 0x29FFFFFF; cv.drawRoundRect(RectF(x, y, x + w2, y + h2), 24f, 24f, p)
        }
        fun card(x: Float, y: Float, label: String, big: String, sub: String) {
            glass(x, y, 161f, 86f)
            txt(cv, label.uppercase(), x + 16f, y + 24f, 10.5f, withAlpha(Color.WHITE, .65f), reg, 0.12f)
            txt(cv, big, x + 16f, y + 56f, 28f, Color.WHITE, light)
            txt(cv, sub, x + 16f, y + 74f, 12.5f, withAlpha(Color.WHITE, .75f), reg)
        }
        card(18f, 262f, "Storage", "${sto.first.toInt()} GB", "of ${sto.second.toInt()} GB used")
        card(191f, 262f, "Battery", "${bat.first}%", if (bat.second) "Charging" else "On battery")
        glass(18f, 360f, 334f, 84f)
        val pct = Math.round((hr * 60 + mi) / 14.4f)
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = 6f; p.strokeCap = Paint.Cap.ROUND
        p.color = 0x26FFFFFF; cv.drawCircle(62f, 402f, 24f, p)
        p.color = m.ac; cv.drawArc(RectF(38f, 378f, 86f, 426f), -90f, 360f * pct / 100f, false, p)
        txt(cv, "$pct%", 62f, 406f, 12f, Color.WHITE, Typeface.create("sans-serif", Typeface.BOLD), align = Paint.Align.CENTER)
        txt(cv, "DAY PROGRESS", 104f, 391f, 10.5f, withAlpha(Color.WHITE, .65f), reg, 0.12f)
        txt(cv, "Today · ${DAYS[cal.get(Calendar.DAY_OF_WEEK) - 1]}", 104f, 413f, 17f, Color.WHITE, semi)
        txt(cv, "${100 - pct}% of the day left", 104f, 432f, 12.5f, withAlpha(Color.WHITE, .7f), reg)

        // hour dial: twelve markers around a slow ring; the current hour sits at the top and glows
        val dcy = H - 30f; val R = 170f
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f; p.color = 0x33FFFFFF
        p.pathEffect = DashPathEffect(floatArrayOf(6f, 5f), (now / 120L % 11).toFloat()); cv.drawCircle(185f, dcy, R, p)
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = 1f; p.color = 0x17FFFFFF; cv.drawCircle(185f, dcy, 232f, p)
        val hf = (hr % 12) + mi / 60f
        for (i in 0 until 12) {
            var ang = (i - hf) * 30f; if (ang > 180f) ang -= 360f; if (ang < -180f) ang += 360f
            if (abs(ang) > 95f) continue
            val a = Math.toRadians(ang.toDouble())
            val x = 185f + R * sin(a).toFloat(); val y = dcy - R * cos(a).toFloat()
            val near = max(0f, 1f - abs(ang) / 30f)
            val rad = 6f * (1f + 1.6f * near)
            if (near > 0.2f) blob(cv, x, y, rad + 30f, m.ac, 0.5f * near)
            p.reset(); p.isAntiAlias = true; p.color = if (near > 0.5f) m.ac else 0x55FFFFFF; cv.drawCircle(x, y, rad, p)
            if (near > 0.3f) txt(cv, (if (i == 0) 12 else i).toString(), x, y + rad + 18f, 13f, withAlpha(Color.WHITE, near), semi, 0f, Paint.Align.CENTER)
        }
        txt(cv, DAYS[cal.get(Calendar.DAY_OF_WEEK) - 1].uppercase(), 185f, dcy - 100f, 12f, withAlpha(Color.WHITE, .55f), reg, 0.3f, Paint.Align.CENTER)
        cv.restore()
    }
}

