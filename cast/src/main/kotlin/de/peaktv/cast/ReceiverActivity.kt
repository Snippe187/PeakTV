package de.peaktv.cast

import android.app.Activity
import android.view.View
import android.content.Intent
import android.media.MediaCodec
import android.media.MediaFormat
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import android.widget.FrameLayout
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.InputStream
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/** Overview while idle, full screen video while a sender is connected. */
class ReceiverActivity : Activity(), SurfaceHolder.Callback {
    private lateinit var overview: Overview
    private lateinit var video: SurfaceView
    @Volatile private var running = false
    private var worker: Thread? = null
    private var openedForStream = false
    private var visible = false

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        openedForStream = intent.getBooleanExtra("incoming", false)
        startService(Intent(this, CastService::class.java))
        val root = FrameLayout(this)
        video = SurfaceView(this)
        video.holder.addCallback(this)
        overview = Overview(this)
        root.addView(video, FrameLayout.LayoutParams(-1, -1))
        root.addView(overview.view, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
    }

    override fun onNewIntent(i: Intent) {
        super.onNewIntent(i)
        // singleTask: an old, invisible instance is reused for an incoming stream and must close again afterwards.
        if (!i.getBooleanExtra("incoming", false)) openedForStream = false else if (!visible) openedForStream = true
    }

    override fun onStart() { super.onStart(); visible = true }
    override fun onStop() { visible = false; super.onStop() }
    override fun onResume() { super.onResume(); overview.start() }
    override fun onPause() { overview.stop(); super.onPause() }

    override fun surfaceCreated(h: SurfaceHolder) {
        running = true
        worker = Thread { serve(h.surface) }.apply { start() }
    }

