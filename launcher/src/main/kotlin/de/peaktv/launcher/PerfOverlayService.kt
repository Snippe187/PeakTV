package de.peaktv.launcher

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Handler
import android.os.IBinder
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import java.io.File

/** Small always-on-top CPU/RAM/temperature readout. Only runs while enabled. */
class PerfOverlayService : Service() {
    private var view: TextView? = null
    private val handler = Handler()
    private var lastTotal = 0L
    private var lastIdle = 0L
    private val tick = object : Runnable {
        override fun run() { view?.text = readStats(); handler.postDelayed(this, 2000) }
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (view == null) {
            val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val d = resources.displayMetrics.density
            val tv = TextView(this).apply {
                textSize = 13f; setTextColor(0xFFB6F7C8.toInt()); setBackgroundColor(0x99000000.toInt())
                setPadding((10 * d).toInt(), (4 * d).toInt(), (10 * d).toInt(), (4 * d).toInt())
            }
            val lp = WindowManager.LayoutParams(-2, -2, WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT)
            lp.gravity = Gravity.TOP or Gravity.RIGHT
            lp.x = (24 * d).toInt(); lp.y = (60 * d).toInt()
            wm.addView(tv, lp); view = tv
            handler.post(tick)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        view?.let { (getSystemService(Context.WINDOW_SERVICE) as WindowManager).removeView(it) }
        view = null
    }

    private fun readStats(): String {
        var cpu = -1
        try {
            val parts = File("/proc/stat").readLines()[0].trim().split(Regex("\\s+")).drop(1).map { it.toLong() }
            val total = parts.sum(); val idle = parts[3]
            if (lastTotal != 0L && total > lastTotal) cpu = (100 * ((total - lastTotal) - (idle - lastIdle)) / (total - lastTotal)).toInt()
            lastTotal = total; lastIdle = idle
        } catch (e: Exception) {}
        var ram = "--"
        try {
            val m = File("/proc/meminfo").readLines().associate { it.substringBefore(":") to it.substringAfter(":").trim().substringBefore(" ").toLong() }
            val free = (m["MemFree"] ?: 0) + (m["Buffers"] ?: 0) + (m["Cached"] ?: 0)
            ram = "${((m["MemTotal"] ?: 0) - free) / 1024}/${(m["MemTotal"] ?: 0) / 1024} MB"
        } catch (e: Exception) {}
        var temp = "--"
        try {
            var v = File("/sys/class/thermal/thermal_zone0/temp").readText().trim().toInt()
            if (v > 1000) v /= 1000
            temp = "$v°C"
        } catch (e: Exception) {}
        return "CPU ${if (cpu >= 0) "$cpu%" else "--"}  RAM $ram  $temp"
    }

    companion object {
        fun sync(c: Context) {
            val i = Intent(c, PerfOverlayService::class.java)
            if (Prefs.perfOverlay(c)) c.startService(i) else c.stopService(i)
        }
    }
}
