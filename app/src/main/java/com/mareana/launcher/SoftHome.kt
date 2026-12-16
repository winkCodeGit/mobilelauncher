package com.mareana.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextClock
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Builds the neumorphic "soft widget" home screen. */
class SoftHome(private val ctx: Context, private val p: SoftPalette, private val actions: Actions) {

    interface Actions {
        fun openDrawer()
        fun openSettings()
        fun start(intent: Intent)
    }

    private class Shortcut(val label: String, val icon: Drawable?, val intent: Intent)

    private fun shortcut(label: String, intent: Intent): Shortcut {
        val pm = ctx.packageManager
        val ri = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        val real = ri?.takeIf { it.activityInfo.packageName != "android" }
        val icon = real?.loadIcon(pm) ?: ctx.getDrawable(android.R.drawable.sym_def_app_icon)
        return Shortcut(label, icon, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun selector(category: String) = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, category)

    private fun icon(sc: Shortcut, sizeDp: Int) = ImageView(ctx).apply {
        setImageDrawable(sc.icon)
        layoutParams = LinearLayout.LayoutParams(ctx.dpi(sizeDp), ctx.dpi(sizeDp))
        contentDescription = sc.label
        setOnClickListener { actions.start(sc.intent) }
    }

    private fun lp(weight: Float) = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight)

