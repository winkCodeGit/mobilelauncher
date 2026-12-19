package com.mareana.launcher

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** One live-wallpaper design (a port of one of the HTML previews). */
interface WallScene {
    val fps: Int
    fun onTap(x: Float, y: Float) {}
    fun onTouch(action: Int, x: Float, y: Float) {}
    fun draw(cv: Canvas, w: Int, h: Int, now: Long)
}

object Sys {
    /** (level 0..100, charging) */
    fun battery(ctx: Context): Pair<Int, Boolean> {
        val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return 100 to false
        val lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 100)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        return (lvl * 100 / scale) to (i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0)
    }

    /** (used GB, total GB) of internal storage */
    fun storage(): Pair<Float, Float> {
        val st = StatFs(Environment.getDataDirectory().path)
        val total = st.totalBytes / 1e9f
        return (total - st.availableBytes / 1e9f) to total
    }

    fun statusBarHeight(ctx: Context): Int {
        val id = ctx.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) ctx.resources.getDimensionPixelSize(id) else (24 * ctx.resources.displayMetrics.density).toInt()
    }
}

internal fun ease(x: Float): Float { val t = x.coerceIn(0f, 1f); return t * t * (3 - 2 * t) }
internal fun alt(now: Long, period: Long): Float { val ph = (now % (2 * period)).toFloat() / period; return ease(if (ph <= 1f) ph else 2f - ph) }
internal fun withAlpha(c: Int, a: Float) = Color.argb((a * 255).toInt().coerceIn(0, 255), Color.red(c), Color.green(c), Color.blue(c))
internal fun two(n: Int) = n.toString().padStart(2, '0')
internal val DAYS = arrayOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
internal val MONTHS = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

// ======================================================================================
// Split
// ======================================================================================

class SplitScene(private val ctx: Context, idx: Int) : WallScene {
    override val fps = 12
    private class Theme(val name: String, val a: Int, val a2: Int, val d: Int, val d2: Int, val ta: Int, val emb: String, val sp: Float, val family: String, val italic: Boolean, val weight: Int, val desc: String)
    companion object {
        private fun c(h: Long) = (0xFF000000L or h).toInt()
        private val T = listOf(
            Theme("Gold Wing", c(0xf4a91c), c(0xffcf5a), c(0x1d2238), c(0x2c3354), c(0x2a1a00), "wing", 50f, "serif", true, 400, "Gold & midnight"),
            Theme("Neon Gate", c(0xff3d9a), c(0xff8cc6), c(0x0b1226), c(0x1a2750), c(0x2b0016), "gate", 50f, "monospace", false, 700, "Pink neon, Tokyo night"),
            Theme("Deep Ocean", c(0x12b5b0), c(0x7ae8e0), c(0x0a1e33), c(0x143556), c(0x032421), "wave", 55f, "serif", true, 400, "Teal tide, navy depth"),
            Theme("Pine Peak", c(0x8fb573), c(0xc9e2a8), c(0x14241b), c(0x1f3a2a), c(0x10240a), "peak", 48f, "serif", false, 800, "Sage, pine & mist"),
            Theme("Dune Sun", c(0xe2703a), c(0xffb27a), c(0x2a1712), c(0x422620), c(0x2e0f00), "sun", 52f, "serif", true, 700, "Terracotta desert dusk"),
            Theme("Orbit", c(0xc9cfe8), c(0xeef0ff), c(0x0d0f26), c(0x1d2150), c(0x10132e), "orbit", 44f, "sans-serif-light", false, 300, "Silver on deep space"),
            Theme("Eclipse", c(0xf1f1f1), c(0xffffff), c(0x0c0c0c), c(0x1e1e1e), c(0x111111), "eclipse", 50f, "serif", true, 400, "Pure black & white"),
            Theme("Iso Cube", c(0x8f7bff), c(0xc7bcff), c(0x14102b), c(0x241d52), c(0x140a33), "cube", 50f, "sans-serif-light", false, 300, "3D cube, violet glow"),
            Theme("Mint Pyramid", c(0x3ddc97), c(0xa4f2cf), c(0x0b1f1a), c(0x12382f), c(0x04261b), "pyramid", 50f, "serif", true, 700, "3D pyramid, mint on forest"),
            Theme("Saturn", c(0xff8a5b), c(0xffc3a0), c(0x1a1027), c(0x2f1d4a), c(0x2e0f00), "planet", 50f, "serif", true, 400, "Ringed planet, coral dusk"),
            Theme("Block Stack", c(0x4fb3ff), c(0xa8dcff), c(0x0c1a2e), c(0x17304f), c(0x04223d), "blocks", 50f, "monospace", false, 700, "Stacked 3D blocks, sky blue")
        )
        val NAMES = T.map { it.name to it.desc }
    }
    private val t = T[idx.coerceIn(0, T.size - 1)]
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var sysT = 0L; private var bat = 100 to false

