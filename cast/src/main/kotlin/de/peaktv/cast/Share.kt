package de.peaktv.cast

import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.URLDecoder

/**
 * What the phone can send after pairing. One command per connection:
 *   LINK <http(s) address>                       -> opens it on the TV
 *   FILE <bytes> <mime> <url-encoded name> + data -> stored in /sdcard/PeakTVCast and shown
 * The answer is DONE or "ERR <reason>".
 */
object Share {
    private const val TAG = "PeakTVCast"
    private const val RESERVE = 300L * 1024 * 1024
    private val ui = Handler(Looper.getMainLooper())

    fun folder() = File(Environment.getExternalStorageDirectory(), "PeakTVCast")

    private fun toast(c: Context, t: String) { ui.post { Toast.makeText(c.applicationContext, t, Toast.LENGTH_LONG).show() } }

    fun handle(c: Context, command: String, input: InputStream, sender: String): String {
        val parts = command.split(' ')
        return when (parts[0]) {
            "LINK" -> link(c, command.substringAfter(' ', "").trim(), sender)
            "FILE" -> if (parts.size == 4) file(c, parts[1].toLongOrNull() ?: -1, parts[2], parts[3], input, sender) else "ERR Befehl unvollständig"
            else -> "ERR Unbekannter Befehl"
        }
    }

    private fun link(c: Context, address: String, sender: String): String {
        val uri = Uri.parse(address)
        // only web addresses: nothing else may be started from the network
        if (uri.scheme?.toLowerCase() !in listOf("http", "https") || uri.host.isNullOrEmpty()) return "ERR Nur Web-Links sind erlaubt"
        val view = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val host = uri.host!!.toLowerCase()
        if (host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com")) {
            val tube = Intent(view).setPackage("org.smarttube.stable")
            if (tube.resolveActivity(c.packageManager) != null) view.setPackage("org.smarttube.stable")
        }
        toast(c, "Link von $sender")
        return try { c.startActivity(view); "DONE" } catch (e: Exception) { "ERR Keine App zum Öffnen" }
    }

    private fun file(c: Context, size: Long, mime: String, encoded: String, input: InputStream, sender: String): String {
        if (size <= 0) return "ERR Leere Datei"
        if (!mime.startsWith("image/") && !mime.startsWith("video/")) return "ERR Nur Fotos und Videos"
        val dir = folder()
        if (!dir.isDirectory && !dir.mkdirs()) return "ERR Ordner auf der Box nicht beschreibbar"
        if (dir.usableSpace < size + RESERVE) return "ERR Nicht genug Platz auf der Box"
        val raw = try { URLDecoder.decode(encoded, "UTF-8") } catch (e: Exception) { "datei" }
        // keep only a harmless file name, never a path
        val clean = raw.substringAfterLast('/').substringAfterLast('\\')
            .map { if (it.isLetterOrDigit() || it in " ._-()") it else '_' }.joinToString("").trimStart('.').takeLast(80)
            .ifEmpty { "datei" }
        var target = File(dir, clean)
        var n = 2
        while (target.exists()) target = File(dir, "${clean.substringBeforeLast('.')} ($n).${clean.substringAfterLast('.', "bin")}").also { n++ }
        val part = File(dir, target.name + ".part")
        toast(c, "Empfange ${target.name} von $sender")
        try {
            FileOutputStream(part).use { out ->
                val buffer = ByteArray(65536)
                var left = size
                while (left > 0) {
                    val got = input.read(buffer, 0, minOf(left, buffer.size.toLong()).toInt())
                    if (got < 0) throw IOException("Übertragung abgebrochen")
                    out.write(buffer, 0, got)
                    left -= got
                }
            }
            if (!part.renameTo(target)) throw IOException("Speichern fehlgeschlagen")
        } catch (e: IOException) {
            Log.w(TAG, "receive", e); part.delete()
            return "ERR ${e.message}"
        }
        MediaScannerConnection.scanFile(c.applicationContext, arrayOf(target.path), arrayOf(mime), null)
        if (mime.startsWith("image/")) {
            c.startActivity(Intent(c, PhotoActivity::class.java).putExtra("path", target.path)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
            return "DONE"
        }
        val view = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.fromFile(target), mime).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        // MX Player is on the box and avoids an "open with" question for videos
        if (mime.startsWith("video/")) {
            val mx = Intent(view).setPackage("com.mxtech.videoplayer.ad")
            if (mx.resolveActivity(c.packageManager) != null) view.setPackage("com.mxtech.videoplayer.ad")
        }
        try { c.startActivity(view) } catch (e: Exception) { toast(c, "Gespeichert in PeakTVCast, keine App zum Anzeigen") }
        return "DONE"
    }
}
