package de.peaktv.launcher

import android.content.Context
import java.net.Socket

/**
 * Keys an app may not press itself (power) are pressed by the PeakTV root daemon on this box.
 * The app pairs once over loopback, where the daemon hands out its code, and keeps the token.
 */
object RootKeys {
    private const val PREFS = "peaktv_daemon"
    const val POWER = 26

    /** Blocking, call off the main thread. False if the daemon is not running or refuses. */
    fun press(c: Context, key: Int): Boolean = try {
        Socket("127.0.0.1", 5600).use { s ->
            s.soTimeout = 2000
            val reader = s.getInputStream().bufferedReader()
            fun send(line: String) { s.getOutputStream().write((line + "\n").toByteArray()); s.getOutputStream().flush() }
            fun ask(line: String): String { send(line); return reader.readLine() ?: "ERR" }
            val prefs = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val token = prefs.getString("token", "") ?: ""
            var ok = token.isNotEmpty() && ask("AUTH $token").startsWith("OK")
            if (!ok) {
                val answer = ask("PAIR " + ask("CODE")).split(' ')
                ok = answer.size >= 2 && answer[0] == "OK"
                if (ok) prefs.edit().putString("token", answer[1]).apply()
            }
            if (ok) {
                send("KEY $key")
                // KEY has no answer; INFO behind it confirms that the daemon has processed the key.
                ok = ask("INFO").startsWith("OK")
            }
            ok
        }
    } catch (e: Exception) { android.util.Log.w("PeakTV", "root key", e); false }
}
