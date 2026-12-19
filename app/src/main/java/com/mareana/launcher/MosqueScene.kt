package com.mareana.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** The styles of the Noor Mosque wallpaper: six animated mosque artworks and a collage of all of them. */
enum class MosqueTheme(val label: String, val description: String) {
    FOUNTAINS("Dusk Fountains", "Glowing lattice, beams, dancing fountains"),
    GRANDEUR("Sacred Grandeur", "White marble facade, glowing calligraphy"),
    WALLS("Calligraphy Walls", "Modern mosque, sky with drifting birds"),
    MINARETS("Sunset Minarets", "Tall lattice minarets, still pools at dusk"),
    ARCHES("Mountain Arches", "Golden lattice arches below the mountains"),
    MOONLIT("Moonlit Gate", "Night, crescent moon and the name of Allah"),
    COLLAGE("Collage", "All six together, each lighting up in turn")
}

/** One artwork + where its animations go. Coordinates are in the picture's own pixels. */
private class Scn(
    val res: Int, val iw: Float, val ih: Float, val rgb: IntArray, val light: Boolean, val stars: Float, val clouds: Boolean, val birds: Boolean,
    val pad: Float, val ff: Float = .12f, val pb: Boolean = false, val moon: FloatArray? = null,
    val beams: Array<FloatArray> = emptyArray(), val glows: Array<FloatArray> = emptyArray(), val fount: Array<FloatArray> = emptyArray(), val shim: FloatArray? = null)

/**
 * "Noor": mosque artworks as live wallpapers (port of mosque.html). Each picture fits the screen width and sits at the bottom;
 * the sky above is extended to match and holds twinkling stars, the clock (with the Islamic date) and Arabic calligraphy.
 * Over the artwork: glowing lights, light beams, fountains, drifting clouds and birds, shimmering water, depending on the scene.
 */
