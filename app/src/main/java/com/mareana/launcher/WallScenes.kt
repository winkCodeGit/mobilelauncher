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
// Aurora Dial
// ======================================================================================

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
        private val APPS = listOf("Camera" to "cam", "Phone" to "phone", "Messages" to "msg", "Browser" to "web", "Music" to "music", "Maps" to "map",
            "Gallery" to "img", "Mail" to "mail", "Calendar" to "cal", "Videos" to "vid", "Notes" to "note", "Settings" to "gear")
    }
    private val m = MOODS[idx.coerceIn(0, MOODS.size - 1)]
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var sysT = 0L; private var bat = 100 to false; private var sto = 0f to 1f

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
        txt(cv, (if (hr < 12) "GOOD MORNING" else if (hr < 17) "GOOD AFTERNOON" else "GOOD EVENING"), 24f, 67f, 13f, withAlpha(Color.WHITE, .7f), reg, 0.14f)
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

        // dial: apps slowly rotate and the one at the top is "in focus"
        val dcy = H - 30f; val R = 170f
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f; p.color = 0x33FFFFFF
        p.pathEffect = DashPathEffect(floatArrayOf(6f, 5f), 0f); cv.drawCircle(185f, dcy, R, p)
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = 1f; p.color = 0x17FFFFFF; cv.drawCircle(185f, dcy, 232f, p)
        val step = floor(now / 3500.0).toLong(); val frac = (now % 3500L) / 3500f
        val rot = -(step + ease(frac / 0.2f)) * 30f
        var focus = 0
        APPS.forEachIndexed { i, (name, icon) ->
            var ang = (i * 30f + rot) % 360f; if (ang > 180f) ang -= 360f; if (ang < -180f) ang += 360f
            if (abs(ang) > 95f) return@forEachIndexed
            val a = Math.toRadians(ang.toDouble())
            val x = 185f + R * sin(a).toFloat(); val y = dcy - R * cos(a).toFloat()
            val near = max(0f, 1f - abs(ang) / 30f)
            val rad = 28f * (1f + 0.4f * near)
            if (near > 0.5f) focus = i
            if (near > 0.3f) {
                blob(cv, x, y, rad + 34f, m.ac, 0.5f * near)
                p.reset(); p.isAntiAlias = true; p.color = withAlpha(Color.WHITE, 0.1f * near); cv.drawCircle(x, y, rad + 7f, p)
            }
            p.reset(); p.isAntiAlias = true
            p.color = if (near > 0.5f) m.ac else 0x1AFFFFFF; cv.drawCircle(x, y, rad, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f; p.color = if (near > 0.5f) Color.WHITE else 0x38FFFFFF; cv.drawCircle(x, y, rad, p)
            p.strokeWidth = 1.8f; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND
            p.color = if (near > 0.5f) m.onac else Color.WHITE
            Icons.draw(cv, icon, x, y, 25f * (1f + 0.4f * near), p)
        }
        txt(cv, APPS[focus].first, 185f, dcy - 270f + 17f, 20f, Color.WHITE, semi, 0.01f, Paint.Align.CENTER)

        // hub
        p.reset(); p.isAntiAlias = true; p.color = 0xBF0A0C18.toInt(); cv.drawCircle(185f, H - 49f, 29f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f; p.color = 0x4DFFFFFF; cv.drawCircle(185f, H - 49f, 29f, p)
        p.strokeWidth = 1.9f; p.color = Color.WHITE; p.strokeJoin = Paint.Join.ROUND; Icons.draw(cv, "grid", 185f, H - 49f, 24f, p)
        cv.restore()
    }
}

// ======================================================================================
// Split
// ======================================================================================