    /** Isometric cube: top, left and right faces in three shades (full size at s = 1). */
    private fun cube(cx: Float, cy: Float, s: Float, fill: (String, Float) -> Unit) {
        val a = 48f * s; val b = 26f * s; val h = 54f * s
        fill("M$cx ${cy - 2 * b}L${cx + a} ${cy - b}L$cx ${cy}L${cx - a} ${cy - b}Z", 1f)
        fill("M${cx - a} ${cy - b}L$cx ${cy}L$cx ${cy + h}L${cx - a} ${cy + h - b}Z", .55f)
        fill("M${cx + a} ${cy - b}L$cx ${cy}L$cx ${cy + h}L${cx + a} ${cy + h - b}Z", .8f)
    }

    private fun emblem(cv: Canvas, color: Int) {
        fun fill(d: String, a: Float = 1f) { p.reset(); p.isAntiAlias = true; p.color = withAlpha(color, a); cv.drawPath(SvgUtil.path(d), p) }
        fun stroke(d: String, w: Float) { p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = w; p.strokeCap = Paint.Cap.ROUND; p.color = color; cv.drawPath(SvgUtil.path(d), p) }
        when (t.emb) {
            "wing" -> {
                val w1 = "M195 52C214 22 270 14 372 40C346 48 334 66 340 98C320 80 304 80 290 100C280 78 262 76 248 96C236 78 214 74 195 78Z"
                fill(w1); cv.save(); cv.translate(390f, 0f); cv.scale(-1f, 1f); fill(w1); cv.restore(); fill("M195 34l18 30-18 30-18-30z")
            }
            "gate" -> {
                fill("M70 26Q195 4 320 26L312 42H78Z"); fill(SvgUtil.rrect(104f, 54f, 182f, 11f, 0f).let { "M104 54h182v11H104z" })
                fill("M124 42h14v70h-14z"); fill("M252 42h14v70h-14z"); fill("M183 42h24v12h-24z")
            }
            "wave" -> {
                fill("M0 74C40 34 84 34 124 74S208 114 248 74 332 34 390 66V120H0Z", .55f)
                fill("M0 96C44 60 88 60 128 96S212 132 252 96 336 60 390 88V120H0Z")
                stroke("M0 52C30 28 62 28 92 52", 7f); stroke("M270 44C300 20 332 20 362 44", 7f)
            }
            "peak" -> {
                fill("M30 112L128 34l44 38 40-56 96 96z"); fill("M300 112l22-40 22 40zM336 112l18-32 18 32zM64 112l16-28 16 28z", .7f); fill(SvgUtil.circ(318f, 30f, 12f))
            }
            "sun" -> {
                fill(SvgUtil.circ(195f, 66f, 40f))
                stroke("M195 8v16M195 108v12M137 66h-16M269 66h16M154 25l-11-11M236 107l11 11M236 25l11-11M154 107l-11 11", 7f)
                fill("M0 112C70 90 120 98 195 104S330 100 390 108V120H0Z")
            }
            "orbit" -> {
                fill(SvgUtil.circ(195f, 62f, 34f))
                cv.save(); cv.rotate(-16f, 195f, 62f); stroke(SvgUtil.circ(195f, 62f, 1f).let { "M85 62a110 22 0 1 0 220 0a110 22 0 1 0 -220 0z" }, 7f); cv.restore()
                fill(SvgUtil.circ(60f, 24f, 3f)); fill(SvgUtil.circ(330f, 100f, 4f)); fill(SvgUtil.circ(108f, 102f, 2.5f)); fill(SvgUtil.circ(302f, 22f, 2.5f))
            }
            "cube" -> { cube(195f, 62f, 1f, ::fill); cube(78f, 76f, .38f, ::fill); cube(312f, 40f, .3f, ::fill) }
            "pyramid" -> {
                fill("M195 10L108 94L195 116Z", .6f); fill("M195 10L195 116L282 94Z")
                fill("M318 70L292 100L318 108Z", .6f); fill("M318 70L318 108L344 100Z", .85f)
            }
            "planet" -> {
                stroke("M85 62a110 22 0 1 0 220 0a110 22 0 1 0 -220 0z", 6f)
                fill(SvgUtil.circ(195f, 62f, 40f), .55f); fill(SvgUtil.circ(181f, 48f, 14f), .9f)
                cv.save(); cv.rotate(-16f, 195f, 62f); stroke("M85 62a110 22 0 0 0 220 0", 7f); cv.restore()
                fill(SvgUtil.circ(62f, 28f, 3f)); fill(SvgUtil.circ(330f, 98f, 4f))
            }
            "blocks" -> { cube(195f, 38f, .5f, ::fill); cube(147f, 76f, .5f, ::fill); cube(243f, 76f, .5f, ::fill) }
            "eclipse" -> {
                stroke(SvgUtil.circ(195f, 62f, 46f), 12f); fill(SvgUtil.circ(195f, 62f, 20f)); stroke("M40 62h72M278 62h72", 5f)
            }
        }
    }

