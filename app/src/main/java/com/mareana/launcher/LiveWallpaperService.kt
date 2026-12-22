package com.mareana.launcher

import android.app.WallpaperManager
import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder

/** The Split live wallpaper (a port of split.html) with several themes. */
enum class WallDesign(val key: String, val title: String, val blurb: String, val serviceClass: Class<*>, val settingsClass: Class<*>) {
    SOFT("soft", "Soft Widgets", "Soft-touch home with a live clock, calendar and an astronaut that jumps when you touch the screen", SoftWallpaperService::class.java, SoftWallpaperSettings::class.java),
    SPLIT("split", "Split", "Two-tone split with an emblem, date block, analog clock and live info", SplitWallpaperService::class.java, SplitWallpaperSettings::class.java),
    AURORA("aurora", "Aurora Dial", "Drifting aurora colours, a giant clock, glass cards and a glowing hour dial", AuroraWallpaperService::class.java, AuroraWallpaperSettings::class.java),
    AVENGERS("avengers", "Avengers", "Hero themes (Iron, Shield, Storm, Rage, Vibranium) with a clock, mission card and spinning emblem", AvengersWallpaperService::class.java, AvengersWallpaperSettings::class.java),
    MOSQUE("mosque", "Noor Mosque", "Six animated mosque artworks and a collage: glowing lights, fountains, birds, clouds, stars, Islamic date and calligraphy that appears word by word. Tap to replay", MosqueWallpaperService::class.java, MosqueWallpaperSettings::class.java),
    KRISHNA("krishna", "Krishna", "Flute-playing silhouette on a glowing moon, twinkling stars and a mantra that pops up word by word. Tap to replay the mantra", KrishnaWallpaperService::class.java, KrishnaWallpaperSettings::class.java),
    DEV("dev", "AI Lab", "For people who build with AI: an editor typing agent and Claude API code, a neural net with a falling loss curve, and a chat that thinks, calls a tool and streams its reply. Tap to replay", DevWallpaperService::class.java, DevWallpaperSettings::class.java),
    ROBOT("robot", "Robot Soft", "A friendly 3D robot head that blinks and changes mood, a vertical clock, a battery buddy, a glowing dial and a days-since-birthday counter. Tap the head and the faces to change its mood", RobotWallpaperService::class.java, RobotWallpaperSettings::class.java);

    val themes: List<Pair<String, String>>
        get() = when (this) { SOFT -> SoftScene.NAMES; SPLIT -> SplitScene.NAMES; AURORA -> AuroraScene.NAMES; AVENGERS -> AvengersScene.NAMES; MOSQUE -> MosqueScene.NAMES; KRISHNA -> KrishnaScene.NAMES; DEV -> DevScene.NAMES; ROBOT -> RobotScene.NAMES }

    fun scene(ctx: Context, theme: Int): WallScene =
        when (this) {
            SOFT -> SoftScene(ctx, SoftTheme.values()[theme.coerceIn(0, SoftTheme.values().size - 1)])
            SPLIT -> SplitScene(ctx, theme)
            AURORA -> AuroraScene(ctx, theme)
            AVENGERS -> AvengersScene(ctx, theme)
            MOSQUE -> MosqueScene(ctx, MosqueTheme.values()[theme.coerceIn(0, MosqueTheme.values().size - 1)])
            KRISHNA -> KrishnaScene(ctx, KrishnaTheme.values()[theme.coerceIn(0, KrishnaTheme.values().size - 1)])
            DEV -> DevScene(DevTheme.values()[theme.coerceIn(0, DevTheme.values().size - 1)])
            ROBOT -> RobotScene(ctx, RobotTheme.values()[theme.coerceIn(0, RobotTheme.values().size - 1)])
        }

    fun theme(ctx: Context): Int = ctx.getSharedPreferences("wallpaper_prefs", Context.MODE_PRIVATE).getInt("theme_$key", 0)
    fun setTheme(ctx: Context, v: Int) = ctx.getSharedPreferences("wallpaper_prefs", Context.MODE_PRIVATE).edit().putInt("theme_$key", v).apply()
}

