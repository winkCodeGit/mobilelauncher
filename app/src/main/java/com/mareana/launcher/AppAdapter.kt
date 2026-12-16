package com.mareana.launcher

import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

enum class ItemMode { ICON_LABEL, ICON_ONLY, ICON_LABEL_ROW, TEXT_ONLY }

class AppAdapter(
    private val mode: ItemMode,
    private val iconDp: Int,
    private val textColor: Int,
    private val shape: IconShape,
    private val onClick: (AppInfo) -> Unit,
    private val onLongClick: (AppInfo) -> Unit
) : RecyclerView.Adapter<AppAdapter.VH>() {

    private var items: List<AppInfo> = emptyList()

    fun submit(list: List<AppInfo>) {
        items = list
        notifyDataSetChanged()
    }

    class VH(root: View, val icon: ImageView?, val label: TextView?) : RecyclerView.ViewHolder(root)

    private fun View.dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val ctx = parent.context
        val row = mode == ItemMode.ICON_LABEL_ROW || mode == ItemMode.TEXT_ONLY
        val root = LinearLayout(ctx).apply {
            orientation = if (row) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            gravity = if (row) Gravity.CENTER_VERTICAL else Gravity.CENTER
            val pad = dp(if (mode == ItemMode.TEXT_ONLY) 12 else 8)
            setPadding(pad, pad, pad, pad)
            layoutParams = RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            isClickable = true
            isFocusable = true
            val tv = android.util.TypedValue()
            ctx.theme.resolveAttribute(android.R.attr.selectableItemBackground, tv, true)
            setBackgroundResource(tv.resourceId)
        }
        var icon: ImageView? = null
        var label: TextView? = null
        if (mode != ItemMode.TEXT_ONLY) {
            icon = ImageView(ctx).apply { layoutParams = LinearLayout.LayoutParams(dp(iconDp), dp(iconDp)) }
            if (shape != IconShape.ORIGINAL) {
                icon.clipToOutline = true
                icon.outlineProvider = object : android.view.ViewOutlineProvider() {
                    override fun getOutline(v: View, o: android.graphics.Outline) {
                        val r = when (shape) {
                            IconShape.CIRCLE -> v.width / 2f
                            IconShape.SQUIRCLE -> v.width * 0.28f
                            else -> v.width * 0.06f
                        }
                        o.setRoundRect(0, 0, v.width, v.height, r)
                    }
                }
            }
            root.addView(icon)
        }
        if (mode != ItemMode.ICON_ONLY) {
            label = TextView(ctx).apply {
                setTextColor(textColor)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                when (mode) {
                    ItemMode.ICON_LABEL -> { textSize = 12f; gravity = Gravity.CENTER; setPadding(0, dp(4), 0, 0) }
                    ItemMode.ICON_LABEL_ROW -> { textSize = 16f; setPadding(dp(16), 0, 0, 0) }
                    else -> { textSize = 26f; typeface = android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL) }
                }
            }
            root.addView(label)
        }
        return VH(root, icon, label)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val app = items[position]
        holder.icon?.setImageDrawable(app.icon)
        holder.label?.text = app.label
        holder.itemView.contentDescription = app.label
        holder.itemView.setOnClickListener { onClick(app) }
        holder.itemView.setOnLongClickListener { onLongClick(app); true }
    }

    override fun getItemCount() = items.size
}
