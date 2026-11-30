package de.peaktv.launcher

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class SettingsActivity : Activity() {
    private lateinit var list: LinearLayout
    private lateinit var bg: BackgroundView
    private val p get() = ProfileStore.current!!

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (ProfileStore.current == null || ProfileStore.current!!.kids) { finish(); return }
        val d = resources.displayMetrics.density
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding((120 * d).toInt(), (30 * d).toInt(), (120 * d).toInt(), (30 * d).toInt()) }
        bg = BackgroundView(this).apply { retro = true }
        val frame = FrameLayout(this)
        frame.addView(bg); frame.addView(ScrollView(this).apply { addView(list) })
        setContentView(frame)
        build()
    }

    private fun add(text: String, onClick: () -> Unit) {
        val d = resources.displayMetrics.density
        val b = Ui.button(this, text, onClick)
        list.addView(b, LinearLayout.LayoutParams(-1, -2).also { it.bottomMargin = (10 * d).toInt() })
    }

    private fun build() {
        val focusIdx = list.focusedChild?.let { list.indexOfChild(it) } ?: 0
        list.removeAllViews()
        list.addView(TextView(this).apply { text = "Einstellungen – ${p.name}   ·   PeakTV ${packageManager.getPackageInfo(packageName, 0).versionName}"; textSize = 28f; setTextColor(Retro.SAND)
            setPadding(0, 0, 0, (16 * resources.displayMetrics.density).toInt()) })
        header("NETZWERK")
        add("LAN (Ethernet) und IP-Adresse  ·  Box-Menü") { boxMenu() }
        add("WLAN") { wifiWarning() }
        add("Bluetooth (Tastatur, Kopfhörer …)") { open(Settings.ACTION_BLUETOOTH_SETTINGS) }
        add("Hotspot und VPN") { open(Settings.ACTION_WIRELESS_SETTINGS) }
        header("BILD UND TON")
        add("Auflösung und Bildanpassung  ·  Box-Menü (Display)") { boxMenu() }
        add("Ton") { open(Settings.ACTION_SOUND_SETTINGS) }
        add("Schriftgröße und Bildschirmübertragung") { open(Settings.ACTION_DISPLAY_SETTINGS) }
        header("PEAKTV")
        add(if (p.pin == null) "PIN für dieses Profil setzen" else "PIN ändern / entfernen") { pinDialog() }
        add("Profil wechseln") {
            ProfileStore.select(this, null)
            startActivity(Intent(this, ProfileActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)); finish()
        }
        add("Apps für Kinderprofile freigeben") { kidsApps() }
        add("Standby nach Inaktivität: " + standbyLabel()) { cycleStandby() }
        add("Leistungsanzeige: " + if (Prefs.perfOverlay(this)) "AN" else "AUS") {
            Prefs.setPerfOverlay(this, !Prefs.perfOverlay(this)); PerfOverlayService.sync(this); build()
        }
        add("Fernbedienung koppeln: " + pairCode()) { build() }
        add("Nach PeakTV-Update suchen") { Updater.check(this) }
        add("Update-Quelle: " + if (Prefs.updateUrl(this) == Prefs.DEFAULT_UPDATE_URL) "GitHub (Standard)" else Prefs.updateUrl(this).take(60)) { updateDialog() }
        header("GERÄT")
        add("Google-Konten (YouTube, Play Store)") { startActivity(Intent(this, AccountsActivity::class.java)) }
        add("Apps verwalten") { open(Settings.ACTION_APPLICATION_SETTINGS) }
        add("Speicher") { open(Settings.ACTION_INTERNAL_STORAGE_SETTINGS) }
        add("Datum, Uhrzeit und Zeitzone") { open(Settings.ACTION_DATE_SETTINGS) }
        add("Sprache") { open(Settings.ACTION_LOCALE_SETTINGS) }
        add("Tastatur und Eingabe") { open(Settings.ACTION_INPUT_METHOD_SETTINGS) }
        add("Info über die Box") { open(Settings.ACTION_DEVICE_INFO_SETTINGS) }
        add("Alle Android-Einstellungen") { open(Settings.ACTION_SETTINGS) }
        list.getChildAt(if (focusIdx in 2 until list.childCount) focusIdx else 2)?.requestFocus()
    }

    private fun header(title: String) {
        val d = resources.displayMetrics.density
        list.addView(TextView(this).apply {
            text = title; textSize = 15f; setTextColor(Retro.SAND); setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, (10 * d).toInt(), 0, (8 * d).toInt())
        })
    }

    /** The MINIX settings app: network switches with IP address, and the HDMI resolution. */
    private fun boxMenu() {
        val i = packageManager.getLaunchIntentForPackage("com.mbx.settingsmbox")
        if (i != null) startActivity(i) else open(Settings.ACTION_SETTINGS)
    }

    private fun wifiWarning() {
        retroDialog(this).setTitle("Achtung: WLAN")
            .setMessage("Sobald WLAN an ist, schaltet diese Box das LAN-Kabel ab. PeakTV Cast, Handy-Fernbedienung und Netzwerkzugriff gehen dann nicht mehr über die gewohnte Adresse.\n\n" +
                "Zum Zurückkehren WLAN wieder ausschalten.")
            .setPositiveButton("WLAN-Seite öffnen") { _, _ -> open(Settings.ACTION_WIFI_SETTINGS) }
            .setNegativeButton("Abbrechen", null).showRetro()
    }

    private var code = "..."
    private fun pairCode(): String {
        Thread {
            val c = try {
                java.net.Socket("127.0.0.1", 5600).use { s ->
                    s.soTimeout = 1500
                    s.getOutputStream().write("CODE\n".toByteArray())
                    s.getInputStream().bufferedReader().readLine() ?: "?"
                }
            } catch (e: Exception) { "Dienst läuft nicht" }
            if (c != code) { code = c; runOnUiThread { if (!isFinishing) build() } }
        }.start()
        return code
    }

    private val steps = intArrayOf(0, 15, 30, 60, 120)
    private fun standbyLabel(): String { val m = Prefs.standbyMinutes(this); return if (m == 0) "nie" else "$m Min" }
    private fun cycleStandby() {
        val cur = Prefs.standbyMinutes(this)
        Prefs.setStandbyMinutes(this, steps[(steps.indexOf(cur) + 1) % steps.size])
        Standby.apply(this)
        build()
    }

    private fun updateDialog() {
        val et = EditText(this).apply { hint = "https://api.github.com/repos/OWNER/REPO/releases/latest"; setText(Prefs.updateUrl(this@SettingsActivity)); setSingleLine() }
        retroDialog(this).setTitle("Update-Quelle (leer = GitHub-Standard)").setView(et)
            .setPositiveButton("OK") { _, _ -> Prefs.setUpdateUrl(this, et.text.toString()); build() }.setNegativeButton("Abbrechen", null).showRetro()
    }

    private fun open(action: String) {
        try { startActivity(Intent(action)) } catch (e: Exception) { startActivity(Intent(Settings.ACTION_SETTINGS)) }
    }

    private fun pinDialog() {
        val et = EditText(this).apply { hint = "4 Ziffern (leer = entfernen)"; inputType = InputType.TYPE_CLASS_NUMBER }
        retroDialog(this).setTitle("PIN").setView(et).setPositiveButton("OK") { _, _ ->
            val v = et.text.toString().trim()
            p.pin = if (v.isEmpty()) null else v
            ProfileStore.save(this); build()
        }.setNegativeButton("Abbrechen", null).showRetro()
    }

    private fun kidsApps() {
        val kids = ProfileStore.all(this).filter { it.kids }
        if (kids.isEmpty()) { retroDialog(this).setMessage("Noch kein Kinderprofil vorhanden.").setPositiveButton("OK", null).showRetro(); return }
        retroDialog(this).setTitle("Kinderprofil wählen").setItems(kids.map { it.name }.toTypedArray()) { _, w -> pickApps(kids[w]) }.showRetro()
    }

    private fun pickApps(kid: Profile) {
        val apps = AppRepo.load(this)
        val checked = BooleanArray(apps.size) { apps[it].pkg in kid.allowed }
        retroDialog(this).setTitle("Erlaubte Apps: ${kid.name}")
            .setMultiChoiceItems(apps.map { it.label }.toTypedArray(), checked) { _, i, c -> checked[i] = c }
            .setPositiveButton("Speichern") { _, _ ->
                kid.allowed.clear(); apps.forEachIndexed { i, a -> if (checked[i]) kid.allowed.add(a.pkg) }
                ProfileStore.save(this)
            }.setNegativeButton("Abbrechen", null).showRetro()
    }
}
