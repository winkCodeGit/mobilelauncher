package com.mareana.launcher

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Colour themes of the AI Lab wallpaper (port of dev.html). Colours are 0xAARRGGBB. */
enum class DevTheme(
    val label: String, val description: String,
    val bg: Int, val card: Int, val bd: Int, val tx: Int, val dim: Int,
    val kw: Int, val str: Int, val fn: Int, val ty: Int, val num: Int, val com: Int, val ac: Int, val ok: Int
) {
    NEURAL("Neural", "Deep navy, indigo and teal",
        0xFF0B1020.toInt(), 0xFF111A33.toInt(), 0x1AFFFFFF, 0xFFD6E4FF.toInt(), 0xFF5B6B8C.toInt(),
        0xFF7C9CFF.toInt(), 0xFFFFB86B.toInt(), 0xFF5EEAD4.toInt(), 0xFFC084FC.toInt(), 0xFFF472B6.toInt(), 0xFF55708F.toInt(), 0xFF6366F1.toInt(), 0xFF34D399.toInt()),
    CLAUDE("Claude", "Warm charcoal and terracotta",
        0xFF1F1B18.toInt(), 0xFF2A2522.toInt(), 0x14FFFFFF, 0xFFEDE6DD.toInt(), 0xFF8A7F74.toInt(),
        0xFFD97757.toInt(), 0xFFE6C07B.toInt(), 0xFF9CCFD8.toInt(), 0xFFC4A7E7.toInt(), 0xFFEBBCBA.toInt(), 0xFF7F7469.toInt(), 0xFFD97757.toInt(), 0xFF8FBF7F.toInt()),
    MATRIX("Matrix", "Green phosphor on black",
        0xFF050805.toInt(), 0xFF0B120B.toInt(), 0x2400FF41, 0xFFB6F7B6.toInt(), 0xFF3F6B3F.toInt(),
        0xFF00FF41.toInt(), 0xFF9CFF9C.toInt(), 0xFF39FF14.toInt(), 0xFF7CFC00.toInt(), 0xFFADFF2F.toInt(), 0xFF2E7D32.toInt(), 0xFF00A82D.toInt(), 0xFF00FF41.toInt()),
    DRACULA("Dracula", "Purple and pink on charcoal",
        0xFF282A36.toInt(), 0xFF2F3242.toInt(), 0x17FFFFFF, 0xFFF8F8F2.toInt(), 0xFF6272A4.toInt(),
        0xFFFF79C6.toInt(), 0xFFF1FA8C.toInt(), 0xFF50FA7B.toInt(), 0xFF8BE9FD.toInt(), 0xFFBD93F9.toInt(), 0xFF6272A4.toInt(), 0xFF9A6FF0.toInt(), 0xFF50FA7B.toInt()),
    CREAM("Cream", "Light paper with terracotta ink",
        0xFFF0EEE6.toInt(), 0xFFFFFDF8.toInt(), 0x1F2B2118, 0xFF2B2118.toInt(), 0xFFA39A8E.toInt(),
        0xFFC15F3C.toInt(), 0xFF6B7D2C.toInt(), 0xFF2F6F8F.toInt(), 0xFF7A4FA3.toInt(), 0xFFB5547A.toInt(), 0xFF9A8F82.toInt(), 0xFFC15F3C.toInt(), 0xFF3F7D3A.toInt())
}

/**
 * "AI Lab": a wallpaper for people who build with AI. A code editor that types an agent loop, a Claude API call, a PyTorch training loop
 * and RAG code with syntax colours; a neural network with signals flowing through it and a falling loss curve; a chat where the assistant
 * "thinks", calls a tool and streams its reply; a status bar with the model and GPU load; faint token rain and a dot grid.
 * Tap to replay everything.
 */
class DevScene(private val th: DevTheme) : WallScene {
    override val fps = 20

    private class Snip(val file: String, val lang: String, val lines: List<String>) {
        val toks: List<List<Pair<String, Int>>> = lines.map { tok(it) }
        val cost = lines.sumOf { it.length + 4 }
    }
    private class Ex(val q: String, val tool: String, val r: List<String>, val tk: Int, val s: String)

