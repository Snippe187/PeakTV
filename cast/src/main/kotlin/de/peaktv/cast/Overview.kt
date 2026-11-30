package de.peaktv.cast

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.net.NetworkInterface
import java.util.Collections

/** The start page in PeakTV style: status, pairing code, ways to connect, short guide, recent devices. */
class Overview(private val a: Activity) {
    private val d = a.resources.displayMetrics.density
    private fun px(v: Int) = (v * d).toInt()
    private val handler = Handler()
    private val status = text(16f, 0xFFB8C0D8.toInt())
    private val code = text(40f, Retro.SAND)
    private val recents = text(15f, 0xFFD5DAEA.toInt())
    private val qr = ImageView(a)
    private var qrText = ""
    private var remoteCode = ""
    private val guide = text(15f, 0xFFD5DAEA.toInt())
    private val refresh = object : Runnable {
        override fun run() { update(); handler.postDelayed(this, 2000) }
    }
    val view: View = build()

    fun start() { handler.removeCallbacks(refresh); handler.post(refresh) }
    fun stop() { handler.removeCallbacks(refresh) }

    private fun text(size: Float, color: Int) = TextView(a).apply { textSize = size; setTextColor(color) }

    private fun card(title: String, body: View) = LinearLayout(a).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply { cornerRadius = 14f * d; setColor(0xE6121829.toInt()); setStroke(maxOf(1, px(1)), 0x50FF8A5C) }
        setPadding(px(18), px(12), px(18), px(12))
        addView(text(14f, Retro.SAND).apply { this.text = title })
        addView(body)
    }

    private fun tile(title: String, sub: String, enabled: Boolean, onClick: () -> Unit): View {
        val bg = RetroFrame(16f * d, d)
        return LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; background = bg
            setPadding(px(8), px(12), px(8), px(12))
            addView(text(20f, if (enabled) Color.WHITE else 0xFF8890A8.toInt()).apply { text = title; gravity = Gravity.CENTER })
            addView(text(13f, 0xFF9AA3BD.toInt()).apply { text = sub; gravity = Gravity.CENTER })
            isFocusable = true; isClickable = true
            setOnClickListener { onClick() }
            setOnFocusChangeListener { v, f ->
                bg.focused = f
                v.animate().scaleX(if (f) 1.05f else 1f).scaleY(if (f) 1.05f else 1f).setDuration(120).start()
            }
        }
    }

    private fun dialog(title: String, message: String) {
        retroDialog(a).setTitle(title).setMessage(message).setPositiveButton("OK", null).showRetro()
    }

    private fun row(vararg views: View, weights: FloatArray? = null) = LinearLayout(a).apply {
        views.forEachIndexed { i, v ->
            addView(v, LinearLayout.LayoutParams(0, -1, weights?.get(i) ?: 1f).apply { setMargins(px(6), px(6), px(6), px(6)) })
        }
    }

    private fun build(): View {
        val page = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(px(32), px(20), px(32), px(20)) }
        page.addView(text(30f, Retro.SAND).apply { text = "PeakTV Cast " + a.packageManager.getPackageInfo(a.packageName, 0).versionName; setPadding(px(6), 0, 0, 0) })
        page.addView(status.apply { setPadding(px(6), 0, 0, px(8)) })
        val pc = tile("PC", "Spiegeln oder erweitern", true) {
            dialog("PC verbinden", "1. PeakTV Cast am PC öffnen.\n2. Box-Adresse prüfen.\n3. Beim ersten Mal den Code von hier eingeben.\n4. Spiegeln oder Erweitern wählen, dann \"Verbinden\".\n\nTon: in Windows \"Miracast\" als Ausgabe wählen.")
        }
        val phone = tile("Handy", "Links, Fotos, Videos", true) {
            dialog("Handy verbinden", "1. Die App \"PeakTV Remote\" auf dem Handy installieren.\n2. Mit der Handy-Kamera den QR-Code hier scannen und öffnen.\n3. Danach in jeder App \"Teilen\" und \"PeakTV\" wählen.\n\nFotos und Videos landen auf der Box im Ordner PeakTVCast.\nHandy und Box müssen im selben Heimnetz sein.")
        }
        val miracast = tile("Miracast", "alte Miracast-App", true) {
            val i = a.packageManager.getLaunchIntentForPackage("com.amlogic.miracast")
            if (i != null) a.startActivity(i) else dialog("Miracast", "Die App ist nicht installiert.")
        }
        val forget = tile("Entkoppeln", "alle Geräte vergessen", true) {
            retroDialog(a).setTitle("Alle Geräte entkoppeln?").setMessage("Danach ist wieder ein Code nötig.")
                .setPositiveButton("Entkoppeln") { _, _ -> Pairing.forgetAll(a); update() }.setNegativeButton("Abbrechen", null).showRetro()
        }
        page.addView(row(pc, phone, miracast, forget), LinearLayout.LayoutParams(-1, px(104)))
        guide.text = "1. Am PC \"PeakTV Cast\" öffnen\n2. Beim ersten Mal den Code eingeben\n3. \"Verbinden\" klicken"
        page.addView(row(card("Code für neue Geräte", code), card("So geht's", guide), card("Letzte Geräte", recents),
            weights = floatArrayOf(0.8f, 1.2f, 1.1f)), LinearLayout.LayoutParams(-1, px(130)))
        val scan = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply { cornerRadius = 14f * d; setColor(0xE6121829.toInt()); setStroke(maxOf(1, px(1)), 0x50FF8A5C) }
            setPadding(px(12), px(12), px(20), px(12))
            addView(qr, LinearLayout.LayoutParams(px(150), px(150)))
            addView(text(17f, 0xFFD5DAEA.toInt()).apply { text = "Handy koppeln:\nmit der Kamera scannen"; setPadding(px(16), 0, 0, 0) })
        }
        page.addView(scan, LinearLayout.LayoutParams(-2, -2).apply { setMargins(px(6), px(6), 0, 0) })
        update()
        pc.post { pc.requestFocus() }
        return FrameLayout(a).apply { addView(BackgroundView(a).apply { retro = true }, FrameLayout.LayoutParams(-1, -1)); addView(page, FrameLayout.LayoutParams(-1, -1)) }
    }

    /** The QR code carries address and both codes (picture transfer and remote control). */
    private fun showQr(address: String?) {
        Thread {
            val fresh = Qr.remoteCode()
            if (fresh != remoteCode) handler.post { remoteCode = fresh }
        }.start()
        val wanted = if (address == null) "" else "peaktv://pair?host=$address&cast=${Pairing.code}&remote=$remoteCode"
        if (wanted == qrText) return
        qrText = wanted
        if (wanted.isEmpty()) qr.setImageDrawable(null) else qr.setImageBitmap(Qr.bitmap(wanted, px(150)))
    }

    private fun ip(): String? = try {
        Collections.list(NetworkInterface.getNetworkInterfaces()).filter { it.name.startsWith("eth") || it.name.startsWith("wlan") }
            .flatMap { Collections.list(it.inetAddresses) }.firstOrNull { it.isSiteLocalAddress }?.hostAddress
    } catch (e: Exception) { null }

    private fun update() {
        val address = ip()
        status.text = if (address != null) "● Bereit  ·  Adresse dieser Box: $address" else "○ Kein Heimnetz gefunden"
        code.text = Pairing.code.substring(0, 3) + " " + Pairing.code.substring(3)
        showQr(address)
        recents.text = Pairing.recents(a).joinToString("\n").ifEmpty { "Noch keine" }
    }
}
