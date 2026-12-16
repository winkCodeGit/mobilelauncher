package com.mareana.launcher

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.PathParser

/** Helpers to turn the SVG path data used in the HTML designs into Android Paths. */
object SvgUtil {
    private val argCount = mapOf('m' to 2, 'l' to 2, 'h' to 1, 'v' to 1, 'c' to 6, 's' to 4, 'q' to 4, 't' to 2, 'a' to 7)

    /** Rewrites path data so numbers/arc flags are space separated (SVG allows "a2 2 0 012 2"). */
    fun normalize(d: String): String {
        val out = StringBuilder()
        var i = 0
        fun skip() { while (i < d.length && (d[i] == ' ' || d[i] == ',' || d[i] == '\n')) i++ }
        fun num(): String {
            skip(); val st = i
            if (i < d.length && (d[i] == '-' || d[i] == '+')) i++
            var dot = false
            while (i < d.length) {
                val c = d[i]
                if (c.isDigit()) i++ else if (c == '.' && !dot) { dot = true; i++ } else break
            }
            return d.substring(st, i)
        }
        fun flag(): String { skip(); return d[i++].toString() }
        while (i < d.length) {
            skip(); if (i >= d.length) break
            val c = d[i]
            if (!c.isLetter()) { i++; continue }
            i++; out.append(c).append(' ')
            val n = argCount[c.lowercaseChar()] ?: continue   // z / Z
            while (true) {
                skip(); if (i >= d.length || d[i].isLetter()) break
                for (k in 0 until n) {
                    out.append(if (c.lowercaseChar() == 'a' && (k == 3 || k == 4)) flag() else num()).append(' ')
                }
            }
        }
        return out.toString()
    }

    private val cache = HashMap<String, Path>()
    fun path(d: String): Path = Path(cache.getOrPut(d) { PathParser.createPathFromPathData(normalize(d)) })

    fun scaled(d: String, k: Float, dx: Float, dy: Float): Path =
        path(d).also { it.transform(Matrix().apply { setScale(k, k); postTranslate(dx, dy) }) }

    fun circ(cx: Float, cy: Float, r: Float) = "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"
    fun rrect(x: Float, y: Float, w: Float, h: Float, r: Float) =
        "M${x + r} ${y}h${w - 2 * r}a$r $r 0 0 1 $r $r v${h - 2 * r}a$r $r 0 0 1 ${-r} $r h${-(w - 2 * r)}a$r $r 0 0 1 ${-r} ${-r} v${-(h - 2 * r)}a$r $r 0 0 1 $r ${-r}z"
}

/** Stroke icons (24x24 grid) shared by the Aurora, Split and Avengers wallpapers. */
object Icons {
    private fun c(x: Float, y: Float, r: Float) = SvgUtil.circ(x, y, r)
    private fun r(x: Float, y: Float, w: Float, h: Float, rad: Float) = SvgUtil.rrect(x, y, w, h, rad)

    private val defs: Map<String, String> = mapOf(
        "phone" to "M5 4h4l2 5-2.5 1.5a11 11 0 005 5L15 13l5 2v4a2 2 0 01-2 2A16 16 0 013 6a2 2 0 012-2z",
        "msg" to "M4 5h16v11H9l-5 4z",
        "cam" to "M3 8h4l2-3h6l2 3h4v11H3z" + c(12f, 13f, 3.6f),
        "web" to c(12f, 12f, 9f) + "M3 12h18M12 3c3 3 3 15 0 18M12 3c-3 3-3 15 0 18",
        "music" to "M9 18V6l10-2v12" + c(6.5f, 18f, 2.5f) + c(16.5f, 16f, 2.5f),
        "map" to "M12 21s-7-6-7-11a7 7 0 0114 0c0 5-7 11-7 11z" + c(12f, 10f, 2.5f),
        "gear" to c(12f, 12f, 3f) + "M12 2v3M12 19v3M2 12h3M19 12h3M5 5l2 2M17 17l2 2M19 5l-2 2M7 17l-2 2",
        "img" to r(3f, 4f, 18f, 16f, 3f) + c(9f, 10f, 2f) + "M4 18l5-5 4 4 3-3 4 4",
        "mail" to r(3f, 5f, 18f, 14f, 2f) + "M3 7l9 7 9-7",
        "clock" to c(12f, 12f, 9f) + "M12 7v5l3 2",
        "cal" to r(3f, 5f, 18f, 16f, 3f) + "M3 10h18M8 3v4M16 3v4",
        "file" to "M4 6a2 2 0 012-2h4l2 3h6a2 2 0 012 2v9a2 2 0 01-2 2H6a2 2 0 01-2-2z",
        "calc" to r(5f, 3f, 14f, 18f, 3f) + "M8 7h8M9 12h1M14 12h1M9 16h1M14 16h1",
        "note" to "M6 3h9l4 4v14H6zM9 11h7M9 15h7",
        "shop" to "M4 8h16l-1 12H5zM8 8a4 4 0 018 0",
        "vid" to r(3f, 5f, 18f, 14f, 3f) + "M10 9l5 3-5 3z",
        "grid" to r(4f, 4f, 6f, 6f, 1.5f) + r(14f, 4f, 6f, 6f, 1.5f) + r(4f, 14f, 6f, 6f, 1.5f) + r(14f, 14f, 6f, 6f, 1.5f),
        "play" to "M8 5l11 7-11 7z",
        "plus" to "M12 5v14M5 12h14",
        "chat" to "M4 11a8 8 0 1114 5l2 4-5-1a8 8 0 01-11-8z",
        "sms" to "M3 6h18v11H8l-5 4zM8 11h8"
    )

    /** Draws icon [name] centred at (cx,cy) with side [size]; [paint] must already be a STROKE paint. */
    fun draw(cv: Canvas, name: String, cx: Float, cy: Float, size: Float, paint: Paint) {
        val d = defs[name] ?: return
        val k = size / 24f
        val p = SvgUtil.scaled(d, k, cx - size / 2, cy - size / 2)
        cv.drawPath(p, paint)
    }
}