    companion object {
        val NAMES = DevTheme.values().map { it.label to it.description }
        private const val CPS = 22f
        private const val HOLD = 3.5f
        private val KW = "def return while for in if else True False None not new const let async await class import from".split(" ").toSet()
        private const val CH = "0101∑∂λθ{}<>"
        private val LAY = intArrayOf(3, 5, 5, 2)
        private val LX = floatArrayOf(168f, 216f, 264f, 312f)
        private fun hash(i: Int, k: Int): Float { val v = sin(i * 12.9898 + k * 78.233) * 43758.5453; return (v - Math.floor(v)).toFloat() }
        private fun ny(l: Int, i: Int): Float { val n = LAY[l]; val g = if (n == 5) 16f else if (n == 3) 22f else 28f; return 58f + (i - (n - 1) / 2f) * g }
        private fun lossAt(u: Float) = .05f + 1.9f * exp(-u / 6f) + .02f * sin(u * 5f)

        /** Classes: 0 plain, 1 keyword, 2 string, 3 function, 4 type, 5 number, 6 comment. */
        private fun tok(line: String): List<Pair<String, Int>> {
            val out = ArrayList<Pair<String, Int>>(); var i = 0
            while (i < line.length) {
                val c = line[i]
                when {
                    line.startsWith("//", i) || c == '#' -> { out.add(line.substring(i) to 6); i = line.length }
                    c == '"' -> { var j = i + 1; while (j < line.length && line[j] != '"') { if (line[j] == '\\') j++; j++ }; j = min(j + 1, line.length); out.add(line.substring(i, j) to 2); i = j }
                    c.isDigit() -> { var j = i; while (j < line.length && line[j].isDigit()) j++; out.add(line.substring(i, j) to 5); i = j }
                    c.isLetter() || c == '_' -> {
                        var j = i; while (j < line.length && (line[j].isLetterOrDigit() || line[j] == '_')) j++
                        val w = line.substring(i, j); val nx = line.substring(j).trimStart().firstOrNull()
                        val cl = if (w in KW) 1 else if (nx == '(') 3 else if (w[0].isUpperCase()) 4 else 0
                        out.add(w to cl); i = j
                    }
                    else -> { out.add(c.toString() to 0); i++ }
                }
            }
            return out
        }

        private val SN: List<Snip> by lazy { listOf(
            Snip("agent.py", "Python", listOf("def run_agent(goal):", "    msgs = [user(goal)]", "    while True:", "        reply = llm.chat(msgs, tools)", "        if reply.done:", "            return reply.text", "        msgs += run_tools(reply)")),
            Snip("chat.ts", "TypeScript", listOf("const client = new Anthropic();", "const msg = await client.messages.create({", "  model: \"claude-sonnet-5-5\",", "  max_tokens: 1024,", "  messages: [{ role: \"user\", content }],", "});")),
            Snip("train.py", "PyTorch", listOf("for epoch in range(10):", "    for x, y in loader:", "        loss = F.cross_entropy(model(x), y)", "        loss.backward()", "        opt.step(); opt.zero_grad()", "    print(f\"epoch {epoch} loss {loss:.3f}\")")),
            Snip("rag.py", "Python", listOf("def answer(question):", "    q = embed(question)", "    docs = index.search(q, top_k=3)", "    prompt = build_prompt(question, docs)", "    return llm.generate(prompt)"))
        ) }
        private val DUR: List<Float> by lazy { SN.map { it.cost / CPS + HOLD } }
        private val EX = listOf(
            Ex("refactor this function to be async", "edit_file(\"Main.kt\")", listOf("Done. I moved the network call into a", "suspend function and added error", "handling."), 184, "0.9s"),
            Ex("why is my training loss flat?", "read_logs(run=42)", listOf("Your learning rate looks too low. Try", "3e-4 with 200 steps of warmup."), 142, "0.7s"),
            Ex("write unit tests for login", "run_tests()", listOf("Added 6 tests for login. All passing."), 96, "0.5s"))
    }

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val mono = Typeface.MONOSPACE
    private val monoI = Typeface.create(Typeface.MONOSPACE, Typeface.ITALIC)
    private val rect = RectF()
    private val path = Path()
    private var start = -1L
    private var posText = ""
    private var dots: FloatArray? = null; private var dotsH = -1f

    override fun onTap(x: Float, y: Float) { start = -1L }

    private fun a(c: Int, al: Float) = (c and 0x00FFFFFF) or ((al.coerceIn(0f, 1f) * 255).toInt() shl 24)
    private fun cls(c: Int) = when (c) { 1 -> th.kw; 2 -> th.str; 3 -> th.fn; 4 -> th.ty; 5 -> th.num; 6 -> th.com; else -> th.tx }

