package de.peaktv.remote

import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URLEncoder

/** Talks to PeakTV Cast on the box (port 5700, protocol PEAKSHARE). All calls block. */
object ShareClient {
    class Result(val ok: Boolean, val message: String, val token: String? = null)

    private fun readLine(input: InputStream): String {
        val b = StringBuilder()
        while (b.length < 300) {
            val c = input.read()
            if (c < 0 || c == '\n'.code) break
            b.append(c.toChar())
        }
        return b.toString().trim()
    }

    private fun open(host: String, secret: String, name: String, then: (Socket, String) -> Result): Result = try {
        Socket().use { s ->
            s.connect(InetSocketAddress(host, 5700), 4000)
            s.soTimeout = 30000
            val device = name.filter { it.code in 33..126 }.ifEmpty { "Handy" }.take(30)
            s.getOutputStream().write("PEAKSHARE 1 $secret $device\n".toByteArray())
            val answer = readLine(s.getInputStream())
            when {
                answer.startsWith("OK ") -> then(s, answer.substring(3))
                answer == "NO" -> Result(false, "Nicht gekoppelt. Bitte den QR-Code am Fernseher erneut scannen.")
                else -> Result(false, "Die Box antwortet nicht passend")
            }
        }
    } catch (e: Exception) {
        Result(false, "Box nicht erreichbar. Ist sie wach und das Handy im Heim-WLAN?")
    }

    private fun finish(s: Socket, token: String): Result {
        val reply = readLine(s.getInputStream())
        return if (reply == "DONE") Result(true, "Angekommen", token) else Result(false, reply.removePrefix("ERR ").ifEmpty { "Keine Bestätigung" }, token)
    }

    /** Pairs only: checks the code (or token) and returns the token for later. */
    fun pair(host: String, secret: String, name: String) = open(host, secret, name) { s, token ->
        s.getOutputStream().write("\n".toByteArray())
        Result(true, "Gekoppelt", token)
    }

    fun link(host: String, secret: String, name: String, url: String) = open(host, secret, name) { s, token ->
        s.getOutputStream().write("LINK $url\n".toByteArray(Charsets.UTF_8))
        finish(s, token)
    }

    fun file(host: String, secret: String, name: String, fileName: String, mime: String, size: Long,
             data: InputStream, progress: (Int) -> Unit) = open(host, secret, name) { s, token ->
        val out: OutputStream = s.getOutputStream()
        out.write("FILE $size $mime ${URLEncoder.encode(fileName, "UTF-8")}\n".toByteArray())
        val buffer = ByteArray(65536)
        var sent = 0L
        var shown = -1
        try {
            while (sent < size) {
                val n = data.read(buffer, 0, minOf(buffer.size.toLong(), size - sent).toInt())
                if (n < 0) break
                out.write(buffer, 0, n); sent += n
                val percent = (sent * 100 / size).toInt()
                if (percent != shown) { shown = percent; progress(percent) }
            }
            out.flush()
        } catch (e: java.io.IOException) {
            // the box may have refused (no space, wrong type): its answer tells why
        }
        finish(s, token)
    }
}
