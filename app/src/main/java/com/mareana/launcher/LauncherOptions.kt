package com.mareana.launcher

import android.content.Context

/** Every layout the user can choose from in Settings. Add a new entry here to add a new option. */
enum class LauncherStyle(val label: String, val description: String) {
    SOFT_WIDGETS("Soft Widgets", "Soft 3D home: big clock, day progress, calendar, battery, analog clock and shortcuts"),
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

enum class IconShape(val label: String) {
    ORIGINAL("Original"), CIRCLE("Circle"), SQUIRCLE("Rounded square"), SQUARE("Square")
}

/** One-tap "phone themes": each changes the wallpaper, layout, colours and icon shape together. */
enum class PhoneTheme(
    val label: String,
    val style: LauncherStyle,
    val theme: LauncherTheme,
    val shape: IconShape,
    val wallTop: Long,
    val wallBottom: Long
) {
    SOFT_LIGHT("Soft Light", LauncherStyle.SOFT_WIDGETS, LauncherTheme.LIGHT, IconShape.SQUIRCLE, 0xFFECEEF2, 0xFFDADDE4),
    SOFT_DARK("Soft Dark", LauncherStyle.SOFT_WIDGETS, LauncherTheme.DARK, IconShape.SQUIRCLE, 0xFF2A2D35, 0xFF1B1D23),
    OCEAN("Ocean", LauncherStyle.CLASSIC_GRID, LauncherTheme.WALLPAPER, IconShape.CIRCLE, 0xFF0A2F50, 0xFF40A9FF),
    SUNSET("Sunset", LauncherStyle.BIG_ICONS, LauncherTheme.WALLPAPER, IconShape.SQUIRCLE, 0xFF5B247A, 0xFFFF8A4C),
    FOREST("Forest", LauncherStyle.LIST, LauncherTheme.WALLPAPER, IconShape.SQUIRCLE, 0xFF0B3D2E, 0xFF52B788),
    NIGHT("AMOLED Night", LauncherStyle.COMPACT_GRID, LauncherTheme.AMOLED, IconShape.CIRCLE, 0xFF000000, 0xFF111827),
    PAPER("Paper Minimal", LauncherStyle.MINIMAL, LauncherTheme.LIGHT, IconShape.ORIGINAL, 0xFFF6F8FB, 0xFFE4E9F0),
    FOCUS("Focus (pinned only)", LauncherStyle.DOCK, LauncherTheme.DARK, IconShape.SQUARE, 0xFF121820, 0xFF24303D)
}

/** Persists the user's choices. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("launcher_prefs", Context.MODE_PRIVATE)

    var style: LauncherStyle
        get() = runCatching { LauncherStyle.valueOf(sp.getString("style", "")!!) }.getOrDefault(LauncherStyle.SOFT_WIDGETS)
        set(v) = sp.edit().putString("style", v.name).apply()

    var theme: LauncherTheme
        get() = runCatching { LauncherTheme.valueOf(sp.getString("theme", "")!!) }.getOrDefault(LauncherTheme.LIGHT)
        set(v) = sp.edit().putString("theme", v.name).apply()

    var iconShape: IconShape
        get() = runCatching { IconShape.valueOf(sp.getString("shape", "")!!) }.getOrDefault(IconShape.ORIGINAL)
        set(v) = sp.edit().putString("shape", v.name).apply()

    var askedDefault: Boolean
        get() = sp.getBoolean("asked_default", false)
        set(v) = sp.edit().putBoolean("asked_default", v).apply()

    var showClock: Boolean
        get() = sp.getBoolean("show_clock", true)
        set(v) = sp.edit().putBoolean("show_clock", v).apply()

    var pinned: Set<String>
        get() = sp.getStringSet("pinned", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("pinned", v).apply()
}
