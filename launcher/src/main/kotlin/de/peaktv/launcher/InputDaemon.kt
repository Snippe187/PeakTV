package de.peaktv.launcher

import android.os.SystemClock
import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.MotionEvent
import java.io.File
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.Random
import java.util.UUID

/**
 * Root input daemon. Started outside the app process:
 *   CLASSPATH=<launcher.apk> app_process /system/bin de.peaktv.launcher.InputDaemon
 * Line protocol over TCP (port 5600). Not paired -> only PAIR <code> is accepted.
 *   PAIR <code>      -> OK <token>        AUTH <token> -> OK
 *   KEY <code> | TEXT <string> | MOVE dx dy | TAP | DOWN | UP | SCROLL dy | CC | INFO -> OK <mac>
 */
object InputDaemon {
    private const val PORT = 5600
    private const val DIR = "/data/peaktv" // init-domain at boot cannot write /data/local/tmp (SELinux)
    private val tokensFile = File(DIR, "peaktv_tokens")
    private val codeFile = File(DIR, "peaktv_code")
    private var code = ""
    private var px = 960f
    private var py = 540f
    private var w = 1920f
    private var h = 1080f
    private var downTime = 0L

    private val im: Any by lazy { Class.forName("android.hardware.input.InputManager").getMethod("getInstance").invoke(null)!! }
    private val injectM by lazy {
        Class.forName("android.hardware.input.InputManager").getMethod("injectInputEvent", InputEvent::class.java, Int::class.javaPrimitiveType)
    }
    private val setSource by lazy { InputEvent::class.java.getDeclaredMethod("setSource", Int::class.javaPrimitiveType) }

    @JvmStatic
    fun main(args: Array<String>) {
        if (args.isNotEmpty() && args[0] == "os") { Class.forName("libcore.io.Os").methods.map { it.name }.filter { it.startsWith("set") || it.contains("gid") || it.contains("uid") }.sorted().forEach { println(it) }; return }
        if (args.size >= 2) { w = args[0].toFloat(); h = args[1].toFloat(); px = w / 2; py = h / 2 }
        // Started from init at boot: no inet group -> socket() is denied. Root may switch egid to AID_INET (3003).
        try { val os = Class.forName("libcore.io.Libcore").getField("os").get(null); Class.forName("libcore.io.Os").getMethod("setgid", Int::class.javaPrimitiveType).invoke(os, 3003); dbg("setgid ok egid=" + Class.forName("libcore.io.Os").getMethod("getegid").invoke(os)) } catch (e: Throwable) { dbg("setgid failed: " + e + " cause=" + e.cause) }
        File(DIR).mkdirs(); File(DIR).setReadable(true, false); File(DIR).setExecutable(true, false)
        newCode()
        KeyboardWatcher.start({ c -> try { key(c) } catch (e: Throwable) { dbg("volume key failed: " + e) } },
            { try { exec("CC", "") } catch (e: Throwable) { dbg("control center failed: " + e) } },
            { try { Runtime.getRuntime().exec(arrayOf("am", "startservice", "-n", "de.peaktv.launcher/.DockService", "-e", "cmd", "toggle")) } catch (e: Throwable) { dbg("dock failed: " + e) } },
            { dbg(it) })
        val ss = try { ServerSocket(PORT) } catch (e: Throwable) { dbg("ServerSocket failed: " + e); throw e }
        println("PeakTV InputDaemon on port $PORT, pairing code $code")
        while (true) {
            val s = ss.accept()
            Thread { try { handle(s) } catch (e: Exception) {} finally { try { s.close() } catch (e: Exception) {} } }.start()
        }
    }

    private fun dbg(m: String) { try { File("/data/peaktv/boot.log").appendText(m + "\n") } catch (e: Exception) {} }

    private fun newCode() {
        code = String.format("%06d", Random().nextInt(1_000_000))
        codeFile.writeText(code); codeFile.setReadable(true, false)
    }

    private fun tokens(): Set<String> = if (tokensFile.exists()) tokensFile.readLines().toSet() else emptySet()

    private fun handle(s: Socket) {
        val r = s.getInputStream().bufferedReader(); val o = s.getOutputStream()
        fun say(t: String) { o.write((t + "\n").toByteArray()); o.flush() }
        var authed = false
        while (true) {
            val line = r.readLine() ?: return
            val cmd = line.substringBefore(' '); val arg = line.substringAfter(' ', "")
            if (!authed) {
                when (cmd) {
                    "CODE" -> say(if (s.inetAddress.isLoopbackAddress) code else "ERR") // on-box Settings screen only
                    "AUTH" -> if (arg in tokens()) { authed = true; say("OK " + mac()) } else say("ERR")
                    "PAIR" -> if (arg == code) {
                        val t = UUID.randomUUID().toString(); tokensFile.appendText(t + "\n"); newCode()
                        authed = true; say("OK $t ${mac()}")
                    } else say("ERR")
                    else -> say("ERR")
                }
                continue
            }
            try { exec(cmd, arg) } catch (e: Exception) { say("ERR " + e.javaClass.simpleName); continue }
            if (cmd == "INFO") say("OK " + mac())
        }
    }

    private fun exec(cmd: String, arg: String) {
        when (cmd) {
            "KEY" -> key(arg.trim().toInt())
            "TEXT" -> KeyCharacterMap.load(-1).getEvents(arg.toCharArray())?.forEach { inject(it) }
            "MOVE" -> { val p = arg.split(' '); px = (px + p[0].toFloat()).coerceIn(0f, w - 1); py = (py + p[1].toFloat()).coerceIn(0f, h - 1)
                if (downTime != 0L) touch(MotionEvent.ACTION_MOVE) }
            "TAP" -> { down(); touch(MotionEvent.ACTION_UP); downTime = 0 }
            "DOWN" -> down()
            "UP" -> if (downTime != 0L) { touch(MotionEvent.ACTION_UP); downTime = 0 }
            "SCROLL" -> { val dy = arg.trim().toFloat(); val sy = py; down(); py = (py + dy).coerceIn(0f, h - 1)
                touch(MotionEvent.ACTION_MOVE); touch(MotionEvent.ACTION_UP); downTime = 0; py = sy }
            "CC" -> Runtime.getRuntime().exec(arrayOf("am", "start", "-a", "de.peaktv.CONTROL_CENTER"))
        }
    }

    private fun key(code: Int) {
        val t = SystemClock.uptimeMillis()
        inject(KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0, 0, -1, 0, 0, InputDevice.SOURCE_KEYBOARD))
        inject(KeyEvent(t, t, KeyEvent.ACTION_UP, code, 0, 0, -1, 0, 0, InputDevice.SOURCE_KEYBOARD))
    }

    private fun down() { downTime = SystemClock.uptimeMillis(); touch(MotionEvent.ACTION_DOWN) }

    private fun touch(action: Int) {
        val e = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, px, py, 0)
        setSource.invoke(e, InputDevice.SOURCE_TOUCHSCREEN)
        inject(e); e.recycle()
    }

    private fun inject(e: InputEvent) { injectM.invoke(im, e, 0) }

    private fun mac(): String = try {
        NetworkInterface.getByName("eth0")?.hardwareAddress?.joinToString(":") { String.format("%02x", it) } ?: "-"
    } catch (e: Exception) { "-" }
}