    /** Sets a clean text paint every time (Paint.reset() would keep letterSpacing / alignment from a previous use). */
    private fun text(size: Float, color: Int, tf: Typeface = mono, align: Paint.Align = Paint.Align.LEFT, spacing: Float = 0f) {
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.typeface = tf; p.textSize = size; p.color = color; p.textAlign = align; p.letterSpacing = spacing
    }

    override fun draw(cv: Canvas, w: Int, h: Int, now: Long) {
        if (start < 0) start = now
        val t = (now - start) / 1000f
        val s = w / 370f; val H = h / s
        val dy = max(0f, (H - 792f) * .4f)
        cv.save(); cv.scale(s, s)

        // background: dot grid + token rain
        p.reset(); p.color = th.bg; cv.drawRect(0f, 0f, 370f, H, p)
        if (dots == null || dotsH != H) {
            val l = ArrayList<Float>(); var y = 12f
            while (y < H) { var x = 12f; while (x < 370f) { l.add(x); l.add(y); x += 24f }; y += 24f }
            dots = l.toFloatArray(); dotsH = H
        }
        p.reset(); p.isAntiAlias = true; p.color = a(th.tx, .14f * .55f); p.strokeWidth = 1.6f; p.strokeCap = Paint.Cap.ROUND; cv.drawPoints(dots!!, p)
        text(12f, a(th.ac, .2f))
        for (c in 0 until 9) {
            val sp = 18f + hash(c, 1) * 16f; val x = 14f + c * 40f
            val off = t * sp; val first = (off / 14f).toInt(); val frac = off - first * 14f
            var r = -1
            while ((r + 1) * 14f - frac < H + 14f) {
                val ch = CH[((hash(c, first - r + 100) * CH.length).toInt()).coerceIn(0, CH.length - 1)].toString()
                cv.drawText(ch, x, r * 14f + frac + 14f, p); r++
            }
        }

        // clock
        val cal = Calendar.getInstance()
        val hr = cal.get(Calendar.HOUR_OF_DAY)
        val h12 = if (cal.get(Calendar.HOUR) == 0) 12 else cal.get(Calendar.HOUR)
        text(12f, th.com, mono, Paint.Align.CENTER)
        cv.drawText("// good ${if (hr < 12) "morning" else if (hr < 18) "afternoon" else "evening"}. how can I help?", 185f, 70f, p)
        val hs = h12.toString(); val ms = "%02d".format(cal.get(Calendar.MINUTE))
        text(68f, th.tx, Typeface.create("sans-serif-thin", Typeface.NORMAL))
        val hw = p.measureText(hs); val cw = p.measureText(":"); val mw = p.measureText(ms)
        var x = 185f - (hw + cw + mw) / 2f
        cv.drawText(hs, x, 136f, p); x += hw
        p.alpha = if ((now / 1000L) % 2L == 0L) 255 else 64; cv.drawText(":", x, 136f, p); x += cw
        p.alpha = 255; cv.drawText(ms, x, 136f, p)
        val days = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        val mons = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        text(12f, th.fn, mono, Paint.Align.CENTER, .12f)
        cv.drawText("${days[cal.get(Calendar.DAY_OF_WEEK) - 1]} · ${cal.get(Calendar.DAY_OF_MONTH)} ${mons[cal.get(Calendar.MONTH)]} ${cal.get(Calendar.YEAR)}", 185f, 162f, p)

        val lang = editor(cv, t, 190f + dy)
        network(cv, t, 412f + dy)
        chat(cv, t, 550f + dy)
        statusBar(cv, H, lang, t)
        cv.restore()
    }