class MosqueScene(private val ctx: Context, private val th: MosqueTheme) : WallScene {
    override val fps = 24
    companion object {
        val NAMES = MosqueTheme.values().map { it.label to it.description }
        private val PHRASES = listOf(
            "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ" to "In the name of Allah, the Most Gracious, the Most Merciful",
            "سُبْحَانَ اللَّهِ" to "Glory be to Allah",
            "الْحَمْدُ لِلَّهِ" to "All praise is due to Allah",
            "اللَّهُ أَكْبَرُ" to "Allah is the Greatest",
            "لَا إِلَٰهَ إِلَّا اللَّهُ" to "There is no god but Allah")
        private const val PHRASE_MS = 9500L
        private fun hash(i: Int, k: Int): Float { val v = sin(i * 12.9898 + k * 78.233) * 43758.5453; return (v - Math.floor(v)).toFloat() }
        private fun f(vararg v: Float) = v
        private val FOUNT = arrayOf(f(14f, 822f, 70f), f(62f, 792f, 55f), f(123f, 792f, 70f), f(183f, 802f, 95f), f(218f, 802f, 85f),
            f(375f, 778f, 60f), f(497f, 782f, 60f), f(567f, 782f, 55f), f(635f, 782f, 65f), f(702f, 832f, 95f))
        private val SCENES: List<Scn> by lazy { listOf(
            Scn(R.drawable.mosque_photo, 732f, 880f, intArrayOf(38, 52, 70), false, .26f, true, false, 330f,
                beams = arrayOf(f(172f, 232f, 7f), f(675f, 225f, 7f)),
                glows = arrayOf(f(60f, 592f, 75f), f(150f, 588f, 62f), f(290f, 468f, 62f), f(410f, 470f, 42f), f(172f, 420f, 34f), f(675f, 425f, 62f), f(675f, 525f, 60f), f(675f, 610f, 48f), f(640f, 608f, 32f), f(460f, 690f, 95f)),
                fount = FOUNT, shim = f(0f, 732f, 795f, 872f)),
            Scn(R.drawable.mosque_2, 708f, 724f, intArrayOf(168, 186, 214), true, 0f, true, false, 330f, ff = .02f,
                glows = arrayOf(f(155f, 401f, 45f), f(220f, 406f, 45f), f(493f, 401f, 45f), f(556f, 406f, 45f), f(355f, 341f, 110f), f(300f, 476f, 40f), f(357f, 476f, 40f), f(404f, 476f, 40f), f(46f, 158f, 30f), f(666f, 158f, 30f), f(355f, 656f, 120f)),
                shim = f(0f, 708f, 531f, 724f)),
            Scn(R.drawable.mosque_3, 1040f, 782f, intArrayOf(154, 190, 223), true, 0f, true, true, 330f,
                glows = arrayOf(f(640f, 540f, 110f), f(860f, 440f, 80f), f(460f, 480f, 70f), f(150f, 470f, 50f), f(65f, 210f, 35f), f(975f, 215f, 35f), f(560f, 340f, 120f)),
                shim = f(260f, 880f, 590f, 700f)),
            Scn(R.drawable.mosque_4, 888f, 888f, intArrayOf(187, 198, 212), true, 0f, true, true, 330f,
                glows = arrayOf(f(285f, 250f, 120f), f(688f, 320f, 60f), f(520f, 500f, 120f), f(650f, 510f, 80f), f(170f, 520f, 70f), f(370f, 520f, 70f)),
                shim = f(0f, 888f, 610f, 888f)),
            Scn(R.drawable.mosque_5, 676f, 876f, intArrayOf(203, 212, 225), true, 0f, false, true, 330f,
                glows = arrayOf(f(240f, 470f, 150f), f(500f, 540f, 90f), f(465f, 290f, 70f)),
                shim = f(30f, 420f, 690f, 745f)),
            Scn(R.drawable.mosque_6, 440f, 760f, intArrayOf(26, 68, 116), false, .075f, false, false, 230f, pb = true, moon = f(345f, 100f, 48f),
                glows = arrayOf(f(160f, 225f, 90f), f(240f, 330f, 130f), f(95f, 480f, 90f), f(235f, 500f, 80f), f(385f, 520f, 70f)))
        ) }
        private val cache = HashMap<Int, Bitmap>()
        private fun load(ctx: Context, res: Int, sample: Int = 1): Bitmap? = cache.getOrPut(res * 10 + sample) {
            runCatching { BitmapFactory.decodeResource(ctx.resources, res, BitmapFactory.Options().apply { inScaled = false; inSampleSize = sample }) }.getOrNull() ?: return null
        }
    }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val photoP = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val screenP = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN) }
    private val ar = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL); textAlign = Paint.Align.LEFT; letterSpacing = 0f }
    private val latin = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; letterSpacing = 0f }
    private val rect = RectF()
    private val srcR = Rect()
    private var phraseStart = 0L
    private var hijri = ""; private var hijriMin = -1

    override fun onTap(x: Float, y: Float) { phraseStart = -1L }

    private fun a(c: Int, al: Float) = (c and 0x00FFFFFF) or ((al.coerceIn(0f, 1f) * 255).toInt() shl 24)
    private fun mix(c: IntArray, o: IntArray, t: Float) = Color.rgb((c[0] * (1 - t) + o[0] * t).toInt(), (c[1] * (1 - t) + o[1] * t).toInt(), (c[2] * (1 - t) + o[2] * t).toInt())

    private fun stars(cv: Canvas, zone: Float, fadeFrom: Float, n: Int, t: Float) {
        p.reset(); p.isAntiAlias = true
        for (i in 0 until n) {
            val y = hash(i, 6) * zone; val x = hash(i, 5) * 370f
            val fd = if (y > fadeFrom) max(0f, 1f - (y - fadeFrom) / (zone - fadeFrom)) else 1f
            val r = if (hash(i, 7) < .12f) 1.1f + hash(i, 8) * .6f else .4f + hash(i, 8) * .6f
            val al = .5f - .5f * cos((t / (1.6f + hash(i, 9) * 3.4f) + hash(i, 10)) * 2 * PI.toFloat())
            p.color = a(Color.WHITE, (.12f + .88f * al) * fd); cv.drawCircle(x, y, r * (.7f + .55f * al), p)
        }
    }

    override fun draw(cv: Canvas, w: Int, h: Int, now: Long) {
        if (phraseStart < 0) phraseStart = now
        val t = now / 1000f
        val s = w / 370f; val H = h / s
        cv.save(); cv.scale(s, s)
        val gold: Int; val tx: Int; val glow: Int; var pTop = 268f
        if (th == MosqueTheme.COLLAGE) {
            collage(cv, H, t); gold = Color.parseColor("#F0D58A"); tx = Color.WHITE; glow = Color.parseColor("#F0C75E"); pTop = 246f
        } else {
            val sc = SCENES[th.ordinal]
            scene(cv, sc, H, t)
            gold = if (sc.light) Color.parseColor("#8A6417") else Color.parseColor("#F0D58A")
            tx = if (sc.light) Color.parseColor("#1D2B44") else Color.WHITE
            glow = if (sc.light) Color.WHITE else Color.parseColor("#F0C75E")
            if (sc.pb) pTop = H - 160f
        }
        clock(cv, t, gold, tx, glow)
        phrase(cv, now, gold, tx, glow, pTop)
        cv.restore()
    }

    private fun scene(cv: Canvas, sc: Scn, H: Float, t: Float) {
        val k = 370f / sc.iw; val imH = sc.ih * k; val top = max(H - imH, sc.pad)
        val px = { x: Float -> x * k }; val py = { y: Float -> top + y * k }
        val fade = Color.rgb(sc.rgb[0], sc.rgb[1], sc.rgb[2])
        val topC = if (sc.light) mix(sc.rgb, intArrayOf(70, 110, 175), .45f) else mix(sc.rgb, intArrayOf(2, 4, 10), .7f)

        // extended sky
        p.reset(); p.isAntiAlias = true; p.color = fade; cv.drawRect(0f, 0f, 370f, H, p)
        p.shader = LinearGradient(0f, 0f, 0f, top + 4f, topC, fade, Shader.TileMode.CLAMP); cv.drawRect(0f, 0f, 370f, top + 4f, p)
        if (sc.stars > 0f) stars(cv, top + imH * sc.stars, top, 130, t)
        if (sc.clouds) for (i in 0 until 4) {
            val dx = 50f * sin((t / (30f + hash(i, 30) * 20f) + hash(i, 31)) * PI.toFloat())
            val cx = 60f + hash(i, 32) * 250f + dx; val cy = 90f + hash(i, 35) * (top + imH * .2f - 90f); val rx = 70f + hash(i, 33) * 50f; val ry = 10f + hash(i, 34) * 10f
            p.reset(); p.isAntiAlias = true
            p.shader = RadialGradient(cx, cy, rx, intArrayOf(a(Color.WHITE, if (sc.light) .55f else .22f), 0), null, Shader.TileMode.CLAMP)
            cv.save(); cv.translate(0f, cy); cv.scale(1f, ry / rx); cv.translate(0f, -cy); cv.drawCircle(cx, cy, rx, p); cv.restore()
        }

        // the artwork, breathing very slightly
        load(ctx, sc.res)?.let { b ->
            val bs = 1f + .01f * (.5f - .5f * cos(t / 14f * 2 * PI.toFloat()))
            cv.save(); cv.scale(bs, bs, 185f, H)
            rect.set(0f, top, 370f, top + imH); cv.drawBitmap(b, null, rect, photoP)
            cv.restore()
        }
        p.reset(); p.isAntiAlias = true
        p.shader = LinearGradient(0f, top - 1f, 0f, top + imH * sc.ff, fade, a(fade, 0f), Shader.TileMode.CLAMP)
        cv.drawRect(0f, top - 1f, 370f, top + imH * sc.ff, p)

        // birds crossing the sky
        if (sc.birds) for (i in 0 until 4) {
            val dur = 26f + hash(i, 60) * 18f; val u = (t / dur + hash(i, 61)) % 1f
            val x = -30f + u * 430f; val y = 110f + hash(i, 62) * (top + imH * .25f - 110f) + 14f * sin(u * 6f)
            val fl = .75f * cos(t * 9f + i) + .25f
            p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = 1.4f; p.strokeCap = Paint.Cap.ROUND; p.color = a(0xFF2A3548.toInt(), .6f)
            val path = Path().apply { moveTo(x - 6f, y); quadTo(x - 3f, y - 4.5f * fl, x, y); quadTo(x + 3f, y - 4.5f * fl, x + 6f, y) }
            cv.drawPath(path, p)
        }
        // light beams
        for ((i, m) in sc.beams.withIndex()) {
            val x = px(m[0]); val y = py(m[1]); val bw = m[2] * k
            val pulse = .35f + .65f * (.5f - .5f * cos(t / (3.5f + i) * 2 * PI.toFloat()))
            val path = Path().apply { moveTo(x - bw, y); lineTo(x - 26f * k, y - 230f); lineTo(x + 26f * k, y - 230f); lineTo(x + bw, y); close() }
            screenP.shader = LinearGradient(0f, y, 0f, y - 230f, a(0xFFFFF4D6.toInt(), .75f * pulse), 0, Shader.TileMode.CLAMP)
            cv.drawPath(path, screenP); screenP.shader = null
        }
        // moon glow
        sc.moon?.let { m ->
            val r = m[2] * k * 1.6f; val cx = px(m[0]); val cy = py(m[1])
            val fl = .45f + .55f * (.5f - .5f * cos(t / 5f * 2 * PI.toFloat()))
            screenP.shader = RadialGradient(cx, cy, r, intArrayOf(a(0xFFFFF6CF.toInt(), .9f * fl), 0), null, Shader.TileMode.CLAMP)
            cv.drawCircle(cx, cy, r, screenP); screenP.shader = null
        }
        // glowing lights
        for ((i, g) in sc.glows.withIndex()) {
            val fl = .45f + .55f * (.5f - .5f * cos((t / (2f + i * .37f) + i * .3f) * 2 * PI.toFloat()))
            val r = g[2] * k * 1.5f; val cx = px(g[0]); val cy = py(g[1])
            screenP.shader = RadialGradient(cx, cy, r, intArrayOf(a(0xFFFFD27A.toInt(), (if (sc.light) .7f else .85f) * fl), a(0xFFFFB347.toInt(), .3f * fl), 0), floatArrayOf(0f, .5f, 1f), Shader.TileMode.CLAMP)
            cv.drawCircle(cx, cy, r, screenP); screenP.shader = null
        }
        // fountains
        for ((i, fo) in sc.fount.withIndex()) {
            val x = px(fo[0]); val y = py(fo[1]); val hh = fo[2] * k * 1.6f
            val lv = .6f + .4f * (.5f - .5f * cos(t / (1.4f + i * .13f) * PI.toFloat() + i * .3f))
            p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f; p.strokeCap = Paint.Cap.ROUND
            p.shader = LinearGradient(0f, y, 0f, y - hh * lv, a(Color.WHITE, .85f), a(0xFFCFE8FF.toInt(), .1f), Shader.TileMode.CLAMP)
            cv.drawLine(x, y, x, y - hh * lv, p)
            p.reset(); p.isAntiAlias = true
            val dur = 1.3f + i * .04f
            for (j in 0 until 6) {
                val u = ((t / dur) + j / 6f) % 1f; val dx = (hash(i * 6 + j, 40) - .5f) * 14f
                val y0 = y - hh * .55f; val cy = y - hh * 1.1f; val q = 1f - u
                val bx = q * q * x + 2 * q * u * (x + dx) + u * u * (x + dx * 2); val by = q * q * y0 + 2 * q * u * cy + u * u * y
                p.color = a(Color.WHITE, .9f * sin(PI.toFloat() * u)); cv.drawCircle(bx, by, 1.2f, p)
            }
            p.style = Paint.Style.STROKE; p.strokeWidth = .8f
            for (j in 0 until 2) {
                val u = ((t + j * 1.2f) % 2.4f) / 2.4f
                p.color = a(Color.WHITE, .7f * (1f - u)); rect.set(x - (2f + 16f * u), y - (.8f + 4.2f * u), x + (2f + 16f * u), y + (.8f + 4.2f * u)); cv.drawOval(rect, p)
            }
        }
        // shimmer on the water
        sc.shim?.let { sh ->
            p.reset(); p.isAntiAlias = true
            for (i in 0 until 16) {
                val x = px(sh[0] + hash(i, 50) * (sh[1] - sh[0])) + 14f * sin(t / (6f + hash(i, 51) * 4f) * 2 * PI.toFloat())
                val y = py(sh[2] + hash(i, 52) * (sh[3] - sh[2])); val rx = 12f + hash(i, 53) * 28f
                val al = .05f + .55f * (.5f - .5f * cos((t / (2f + hash(i, 54) * 3f) + hash(i, 55)) * 2 * PI.toFloat()))
                p.color = a(Color.WHITE, al); rect.set(x - rx, y - 1.3f, x + rx, y + 1.3f); cv.drawOval(rect, p)
            }
        }
    }

    /** All six pictures as rounded tiles; each lights up (gold border, brighter) in turn, with a slow zoom. */
    private fun collage(cv: Canvas, H: Float, t: Float) {
        p.reset(); p.isAntiAlias = true
        p.shader = LinearGradient(0f, 0f, 0f, H, 0xFF070B1A.toInt(), 0xFF16224A.toInt(), Shader.TileMode.CLAMP); cv.drawRect(0f, 0f, 370f, H, p)
        stars(cv, 330f, 200f, 110, t)
        val tw = 167f; val gap = 12f; val top = 372f; val th = (H - top - 14f - gap * 2) / 3f
        val phase = (t % 18f) / 3f
        for (i in 0 until 6) {
            val x = 12f + (i % 2) * (tw + gap); val y = top + (i / 2) * (th + gap)
            val b = load(ctx, SCENES[i].res, 2) ?: continue
            var d = abs(phase - (i + .5f)); if (d > 3f) d = 6f - d
            val act = ((.7f - d) * 5f).coerceIn(0f, 1f)
            val zoom = 1f + .09f * (.5f - .5f * cos((t / 16f + i * .17f) * PI.toFloat()))
            // centre-crop the picture to the tile, then zoom a little
            val ta = tw / th; val ba = b.width.toFloat() / b.height
            var sw = if (ba > ta) b.height * ta else b.width.toFloat(); var sh = if (ba > ta) b.height.toFloat() else b.width / ta
            sw /= zoom; sh /= zoom
            val cx = b.width / 2f; val cy = b.height * .55f
            srcR.set((cx - sw / 2).toInt().coerceAtLeast(0), (cy - sh / 2).toInt().coerceAtLeast(0), (cx + sw / 2).toInt().coerceAtMost(b.width), (cy + sh / 2).toInt().coerceAtMost(b.height))
            rect.set(x, y, x + tw, y + th)
            cv.save(); cv.clipPath(Path().apply { addRoundRect(rect, 14f, 14f, Path.Direction.CW) })
            cv.drawBitmap(b, srcR, rect, photoP)
            p.reset(); p.color = a(Color.BLACK, .35f * (1f - act)); cv.drawRect(rect, p)
            cv.restore()
            if (act > .01f) { p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = a(0xFFF0C75E.toInt(), act); rect.inset(1f, 1f); cv.drawRoundRect(rect, 13f, 13f, p) }
        }
    }

    private fun clock(cv: Canvas, t: Float, gold: Int, tx: Int, glow: Int) {
        val c = Calendar.getInstance()
        // greeting
        ar.textSize = 20f; ar.color = gold; ar.setShadowLayer(12f, 0f, 0f, a(glow, .6f))
        val salam = "السلام عليكم"; cv.drawText(salam, 185f - ar.measureText(salam) / 2f, 98f, ar)
        ar.clearShadowLayer()
        // time with a blinking colon
        val hr = if (c.get(Calendar.HOUR) == 0) 12 else c.get(Calendar.HOUR)
        val hs = hr.toString(); val ms = "%02d".format(c.get(Calendar.MINUTE))
        latin.typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL); latin.textAlign = Paint.Align.LEFT; latin.textSize = 62f
        val hw = latin.measureText(hs); val cw = latin.measureText(":"); val mw = latin.measureText(ms)
        var x = 185f - (hw + cw + mw) / 2f
        latin.color = tx; latin.setShadowLayer(18f, 0f, 0f, a(glow, .5f))
        cv.drawText(hs, x, 157f, latin); x += hw
        latin.alpha = if (c.get(Calendar.SECOND) % 2 == 0) 255 else 70; cv.drawText(":", x, 157f, latin); x += cw
        latin.alpha = 255; cv.drawText(ms, x, 157f, latin); latin.clearShadowLayer()
        // date lines
        val days = arrayOf("SUNDAY", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY")
        val mons = arrayOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")
        latin.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); latin.textAlign = Paint.Align.CENTER
        latin.textSize = 11f; latin.letterSpacing = .24f; latin.color = gold
        cv.drawText("${days[c.get(Calendar.DAY_OF_WEEK) - 1]} ${c.get(Calendar.DAY_OF_MONTH)} ${mons[c.get(Calendar.MONTH)]}", 185f, 179f, latin)
        latin.letterSpacing = 0f
        val minNow = c.get(Calendar.MINUTE) + c.get(Calendar.HOUR_OF_DAY) * 60
        if (minNow != hijriMin) {
            hijriMin = minNow
            hijri = runCatching {
                android.icu.text.SimpleDateFormat("d MMMM y", android.icu.util.ULocale("ar-SA@calendar=islamic-umalqura")).format(java.util.Date())
            }.getOrDefault("")
        }
        ar.textSize = 15f; ar.color = a(tx, .85f)
        cv.drawText(hijri, 185f - ar.measureText(hijri) / 2f, 201f, ar)
    }

    /** One phrase at a time: each word pops in with a glow, holds, then fades; the phrase changes every 9.5 s. */
    private fun phrase(cv: Canvas, now: Long, gold: Int, tx: Int, glow: Int, pTop: Float) {
        val el = (now - phraseStart).coerceAtLeast(0L)
        val idx = ((el / PHRASE_MS) % PHRASES.size).toInt(); val tt = (el % PHRASE_MS) / 1000f
        val (text, meaning) = PHRASES[idx]
        val words = text.split(" ")
        ar.textSize = if (text.length > 20) 29f else 38f
        val gap = ar.textSize * .3f
        val widths = words.map { ar.measureText(it) }
        var xr = 185f + (widths.sum() + gap * (words.size - 1)) / 2f      // Arabic reads right to left
        val y = pTop + ar.textSize * 1.05f
        for ((i, wd) in words.withIndex()) {
            val u = tt - (0.25f + i * .5f)
            val al: Float; val sc: Float
            when {
                u < 0f -> { al = 0f; sc = .4f }
                u < .54f -> { al = u / .54f; sc = .4f + .8f * al }
                u < .9f -> { al = 1f; sc = 1.2f - .2f * ((u - .54f) / .36f) }
                u < 7.4f -> { al = 1f; sc = 1f }
                u < 9f -> { al = 1f - (u - 7.4f) / 1.6f; sc = 1f }
                else -> { al = 0f; sc = 1f }
            }
            if (al > .01f) {
                val cx = xr - widths[i] / 2f
                cv.save(); cv.translate(cx, y); cv.scale(sc, sc)
                ar.setShadowLayer(16f, 0f, 0f, a(glow, .7f * al)); ar.color = a(gold, al)
                cv.drawText(wd, -widths[i] / 2f, 0f, ar); ar.clearShadowLayer(); cv.restore()
            }
            xr -= widths[i] + gap
        }
        val ma = when { tt < 1.6f -> 0f; tt < 2.5f -> (tt - 1.6f) / .9f * .8f; tt < 7.4f -> .8f; tt < 9f -> .8f * (1f - (tt - 7.4f) / 1.6f); else -> 0f }
        if (ma > .01f) {
            latin.typeface = Typeface.create("sans-serif", Typeface.NORMAL); latin.textAlign = Paint.Align.CENTER; latin.textSize = 11f; latin.letterSpacing = .06f
            latin.color = a(tx, ma); cv.drawText(meaning, 185f, y + 26f, latin); latin.letterSpacing = 0f
        }
    }
}
