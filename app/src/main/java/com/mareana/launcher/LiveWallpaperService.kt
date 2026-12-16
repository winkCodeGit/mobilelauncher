package com.mareana.launcher

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder

/** The four HTML designs, each exposed as its own live wallpaper with several themes. */
enum class WallDesign(val key: String, val title: String, val blurb: String, val serviceClass: Class<*>, val settingsClass: Class<*>) {
    SOFT("soft", "Soft Widgets", "3D soft-touch home with astronaut, wave, clock and calendar", SoftWallpaperService::class.java, SoftWallpaperSettings::class.java),
    AURORA("aurora", "Aurora Dial", "Drifting aurora colours, giant clock, glass cards and a spinning app dial", AuroraWallpaperService::class.java, AuroraWallpaperSettings::class.java),
    SPLIT("split", "Split", "Two-tone split with an emblem, date block, analog clock and icon cluster", SplitWallpaperService::class.java, SplitWallpaperSettings::class.java),
    AVENGERS("avengers", "Avengers", "Hero themes: Iron, Shield, Storm, Rage and Vibranium", AvengersWallpaperService::class.java, AvengersWallpaperSettings::class.java);

    val themes: List<Pair<String, String>>
        get() = when (this) {
            SOFT -> SoftScene.NAMES
            AURORA -> AuroraScene.NAMES
            SPLIT -> SplitScene.NAMES
            AVENGERS -> AvengersScene.NAMES
        }

    fun scene(ctx: Context, theme: Int): WallScene = when (this) {
        SOFT -> SoftScene(ctx, SoftTheme.values()[theme.coerceIn(0, SoftTheme.values().size - 1)])
        AURORA -> AuroraScene(ctx, theme)
        SPLIT -> SplitScene(ctx, theme)
        AVENGERS -> AvengersScene(ctx, theme)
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
        private val frame = object : Runnable { override fun run() { drawFrame() } }

        override fun onCreate(holder: SurfaceHolder) { super.onCreate(holder); prefs.registerOnSharedPreferenceChangeListener(this) }
        override fun onDestroy() { prefs.unregisterOnSharedPreferenceChangeListener(this); handler.removeCallbacks(frame); super.onDestroy() }

        override fun onSharedPreferenceChanged(sp: SharedPreferences?, key: String?) {
            if (key == "theme_${design.key}") { scene = design.scene(this@BaseWallpaperService, design.theme(this@BaseWallpaperService)); if (visible) drawFrame() }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            w = width; h = height; super.onSurfaceChanged(holder, format, width, height); if (visible) drawFrame()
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
                try { scene.draw(c, w, h, SystemClock.uptimeMillis()) } finally { runCatching { holder.unlockCanvasAndPost(c) } }
            }
            if (visible) handler.postDelayed(frame, (1000 / scene.fps).toLong())
        }
    }
}

class SoftWallpaperService : BaseWallpaperService(WallDesign.SOFT)
class AuroraWallpaperService : BaseWallpaperService(WallDesign.AURORA)
class SplitWallpaperService : BaseWallpaperService(WallDesign.SPLIT)
class AvengersWallpaperService : BaseWallpaperService(WallDesign.AVENGERS)
