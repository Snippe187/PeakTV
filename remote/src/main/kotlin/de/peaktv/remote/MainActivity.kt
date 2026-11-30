package de.peaktv.remote

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val conn = Conn()
    private lateinit var status: TextView
    private lateinit var ip: EditText
    private val prefs get() = getSharedPreferences("remote", Context.MODE_PRIVATE)
    private val worker = java.util.concurrent.Executors.newSingleThreadExecutor()
    private lateinit var shareStatus: TextView
    private val sand = 0xFFFFC38A.toInt()
    private var d = 1f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        d = resources.displayMetrics.density
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFF000000.toInt(), 0xFF171021.toInt()))
            setPadding((16 * d).toInt(), (24 * d).toInt(), (16 * d).toInt(), (16 * d).toInt())
        }
        val brand = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        brand.addView(android.widget.ImageView(this).apply { setImageResource(R.drawable.ic_peaktv) }, LinearLayout.LayoutParams((44 * d).toInt(), (44 * d).toInt()))
        brand.addView(TextView(this).apply { text = "  PeakTV Remote " + packageManager.getPackageInfo(packageName, 0).versionName; setTextColor(sand); textSize = 20f })
        root.addView(brand)

        // send things to the TV
        shareStatus = TextView(this).apply { setTextColor(sand); text = "Zum Senden: hier tippen oder in einer App \"Teilen\" und PeakTV wählen" }
        val send = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        send.addView(btn("Link senden") { askLink() }, LinearLayout.LayoutParams(0, -2, 1f).also { it.rightMargin = (4 * d).toInt() })
        send.addView(btn("Fotos / Videos") { pickMedia() }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(send); root.addView(shareStatus)

        // connection row
        ip = EditText(this).apply {
            setText(prefs.getString("ip", "")); setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
            hint = "Box-IP"; inputType = InputType.TYPE_CLASS_PHONE; setSingleLine()
        }
        status = TextView(this).apply { setTextColor(0xFF8B91A8.toInt()); text = "Nicht verbunden" }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(ip, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(btn("Verbinden") { connect(null) }, LinearLayout.LayoutParams(-2, -2))
        root.addView(top); root.addView(status)

        // D-pad
        fun row(vararg v: View) = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            v.forEach { addView(it, LinearLayout.LayoutParams(0, (60 * d).toInt(), 1f).also { p -> p.setMargins(4, 4, 4, 4) }) } }
        fun gap() = View(this)
        root.addView(row(gap(), key("▲", 19), gap()))
        root.addView(row(key("◀", 21), key("OK", 23), key("▶", 22)))
        root.addView(row(gap(), key("▼", 20), gap()))
        root.addView(row(key("Zurück", 4), key("Home", 3), btn("Kontrollz.") { conn.send("CC") }))
        root.addView(row(key("Vol −", 25), key("Vol +", 24), key("Standby", 26)))

        // touchpad
        root.addView(pad(), LinearLayout.LayoutParams(-1, 0, 1f).also { it.topMargin = (8 * d).toInt() })

        // keyboard
        val txt = EditText(this).apply { hint = "Text an die Box senden"; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); setSingleLine() }
        val kb = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        kb.addView(txt, LinearLayout.LayoutParams(0, -2, 1f))
        kb.addView(btn("Senden") { val t = txt.text.toString(); if (t.isNotEmpty()) { conn.send("TEXT $t"); txt.setText("") } })
        kb.addView(btn("⌫") { conn.send("KEY 67") }); kb.addView(btn("↵") { conn.send("KEY 66") })
        root.addView(kb)
        setContentView(root)

        if (prefs.getString("token", null) != null) connect(null)
        if (savedInstanceState == null) handle(intent)
    }

    override fun onNewIntent(i: android.content.Intent) { super.onNewIntent(i); setIntent(i); handle(i) }

    /** Opened by the QR code (peaktv://pair?...) or through "Share". */
    private fun handle(i: android.content.Intent?) {
        if (i == null) return
        val uri = i.data
        if (i.action == android.content.Intent.ACTION_VIEW && uri?.scheme == "peaktv" && uri.host == "pair") { askPair(uri); return }
        if (i.action == android.content.Intent.ACTION_SEND || i.action == android.content.Intent.ACTION_SEND_MULTIPLE) {
            @Suppress("DEPRECATION")
            val streams: List<android.net.Uri> = if (i.action == android.content.Intent.ACTION_SEND_MULTIPLE)
                i.getParcelableArrayListExtra<android.net.Uri>(android.content.Intent.EXTRA_STREAM) ?: emptyList()
            else listOfNotNull(i.getParcelableExtra<android.net.Uri>(android.content.Intent.EXTRA_STREAM))
            if (streams.isNotEmpty()) sendFiles(streams)
            else sendLink(i.getStringExtra(android.content.Intent.EXTRA_TEXT) ?: "")
        }
    }

    /** A web page could open such an address too, so only home network boxes and only after a question. */
    private fun askPair(uri: android.net.Uri) {
        val host = uri.getQueryParameter("host") ?: ""
        val castCode = uri.getQueryParameter("cast") ?: ""
        val remoteCode = uri.getQueryParameter("remote") ?: ""
        if (!Regex("^(10\\.|192\\.168\\.|172\\.(1[6-9]|2\\d|3[01])\\.)[0-9.]+$").matches(host)) {
            shareStatus.text = "Dieser Code gehört nicht zu einer Box im Heimnetz"; return
        }
        AlertDialog.Builder(this).setTitle("Mit PeakTV koppeln?").setMessage("Box im Heimnetz: $host")
            .setPositiveButton("Koppeln") { _, _ ->
                prefs.edit().putString("ip", host).remove("token").remove("shareToken").apply()
                ip.setText(host)
                if (remoteCode.isNotEmpty()) connect(remoteCode)
                shareStatus.text = "Kopple zum Senden …"
                worker.execute {
                    val r = ShareClient.pair(host, castCode, android.os.Build.MODEL)
                    if (r.ok) prefs.edit().putString("shareToken", r.token).apply()
                    runOnUiThread { shareStatus.text = if (r.ok) "Gekoppelt. Jetzt kannst du Links, Fotos und Videos senden." else r.message }
                }
            }.setNegativeButton("Abbrechen", null).show()
    }

    private fun shareTarget(): Pair<String, String>? {
        val token = prefs.getString("shareToken", null)
        if (token == null) { shareStatus.text = "Erst koppeln: am Fernseher PeakTV Cast öffnen und den QR-Code mit der Kamera scannen"; return null }
        return (prefs.getString("ip", "") ?: "") to token
    }

    private fun sendLink(text: String) {
        val url = Regex("https?://\\S+").find(text)?.value
        if (url == null) { shareStatus.text = "Darin ist kein Web-Link"; return }
        val (host, token) = shareTarget() ?: return
        shareStatus.text = "Sende Link …"
        worker.execute {
            val r = ShareClient.link(host, token, android.os.Build.MODEL, url)
            runOnUiThread { shareStatus.text = if (r.ok) "Link ist auf dem Fernseher" else r.message }
        }
    }

    private fun sendFiles(uris: List<android.net.Uri>) {
        val (host, token) = shareTarget() ?: return
        worker.execute {
            var done = 0
            var problem = ""
            for ((index, uri) in uris.withIndex()) {
                try {
                    val mime = contentResolver.getType(uri) ?: ""
                    var name = "datei"
                    var size = -1L
                    contentResolver.query(uri, null, null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            val n = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                            val s = c.getColumnIndex(android.provider.OpenableColumns.SIZE)
                            if (n >= 0) name = c.getString(n) ?: name
                            if (s >= 0 && !c.isNull(s)) size = c.getLong(s)
                        }
                    }
                    if (size <= 0) size = contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
                    if (size <= 0 || mime.isEmpty()) { problem = "$name: Größe oder Art unbekannt"; continue }
                    val r = contentResolver.openInputStream(uri)!!.use { data ->
                        ShareClient.file(host, token, android.os.Build.MODEL, name, mime, size, data) { percent ->
                            runOnUiThread { shareStatus.text = "Sende ${index + 1} von ${uris.size}: $percent %" }
                        }
                    }
                    if (r.ok) done++ else problem = r.message
                } catch (e: Exception) { problem = e.message ?: "Datei nicht lesbar" }
            }
            runOnUiThread { shareStatus.text = if (done == uris.size) "$done Datei(en) auf der Box gespeichert" else "$done von ${uris.size} gesendet. $problem" }
        }
    }

    private fun askLink() {
        val et = EditText(this).apply { hint = "https://…"; inputType = InputType.TYPE_TEXT_VARIATION_URI }
        AlertDialog.Builder(this).setTitle("Link an den Fernseher").setView(et)
            .setPositiveButton("Senden") { _, _ -> sendLink(et.text.toString()) }.setNegativeButton("Abbrechen", null).show()
    }

    private fun pickMedia() {
        val i = android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).addCategory(android.content.Intent.CATEGORY_OPENABLE)
            .setType("*/*").putExtra(android.content.Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
            .putExtra(android.content.Intent.EXTRA_ALLOW_MULTIPLE, true)
        startActivityForResult(i, 1)
    }

    @Deprecated("plain Activity without AndroidX")
    override fun onActivityResult(request: Int, result: Int, data: android.content.Intent?) {
        if (request != 1 || result != RESULT_OK || data == null) return
        val clip = data.clipData
        val uris = if (clip != null) (0 until clip.itemCount).map { clip.getItemAt(it).uri } else listOfNotNull(data.data)
        if (uris.isNotEmpty()) sendFiles(uris)
    }

    private fun style(b: Button) {
        b.setTextColor(Color.WHITE); b.isAllCaps = false
        b.background = GradientDrawable().apply { cornerRadius = 14 * d; setColor(0xFF121829.toInt()); setStroke((1.5f * d).toInt(), 0x96FF8A5C.toInt()) }
    }

    private fun btn(t: String, a: () -> Unit) = Button(this).also { it.text = t; style(it)
        it.setOnClickListener { v -> v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); a() } }

    private fun key(t: String, code: Int) = btn(t) { conn.send("KEY $code") }

    private fun pad(): View = TextView(this).apply {
        text = "Touchpad"; setTextColor(0xFF555B70.toInt()); gravity = Gravity.CENTER
        background = GradientDrawable().apply { cornerRadius = 20 * d; setColor(0xCC121829.toInt()); setStroke((1.5f * d).toInt(), 0x60FF8A5C) }
        var lx = 0f; var ly = 0f; var t0 = 0L; var moved = 0f; var multi = false; var lastSend = 0L
        var ax = 0f; var ay = 0f
        setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { lx = e.x; ly = e.y; t0 = e.eventTime; moved = 0f; multi = false; ax = 0f; ay = 0f }
                MotionEvent.ACTION_POINTER_DOWN -> { multi = true; ly = e.getY(0) }
                MotionEvent.ACTION_MOVE -> {
                    if (multi) {
                        val dy = e.getY(0) - ly
                        if (kotlin.math.abs(dy) > 40 * d) { conn.send("SCROLL ${if (dy > 0) 400 else -400}"); ly = e.getY(0) }
                    } else {
                        val dx = (e.x - lx) * 1.8f; val dy = (e.y - ly) * 1.8f
                        moved += kotlin.math.abs(e.x - lx) + kotlin.math.abs(e.y - ly); lx = e.x; ly = e.y
                        ax += dx; ay += dy
                        if (e.eventTime - lastSend > 16) { conn.send("MOVE ${ax.toInt()} ${ay.toInt()}"); ax = 0f; ay = 0f; lastSend = e.eventTime }
                    }
                }
                MotionEvent.ACTION_UP -> if (!multi && e.eventTime - t0 < 220 && moved < 12 * d) conn.send("TAP")
            }
            true
        }
    }

    private fun connect(code: String?) {
        val addr = ip.text.toString().trim()
        prefs.edit().putString("ip", addr).apply()
        status.text = "Verbinde …"
        conn.connect(addr, prefs.getString("token", null), code) { ok, token, mac, err ->
            runOnUiThread {
                if (ok) {
                    prefs.edit().putString("token", token).apply { if (mac != null && mac != "-") putString("mac", mac) }.apply()
                    status.text = "Verbunden"
                } else if (err == "Koppel-Code nötig" || err == "Code/Token ungültig") {
                    prefs.edit().remove("token").apply(); status.text = "Nicht gekoppelt"; askCode()
                } else status.text = "Fehler: $err"
            }
        }
    }

    private fun askCode() {
        val et = EditText(this).apply { hint = "6-stelliger Code vom Fernseher"; inputType = InputType.TYPE_CLASS_NUMBER }
        AlertDialog.Builder(this).setTitle("Koppeln").setMessage("Am einfachsten: QR-Code in PeakTV Cast scannen. Sonst den Code am Fernseher unter Einstellungen → Fernbedienung koppeln ablesen.")
            .setView(et).setPositiveButton("Koppeln") { _, _ -> connect(et.text.toString().trim()) }
            .setNegativeButton("Abbrechen", null).show()
    }

    private fun wake() {
        val mac = prefs.getString("mac", null)
        if (mac == null) { Toast.makeText(this, "MAC unbekannt – einmal verbinden", Toast.LENGTH_SHORT).show(); return }
        val parts = ip.text.toString().trim().split(".")
        val bc = if (parts.size == 4) "${parts[0]}.${parts[1]}.${parts[2]}.255" else "255.255.255.255"
        Conn.wake(mac, bc); Toast.makeText(this, "Wake-on-LAN gesendet", Toast.LENGTH_SHORT).show()
    }

    override fun onDestroy() { super.onDestroy(); conn.close(); worker.shutdown() }
}
