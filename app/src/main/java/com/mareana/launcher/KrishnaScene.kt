package com.mareana.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Extra animated effect that goes with each Krishna style. */
enum class KrishnaFx { SHOOT, SPARKS, PETALS, FIREFLIES, MIST }

/** Each style is the same artwork, re-coloured with a colour matrix (R,G,B,A rows of 5), plus its own effect. */
enum class KrishnaTheme(
    val label: String, val description: String, val fx: KrishnaFx, val m: FloatArray,
    val txt: String, val star: String, val glow: String,
) {
    BLUE("Moonlit Blue", "Original blue night + shooting stars", KrishnaFx.SHOOT,
        floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f), "#F3E3A0", "#FFFFFF", "#FFF2B0"),
    GOLD("Golden Hour", "Warm gold + rising sparks", KrishnaFx.SPARKS,
        floatArrayOf(.25f, .3f, 1f, 0f, 0f, .08f, .34f, .5f, 0f, 0f, .03f, .04f, .1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f), "#FFE08A", "#FFF1C8", "#FFD27A"),
    ROSE("Radha Rose", "Rose twilight + falling petals", KrishnaFx.PETALS,
        floatArrayOf(.3f, .1f, .75f, 0f, 0f, .15f, .3f, .3f, 0f, 0f, .2f, .2f, .85f, 0f, 0f, 0f, 0f, 0f, 1f, 0f), "#FFDCEA", "#FFE6F0", "#FFC4DC"),
    EMERALD("Yamuna Emerald", "Teal river night + fireflies", KrishnaFx.FIREFLIES,
        floatArrayOf(.2f, 0f, .1f, 0f, 0f, .2f, .5f, .8f, 0f, 0f, .1f, .4f, .5f, 0f, 0f, 0f, 0f, 0f, 1f, 0f), "#C4F7E8", "#D8FFF4", "#BDFBE6"),
    VIOLET("Violet Twilight", "Purple dusk + shooting stars", KrishnaFx.SHOOT,
        floatArrayOf(.4f, .1f, .55f, 0f, 0f, .1f, .2f, .2f, 0f, 0f, .2f, .1f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f), "#E9DCFF", "#EFE6FF", "#E3D4FF"),
    SILVER("Silver Mist", "Soft grey-blue + thick drifting mist", KrishnaFx.MIST,
        floatArrayOf(.45f, .45f, .1f, 0f, 0f, .4f, .5f, .1f, 0f, 5f, .4f, .4f, .25f, 0f, 10f, 0f, 0f, 0f, 1f, 0f), "#EAF2FF", "#FFFFFF", "#E8F0FF"),
    EMBER("Diwali Ember", "Deep amber + rising embers", KrishnaFx.SPARKS,
        floatArrayOf(.2f, .2f, 1.1f, 0f, 0f, .1f, .35f, .4f, 0f, 0f, .05f, .05f, .05f, 0f, 0f, 0f, 0f, 0f, 1f, 0f), "#FFC65E", "#FFD9A0", "#FFB04A");

    val cTxt get() = Color.parseColor(txt); val cStar get() = Color.parseColor(star); val cGlow get() = Color.parseColor(glow)
}

/**
 * Krishna live wallpaper (port of krishna.html). The artwork (res/drawable-nodpi/krishna_photo.jpg) fits the screen
 * width and sits at the bottom; the dark sky above it is filled with twinkling stars and the mantra. Over the artwork:
 * a pulsing moon with rings, drifting mist, sparkles on the feathers and jewels, flute notes, and the style's effect.
 */
class KrishnaScene(private val ctx: Context, private val th: KrishnaTheme) : WallScene {
    override val fps = 30
    companion object {
        val NAMES = KrishnaTheme.values().map { it.label to it.description }
        private const val L1 = "ॐ कृष्णाय वासुदेवाय हरये परमात्मने॥"
        private const val L2 = "प्रणतः क्लेशनाशाय गोविंदाय नमो नमः ॥"
        private const val CYCLE = 15500L
        private const val IW = 714f; private const val IH = 1004f
        private const val SKY = 0xFF03060F.toInt()
        private fun hash(i: Int, k: Int): Float { val v = sin(i * 12.9898 + k * 78.233) * 43758.5453; return (v - Math.floor(v)).toFloat() }
        private var photo: Bitmap? = null
    }

    private val img: Bitmap? = photo ?: runCatching {
        BitmapFactory.decodeResource(ctx.resources, R.drawable.krishna_photo, BitmapFactory.Options().apply { inScaled = false })
    }.getOrNull().also { photo = it }

