package com.mareana.launcher

import android.content.Context

/** Every layout the user can choose from in Settings. Add a new entry here to add a new option. */
enum class LauncherStyle(val label: String, val description: String) {
    CLASSIC_GRID("Classic Grid", "4 columns, icons with names, clock on top"),
    BIG_ICONS("Big Icons", "3 columns of large icons, easy to tap"),
    COMPACT_GRID("Compact Grid", "6 columns of small icons, no names - fits the most apps"),
    LIST("List", "Single column list with icon and name"),
    MINIMAL("Minimal Text", "Text-only list with large type, distraction free"),
    DOCK("Home + All Apps", "Home shows only your pinned apps; tap 'All apps' for the rest")
}

enum class LauncherTheme(val label: String) {
    WALLPAPER("Wallpaper (transparent)"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED black")
}

/** Persists the user's choices. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("launcher_prefs", Context.MODE_PRIVATE)

    var style: LauncherStyle
        get() = runCatching { LauncherStyle.valueOf(sp.getString("style", "")!!) }.getOrDefault(LauncherStyle.CLASSIC_GRID)
        set(v) = sp.edit().putString("style", v.name).apply()

    var theme: LauncherTheme
        get() = runCatching { LauncherTheme.valueOf(sp.getString("theme", "")!!) }.getOrDefault(LauncherTheme.WALLPAPER)
        set(v) = sp.edit().putString("theme", v.name).apply()

    var showClock: Boolean
        get() = sp.getBoolean("show_clock", true)
        set(v) = sp.edit().putBoolean("show_clock", v).apply()

    var pinned: Set<String>
        get() = sp.getStringSet("pinned", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("pinned", v).apply()
}
