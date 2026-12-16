package com.mareana.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class HomeActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private var allApps: List<AppInfo> = emptyList()
    private var adapter: AppAdapter? = null
    private var query = ""
    private var showAllInDock = false
    private var showDrawer = false
    private var toggleButton: Button? = null

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) = loadApps()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            // A launcher has nowhere to go "back" to; use back to close search / all-apps instead.
            override fun handleOnBackPressed() {
                if (query.isNotEmpty() || showAllInDock || showDrawer) {
                    query = ""
                    showAllInDock = false
                    showDrawer = false
                    render()
                }
            }
        })
    }

    override fun onStart() {
        super.onStart()
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        registerReceiver(packageReceiver, f)
    }

    override fun onStop() {
        unregisterReceiver(packageReceiver)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        // Re-read prefs so a style/theme chosen in Settings is applied immediately.
        query = ""
        showAllInDock = false
        showDrawer = false
        render()
        loadApps()
        askToBeDefaultOnce()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Home button pressed while already on home: reset the view.
        query = ""
        showAllInDock = false
        showDrawer = false
        render()
    }

    /** First launch: ask Android to make this the home screen so the theme shows on the phone itself. */
    private fun askToBeDefaultOnce() {
        if (android.os.Build.VERSION.SDK_INT < 29 || prefs.askedDefault) return
        val rm = getSystemService(android.app.role.RoleManager::class.java)
        if (rm.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME) && !rm.isRoleHeld(android.app.role.RoleManager.ROLE_HOME)) {
            prefs.askedDefault = true
            startActivity(rm.createRequestRoleIntent(android.app.role.RoleManager.ROLE_HOME))
        }
    }

    private fun loadApps() {
        Thread {
            val apps = AppRepository.load(this)
            runOnUiThread { allApps = apps; refreshList() }
        }.start()
    }

    // ---------- UI ----------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private data class Colors(val bg: Int, val text: Int, val hint: Int, val field: Int, val lightStatus: Boolean)

    private fun colors(): Colors {
        if (prefs.style == LauncherStyle.SOFT_WIDGETS) {
            val t = prefs.softTheme
            return Colors(t.bg, t.ink, t.mu, t.s1 and 0x00FFFFFF or 0x66000000, !t.dark)
        }
        return legacyColors()
    }

    private fun legacyColors(): Colors = when (prefs.theme) {
        LauncherTheme.WALLPAPER -> Colors(Color.parseColor("#66000000"), Color.WHITE, Color.parseColor("#B3FFFFFF"), Color.parseColor("#33FFFFFF"), false)
        LauncherTheme.LIGHT -> Colors(Color.parseColor("#F6F8FB"), Color.parseColor("#1A1C21"), Color.parseColor("#98A2B3"), Color.parseColor("#E4E9F0"), true)
        LauncherTheme.DARK -> Colors(Color.parseColor("#121820"), Color.WHITE, Color.parseColor("#98A2B3"), Color.parseColor("#24303D"), false)
        LauncherTheme.AMOLED -> Colors(Color.BLACK, Color.WHITE, Color.parseColor("#808080"), Color.parseColor("#1C1C1C"), false)
    }

    private fun render() {
        val c = colors()
        val style = prefs.style
        if (style == LauncherStyle.SOFT_WIDGETS && !showDrawer) { renderSoft(); return }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(c.bg)
            setPadding(dp(12), 0, dp(12), 0)
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(dp(12), bars.top + dp(8), dp(12), bars.bottom + dp(8))
            insets
        }
        WindowCompat.getInsetsController(window, root).apply {
            isAppearanceLightStatusBars = c.lightStatus
            isAppearanceLightNavigationBars = c.lightStatus
        }

        // Clock
        if (prefs.showClock && style != LauncherStyle.MINIMAL && style != LauncherStyle.SOFT_WIDGETS) {
            root.addView(TextClock(this).apply {
                format12Hour = "h:mm"; format24Hour = "HH:mm"
                textSize = 48f; setTextColor(c.text)
                typeface = android.graphics.Typeface.create("sans-serif-thin", android.graphics.Typeface.NORMAL)
            })
            root.addView(TextClock(this).apply {
                format12Hour = "EEEE, d MMMM"; format24Hour = "EEEE, d MMMM"
                textSize = 14f; setTextColor(c.hint)
                setPadding(0, 0, 0, dp(8))
            })
        }

        // Search + settings row
        val searchRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val search = EditText(this).apply {
            hint = "Search apps"
            setHintTextColor(c.hint); setTextColor(c.text)
            setSingleLine(); textSize = 14f
            setBackgroundColor(c.field)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setText(query)
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) { query = s?.toString().orEmpty(); refreshList() }
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        }
        searchRow.addView(search, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        searchRow.addView(ImageButton(this).apply {
            setImageResource(android.R.drawable.ic_menu_preferences)
            setColorFilter(c.text)
            setBackgroundColor(Color.TRANSPARENT)
            contentDescription = "Launcher settings"
            setOnClickListener { startActivity(Intent(this@HomeActivity, SettingsActivity::class.java)) }
        })
        root.addView(searchRow)

        // Dock style: toggle between pinned apps and all apps
        toggleButton = null
        if (style == LauncherStyle.DOCK) {
            toggleButton = Button(this).apply {
                isAllCaps = false; setTextColor(c.text)
                setBackgroundColor(Color.TRANSPARENT)
                setOnClickListener { showAllInDock = !showAllInDock; refreshList(); updateToggleLabel() }
            }
            updateToggleLabel()
            root.addView(toggleButton, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { gravity = Gravity.END })
        }

        // App list
        val (mode, iconDp, columns) = when (style) {
            LauncherStyle.CLASSIC_GRID, LauncherStyle.DOCK, LauncherStyle.SOFT_WIDGETS -> Triple(ItemMode.ICON_LABEL, 52, 4)
            LauncherStyle.BIG_ICONS -> Triple(ItemMode.ICON_LABEL, 76, 3)
            LauncherStyle.COMPACT_GRID -> Triple(ItemMode.ICON_ONLY, 40, 6)
            LauncherStyle.LIST -> Triple(ItemMode.ICON_LABEL_ROW, 44, 1)
            LauncherStyle.MINIMAL -> Triple(ItemMode.TEXT_ONLY, 0, 1)
        }
        adapter = AppAdapter(mode, iconDp, c.text, prefs.iconShape, ::launch, ::showAppMenu)
        val list = RecyclerView(this).apply {
            layoutManager = if (columns == 1) LinearLayoutManager(this@HomeActivity) else GridLayoutManager(this@HomeActivity, columns)
            adapter = this@HomeActivity.adapter
            clipToPadding = false
            setPadding(0, dp(8), 0, 0)
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        root.addView(list, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        setContentView(root)
        refreshList()
    }

    private fun renderSoft() {
        val soft = prefs.softTheme
        lateinit var view: SoftScreenView
        view = SoftScreenView(this, soft, ::softAction) {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            (v as SoftScreenView).setInsets(bars.top, bars.bottom)
            insets
        }
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !soft.dark
            isAppearanceLightNavigationBars = !soft.dark
        }
        setContentView(view)
        ViewCompat.requestApplyInsets(view)
    }

    private fun softAction(action: String) {
        val intent = when (action) {
            "drawer" -> { showDrawer = true; render(); return }
            "messages" -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING)
            "calculator" -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR)
            "photos" -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY)
            "contacts" -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CONTACTS)
            "browser" -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER)
            "phone" -> Intent(Intent.ACTION_DIAL)
            "camera" -> Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            "clock" -> Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS)
            else -> return
        }
        runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { Toast.makeText(this, "No app available for that shortcut", Toast.LENGTH_SHORT).show() }
    }

    private fun updateToggleLabel() {
        toggleButton?.text = if (showAllInDock) "◂ Pinned apps" else "All apps ▸"
    }

    private fun refreshList() {
        val pinned = prefs.pinned
        var shown = allApps
        if (query.isNotBlank()) {
            shown = shown.filter { it.label.contains(query.trim(), ignoreCase = true) }
        } else if (prefs.style == LauncherStyle.DOCK && !showAllInDock) {
            shown = shown.filter { it.packageName in pinned }
        }
        adapter?.submit(shown)
    }

    // ---------- Actions ----------

    private fun launch(app: AppInfo) {
        runCatching { startActivity(app.launchIntent()) }
            .onFailure { Toast.makeText(this, "Can't open ${app.label}", Toast.LENGTH_SHORT).show() }
    }

    private fun showAppMenu(app: AppInfo) {
        val isPinned = app.packageName in prefs.pinned
        val options = arrayOf(if (isPinned) "Unpin from home" else "Pin to home", "App info", "Uninstall")
        AlertDialog.Builder(this)
            .setTitle(app.label)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> {
                        prefs.pinned = if (isPinned) prefs.pinned - app.packageName else prefs.pinned + app.packageName
                        refreshList()
                    }
                    1 -> startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}"))
                    )
                    2 -> startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}")))
                }
            }
            .show()
    }
}