    private val photoP = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(ColorMatrix(th.m)) }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
    private val txtP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD); textAlign = Paint.Align.LEFT }
    private val clockP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL); textAlign = Paint.Align.LEFT }
    private val dateP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); textAlign = Paint.Align.CENTER }
    private val screenP = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN) }
    private val oval = RectF()
    private val spark = Path().apply { moveTo(0f, -7f); lineTo(1.6f, -1.6f); lineTo(7f, 0f); lineTo(1.6f, 1.6f); lineTo(0f, 7f); lineTo(-1.6f, 1.6f); lineTo(-7f, 0f); lineTo(-1.6f, -1.6f); close() }
    private var mantraStart = 0L

    override fun onTap(x: Float, y: Float) { mantraStart = -1L }   // replay the mantra

    private fun withA(c: Int, a: Int) = (c and 0x00FFFFFF) or (a.coerceIn(0, 255) shl 24)

    override fun draw(cv: Canvas, w: Int, h: Int, now: Long) {
        if (mantraStart < 0) mantraStart = now
        val t = now / 1000f
        cv.drawColor(SKY)
        val k = w / IW; val imH = IH * k; val top = h - imH
        val px = { x: Float -> x * k }; val py = { y: Float -> top + y * k }
        val mx = px(388f); val my = py(433f); val mr = 239f * k
        val u = w / 370f

        // stars in the dark sky and just above the moon
        val zone = maxOf(60f * u, top + imH * .2f)
        for (i in 0 until 150) {
            val y = hash(i, 6) * zone; val x = hash(i, 5) * w
            val f = if (y > top) (1f - (y - top) / (zone - top + 1f)).coerceIn(0f, 1f) else 1f
            val big = hash(i, 7) < .12f
            val r = (if (big) 1.1f + hash(i, 8) * .6f else .4f + hash(i, 8) * .6f) * u
            val per = 1.6f + hash(i, 9) * 3.4f
            val a = .5f - .5f * cos((t / per + hash(i, 10)) * 2 * PI.toFloat())
            fill.color = withA(th.cStar, (30 + 225 * a).toInt().let { (it * f).toInt() })
            cv.drawCircle(x, y, r * (.7f + .55f * a), fill)
        }
        for (i in 0 until 10) {
            val x = 10f * u + hash(i, 11) * (w - 20f * u); val y = 10f * u + hash(i, 12) * zone * .9f
            val a = .5f - .5f * cos((t / (3f + hash(i, 13) * 3f) + hash(i, 14)) * 2 * PI.toFloat())
            if (a < .03f) continue
            fill.color = withA(th.cStar, (255 * a).toInt())
            cv.save(); cv.translate(x, y); cv.rotate(45f * a); cv.scale(a * u, a * u); cv.drawPath(spark, fill); cv.restore()
        }
        if (th.fx == KrishnaFx.SHOOT) shooting(cv, t, u)

        // the artwork, breathing very slightly
        img?.let { b ->
            val sc = 1f + .014f * (.5f - .5f * cos(t / 12f * 2 * PI.toFloat()))
            cv.save(); cv.scale(sc, sc, w / 2f, h.toFloat())
            oval.set(0f, top, w.toFloat(), h.toFloat())
            cv.drawBitmap(b, null, oval, photoP)
            cv.restore()
        }
        // fade the top edge of the artwork into the sky
        fill.shader = LinearGradient(0f, top, 0f, top + imH * .16f, SKY, 0, Shader.TileMode.CLAMP)
        cv.drawRect(0f, top - 1f, w.toFloat(), top + imH * .16f, fill); fill.shader = null

        // moon pulse + rings
        val pulse = .5f - .5f * cos(t / 5f * 2 * PI.toFloat())
        screenP.shader = RadialGradient(mx, my, mr * 1.45f, intArrayOf(0, 0, withA(th.cGlow, 140), 0), floatArrayOf(0f, .78f, .9f, 1f), Shader.TileMode.CLAMP)
        screenP.alpha = (255 * (.15f + .6f * pulse)).toInt()
        cv.drawCircle(mx, my, mr * 1.45f, screenP); screenP.shader = null
        stroke.strokeWidth = 1.2f * u
        for (i in 0 until 3) {
            val q = (((t - i * 2f) % 6f) + 6f) % 6f / 6f
            stroke.color = withA(th.cGlow, (130 * (1f - q)).toInt()); cv.drawCircle(mx, my, mr * 1.02f * (1f + .7f * q), stroke)
        }

        // sparkles on feathers, earring, necklace, bracelet
        val pts = arrayOf(395f to 300f, 480f to 352f, 312f to 372f, 340f to 555f, 388f to 690f, 520f to 775f, 485f to 375f, 330f to 585f)
        fill.color = Color.WHITE
        for ((i, p) in pts.withIndex()) {
            val a = .5f - .5f * cos((t / (2.4f + i * .37f) - i * .3f) * 2 * PI.toFloat())
            if (a < .03f) continue
            fill.alpha = (255 * a).toInt()
            cv.save(); cv.translate(px(p.first), py(p.second)); cv.rotate(60f * a); cv.scale(a * u, a * u); cv.drawPath(spark, fill); cv.restore()
        }
        fill.alpha = 255

        // drifting mist
        val mc = if (th.fx == KrishnaFx.MIST) 7 else 4
        for (i in 0 until mc) {
            val dur = 16f + hash(i, 40) * 14f
            val dx = 60f * u * sin((t / dur + hash(i, 41)) * PI.toFloat())
            val cx = (40f + hash(i, 42) * 290f) * u + dx; val cy = py(560f) + i * (imH * .4f / mc)
            val rx = (110f + hash(i, 43) * 60f) * u; val ry = (16f + hash(i, 44) * 12f) * u
            fill.shader = RadialGradient(cx, cy, rx, intArrayOf(Color.argb(if (th.fx == KrishnaFx.MIST) 120 else 70, 207, 226, 255), 0), null, Shader.TileMode.CLAMP)
            cv.save(); cv.translate(0f, cy); cv.scale(1f, ry / rx); cv.translate(0f, -cy); cv.drawCircle(cx, cy, rx, fill); cv.restore()
            fill.shader = null
        }

        // flute notes drifting up from the flute's mouthpiece
        txtP.textSize = 16f * u
        for (i in 0 until 5) {
            val q = (((t - i * 1.1f) % 5.5f) + 5.5f) % 5.5f / 5.5f
            val a = if (q < .15f) q / .15f else (1f - q) / .85f
            txtP.color = withA(th.cTxt, (240 * a).toInt()); txtP.clearShadowLayer()
            cv.save(); cv.translate(px(478f) + i * 3f + 36f * u * q, py(592f) - i * 2f - 110f * u * q); cv.rotate(14f * q); cv.scale(.6f + .6f * q, .6f + .6f * q)
            cv.drawText(if (i % 2 == 0) "♪" else "♫", 0f, 0f, txtP); cv.restore()
        }

        extras(cv, w, h, t, u)
        timeWidget(cv, w, h, u, t)
        mantra(cv, w, h, top, u, now)
    }

    /** Big thin clock with the date under it, at the top of the sky. The colon blinks every second. */
    private fun timeWidget(cv: Canvas, w: Int, h: Int, u: Float, t: Float) {
        val c = java.util.Calendar.getInstance()
        val is24 = android.text.format.DateFormat.is24HourFormat(ctx)
        val hr = if (is24) c.get(java.util.Calendar.HOUR_OF_DAY) else (c.get(java.util.Calendar.HOUR) .let { if (it == 0) 12 else it })
        val hs = if (is24) "%02d".format(hr) else hr.toString()
        val ms = "%02d".format(c.get(java.util.Calendar.MINUTE))
        val big = 50f * u
        clockP.textSize = big
        val cw = clockP.measureText(":"); val hw = clockP.measureText(hs); val mw = clockP.measureText(ms)
        var x = (w - (hw + cw + mw)) / 2f
        val y = h * .062f + big
        clockP.color = Color.WHITE
        clockP.setShadowLayer(big * .35f, 0f, 0f, withA(th.cTxt, 140))
        cv.drawText(hs, x, y, clockP); x += hw
        clockP.alpha = if (c.get(java.util.Calendar.SECOND) % 2 == 0) 255 else 70
        cv.drawText(":", x, y, clockP); x += cw
        clockP.alpha = 255
        cv.drawText(ms, x, y, clockP); clockP.clearShadowLayer()
        val days = arrayOf("SUNDAY", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY")
        val mons = arrayOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")
        val date = "${days[c.get(java.util.Calendar.DAY_OF_WEEK) - 1]}  ${c.get(java.util.Calendar.DAY_OF_MONTH)} ${mons[c.get(java.util.Calendar.MONTH)]}"
        dateP.textSize = 11f * u; dateP.letterSpacing = .28f; dateP.color = withA(th.cTxt, 230)
        cv.drawText(date, w / 2f, y + 22f * u, dateP)
    }

    private fun shooting(cv: Canvas, t: Float, u: Float) {
        stroke.strokeWidth = 1.8f * u
        for (i in 0 until 4) {
            val k = (((t - i * 2.6f) % 9f) + 9f) % 9f / 9f
            if (k > .12f) continue
            val q = k / .12f; val a = if (q < .15f) q / .15f else 1f - (q - .15f) / .85f
            val x = (230f + i * 45f - 150f * q) * u; val y = (30f + i * 38f + 95f * q) * u
            for (j in 0 until 6) {
                stroke.color = withA(th.cStar, (255 * a * (1f - j / 6f)).toInt())
                cv.drawLine(x + j * 10f * u, y - j * 6.3f * u, x + (j + 1) * 10f * u, y - (j + 1) * 6.3f * u, stroke)
            }
        }
    }

    private fun extras(cv: Canvas, w: Int, h: Int, t: Float, u: Float) {
        when (th.fx) {
            KrishnaFx.PETALS -> for (i in 0 until 14) {
                val dur = 9f + hash(i, 20) * 7f; val k = ((t + hash(i, 21) * dur) % dur) / dur
                val x = hash(i, 22) * w + 40f * u * sin(k * PI.toFloat() * 2); val y = -20f + k * (h + 40f)
                cv.save(); cv.translate(x, y); cv.rotate(k * 360f)
                fill.color = Color.argb(215, 255, 150, 190); oval.set(-5f * u, -6.5f * u, 5f * u, 6.5f * u); cv.drawOval(oval, fill); cv.restore()
            }
            KrishnaFx.FIREFLIES -> for (i in 0 until 16) {
                val per = 4f + hash(i, 23) * 4f; val k = (t / per + hash(i, 24)) * 2 * PI.toFloat()
                val x = (.04f + hash(i, 25) * .9f) * w + 26f * u * sin(k); val y = (.45f + hash(i, 26) * .47f) * h + 24f * u * sin(k * .8f)
                val a = abs(sin(k * .6f))
                fill.color = Color.argb((70 * a).toInt(), 157, 255, 122); cv.drawCircle(x, y, 9f * u, fill)
                fill.color = Color.argb((255 * a).toInt(), 200, 255, 176); cv.drawCircle(x, y, 2.2f * u, fill)
            }
            KrishnaFx.SPARKS -> for (i in 0 until 24) {
                val dur = 4f + hash(i, 27) * 4f; val k = ((t + hash(i, 28) * dur) % dur) / dur
                val x = (.03f + hash(i, 29) * .94f) * w + (hash(i, 30) - .5f) * 80f * u * k; val y = h - 20f * u - 520f * u * k
                val a = if (k < .15f) k / .15f else 1f - k
                fill.color = Color.argb((90 * a).toInt().coerceIn(0, 255), 255, 174, 43); cv.drawCircle(x, y, 5f * u, fill)
                fill.color = Color.argb((255 * a).toInt().coerceIn(0, 255), 255, 207, 107); cv.drawCircle(x, y, 1.6f * u, fill)
            }
            else -> {}
        }
    }

    /** The mantra: each word pops in with a glow, holds, then fades; the whole thing repeats. */
    private fun mantra(cv: Canvas, w: Int, h: Int, top: Float, u: Float, now: Long) {
        val tt = ((now - mantraStart) % CYCLE) / 1000f
        val size = 14f * u * 1.1f
        txtP.textSize = size
        var idx = 0
        val baseY = (top * .62f).coerceIn(h * .2f, h * .3f)
        for ((li, line) in listOf(L1, L2).withIndex()) {
            val words = line.split(" ")
            val gap = size * .52f
            val widths = words.map { txtP.measureText(it) }
            var x = (w - (widths.sum() + gap * (words.size - 1))) / 2f
            val y = baseY + size * (1.35f + li * 1.75f)
            for ((wi, wd) in words.withIndex()) {
                val q = tt - (0.25f + idx * .42f); idx++
                val a: Float; val sc: Float
                when {
                    q < 0f -> { a = 0f; sc = .4f }
                    q < .45f -> { a = q / .45f; sc = .4f + 1.0f * a }
                    q < .75f -> { a = 1f; sc = 1.22f - .22f * ((q - .45f) / .3f) }
                    q < 11.7f -> { a = 1f; sc = 1f }
                    q < 13.8f -> { a = 1f - (q - 11.7f) / 2.1f; sc = 1f }
                    else -> { a = 0f; sc = 1f }
                }
                if (a > .01f) {
                    cv.save(); cv.translate(x + widths[wi] / 2f, y); cv.scale(sc, sc)
                    txtP.setShadowLayer(size * .6f, 0f, 0f, withA(th.cTxt, (200 * a).toInt()))
                    txtP.color = withA(th.cTxt, (255 * a).toInt())
                    cv.drawText(wd, -widths[wi] / 2f, 0f, txtP); txtP.clearShadowLayer(); cv.restore()
                }
                x += widths[wi] + gap
            }
        }
    }
}
