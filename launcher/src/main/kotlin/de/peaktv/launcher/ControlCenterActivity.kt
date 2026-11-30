package de.peaktv.launcher

import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.ConnectivityManager
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateFormat
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import java.util.Date
import java.util.Locale

/** Pull-down control center like on a tablet; opened by Intent action de.peaktv.CONTROL_CENTER over any app. */
class ControlCenterActivity : Activity() {
    private lateinit var pane: FrameLayout
    private lateinit var audio: AudioManager
    private val toggles = mutableListOf<View>()
    private var unit = 1f
    private var closing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val metrics = android.util.DisplayMetrics()
        windowManager.defaultDisplay.getRealMetrics(metrics)
        unit = metrics.widthPixels / 1920f

        val dim = FrameLayout(this).apply { setBackgroundColor(0xA0000000.toInt()); setOnClickListener { close() } }
        pane = FrameLayout(this).apply { clipChildren = false }
        dim.addView(pane, FrameLayout.LayoutParams(-1, -1))

        val now = Date()
        val profile = ProfileStore.restore(this)
        place(QuickViews.Sheet(this, DateFormat.format("HH:mm", now).toString(),
            java.text.SimpleDateFormat("EEEE, d. MMMM", Locale.GERMANY).format(now), Weather.text, profile?.name ?: "") { close() },
            260, 0, 1400, 730)

        val slider = QuickViews.Volume(this, audio) { refresh() }
        toggle(0, { if (muted()) "mute" else "sound" }, { if (muted()) "Ton aus" else "Ton an" }, { !muted() }) {
            toggleMute(); slider.invalidate(); refresh()
        }
        toggle(1, { "lan" }, { if (lan()) "LAN verbunden" else "Kein LAN" }, { lan() }) {
            packageManager.getLaunchIntentForPackage("com.mbx.settingsmbox")?.let { go(it) }
        }
        toggle(2, { "bt" }, { "Bluetooth" }, { BluetoothAdapter.getDefaultAdapter()?.isEnabled == true }) {
            go(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        }
        toggle(3, { "cast" }, { "PeakTV Cast" }, { false }) {
            val i = packageManager.getLaunchIntentForPackage("de.peaktv.cast")
            if (i != null) go(i) else Toast.makeText(this, "PeakTV Cast ist nicht installiert", Toast.LENGTH_SHORT).show()
        }
        toggle(4, { "perf" }, { "Leistungsanzeige" }, { Prefs.perfOverlay(this) }) {
            Prefs.setPerfOverlay(this, !Prefs.perfOverlay(this)); PerfOverlayService.sync(this); refresh()
        }
        toggle(5, { "profile" }, { "Profil wechseln" }, { false }) {
            ProfileStore.select(this, null)
            go(Intent(this, ProfileActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
        }
        toggle(6, { "settings" }, { "Einstellungen" }, { false }) {
            val p = ProfileStore.current
            if (p == null || p.kids) Toast.makeText(this, "Mit diesem Profil nicht möglich", Toast.LENGTH_SHORT).show()
            else go(Intent(this, SettingsActivity::class.java))
        }
        toggle(7, { "standby" }, { "Standby" }, { false }) { standby() }
        place(slider, 328, 568, 1264, 100)

        setContentView(dim)
        toggles[0].requestFocus()
        pane.translationY = -730 * unit
        pane.animate().translationY(0f).setDuration(220).start()
    }

    private fun place(v: View, x: Int, y: Int, w: Int, h: Int) {
        pane.addView(v, FrameLayout.LayoutParams((w * unit).toInt(), (h * unit).toInt()).also {
            it.leftMargin = (x * unit).toInt(); it.topMargin = (y * unit).toInt()
        })
    }

    private fun toggle(index: Int, symbol: () -> String, label: () -> String, on: () -> Boolean, click: () -> Unit) {
        val v = QuickViews.Toggle(this, symbol, label, on)
        v.setOnClickListener { click() }
        toggles.add(v)
        place(v, 320 + (index % 4) * 327, 185 + (index / 4) * 180, 300, 170)
    }

    private fun refresh() = toggles.forEach { it.invalidate() }

    private fun muted() = audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0

    /** Android 4.4 has no mute switch that survives the app, so the volume is set to 0 and restored later. */
    private fun toggleMute() {
        val prefs = getSharedPreferences("peaktv_quick", Context.MODE_PRIVATE)
        if (muted()) audio.setStreamVolume(AudioManager.STREAM_MUSIC, prefs.getInt("volume", 7), 0)
        else {
            prefs.edit().putInt("volume", audio.getStreamVolume(AudioManager.STREAM_MUSIC)).apply()
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
        }
    }

    private fun lan(): Boolean {
        val info = (getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager).activeNetworkInfo
        return info != null && info.isConnected && info.type == ConnectivityManager.TYPE_ETHERNET
    }

    private fun go(i: Intent) {
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (e: Exception) { Toast.makeText(this, "Nicht verfügbar", Toast.LENGTH_SHORT).show() }
        finish()
    }

    private fun standby() {
        val app = applicationContext
        finish()
        Thread {
            // let the OK key be released first, otherwise it could wake the box again at once
            Thread.sleep(700)
            if (!RootKeys.press(app, RootKeys.POWER)) android.os.Handler(android.os.Looper.getMainLooper()).post {
                Toast.makeText(app, "Standby nicht möglich: PeakTV-Dienst antwortet nicht", Toast.LENGTH_LONG).show()
            }
        }.start()
    }

    /** Slides back up, then leaves. */
    private fun close() {
        if (closing) return
        closing = true
        pane.animate().translationY(-730 * unit).setDuration(180).withEndAction { finish(); overridePendingTransition(0, 0) }.start()
    }

    /** The Windows key a second time closes it again. */
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); close() }

    override fun onKeyUp(code: Int, event: KeyEvent): Boolean {
        if (code == KeyEvent.KEYCODE_ESCAPE) { close(); return true }
        return super.onKeyUp(code, event)
    }

    override fun onBackPressed() = close()

    override fun onStop() { super.onStop(); if (!isFinishing) finish() }
}
