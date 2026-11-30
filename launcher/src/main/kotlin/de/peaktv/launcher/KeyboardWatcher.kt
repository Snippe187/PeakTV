package de.peaktv.launcher

import java.io.DataInputStream
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Collections

/**
 * Part of the root daemon: reads real keyboards (device name contains "Keyboard") so that
 * F7 / F8 / F9 (mute, quieter, louder, as printed on the HP SK-2064) F10 (PeakTV bar) and the Windows key (control center) work over every app.
 * Reads /dev/input directly (struct input_event, 32 bit: 8 byte time, u16 type, u16 code, s32 value).
 */
object KeyboardWatcher {
    private const val EV_KEY = 1
    private const val F7 = 65
    private const val F8 = 66
    private const val F9 = 67
    private const val F10 = 68
    private const val META_LEFT = 125
    private const val META_RIGHT = 126
    private val open = Collections.synchronizedSet(HashSet<String>())

    /** Keyboards can be plugged in later, so rescan every few seconds. */
    fun start(volumeKey: (Int) -> Unit, controlCenter: () -> Unit, dock: () -> Unit, log: (String) -> Unit) {
        Thread {
            while (true) {
                try { scan(volumeKey, controlCenter, dock, log) } catch (e: Throwable) { log("scan failed: $e") }
                Thread.sleep(5000)
            }
        }.start()
    }

    private fun scan(volumeKey: (Int) -> Unit, controlCenter: () -> Unit, dock: () -> Unit, log: (String) -> Unit) {
        File("/sys/class/input").listFiles()?.filter { it.name.startsWith("event") }?.forEach { sys ->
            val name = try { File(sys, "device/name").readText() } catch (e: Exception) { "" }
            if (!name.contains("Keyboard", true) || !open.add(sys.name)) return@forEach
            Thread {
                try { read("/dev/input/${sys.name}", volumeKey, controlCenter, dock) }
                catch (e: Throwable) { log("${sys.name} closed: $e") }
                finally { Thread.sleep(3000); open.remove(sys.name) }
            }.start()
        }
    }

    private fun read(path: String, volumeKey: (Int) -> Unit, controlCenter: () -> Unit, dock: () -> Unit) {
        DataInputStream(FileInputStream(path)).use { input ->
            val raw = ByteArray(16)
            var metaAlone = false
            while (true) {
                input.readFully(raw)
                val b = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
                if (b.getShort(8).toInt() != EV_KEY) continue
                val code = b.getShort(10).toInt()
                val value = b.getInt(12) // 0 up, 1 down, 2 repeat
                if (code == META_LEFT || code == META_RIGHT) {
                    if (value == 1) metaAlone = true
                    else if (value == 0 && metaAlone) { metaAlone = false; controlCenter() }
                    continue
                }
                if (value == 0) continue
                metaAlone = false // Windows key used in a combination
                when (code) {
                    F7 -> if (value == 1) volumeKey(164) // KEYCODE_VOLUME_MUTE
                    F8 -> volumeKey(25)
                    F9 -> volumeKey(24)
                    F10 -> if (value == 1) dock()
                }
            }
        }
    }
}