    private fun card(cv: Canvas, top: Float, hgt: Float) {
        rect.set(12f, top, 358f, top + hgt)
        p.reset(); p.isAntiAlias = true; p.color = a(0xFF000000.toInt(), .28f); cv.drawRoundRect(RectF(rect).apply { offset(0f, 4f) }, 14f, 14f, p)
        p.color = th.card; cv.drawRoundRect(rect, 14f, 14f, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1f; p.color = th.bd; cv.drawRoundRect(rect, 14f, 14f, p)
    }

    private fun titleBar(cv: Canvas, top: Float, title: String, right: String?) {
        p.reset(); p.isAntiAlias = true
        p.color = 0xFFFF5F57.toInt(); cv.drawCircle(28.5f, top + 14f, 4.5f, p)
        p.color = 0xFFFEBC2E.toInt(); cv.drawCircle(43.5f, top + 14f, 4.5f, p)
        p.color = 0xFF28C840.toInt(); cv.drawCircle(58.5f, top + 14f, 4.5f, p)
        p.color = th.bd; cv.drawRect(13f, top + 28f, 357f, top + 29f, p)
        text(11f, th.tx); cv.drawText(title, 77f, top + 18f, p)
        if (right != null) { text(11f, th.ac, mono, Paint.Align.RIGHT); cv.drawText(right, 346f, top + 18f, p) }
    }

    /** The code editor: types the current snippet, holds, then moves to the next one. Returns the language label. */
    private fun editor(cv: Canvas, t: Float, top: Float): String {
        card(cv, top, 206f)
        val tot = DUR.sum(); var tt = t % tot; var si = 0
        while (tt >= DUR[si]) { tt -= DUR[si]; si++ }
        val sn = SN[si]
        titleBar(cv, top, sn.file, sn.lang)
        var budget = (tt * CPS).toInt(); var curLine = 0; var curCol = 0
        text(12f, th.tx); val cw = p.measureText("M")
        for (li in sn.lines.indices) {
            val len = sn.lines[li].length; val take = budget.coerceIn(0, len); budget -= len + 4
            val isCur = budget < 0 || li == sn.lines.lastIndex
            val rowTop = top + 28f + 8f + li * 22f; val base = rowTop + 15.5f
            if (isCur) { curLine = li; curCol = take; p.reset(); p.color = a(th.tx, .07f); cv.drawRect(13f, rowTop, 357f, rowTop + 22f, p) }
            text(12f, if (isCur) th.tx else th.dim, mono, Paint.Align.RIGHT); cv.drawText("${li + 1}", 32f, base, p)
            var n = 0; var px = 40f
            for ((tx, c) in sn.toks[li]) {
                if (n >= take) break
                val part = tx.substring(0, min(tx.length, take - n)); n += part.length
                text(12f, cls(c), if (c == 6) monoI else mono); cv.drawText(part, px, base, p); px += cw * part.length
            }
            if (isCur) {
                if ((t % 1f) < .5f) { p.reset(); p.color = th.tx; cv.drawRect(px, rowTop + 3f, px + 6f, rowTop + 18f, p) }
                break
            }
        }
        posText = "Ln ${curLine + 1}, Col ${curCol + 1}"
        return sn.lang
    }

    /** A small neural net with signals travelling along its connections, and training stats with a falling loss curve. */
    private fun network(cv: Canvas, t: Float, top: Float) {
        card(cv, top, 122f)
        cv.save(); cv.translate(12f, top)
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = 1f; p.color = a(th.dim, .35f)
        for (l in 0 until 3) for (i in 0 until LAY[l]) for (j in 0 until LAY[l + 1]) cv.drawLine(LX[l], ny(l, i), LX[l + 1], ny(l + 1, j), p)
        // signals
        p.style = Paint.Style.FILL
        for (j in 0 until 7) {
            val ph = t / 1.4f + j / 7f; val k = ph.toInt(); val u = ph - k; val l = (k + j) % 3
            val ai = (hash(k, j + 1) * LAY[l]).toInt(); val bi = (hash(k, j + 9) * LAY[l + 1]).toInt()
            val x = LX[l] + (LX[l + 1] - LX[l]) * u; val y = ny(l, ai) + (ny(l + 1, bi) - ny(l, ai)) * u
            p.color = a(th.fn, sin(PI.toFloat() * u)); cv.drawCircle(x, y, 2.6f, p)
        }
        // neurons
        for (l in 0 until 4) for (i in 0 until LAY[l]) {
            val f = .35f + .65f * (.5f + .5f * sin(t * 2f + hash(l, i) * 6.28f))
            p.style = Paint.Style.FILL; p.color = th.card; cv.drawCircle(LX[l], ny(l, i), 5f, p)
            p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f; p.color = th.ac; cv.drawCircle(LX[l], ny(l, i), 5f, p)
            p.style = Paint.Style.FILL; p.color = a(th.ac, f); cv.drawCircle(LX[l], ny(l, i), 3f, p)
        }
        // stats + loss curve
        val cyc = t % 24f; val loss = lossAt(cyc); val ep = 1 + (cyc / 2.4f).toInt()
        text(9.5f, th.dim); cv.drawText("TRAINING · GPU 0", 14f, 22f, p)
        text(10.5f, th.dim); cv.drawText("loss", 14f, 44f, p)
        text(17f, th.ok, Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)); cv.drawText("%.3f".format(loss), 44f, 46f, p)
        text(10f, th.dim); cv.drawText("epoch $ep/10 · step ${"%,d".format(1000 + (t * 37f).toInt())}", 14f, 60f, p)
        path.reset()
        for (i in 0..40) {
            val u = cyc * i / 40f; val px = 14f + u / 24f * 104f; val py = 100f - (lossAt(u) - .05f) / 2f * 34f
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = 1.6f; p.strokeCap = Paint.Cap.ROUND; p.color = th.ok; cv.drawPath(path, p)
        p.style = Paint.Style.FILL; cv.drawCircle(14f + cyc / 24f * 104f, 100f - (loss - .05f) / 2f * 34f, 2.8f, p)
        text(10f, th.dim); cv.drawText("ctx 8,192 · ${40 + (4f * sin(t)).roundToInt()} tok/s", 14f, 114f, p)
        cv.restore()
    }

    /** A chat that loops through three prompts: the prompt is typed, the model "thinks", calls a tool, then streams its reply. */
    private fun chat(cv: Canvas, t: Float, top: Float) {
        card(cv, top, 176f)
        titleBar(cv, top, "chat — claude", null)
        val D = 15f; val x = EX[((t / D).toInt()) % EX.size]; val T = t % D
        fun row(k: Int) = top + 52f + 20f * k
        text(12f, th.tx); val cw = p.measureText("M")
        val blink = (T % 1f) < .5f
        val q = x.q.substring(0, min(x.q.length, (T * 25f).toInt()))
        text(12f, th.ac); cv.drawText("›", 14f, row(0), p)
        text(12f, th.tx); cv.drawText(q, 14f + cw * 2f, row(0), p)
        if (T < 1.7f && blink) { p.reset(); p.color = th.tx; val cx = 14f + cw * (2 + q.length); cv.drawRect(cx, row(0) - 12f, cx + 6f, row(0) + 3f, p) }
        if (T > 1.8f && T < 3f) {
            text(12f, th.dim); cv.drawText("thinking" + ".".repeat(1 + ((T * 3f).toInt() % 3)), 14f, row(1), p)
        } else if (T >= 3f) {
            text(12f, th.dim); cv.drawText("→", 14f, row(1), p)
            text(12f, th.fn); cv.drawText(x.tool, 14f + cw * 2f, row(1), p)
            val ex = 14f + cw * (3 + x.tool.length)
            if (T < 4f) { text(12f, th.dim); cv.drawText("…", ex, row(1), p) } else { text(12f, th.ok); cv.drawText("✓", ex, row(1), p) }
        }
        if (T > 4.2f) {
            var rem = ((T - 4.2f) * 50f).toInt(); var curL = x.r.lastIndex; var curC = x.r.last().length; var found = false
            for ((i, ln) in x.r.withIndex()) {
                val take = rem.coerceIn(0, ln.length)
                text(12f, th.tx); cv.drawText(ln.substring(0, take), 14f, row(2 + i), p)
                if (!found && rem <= ln.length) { curL = i; curC = take; found = true }
                rem -= ln.length
            }
            if (T < 9f && ((T * 2f).toInt() % 2 == 0)) { p.reset(); p.color = th.tx; val cx = 14f + cw * curC; cv.drawRect(cx, row(2 + curL) - 12f, cx + 6f, row(2 + curL) + 3f, p) }
        }
        if (T > 9f) { text(12f, th.dim); cv.drawText("${x.tk} tokens · ${x.s}", 14f, row(2 + x.r.size + 1), p) }
    }

    private fun statusBar(cv: Canvas, H: Float, lang: String, t: Float) {
        p.reset(); p.color = th.ac; cv.drawRect(0f, H - 26f, 370f, H, p)
        val y = H - 9f
        text(10.5f, Color.WHITE); cv.drawText("claude-sonnet-5-5", 12f, y, p); val w1 = p.measureText("claude-sonnet-5-5")
        cv.drawText("GPU ${(65f + 20f * sin(t / 2f)).roundToInt()}%", 12f + w1 + 12f, y, p)
        text(10.5f, Color.WHITE, mono, Paint.Align.RIGHT)
        var rx = 358f
        for (part in listOf(lang, posText)) { cv.drawText(part, rx, y, p); rx -= p.measureText(part) + 12f }
    }
}
