package com.mareana.launcher

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

/** Pick a theme for one live wallpaper, then apply it. Also opened from the system wallpaper picker's settings gear. */
abstract class BaseWallpaperSettings(private val design: WallDesign) : AppCompatActivity() {
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { setBackgroundColor(Color.parseColor("#F6F8FB")); addView(col) }
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { _, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars()); col.setPadding(dp(20), b.top + dp(16), dp(20), b.bottom + dp(24)); insets
        }
        col.addView(TextView(this).apply { text = "${design.title} wallpaper"; textSize = 22f; setTextColor(Color.parseColor("#343741")); typeface = android.graphics.Typeface.DEFAULT_BOLD })
        col.addView(TextView(this).apply { text = design.blurb; textSize = 13f; setTextColor(Color.parseColor("#69707D")); setPadding(0, dp(4), 0, dp(12)) })

        val group = RadioGroup(this)
        design.themes.forEachIndexed { i, (name, desc) ->
            group.addView(RadioButton(this).apply {
                id = View.generateViewId(); tag = i
                text = "$name\n$desc"; setTextColor(Color.parseColor("#1A1C21")); setPadding(dp(4), dp(8), 0, dp(8))
                isChecked = i == design.theme(this@BaseWallpaperSettings)
            })
        }
        group.setOnCheckedChangeListener { g, id -> design.setTheme(this, g.findViewById<RadioButton>(id).tag as Int) }
        col.addView(group)

        col.addView(Button(this).apply {
            text = "Set as live wallpaper"; isAllCaps = false
            setOnClickListener {
                val i = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
                    .putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(this@BaseWallpaperSettings, design.serviceClass))
                runCatching { startActivity(i) }.onFailure { startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)) }
            }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)).apply { topMargin = dp(16) })
        setContentView(scroll)
    }
}

class SoftWallpaperSettings : BaseWallpaperSettings(WallDesign.SOFT)
class AuroraWallpaperSettings : BaseWallpaperSettings(WallDesign.AURORA)
class SplitWallpaperSettings : BaseWallpaperSettings(WallDesign.SPLIT)
class AvengersWallpaperSettings : BaseWallpaperSettings(WallDesign.AVENGERS)
