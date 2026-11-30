package de.peaktv.launcher

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView

/** Rounded, focusable tile. Scales up and shows an accent border when focused. */
class TileView(c: Context) : FrameLayout(c) {
    private companion object { var marked: TileView? = null }

    override fun onDetachedFromWindow() {
        if (marked === this) marked = null
        super.onDetachedFromWindow()
    }

    private val icon = ImageView(c)
    private val label = TextView(c)
    private val bg = RetroFrame(18 * c.resources.displayMetrics.density, c.resources.displayMetrics.density, true)
    var accent = Color.WHITE

    init {
        val d = resources.displayMetrics.density
        isFocusable = true
        isFocusableInTouchMode = false
        isClickable = true
        background = bg
        icon.scaleType = ImageView.ScaleType.FIT_CENTER
        addView(icon, LayoutParams((64 * d).toInt(), (64 * d).toInt(), Gravity.CENTER_HORIZONTAL).also { it.topMargin = (18 * d).toInt() })
        label.setTextColor(0xFFEAEAF0.toInt()); label.textSize = 14f
        label.gravity = Gravity.CENTER; label.maxLines = 1
        label.ellipsize = android.text.TextUtils.TruncateAt.END
        addView(label, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).also {
            it.bottomMargin = (12 * d).toInt(); it.leftMargin = (6 * d).toInt(); it.rightMargin = (6 * d).toInt() })
        onFocusChangeListener = OnFocusChangeListener { v, f -> applyFocus(v, f) }
        // the mouse pointer marks a tile the same way as the keyboard does
        setOnHoverListener { v, e ->
            if (e.action == android.view.MotionEvent.ACTION_HOVER_ENTER) applyFocus(v, true)
            else if (e.action == android.view.MotionEvent.ACTION_HOVER_EXIT) applyFocus(v, false)
            false
        }
    }

    override fun setSelected(selected: Boolean) {
        super.setSelected(selected)
        val list = parent as? android.widget.AbsListView ?: return
        applyFocus(this, selected && list.hasFocus())
    }

    fun bind(e: AppEntry) { icon.setImageDrawable(e.icon); label.text = e.label }
    fun bind(image: android.graphics.drawable.Drawable, text: String) { icon.setImageDrawable(image); label.text = text }

    /** Grid tiles never take focus themselves: the GridView does, so OK / long-press reach its item listeners. */
    fun asGridItem() { isFocusable = false; isClickable = false; onFocusChangeListener = null }

    fun highlight(on: Boolean) = applyFocus(this, on)

    private fun applyFocus(v: View, f: Boolean) {
        if (f) {
            if (marked === this) return
            // only one tile carries the frame, no matter whether mouse or keyboard chose it
            marked?.let { old -> old.applyFocus(old, false) }
            marked = this
            Sounds.click(context)
        } else if (marked === this) marked = null
        val d = resources.displayMetrics.density
        bg.focused = f
        v.animate().scaleX(if (f) 1.12f else 1f).scaleY(if (f) 1.12f else 1f)
            .setDuration(120).start()
    }
}