    override fun draw(cv: Canvas, w: Int, h: Int, now: Long) {
        if (now - sysT > 5000) { sysT = now; bat = Sys.battery(ctx) }
        val s = min(w / 370f, h / 792f); val H = h / s
        cv.drawColor(t.d)
        cv.save(); cv.translate((w - 370 * s) / 2f, 0f); cv.scale(s, s)
        val seam = 370f * t.sp / 100f

        p.reset(); p.shader = LinearGradient(0f, 0f, 0f, H, t.a2, t.a, Shader.TileMode.CLAMP); cv.drawRect(-200f, 0f, seam, H, p)
        p.reset(); p.shader = RadialGradient(370f, 0f, H * 0.95f, t.d2, t.d, Shader.TileMode.CLAMP); cv.drawRect(seam, 0f, 570f, H, p)

        // emblem crossing the seam, colour flips at the seam
        val k = 370f / 390f
        val bob = if (t.emb in setOf("cube", "pyramid", "planet", "blocks")) (alt(now, 2200) - .5f) * 14f else 0f
        val ey = H * 0.38f + bob
        for (side in 0..1) {
            cv.save(); cv.translate(0f, ey); cv.scale(k, k)
            val sx = 390f * t.sp / 100f
            if (side == 0) cv.clipRect(-300f, -40f, sx, 160f) else cv.clipRect(sx, -40f, 700f, 160f)
            emblem(cv, if (side == 0) t.d else t.a)
            cv.restore()
        }

        val cal = Calendar.getInstance()
        val tf = { size: Int -> Typeface.create(Typeface.create(t.family, Typeface.NORMAL),
            if (t.weight >= 700 && t.italic) Typeface.BOLD_ITALIC else if (t.weight >= 700) Typeface.BOLD else if (t.italic) Typeface.ITALIC else Typeface.NORMAL) }
        // date block
        fun small(s2: String, y: Float) { p.reset(); p.isAntiAlias = true; p.textSize = 11f; p.letterSpacing = 0.55f; p.color = withAlpha(t.ta, .8f); p.textAlign = Paint.Align.CENTER
            p.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); cv.drawText(s2, 69f + 3f, y, p) }
        small(DAYS[cal.get(Calendar.DAY_OF_WEEK) - 1].substring(0, 3).uppercase(), 92f)
        p.reset(); p.isAntiAlias = true; p.color = t.d; cv.drawRoundRect(RectF(30f, 103f, 108f, 181f), 3f, 3f, p)
        p.color = t.a2; p.textSize = 40f; p.typeface = tf(40); p.textAlign = Paint.Align.CENTER; p.letterSpacing = 0f
        cv.drawText(cal.get(Calendar.DAY_OF_MONTH).toString(), 69f, 142f + 14f, p)
        small(MONTHS[cal.get(Calendar.MONTH)].uppercase(), 205f)

