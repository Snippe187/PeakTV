package de.peaktv.cast

import android.app.Notification
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.util.Log
import java.io.InputStream
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) { c.startService(Intent(c, CastService::class.java)) }
}

/** An authenticated sender waiting for, or being shown by, the activity. */
object Session {
    @Volatile var pending: Socket? = null
    @Volatile var active: Socket? = null
    @Volatile var sender = ""
    fun busy() = (active?.isClosed == false) || (pending?.isClosed == false)
}

/** Pairing code, trusted tokens and the list of recent devices. */
object Pairing {
    private val random = SecureRandom()
    private var failures = 0
    @Volatile var code = newCode()
        private set

    private fun newCode() = "%06d".format(random.nextInt(1_000_000))
    private fun prefs(c: Context) = c.getSharedPreferences("cast", Context.MODE_PRIVATE)
    private fun tokens(c: Context) = prefs(c).getString("tokens", "")!!.split(',').filter { it.isNotEmpty() }

    fun recents(c: Context) = prefs(c).getString("recents", "")!!.split('\n').filter { it.isNotEmpty() }

    private fun remember(c: Context, name: String) {
        val stamp = java.text.SimpleDateFormat("d.M. HH:mm", java.util.Locale.GERMANY).format(java.util.Date())
        val list = listOf("$name  ·  $stamp") + recents(c).filter { !it.startsWith("$name  ·") }
        prefs(c).edit().putString("recents", list.take(4).joinToString("\n")).apply()
    }

    /** secret = stored token or the 6 digit code. Returns the token to use from now on, or null. */
    @Synchronized
    fun check(c: Context, secret: String, name: String): String? {
        if (secret in tokens(c)) { failures = 0; remember(c, name); return secret }
        if (secret == code) {
            val token = ByteArray(16).also { random.nextBytes(it) }.joinToString("") { "%02x".format(it) }
            prefs(c).edit().putString("tokens", (tokens(c) + token).takeLast(10).joinToString(",")).apply()
            code = newCode(); failures = 0; remember(c, name)
            return token
        }
        if (++failures >= 5) { code = newCode(); failures = 0 }
        return null
    }

    fun forgetAll(c: Context) { prefs(c).edit().remove("tokens").remove("recents").apply(); code = newCode() }
}

/**
 * Keeps port 5700 open in the background. First line from the sender:
 *   PEAKCAST 1 <token or code> <device name>   ->  OK <token>  |  NO  |  BUSY
 * then the FLV stream. Only addresses from the home network are accepted.
 */
class CastService : Service() {
    private var server: ServerSocket? = null

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        @Suppress("DEPRECATION")
        val note = Notification.Builder(this).setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("PeakTV Cast").setContentText("Bereit für Verbindungen").setPriority(Notification.PRIORITY_MIN).build()
        startForeground(1, note)
        Thread { listen() }.start()
    }

    override fun onStartCommand(i: Intent?, flags: Int, id: Int) = START_STICKY

    override fun onDestroy() {
        try { server?.close() } catch (e: Exception) {}
        super.onDestroy()
    }

    private fun listen() {
        try {
            val s = ServerSocket(PORT); server = s
            while (true) {
                val client = s.accept()
                // own thread: a long file transfer must not block the next connection
                Thread { try { greet(client) } catch (e: Exception) { Log.w(TAG, "greeting", e); close(client) } }.start()
            }
        } catch (e: Exception) { Log.w(TAG, "server", e) }
    }

    private fun greet(client: Socket) {
        val from = client.inetAddress
        if (!from.isSiteLocalAddress && !from.isLoopbackAddress) { close(client); return }
        client.soTimeout = 3000
        val parts = readLine(client.getInputStream()).split(' ', limit = 4)
        fun say(t: String) { client.getOutputStream().write((t + "\n").toByteArray()); client.getOutputStream().flush() }
        if (parts.size < 4 || parts[1] != "1" || (parts[0] != "PEAKCAST" && parts[0] != "PEAKSHARE")) { close(client); return }
        val sharing = parts[0] == "PEAKSHARE"
        if (!sharing && Session.busy()) { say("BUSY"); close(client); return }
        val name = parts[3].filter { it >= ' ' }.take(30)
        val token = Pairing.check(this, parts[2], name)
        if (token == null) { Thread.sleep(1000); say("NO"); close(client); return }
        say("OK $token")
        if (sharing) {
            client.soTimeout = 30000
            val input = client.getInputStream()
            val command = readLine(input, 2000)
            if (command.isNotEmpty()) say(Share.handle(this, command, input, name))
            close(client)
            return
        }
        synchronized(Session) {
            if (Session.busy()) { close(client); return }
            Session.pending = client
        }
        client.soTimeout = 10000
        client.tcpNoDelay = true
        Session.sender = name
        startActivity(Intent(this, ReceiverActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("incoming", true))
    }

    /** Byte by byte, so nothing of the video stream is swallowed. */
    private fun readLine(input: InputStream, max: Int = 200): String {
        val line = java.io.ByteArrayOutputStream()
        while (line.size() < max) {
            val b = input.read()
            if (b < 0 || b == '\n'.code) break
            line.write(b)
        }
        return String(line.toByteArray(), Charsets.UTF_8).trim()
    }

    private fun close(s: Socket) { try { s.close() } catch (e: Exception) {} }

    companion object {
        const val PORT = 5700
        private const val TAG = "PeakTVCast"
    }
}
