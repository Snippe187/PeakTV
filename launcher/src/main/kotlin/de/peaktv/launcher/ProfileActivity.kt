package de.peaktv.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout

class ProfileActivity : Activity() {
    private lateinit var row: LinearLayout

    /** Pixels per design unit of the retro screen. */
    private var unit = 1f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_HORIZONTAL; clipChildren = false
        }
        val frame = object : android.widget.FrameLayout(this) {
            override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
                super.onSizeChanged(w, h, ow, oh)
                post { place(w, h) }
            }
        }
        frame.addView(Retro.Scene(this, "W E R   S C H A U T ?"), android.widget.FrameLayout.LayoutParams(-1, -1))
        frame.addView(row, android.widget.FrameLayout.LayoutParams(-1, -2))
        setContentView(frame)
    }

    private fun place(w: Int, h: Int) {
        unit = Retro.scaleFor(w, h)
        val lp = row.layoutParams as android.widget.FrameLayout.LayoutParams
        lp.topMargin = (500 * unit).toInt()
        row.layoutParams = lp
        build()
    }

    override fun onResume() {
        super.onResume()
        if (row.childCount > 0) build()
        else unit = Retro.scaleFor(resources.displayMetrics.widthPixels, resources.displayMetrics.heightPixels)
    }

    private fun build() {
        row.removeAllViews()
        val ps = ProfileStore.all(this)
        ps.forEach { p ->
            row.addView(card(p.name + if (p.pin != null) " 🔒" else "", p.name.take(1).toUpperCase(java.util.Locale.GERMANY)) { pick(p) })
        }
        row.addView(card("Neu", null) { create() })
        row.getChildAt(0).requestFocus()
    }

    private fun card(name: String, letter: String?, click: () -> Unit): View {
        val size = (340 * unit).toInt()
        return Retro.Card(this, name, letter).apply {
            isFocusable = true; isClickable = true
            contentDescription = name
            layoutParams = LinearLayout.LayoutParams(size, size).also { it.setMargins((22 * unit).toInt(), 0, (22 * unit).toInt(), 0) }
            setOnClickListener { click() }
        }
    }

    private fun pick(p: Profile) {
        val pin = p.pin
        if (pin == null) return enter(p)
        val et = EditText(this).apply { inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD }
        retroDialog(this).setTitle("PIN für ${p.name}").setView(et)
            .setPositiveButton("OK") { _, _ -> if (et.text.toString() == pin) enter(p) }
            .setNegativeButton("Abbrechen", null).showRetro()
    }

    private fun create() {
        val et = EditText(this).apply { hint = "Name" }
        val opts = arrayOf("Normales Profil", "Kinderprofil")
        var kids = false
        retroDialog(this).setTitle("Neues Profil").setView(et)
            .setSingleChoiceItems(opts, 0) { _, w -> kids = w == 1 }
            .setPositiveButton("Anlegen") { _, _ ->
                val n = et.text.toString().trim()
                if (n.isNotEmpty()) {
                    val c = ProfileStore.COLORS[ProfileStore.all(this).size % ProfileStore.COLORS.size]
                    ProfileStore.add(this, n, c, kids); build()
                }
            }.setNegativeButton("Abbrechen", null).showRetro()
    }

    private fun enter(p: Profile) {
        ProfileStore.select(this, p)
        startActivity(Intent(this, HomeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
    }

    override fun onBackPressed() { /* Home: nicht schliessen */ }
}
