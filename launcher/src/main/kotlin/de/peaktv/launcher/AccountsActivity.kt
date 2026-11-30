package de.peaktv.launcher

import android.accounts.AccountManager
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** Google accounts window. Sign-in, password entry and removal happen in Android's own screens. */
class AccountsActivity : Activity() {
    private lateinit var list: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val p = ProfileStore.current
        if (p == null || p.kids) { finish(); return }
        val d = resources.displayMetrics.density
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding((120 * d).toInt(), (30 * d).toInt(), (120 * d).toInt(), (30 * d).toInt()) }
        val bg = BackgroundView(this).apply { retro = true }
        val frame = FrameLayout(this)
        frame.addView(bg); frame.addView(ScrollView(this).apply { addView(list) })
        setContentView(frame)
    }

    override fun onResume() { super.onResume(); if (!isFinishing) build() }

    private fun text(t: String, size: Float, color: Int) = list.addView(TextView(this).apply {
        text = t; textSize = size; setTextColor(color)
        setPadding(0, 0, 0, (12 * resources.displayMetrics.density).toInt())
    })

    private fun add(label: String, onClick: () -> Unit) {
        val d = resources.displayMetrics.density
        list.addView(Ui.button(this, label, onClick),
            LinearLayout.LayoutParams(-1, -2).also { it.bottomMargin = (10 * d).toInt() })
    }

    private fun build() {
        list.removeAllViews()
        text("Google-Konten", 28f, Retro.SAND)
        val accounts = AccountManager.get(this).getAccountsByType("com.google")
        text(if (accounts.isEmpty()) "Noch kein Google-Konto angemeldet."
             else "Angemeldet (gilt für YouTube, Play Store und alle Profile):", 16f, 0xFF8B91A8.toInt())
        accounts.forEach { a -> add(a.name) { open(Intent(Settings.ACTION_SYNC_SETTINGS)) } }
        val first = list.childCount
        add("+ Google-Konto hinzufügen") {
            open(Intent(Settings.ACTION_ADD_ACCOUNT).putExtra("account_types", arrayOf("com.google")))
        }
        add("Konten verwalten / entfernen / synchronisieren") { open(Intent(Settings.ACTION_SYNC_SETTINGS)) }
        list.getChildAt(first)?.requestFocus()
    }

    private fun open(i: Intent) {
        try { startActivity(i) } catch (e: Exception) { Toast.makeText(this, "Nicht verfügbar", Toast.LENGTH_SHORT).show() }
    }
}
