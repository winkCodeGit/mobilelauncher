package com.mareana.launcher

import android.app.role.RoleManager
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CompoundButton
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

/** Lets the user choose a launcher style + theme. Choices are saved and applied instantly. */
class SettingsActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#F6F8FB"))
            addView(content)
        }
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            content.setPadding(dp(20), bars.top + dp(16), dp(20), bars.bottom + dp(24))
            insets
        }

        content.addView(title("Launcher Settings", 22f))
        content.addView(sub("Pick a layout - it is applied immediately. Go back to see it."))

        // Layout style
        content.addView(title("Layout style", 16f))
        val styleGroup = RadioGroup(this)
        LauncherStyle.values().forEach { s ->
            styleGroup.addView(RadioButton(this).apply {
                id = View.generateViewId()
                tag = s
                text = "${s.label}\n${s.description}"
                isChecked = s == prefs.style
                setPadding(dp(4), dp(8), 0, dp(8))
            })
        }
        styleGroup.setOnCheckedChangeListener { g, id ->
            val s = g.findViewById<RadioButton>(id).tag as LauncherStyle
            prefs.style = s
            Toast.makeText(this, "${s.label} applied", Toast.LENGTH_SHORT).show()
        }
        content.addView(styleGroup)

        // Theme
        content.addView(title("Theme", 16f))
        val themeGroup = RadioGroup(this)
        LauncherTheme.values().forEach { t ->
            themeGroup.addView(RadioButton(this).apply {
                id = View.generateViewId()
                tag = t
                text = t.label
                isChecked = t == prefs.theme
                setPadding(dp(4), dp(8), 0, dp(8))
            })
        }
        themeGroup.setOnCheckedChangeListener { g, id ->
            prefs.theme = g.findViewById<RadioButton>(id).tag as LauncherTheme
        }
        content.addView(themeGroup)

        // Clock toggle
        content.addView(Switch(this).apply {
            text = "Show clock on home"
            isChecked = prefs.showClock
            setPadding(0, dp(16), 0, dp(16))
            setOnCheckedChangeListener { _: CompoundButton, checked: Boolean -> prefs.showClock = checked }
        })

        // Default launcher
        content.addView(Button(this).apply {
            text = "Set as default launcher"
            setOnClickListener { requestDefaultLauncher() }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        setContentView(scroll)
    }

    private fun requestDefaultLauncher() {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = getSystemService(RoleManager::class.java)
            if (rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                startActivity(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
                return
            }
            if (rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                Toast.makeText(this, "Already the default launcher", Toast.LENGTH_SHORT).show()
                return
            }
        }
        startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
    }

    private fun title(t: String, size: Float) = TextView(this).apply {
        text = t; textSize = size; setTextColor(Color.parseColor("#343741"))
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        setPadding(0, dp(16), 0, dp(4))
    }

    private fun sub(t: String) = TextView(this).apply {
        text = t; textSize = 13f; setTextColor(Color.parseColor("#69707D"))
    }
}
