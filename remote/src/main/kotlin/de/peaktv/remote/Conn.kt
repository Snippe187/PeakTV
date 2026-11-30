package de.peaktv.remote

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors

/** Single persistent TCP connection to the box daemon. All IO on one background thread. */
class Conn {
    private val io = Executors.newSingleThreadExecutor()
    private var sock: Socket? = null
    private var reader: BufferedReader? = null

    fun connect(ip: String, token: String?, code: String?, cb: (ok: Boolean, token: String?, mac: String?, err: String?) -> Unit) {
        io.execute {
            try {
                close()
                val s = Socket(); s.connect(InetSocketAddress(ip, 5600), 3000); s.tcpNoDelay = true; s.soTimeout = 4000
                sock = s; reader = BufferedReader(InputStreamReader(s.getInputStream()))
                val req = if (!token.isNullOrEmpty()) "AUTH $token" else if (!code.isNullOrEmpty()) "PAIR $code" else null
                if (req == null) { cb(false, null, null, "Koppel-Code nötig"); return@execute }
                s.getOutputStream().write((req + "\n").toByteArray())
                val ans = reader!!.readLine()?.split(' ') ?: listOf("ERR")
                if (ans[0] != "OK") { close(); cb(false, null, null, "Code/Token ungültig"); return@execute }
                s.soTimeout = 0
                if (!token.isNullOrEmpty()) cb(true, token, ans.getOrNull(1), null) else cb(true, ans.getOrNull(1), ans.getOrNull(2), null)
            } catch (e: Exception) { close(); cb(false, null, null, e.message ?: "Verbindung fehlgeschlagen") }
        }
    }

    fun send(line: String) {
        io.execute {
            try { sock?.getOutputStream()?.write((line + "\n").toByteArray()) } catch (e: Exception) { close() }
        }
    }

    val connected get() = sock?.isConnected == true && sock?.isClosed == false

    fun close() { try { sock?.close() } catch (e: Exception) {}; sock = null }

    companion object {
        /** Wake-on-LAN magic packet via UDP broadcast. */
        fun wake(mac: String, broadcast: String) {
            Thread {
                try {
                    val m = mac.split(":").map { it.toInt(16).toByte() }.toByteArray()
                    val data = ByteArray(6) { 0xFF.toByte() } + (1..16).flatMap { m.toList() }.toByteArray()
                    DatagramSocket().use { s ->
                        s.broadcast = true
                        s.send(DatagramPacket(data, data.size, InetAddress.getByName(broadcast), 9))
                        s.send(DatagramPacket(data, data.size, InetAddress.getByName("255.255.255.255"), 9))
                    }
                } catch (e: Exception) {}
            }.start()
        }
    }
}
