package com.mareana.launcher

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader

/** Applies a PhoneTheme: saves launcher prefs and sets a matching home + lock screen wallpaper. */
object ThemeApplier {
    fun apply(context: Context, t: PhoneTheme, onDone: (Boolean) -> Unit) {
        val prefs = Prefs(context)
        prefs.style = t.style
        prefs.theme = t.theme
        prefs.iconShape = t.shape
        Thread {
            val ok = runCatching {
                val m = context.resources.displayMetrics
                val bmp = Bitmap.createBitmap(m.widthPixels, m.heightPixels, Bitmap.Config.ARGB_8888)
                val paint = Paint().apply {
                    shader = LinearGradient(0f, 0f, 0f, m.heightPixels.toFloat(), t.wallTop.toInt(), t.wallBottom.toInt(), Shader.TileMode.CLAMP)
                }
                Canvas(bmp).drawRect(0f, 0f, m.widthPixels.toFloat(), m.heightPixels.toFloat(), paint)
                WallpaperManager.getInstance(context)
                    .setBitmap(bmp, null, true, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
            }.isSuccess
            android.os.Handler(android.os.Looper.getMainLooper()).post { onDone(ok) }
        }.start()
    }
}
