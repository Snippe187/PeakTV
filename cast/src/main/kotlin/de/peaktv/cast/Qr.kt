package de.peaktv.cast

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.net.Socket

object Qr {
    /** Black on white with a quiet zone, so phone cameras read it from the sofa. */
    fun bitmap(text: String, size: Int): Bitmap {
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, mapOf(EncodeHintType.MARGIN to 2))
        val pixels = IntArray(size * size) { if (matrix.get(it % size, it / size)) Color.BLACK else Color.WHITE }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.RGB_565)
    }

    /** The pairing code of the remote-control daemon on this box (it hands it out only locally). Blocking. */
    fun remoteCode(): String = try {
        Socket("127.0.0.1", 5600).use { s ->
            s.soTimeout = 1500
            s.getOutputStream().write("CODE\n".toByteArray())
            val answer = s.getInputStream().bufferedReader().readLine() ?: ""
            if (answer.length == 6 && answer.all { it.isDigit() }) answer else ""
        }
    } catch (e: Exception) { "" }
}
