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
        if (design == WallDesign.SOFT || design == WallDesign.AURORA) {
            val prefs = getSharedPreferences("wallpaper_prefs", MODE_PRIVATE)
            col.addView(TextView(this).apply { text = "Your name (shown in the greeting)"; textSize = 13f; setTextColor(Color.parseColor("#343741")); typeface = android.graphics.Typeface.DEFAULT_BOLD; setPadding(0, dp(16), 0, dp(4)) })
            col.addView(android.widget.EditText(this).apply {
                setText(prefs.getString("owner_name", "Fahad")); hint = "Leave empty for no name"; setSingleLine(true)
                inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS
                addTextChangedListener(object : android.text.TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun afterTextChanged(s: android.text.Editable?) { prefs.edit().putString("owner_name", s?.toString()?.take(20) ?: "").apply() }
                })
            })
            if (design == WallDesign.SOFT) {
                col.addView(TextView(this).apply { text = "The forecast card uses your approximate location (coarse, 2 decimals) to show today's temperature."; textSize = 12f; setTextColor(Color.parseColor("#69707D")); setPadding(0, dp(12), 0, 0) })
                if (checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                    requestPermissions(arrayOf(android.Manifest.permission.ACCESS_COARSE_LOCATION), 7)
            }
        }
        if (design == WallDesign.ROBOT) {
            val prefs = getSharedPreferences("wallpaper_prefs", MODE_PRIVATE)
            col.addView(TextView(this).apply { text = "Birthday (month-day, for the days counter)"; textSize = 13f; setTextColor(Color.parseColor("#343741")); typeface = android.graphics.Typeface.DEFAULT_BOLD; setPadding(0, dp(16), 0, dp(4)) })
            col.addView(android.widget.EditText(this).apply {
                setText(prefs.getString("robot_birthday", "01-01")); hint = "MM-DD, for example 07-19"; setSingleLine(true)
                inputType = android.text.InputType.TYPE_CLASS_DATETIME or android.text.InputType.TYPE_DATETIME_VARIATION_DATE
                addTextChangedListener(object : android.text.TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun afterTextChanged(s: android.text.Editable?) {
                        val v = s?.toString()?.trim().orEmpty()
                        val m = Regex("^(\\d{1,2})-(\\d{1,2})$").matchEntire(v)
                        if (m != null && m.groupValues[1].toInt() in 1..12 && m.groupValues[2].toInt() in 1..31) prefs.edit().putString("robot_birthday", v).apply()
                    }
                })
            })
            col.addView(TextView(this).apply { text = "Tap the robot's head, or the three small faces on the wallpaper to change its mood, and the robot in the battery capsule to make it jump. The weather card uses your approximate location (coarse, 2 decimals)."; textSize = 12f; setTextColor(Color.parseColor("#69707D")); setPadding(0, dp(12), 0, 0) })
            if (checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                requestPermissions(arrayOf(android.Manifest.permission.ACCESS_COARSE_LOCATION), 7)
        }
        setContentView(scroll)
    }
}

class SoftWallpaperSettings : BaseWallpaperSettings(WallDesign.SOFT)
class SplitWallpaperSettings : BaseWallpaperSettings(WallDesign.SPLIT)
class KrishnaWallpaperSettings : BaseWallpaperSettings(WallDesign.KRISHNA)
class AuroraWallpaperSettings : BaseWallpaperSettings(WallDesign.AURORA)
class AvengersWallpaperSettings : BaseWallpaperSettings(WallDesign.AVENGERS)
class MosqueWallpaperSettings : BaseWallpaperSettings(WallDesign.MOSQUE)
class DevWallpaperSettings : BaseWallpaperSettings(WallDesign.DEV)
class RobotWallpaperSettings : BaseWallpaperSettings(WallDesign.ROBOT)