abstract class BaseWallpaperService(private val design: WallDesign) : WallpaperService() {
    override fun onCreateEngine(): Engine = SceneEngine()

    inner class SceneEngine : Engine(), SharedPreferences.OnSharedPreferenceChangeListener {
        private val handler = Handler(Looper.getMainLooper())
        private val prefs = getSharedPreferences("wallpaper_prefs", Context.MODE_PRIVATE)
        private var scene: WallScene = design.scene(this@BaseWallpaperService, design.theme(this@BaseWallpaperService))
        private var visible = false
        private var w = 0; private var h = 0
        private var xOff = 0f
        private val frame = object : Runnable { override fun run() { drawFrame() } }

        override fun onCreate(holder: SurfaceHolder) { super.onCreate(holder); setTouchEventsEnabled(true); prefs.registerOnSharedPreferenceChangeListener(this) }
        override fun onDestroy() { prefs.unregisterOnSharedPreferenceChangeListener(this); handler.removeCallbacks(frame); super.onDestroy() }

        override fun onSharedPreferenceChanged(sp: SharedPreferences?, key: String?) {
            if (key == "theme_${design.key}") { scene = design.scene(this@BaseWallpaperService, design.theme(this@BaseWallpaperService)); if (visible) drawFrame() }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            w = width; h = height; super.onSurfaceChanged(holder, format, width, height); if (visible) drawFrame()
        }

        override fun onOffsetsChanged(xOffset: Float, yOffset: Float, xStep: Float, yStep: Float, xPixels: Int, yPixels: Int) {
            xOff = xOffset; if (visible) drawFrame()
        }


        override fun onTouchEvent(event: MotionEvent) {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) scene.onTap(event.x, event.y)
            scene.onTouch(event.actionMasked, event.x, event.y)
            if (visible) drawFrame()
            super.onTouchEvent(event)
        }

        // launchers forward home-screen taps to the wallpaper as a command rather than a touch event
        override fun onCommand(action: String?, x: Int, y: Int, z: Int, extras: Bundle?, resultRequested: Boolean): Bundle? {
            if (action == WallpaperManager.COMMAND_TAP) { scene.onTap(x.toFloat(), y.toFloat()); if (visible) drawFrame() }
            return super.onCommand(action, x, y, z, extras, resultRequested)
        }

        override fun onVisibilityChanged(v: Boolean) {
            visible = v
            handler.removeCallbacks(frame)
            if (v) drawFrame()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) { visible = false; handler.removeCallbacks(frame); super.onSurfaceDestroyed(holder) }

        private fun drawFrame() {
            handler.removeCallbacks(frame)
            if (!visible || w == 0) return
            val holder = surfaceHolder
            val c = runCatching { holder.lockCanvas() }.getOrNull()
            if (c != null) {
                try {
                    // Launchers may give a surface wider than the screen (scrolling wallpaper). Draw into one
                    // screen-wide window only; centring on the wide surface is what cut the calendar in half.
                    val screenW = resources.displayMetrics.widthPixels
                    val vw = if (w > screenW && h >= screenW) screenW else w
                    c.save()
                    if (vw < w) c.translate(xOff.coerceIn(0f, 1f) * (w - vw), 0f)
                    scene.draw(c, vw, h, SystemClock.uptimeMillis())
                    c.restore()
                } finally { runCatching { holder.unlockCanvasAndPost(c) } }
            }
            if (visible) handler.postDelayed(frame, (1000 / scene.fps).toLong())
        }
    }
}

class SoftWallpaperService : BaseWallpaperService(WallDesign.SOFT)
class SplitWallpaperService : BaseWallpaperService(WallDesign.SPLIT)
class KrishnaWallpaperService : BaseWallpaperService(WallDesign.KRISHNA)
class AuroraWallpaperService : BaseWallpaperService(WallDesign.AURORA)
class AvengersWallpaperService : BaseWallpaperService(WallDesign.AVENGERS)
class MosqueWallpaperService : BaseWallpaperService(WallDesign.MOSQUE)
class DevWallpaperService : BaseWallpaperService(WallDesign.DEV)
class RobotWallpaperService : BaseWallpaperService(WallDesign.ROBOT)
