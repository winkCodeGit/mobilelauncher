package com.mareana.launcher

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

/**
 * The app's only launcher screen: lists every live wallpaper with a live-rendered preview.
 * Tapping one opens that wallpaper's options (style, name) and the "Set as live wallpaper" button.
 */
class MainActivity : AppCompatActivity() {
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private val ui = Handler(Looper.getMainLooper())
    private val thumbs = HashMap<WallDesign, ImageView>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { setBackgroundColor(Color.parseColor("#F6F8FB")); addView(col) }
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { _, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars()); col.setPadding(dp(18), b.top + dp(20), dp(18), b.bottom + dp(24)); insets
        }
        col.addView(TextView(this).apply { text = getString(R.string.app_name); textSize = 26f; setTextColor(Color.parseColor("#343741")); typeface = android.graphics.Typeface.DEFAULT_BOLD })
        col.addView(TextView(this).apply { text = "Live wallpapers. Pick one to choose its style and set it."; textSize = 13f; setTextColor(Color.parseColor("#69707D")); setPadding(0, dp(2), 0, dp(16)) })

        WallDesign.values().forEach { d ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; setPadding(dp(12), dp(12), dp(12), dp(12)); isClickable = true; isFocusable = true
                background = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = dp(18).toFloat() }
                elevation = dp(2).toFloat()
                setOnClickListener { startActivity(Intent(this@MainActivity, d.settingsClass)) }
            }
            val img = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = GradientDrawable().apply { setColor(Color.parseColor("#DDE3EE")); cornerRadius = dp(12).toFloat() }
                clipToOutline = true; outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            }
            thumbs[d] = img
            card.addView(img, LinearLayout.LayoutParams(dp(84), dp(182)))
            val txt = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, 0, 0); gravity = Gravity.CENTER_VERTICAL }
            txt.addView(TextView(this).apply { text = d.title; textSize = 17f; setTextColor(Color.parseColor("#343741")); typeface = android.graphics.Typeface.DEFAULT_BOLD })
            txt.addView(TextView(this).apply { text = d.blurb; textSize = 12f; setTextColor(Color.parseColor("#69707D")); setPadding(0, dp(4), 0, dp(8)) })
            txt.addView(TextView(this).apply {
                text = "${d.themes.size} styles  ›"; textSize = 11.5f; setTextColor(Color.parseColor("#0071C2")); typeface = android.graphics.Typeface.DEFAULT_BOLD
                background = GradientDrawable().apply { setColor(Color.parseColor("#E8F2FB")); cornerRadius = dp(20).toFloat() }; setPadding(dp(10), dp(3), dp(10), dp(3))
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            card.addView(txt, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            col.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = dp(12) })
        }
        setContentView(scroll)
        // the Soft wallpaper's weather card needs the approximate location of the phone
        if (checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(android.Manifest.permission.ACCESS_COARSE_LOCATION), 7)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        WeatherRepo.get(applicationContext)    // start fetching for the new location straight away
    }

    override fun onResume() { super.onResume(); renderThumbs() }

    /** Draw each wallpaper once, off the main thread, as a small preview (uses the style currently chosen). */
    private fun renderThumbs() {
        val ctx: Context = applicationContext
        Thread {
            WallDesign.values().forEach { d ->
                val bmp = runCatching {
                    val b = Bitmap.createBitmap(360, 780, Bitmap.Config.ARGB_8888)
                    d.scene(ctx, d.theme(ctx)).draw(Canvas(b), 360, 780, SystemClock.uptimeMillis() + 3000L)
                    b
                }.getOrNull()
                if (bmp != null) ui.post { thumbs[d]?.setImageBitmap(bmp) }
            }
        }.start()
    }
}
