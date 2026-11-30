package de.peaktv.launcher

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.provider.Settings

/**
 * The box sets the screen timeout back to "never" while booting, so PeakTV writes the chosen value again.
 * The moment of that reset is unknown, therefore it is repeated for a few minutes after the start.
 */
object Standby {
    private const val NEVER = Int.MAX_VALUE
    private val handler = Handler(Looper.getMainLooper())
    private var pending: Runnable? = null

    fun apply(c: Context) {
        val min = Prefs.standbyMinutes(c)
        val value = if (min == 0) NEVER else min * 60000
        try {
            val r = c.contentResolver
            if (Settings.System.getInt(r, Settings.System.SCREEN_OFF_TIMEOUT, -1) != value)
                Settings.System.putInt(r, Settings.System.SCREEN_OFF_TIMEOUT, value)
        } catch (e: Exception) { android.util.Log.w("PeakTV", "standby", e) }
    }

    /** Now and again every 30 s for five minutes. */
    fun enforce(c: Context) {
        val app = c.applicationContext
        pending?.let { handler.removeCallbacks(it) }
        var left = 10
        val job = object : Runnable {
            override fun run() { apply(app); if (left-- > 0) handler.postDelayed(this, 30_000) }
        }
        pending = job
        job.run()
    }
}