    override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, ht: Int) {}

    override fun surfaceDestroyed(h: SurfaceHolder) {
        running = false
        try { Session.active?.close() } catch (e: Exception) {}
        try { worker?.join(1000) } catch (e: Exception) {}
    }

    private fun show(t: String) { Log.i(TAG, t) }

    private fun serve(surface: Surface) {
        while (running) {
            val c = Session.pending
            if (c == null) { SystemClock.sleep(50); continue }
            Session.active = c
            Session.pending = null
            runOnUiThread { overview.view.visibility = View.GONE }
            try { decode(c.getInputStream(), surface) } catch (e: Exception) { if (running) Log.w(TAG, "stream", e) }
            finally { try { c.close() } catch (e: Exception) {}; Session.active = null }
            if (!running) break
            runOnUiThread {
                // Opened by an incoming connection: go back to whatever was on screen before.
                if (openedForStream && Session.pending == null) finish()
                else overview.view.visibility = View.VISIBLE
            }
        }
    }

    /** Reads an FLV stream: every video tag is exactly one frame, so it can be decoded at once. */
    private fun decode(raw: InputStream, surface: Surface) {
        val input = DataInputStream(BufferedInputStream(raw, 65536))
        // Software decoder by default: measured a few ms, the Amlogic hardware decoder holds ~100 ms. --ez sw false switches back.
        val codec = if (intent.getBooleanExtra("sw", true)) MediaCodec.createByCodecName("OMX.google.h264.decoder") else MediaCodec.createDecoderByType("video/avc")
        val open = AtomicBoolean(true)
        var output: Thread? = null
        val audio = AudioOut()
        val frames = AtomicInteger()
        val delaySum = AtomicLong()
        try {
            val format = MediaFormat.createVideoFormat("video/avc", 1920, 1080)
            format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, MAX_FRAME)
            codec.configure(format, surface, null, 0)
            codec.start()
            val inputs = codec.inputBuffers
            // Own thread: a finished picture must not wait until the next one arrives from the network.
            output = Thread {
                val out = MediaCodec.BufferInfo()
                try {
                    while (open.get()) {
                        val i = codec.dequeueOutputBuffer(out, 5000)
                        if (i >= 0) {
                            delaySum.addAndGet(System.nanoTime() / 1000 - out.presentationTimeUs)
                            codec.releaseOutputBuffer(i, true)
                            frames.incrementAndGet()
                        }
                    }
                } catch (e: Exception) { if (open.get()) Log.w(TAG, "output", e) }
            }.apply { start() }

            fun feed(data: ByteArray, len: Int, flags: Int) {
                var i = -1
                while (running && i < 0) i = codec.dequeueInputBuffer(5000)
                if (i < 0) return
                inputs[i].clear(); inputs[i].put(data, 0, len)
                codec.queueInputBuffer(i, 0, len, System.nanoTime() / 1000, flags)
            }

            val head = ByteArray(11)
            val tag = ByteArray(MAX_FRAME)
            var bytes = 0L
            var since = SystemClock.elapsedRealtime()
            input.readFully(tag, 0, 13) // file header + first "previous tag size"
            if (tag[0] != 'F'.code.toByte() || tag[1] != 'L'.code.toByte() || tag[2] != 'V'.code.toByte()) return
            while (running) {
                input.readFully(head)
                val size = (head[1].toInt() and 255 shl 16) or (head[2].toInt() and 255 shl 8) or (head[3].toInt() and 255)
                if (size > tag.size) break
                input.readFully(tag, 0, size)
                input.readInt() // "previous tag size"
                bytes += size
                // FLV audio tag: 0x3F = PCM 16 bit little endian, 44.1 kHz, stereo.
                if (head[0].toInt() == 8 && size > 1 && tag[0].toInt() == 0x3F) audio.play(tag.copyOfRange(1, size))
                if (head[0].toInt() == 9 && size > 5) {
                    if (tag[1].toInt() == 0) {
                        val config = parameterSets(tag, size)
                        feed(config, config.size, MediaCodec.BUFFER_FLAG_CODEC_CONFIG)
                    } else if (tag[1].toInt() == 1) {
                        // Replace every 4 byte NAL length with a start code, in place.
                        var p = 5
                        while (p + 4 <= size) {
                            val n = (tag[p].toInt() and 255 shl 24) or (tag[p + 1].toInt() and 255 shl 16) or (tag[p + 2].toInt() and 255 shl 8) or (tag[p + 3].toInt() and 255)
                            if (n < 0 || n > size - p - 4) break
                            tag[p] = 0; tag[p + 1] = 0; tag[p + 2] = 0; tag[p + 3] = 1
                            p += 4 + n
                        }
                        val frame = tag.copyOfRange(5, size)
                        feed(frame, frame.size, 0)
                    }
                }
                val now = SystemClock.elapsedRealtime()
                if (now - since >= 2000) {
                    val f = frames.getAndSet(0)
                    val d = delaySum.getAndSet(0)
                    show("%.1f Bilder/s  %.1f Mbit/s  Decoder %d ms  Ton %d kB".format(f * 1000.0 / (now - since), bytes * 8.0 / 1000 / (now - since), if (f > 0) d / f / 1000 else 0, audio.received / 1024))
                    bytes = 0; since = now
                }
            }
        } finally {
            open.set(false)
            audio.close()
            try { output?.join(500) } catch (e: Exception) {}
            try { codec.stop() } catch (e: Exception) {}
            codec.release()
        }
    }

    /** AVCDecoderConfigurationRecord (starts at byte 5 of the tag) -> SPS and PPS with start codes. */
    private fun parameterSets(tag: ByteArray, size: Int): ByteArray {
        val result = ByteArrayOutputStream()
        var p = 10
        for (group in 0..1) {
            val count = tag[p++].toInt() and (if (group == 0) 31 else 255)
            repeat(count) {
                val n = (tag[p].toInt() and 255 shl 8) or (tag[p + 1].toInt() and 255)
                p += 2
                if (p + n <= size) { result.write(byteArrayOf(0, 0, 0, 1)); result.write(tag, p, n) }
                p += n
            }
        }
        return result.toByteArray()
    }

    companion object {
        private const val TAG = "PeakTVCast"
        private const val MAX_FRAME = 2 * 1024 * 1024
    }
}
