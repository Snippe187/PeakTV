package de.peaktv.launcher

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.TextView

/** Android's dialogs in the retro look: dark rounded window, orange edge, sand title, glowing selection. */
fun retroDialog(c: Context): AlertDialog.Builder = AlertDialog.Builder(c, AlertDialog.THEME_HOLO_DARK)

fun AlertDialog.Builder.showRetro(): AlertDialog = create().also { it.show(); it.retro() }

/** Call after show(): the parts of the window only exist then. */
fun AlertDialog.retro() {
    val d = context.resources.displayMetrics.density
    val box = GradientDrawable().apply {
        cornerRadius = 20 * d; setColor(0xFA0F1320.toInt()); setStroke((2 * d).toInt(), 0x96FF8A5C.toInt())
    }
    window?.setBackgroundDrawable(InsetDrawable(box, (12 * d).toInt()))
    val root = window?.decorView ?: return
    fun part(name: String): View? {
        val id = context.resources.getIdentifier(name, "id", "android")
        return if (id == 0) null else root.findViewById(id)
    }
    (part("alertTitle") as? TextView)?.setTextColor(Retro.SAND)
    part("titleDivider")?.setBackgroundColor(Retro.ORANGE)

    fun walk(v: View) {
        if (v is EditText) {
            // dark field: the activity theme would give it a light one with invisible white text
            v.setTextColor(Color.WHITE); v.setHintTextColor(0xFF8D98B5.toInt())
            v.background = GradientDrawable().apply { cornerRadius = 8 * d; setColor(0xFF1D2335.toInt()); setStroke((1.5f * d).toInt(), 0x96FF8A5C.toInt()) }
            v.setPadding((14 * d).toInt(), (10 * d).toInt(), (14 * d).toInt(), (10 * d).toInt())
        }
        else if (v is ListView) {
            v.selector = RetroFrame(10 * d, d, true).apply { focused = true }
            v.setDrawSelectorOnTop(false)
        }
        if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
    }
    walk(root)

    for (which in intArrayOf(AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL)) {
        val b: Button = getButton(which) ?: continue
        if (b.visibility != View.VISIBLE) continue
        val frame = RetroFrame(12 * d, d)
        b.background = frame
        b.setTextColor(Color.WHITE)
        b.setOnFocusChangeListener { _, f -> frame.focused = f }
    }
}
