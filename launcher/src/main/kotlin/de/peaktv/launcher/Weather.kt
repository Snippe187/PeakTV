package de.peaktv.launcher

import android.os.Handler
import android.os.Looper
import org.json.JSONObject

/**
 * Current temperature. Location via ip-api (plain HTTP), temperature via wttr.in (plain HTTP):
 * Android 4.4 cannot complete modern TLS handshakes (e.g. Open-Meteo), so HTTPS sources fail here.
 * Cached 30 min; silent on failure.
 */
object Weather {
    @Volatile var text: String = ""
    private var last = 0L
    private var running = false

    /** Plain symbols that the Android 4.4 fonts can draw. */
    private fun symbol(condition: String): String {
        val c = condition.toLowerCase()
        fun has(vararg w: String) = w.any { it in c }
        return when {
            has("thunder") -> "\u26A1"
            has("snow", "sleet", "blizzard", "ice") -> "\u2744"
            has("rain", "drizzle", "shower") -> "\u2614" // U+2602 has no glyph in the box's Android 4.4 fonts
            has("fog", "mist", "haze") -> "\u2261"
            has("cloud", "overcast") -> "\u2601"
            has("sunny", "clear") -> "\u2600"
            else -> ""
        }
    }

    fun refresh(done: () -> Unit) {
        if (running || System.currentTimeMillis() - last < 30 * 60_000) return
        running = true
        Thread {
            try {
                val loc = JSONObject(Net.get("http://ip-api.com/json/?fields=lat,lon,status"))
                if (loc.optString("status") == "success") {
                    val answer = Net.get("http://wttr.in/${loc.getDouble("lat")},${loc.getDouble("lon")}?format=%25t%7C%25C").trim()
                    val t = answer.substringBefore("|").trim()
                    val sky = symbol(answer.substringAfter("|", ""))
                    android.util.Log.i("PeakTVWeather", "Antwort: " + answer.take(60))
                    if (t.length in 2..8 && t.any { it.isDigit() }) {
                        text = (sky + " " + t.removePrefix("+").replace(" ", "")).trim()
                        last = System.currentTimeMillis()
                        Handler(Looper.getMainLooper()).post(done)
                    }
                }
            } catch (e: Exception) { android.util.Log.w("PeakTVWeather", e.toString()) }
            running = false
        }.start()
    }
}