    private fun row(heightDp: Int) = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ctx.dpi(heightDp))
    }

    private fun tile(sc: Shortcut, withLabel: Boolean, corner: Float = 24f, iconDp: Int = 30): View =
        SoftCard(ctx, p, corner).apply {
            val col = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                addView(icon(sc, iconDp))
                if (withLabel) addView(text(sc.label, 11f, p.sub).apply { setPadding(0, ctx.dpi(6), 0, 0) })
            }
            addView(col, FrameLayout.LayoutParams(-1, -1))
            setOnClickListener { actions.start(sc.intent) }
        }

    private fun text(t: String, sp: Float, color: Int, italic: Boolean = false, bold: Boolean = false) = TextView(ctx).apply {
        text = t; textSize = sp; setTextColor(color)
        setTypeface(Typeface.DEFAULT, when { bold && italic -> Typeface.BOLD_ITALIC; bold -> Typeface.BOLD; italic -> Typeface.ITALIC; else -> Typeface.NORMAL })
    }

    private fun clock(format: String, sp: Float, color: Int) = TextClock(ctx).apply {
        format12Hour = format; format24Hour = format
        textSize = sp; setTextColor(color)
        typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)
        includeFontPadding = false
    }

    fun build(): View {
        val content = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(ctx.dpi(6), ctx.dpi(8), ctx.dpi(6), ctx.dpi(16))
            setOnLongClickListener { actions.openSettings(); true }
        }

        // Row 1: big clock | day-progress pill | message + calculator pill
        val msg = shortcut("Messages", selector(Intent.CATEGORY_APP_MESSAGING))
        val calc = shortcut("Calculator", selector(Intent.CATEGORY_APP_CALCULATOR))
        content.addView(row(200).apply {
            addView(clockWidget(), lp(1.25f))
            addView(SoftCard(ctx, p, 999f).apply { addView(DayProgressView(ctx, p), FrameLayout.LayoutParams(-1, -1)) }, lp(0.45f))
            addView(SoftCard(ctx, p, 999f).apply {
                addView(LinearLayout(ctx).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                    addView(icon(msg, 30))
                    addView(View(ctx).apply { setBackgroundColor(p.sub) }, LinearLayout.LayoutParams(ctx.dpi(26), ctx.dpi(2)).apply { topMargin = ctx.dpi(18); bottomMargin = ctx.dpi(18) })
                    addView(icon(calc, 30))
                }, FrameLayout.LayoutParams(-1, -1))
            }, lp(0.45f))
        })

        // Row 2: all-apps neon pill | photo | contacts
        val photo = shortcut("Photo", selector(Intent.CATEGORY_APP_GALLERY))
        val contact = shortcut("Contacts", selector(Intent.CATEGORY_APP_CONTACTS))
        content.addView(row(100).apply {
            addView(NeonPillView(ctx).apply {
                contentDescription = "All apps"
                setOnClickListener { actions.openDrawer() }
            }, lp(1.7f))
            addView(tile(photo, true), lp(0.8f))
            addView(tile(contact, true), lp(0.8f))
        })

        // Row 3: calendar + battery
        content.addView(calendarCard())

        // Row 4: analog clock | browser pill
        val browser = shortcut("The browser", selector(Intent.CATEGORY_APP_BROWSER))
        content.addView(row(175).apply {
            addView(SoftCard(ctx, p, 30f).apply { addView(AnalogClockView(ctx), FrameLayout.LayoutParams(-1, -1)) }, lp(1f))
            addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                addView(View(ctx), LinearLayout.LayoutParams(-1, 0, 1f))
                addView(SoftCard(ctx, p, 999f).apply {
                    addView(LinearLayout(ctx).apply {
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(ctx.dpi(14), 0, ctx.dpi(4), 0)
                        addView(text("The browser", 13f, p.sub), LinearLayout.LayoutParams(0, -2, 1f))
                        addView(icon(browser, 38))
                    }, FrameLayout.LayoutParams(-1, -1))
                    setOnClickListener { actions.start(browser.intent) }
                }, LinearLayout.LayoutParams(-1, ctx.dpi(82)))
            }, lp(1f))
        })

        // Row 5: dock (phone ... camera)
        val phone = shortcut("Phone", Intent(Intent.ACTION_DIAL, Uri.parse("tel:")))
        val camera = shortcut("Camera", Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
        content.addView(row(105).apply {
            addView(tile(phone, false, 30f, 44), lp(1f))
            addView(View(ctx), lp(2.2f))
            addView(tile(camera, false, 30f, 44), lp(1f))
        })

        return ScrollView(ctx).apply {
            setBackgroundColor(p.bg)
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(content)
        }
    }

    private fun clockWidget(): View = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(ctx.dpi(14), ctx.dpi(6), 0, 0)
        val hourRow = LinearLayout(ctx).apply {
            gravity = Gravity.BOTTOM
            addView(clock("HH", 66f, p.text))
            addView(text("Hour", 12f, p.sub, italic = true).apply { setPadding(ctx.dpi(8), 0, 0, ctx.dpi(10)) })
        }
        addView(hourRow)
        addView(TextClock(ctx).apply {
            format12Hour = "EEEE"; format24Hour = "EEEE"
            textSize = 24f; setTextColor(p.sub); setTypeface(Typeface.DEFAULT, Typeface.ITALIC)
            maxLines = 1
        })
        addView(LinearLayout(ctx).apply {
            gravity = Gravity.BOTTOM
            addView(TextClock(ctx).apply {
                format12Hour = "yyyy-MM-dd"; format24Hour = "yyyy-MM-dd"
                textSize = 11f; setTextColor(p.text)
            }, LinearLayout.LayoutParams(0, -2, 1f).apply { bottomMargin = ctx.dpi(14) })
            addView(text("Min", 12f, p.sub, italic = true).apply { setPadding(0, 0, ctx.dpi(4), ctx.dpi(10)) })
            addView(clock("mm", 66f, p.text))
        }, LinearLayout.LayoutParams(-1, 0, 1f))
        isLongClickable = true
        setOnLongClickListener { actions.openSettings(); true }
    }

    private fun calendarCard(): View {
        val card = SoftCard(ctx, p, 26f)
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(ctx.dpi(8), ctx.dpi(8), ctx.dpi(8), ctx.dpi(6)) }

        val week = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val cal = Calendar.getInstance()
        val today = cal.get(Calendar.DAY_OF_YEAR)
        cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
        val dayName = SimpleDateFormat("EEE", Locale.getDefault())
        repeat(7) {
            val isToday = cal.get(Calendar.DAY_OF_YEAR) == today
            week.addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                addView(text(dayName.format(cal.time).uppercase(), 10f, p.sub))
                addView(TextView(ctx).apply {
                    text = cal.get(Calendar.DAY_OF_MONTH).toString()
                    textSize = 13f; gravity = Gravity.CENTER
                    setTextColor(if (isToday) p.bg else p.text)
                    setTypeface(Typeface.DEFAULT, if (isToday) Typeface.BOLD else Typeface.NORMAL)
                    background = GradientDrawable().apply {
                        cornerRadius = ctx.dpf(16)
                        setColor(if (isToday) p.text else p.light)
                    }
                }, LinearLayout.LayoutParams(ctx.dpi(38), ctx.dpi(30)).apply { topMargin = ctx.dpi(6) })
            }, LinearLayout.LayoutParams(0, -2, 1f))
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        col.addView(week)

        // Battery row
        val levelText = text("100", 20f, p.text, bold = true)
        val statusText = text("stable", 10f, p.sub)
        val battery = BatteryView(ctx, p).apply {
            onChange = { lvl, charging ->
                levelText.text = lvl.toString()
                statusText.text = if (charging) "charging" else "stable"
            }
        }
        col.addView(LinearLayout(ctx).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(TextView(ctx).apply {
                text = "⚡"; textSize = 20f; gravity = Gravity.CENTER; setTextColor(p.accent)
                background = GradientDrawable().apply { cornerRadius = ctx.dpf(12); setColor(if (p.dark) 0xFF14161B.toInt() else 0xFF11131F.toInt()) }
            }, LinearLayout.LayoutParams(ctx.dpi(48), ctx.dpi(48)))
            addView(statusText.apply { setPadding(ctx.dpi(12), 0, ctx.dpi(12), 0) })
            addView(levelText)
            addView(battery, LinearLayout.LayoutParams(ctx.dpi(88), ctx.dpi(34)).apply { marginStart = ctx.dpi(12) })
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = ctx.dpi(14); marginStart = ctx.dpi(6) })

        card.addView(col, FrameLayout.LayoutParams(-1, -1))
        return card.apply { layoutParams = LinearLayout.LayoutParams(-1, ctx.dpi(150)) }
    }
}