class SplitScene(private val ctx: Context, idx: Int) : WallScene {
    override val fps = 4
    private class Theme(val name: String, val a: Int, val a2: Int, val d: Int, val d2: Int, val ta: Int, val emb: String, val sp: Float, val family: String, val italic: Boolean, val weight: Int, val desc: String)
    companion object {
        private fun c(h: Long) = (0xFF000000L or h).toInt()
        private val T = listOf(
            Theme("Gold Wing", c(0xf4a91c), c(0xffcf5a), c(0x1d2238), c(0x2c3354), c(0x2a1a00), "wing", 52f, "serif", true, 400, "Gold & midnight"),
            Theme("Neon Gate", c(0xff3d9a), c(0xff8cc6), c(0x0b1226), c(0x1a2750), c(0x2b0016), "gate", 50f, "monospace", false, 700, "Pink neon, Tokyo night"),
            Theme("Deep Ocean", c(0x12b5b0), c(0x7ae8e0), c(0x0a1e33), c(0x143556), c(0x032421), "wave", 55f, "serif", true, 400, "Teal tide, navy depth"),
            Theme("Pine Peak", c(0x8fb573), c(0xc9e2a8), c(0x14241b), c(0x1f3a2a), c(0x10240a), "peak", 48f, "serif", false, 800, "Sage, pine & mist"),
            Theme("Dune Sun", c(0xe2703a), c(0xffb27a), c(0x2a1712), c(0x422620), c(0x2e0f00), "sun", 52f, "serif", true, 700, "Terracotta desert dusk"),
            Theme("Orbit", c(0xc9cfe8), c(0xeef0ff), c(0x0d0f26), c(0x1d2150), c(0x10132e), "orbit", 44f, "sans-serif-light", false, 300, "Silver on deep space"),
            Theme("Eclipse", c(0xf1f1f1), c(0xffffff), c(0x0c0c0c), c(0x1e1e1e), c(0x111111), "eclipse", 50f, "serif", true, 400, "Pure black & white")
        )
        val NAMES = T.map { it.name to it.desc }
        private val CELLS = listOf("cam" to false, "grid" to true, "play" to true, "img" to false, "vid" to false, "plus" to true,
            "cam" to false, "gear" to false, "chat" to false, "phone" to false, "sms" to false, "web" to false)
    }
    private val t = T[idx.coerceIn(0, T.size - 1)]
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var sysT = 0L; private var bat = 100 to false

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
        val k = 370f / 390f; val ey = H * 0.38f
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
        p.color = t.a2; p.textSize = 40f; p.typeface = tf(40); p.textAlign = Paint.Align.CENTER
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
        cv.drawText("${if (hr % 12 == 0) 12 else hr % 12}:${two(mi)}", 28f, top + 32f, p)
        val lines = listOf(DAYS[cal.get(Calendar.DAY_OF_WEEK) - 1], "${cal.get(Calendar.DAY_OF_MONTH)} ${MONTHS[cal.get(Calendar.MONTH)]} ${cal.get(Calendar.YEAR)}",
            "Battery : ${bat.first}%${if (bat.second) " ⚡" else ""}", "Day : ${Math.round((hr * 60 + mi) / 14.4f)}% gone")
        lines.forEachIndexed { i, l ->
            p.reset(); p.isAntiAlias = true; p.color = withAlpha(t.ta, .85f); p.textSize = 13f; p.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            cv.drawText(l, 28f, top + 62f + i * 20.8f, p)
        }

        // icon cluster, 3 x 4
        val left = 370f - 16f - 192f; val gtop = H - 56f - 260f
        CELLS.forEachIndexed { i, (icon, filled) ->
            val ccx = left + (i % 3) * 68f + 28f; val ccy = gtop + (i / 3) * 68f + 28f
            p.reset(); p.isAntiAlias = true
            if (filled) p.color = t.a else p.shader = LinearGradient(ccx - 20f, ccy - 28f, ccx + 20f, ccy + 28f, t.d2, t.d, Shader.TileMode.CLAMP)
            cv.drawCircle(ccx, ccy, 27f, p)
            p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = 2f; p.color = if (filled) t.a2 else t.a; cv.drawCircle(ccx, ccy, 27f, p)
            p.strokeWidth = 2f; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND; p.color = if (filled) t.d else t.a2
            Icons.draw(cv, icon, ccx, ccy, 24.6f, p)
        }
        cv.restore()
    }
}