        // analog clock
        val cx = 296f; val cy = 130f
        p.reset(); p.isAntiAlias = true; p.color = 0xFFFBE7C8.toInt(); cv.drawCircle(cx, cy, 52f, p)
        p.reset(); p.shader = RadialGradient(cx, cy - 10f, 56f, t.a2, t.a, Shader.TileMode.CLAMP); cv.drawCircle(cx, cy, 47f, p)
        for (i in 0 until 12) {
            val a = Math.toRadians(i * 30.0)
            p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = withAlpha(t.d, .55f)
            cv.drawLine(cx + 38f * sin(a).toFloat(), cy - 38f * cos(a).toFloat(), cx + 44f * sin(a).toFloat(), cy - 44f * cos(a).toFloat(), p)
        }
        val sec = cal.get(Calendar.SECOND) + (now % 1000) / 1000f; val mn = cal.get(Calendar.MINUTE) + sec / 60f; val hh = (cal.get(Calendar.HOUR) % 12) + mn / 60f
        fun hand(deg: Float, len: Float, wd: Float, col: Int) {
            val a = Math.toRadians(deg.toDouble())
            p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = wd; p.strokeCap = Paint.Cap.ROUND; p.color = col
            cv.drawLine(cx, cy, cx + len * sin(a).toFloat(), cy - len * cos(a).toFloat(), p)
        }
        hand(hh * 30f, 26f, 4f, t.d); hand(mn * 6f, 38f, 3f, t.d); hand(sec * 6f, 42f, 1.5f, 0xFFC4401B.toInt())
        p.reset(); p.isAntiAlias = true; p.color = t.d; cv.drawCircle(cx, cy, 4.5f, p)

        // live info (time, weekday, date, battery, day progress)
        val hr = cal.get(Calendar.HOUR_OF_DAY); val mi = cal.get(Calendar.MINUTE)
        val top = H - 281f
        p.reset(); p.isAntiAlias = true; p.color = t.ta; p.textSize = 38f; p.typeface = Typeface.create("cursive", Typeface.ITALIC)
        p.letterSpacing = 0f; p.textAlign = Paint.Align.LEFT   // Paint.reset() keeps these from the date labels
        cv.drawText("${if (hr % 12 == 0) 12 else hr % 12}:${two(mi)}", 28f, top + 32f, p)
        val lines = listOf(DAYS[cal.get(Calendar.DAY_OF_WEEK) - 1], "${cal.get(Calendar.DAY_OF_MONTH)} ${MONTHS[cal.get(Calendar.MONTH)]} ${cal.get(Calendar.YEAR)}",
            "Battery : ${bat.first}%${if (bat.second) " ⚡" else ""}", "Day : ${Math.round((hr * 60 + mi) / 14.4f)}% gone")
        lines.forEachIndexed { i, l ->
            p.reset(); p.isAntiAlias = true; p.color = withAlpha(t.ta, .85f); p.textSize = 13f; p.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            p.letterSpacing = 0f; p.textAlign = Paint.Align.LEFT
            cv.drawText(l, 28f, top + 62f + i * 20.8f, p)
        }

        cv.restore()
    }
}


// ======================================================================================
// Soft Widgets: the astronaut jumps (and flips) whenever the screen is touched
// ======================================================================================

class SoftScene(private val ctx: Context, theme: SoftTheme) : WallScene {
    override val fps = 30
    companion object {
        val NAMES = SoftTheme.values().map { it.label to it.description }
        private const val JUMP_MS = 850L
    }
    private val r = SoftRenderer(theme)
    private var bmp: Bitmap? = null
    private var sprite: Bitmap? = null
    private var key = ""
    private var spriteS = 0f
    private var jumpStart = -1L

    // the astronaut jumps only when it is touched, not anywhere else on the screen
    override fun onTap(x: Float, y: Float) { if (jumpStart < 0 && r.hitAstronaut(x, y)) jumpStart = android.os.SystemClock.uptimeMillis() }
    // press and drag on the forecast chart to read the exact time and temperature
    override fun onTouch(action: Int, x: Float, y: Float) = r.touch(action, x, y, android.os.SystemClock.uptimeMillis())

    override fun draw(cv: Canvas, w: Int, h: Int, now: Long) {
        r.owner = ctx.getSharedPreferences("wallpaper_prefs", Context.MODE_PRIVATE).getString("owner_name", "Fahad") ?: ""
        if (jumpStart >= 0 && now - jumpStart > JUMP_MS) jumpStart = -1L
        r.jumpT = if (jumpStart >= 0) (now - jumpStart) / JUMP_MS.toFloat() else -1f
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
        r.drawLive(cv, cal, now, sprite, WeatherRepo.get(ctx))
    }
}
