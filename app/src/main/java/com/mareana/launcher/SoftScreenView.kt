package com.mareana.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.BatteryManager
import android.os.SystemClock
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import java.util.Calendar
import kotlin.math.abs

/** Home screen view: draws the soft widget design and reports taps via [onAction]. */
class SoftScreenView(
    context: Context,
    theme: SoftTheme,
    private val onAction: (String) -> Unit,
    private val onSettings: () -> Unit
) : View(context) {

    private val r = SoftRenderer(theme)
    private var staticBmp: Bitmap? = null
    private var sprite: Bitmap? = null
    private var key = ""
    private var topInset = 0
    private var bottomInset = 0
    private var selIdx = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - 1
    private var battery = 100
    private var charging = false
    private var pressed: Triple<RectF, String, Float>? = null
    private val overlay = Paint(Paint.ANTI_ALIAS_FLAG)
    private val frame = object : Runnable {
        override fun run() { invalidate(); postDelayed(this, 33) }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) { readBattery(i) }
    }

    private fun readBattery(i: Intent?) {
        i ?: return
        val lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        if (lvl >= 0) battery = lvl * 100 / scale
        charging = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
    }

    fun setInsets(top: Int, bottom: Int) { topInset = top; bottomInset = bottom; key = ""; invalidate() }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        readBattery(context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
        post(frame)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(frame)
        runCatching { context.unregisterReceiver(receiver) }
        super.onDetachedFromWindow()
    }

    private fun ensureStatic() {
        val now = Calendar.getInstance()
        val k = "$width $height $topInset $bottomInset ${now.get(Calendar.DAY_OF_YEAR)} $selIdx $battery $charging"
        if (k == key && staticBmp != null) return
        key = k
        r.setLayout(width, height, topInset, bottomInset)
        val week = now.clone() as Calendar
        week.add(Calendar.DAY_OF_YEAR, -(now.get(Calendar.DAY_OF_WEEK) - 1))
        val bmp = staticBmp?.takeIf { it.width == width && it.height == height }
            ?: Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { staticBmp = it }
        r.drawStatic(Canvas(bmp), SoftRenderer.State(week, selIdx, battery, charging))
        if (sprite == null || sprite!!.width != (150f * r.s + 48f * r.s).toInt()) sprite = r.buildAstronaut()
    }

    override fun onDraw(c: Canvas) {
        if (width == 0 || height == 0) return
        ensureStatic()
        c.drawBitmap(staticBmp!!, 0f, 0f, null)
        r.drawLive(c, Calendar.getInstance(), SystemClock.uptimeMillis(), sprite)
        pressed?.let { (rect, _, rad) ->
            overlay.color = 0x22000000
            c.drawRoundRect(rect, rad * r.s, rad * r.s, overlay)
        }
    }

    private val gestures = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true
        override fun onLongPress(e: MotionEvent) { pressed = null; invalidate(); onSettings() }
        override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
            if (vy < -900 && abs(vy) > abs(vx)) { pressed = null; onAction("drawer"); return true }
            return false
        }
        override fun onSingleTapUp(e: MotionEvent): Boolean {
            hitAt(e.x, e.y)?.let { (_, action, _) ->
                if (action.startsWith("day:")) { selIdx = action.substring(4).toInt(); key = ""; invalidate() }
                else onAction(action)
            }
            pressed = null; invalidate()
            return true
        }
    })

    private fun hitAt(x: Float, y: Float) = r.hits().firstOrNull { it.first.contains(x, y) }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> pressed = hitAt(e.x, e.y)?.takeIf { !it.second.startsWith("day:") }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> pressed = null
        }
        gestures.onTouchEvent(e)
        invalidate()
        return true
    }
}
