package de.peaktv.launcher

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.widget.TextView

object Ui {
    /** Focusable button in the retro look. */
    fun button(c: Context, text: String, onClick: () -> Unit): TextView {
        val d = c.resources.displayMetrics.density
        val bg = RetroFrame(14 * d, d)
        return TextView(c).apply {
            this.text = text; textSize = 20f; setTextColor(Color.WHITE); background = bg
            gravity = Gravity.CENTER_VERTICAL
            setPadding((22 * d).toInt(), (14 * d).toInt(), (22 * d).toInt(), (14 * d).toInt())
            isFocusable = true; isClickable = true
            setOnClickListener { onClick() }
            setOnFocusChangeListener { _, f -> if (f) Sounds.click(c); bg.focused = f }
        }
    }
}
