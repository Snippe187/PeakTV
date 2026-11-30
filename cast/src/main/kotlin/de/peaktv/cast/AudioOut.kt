package de.peaktv.cast

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit

/** Plays 44.1 kHz 16 bit stereo PCM on its own thread. If it falls behind, the oldest sound is dropped. */
class AudioOut {
    private val queue = ArrayBlockingQueue<ByteArray>(8)
    @Volatile private var open = true
    @Volatile var received = 0L
        private set
    private var thread: Thread? = null

    fun play(data: ByteArray) {
        received += data.size
        if (thread == null) thread = Thread { run() }.apply { start() }
        while (!queue.offer(data)) queue.poll()
    }

    private fun run() {
        val min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
        val track = AudioTrack(AudioManager.STREAM_MUSIC, RATE, AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT, maxOf(min, RATE * 4 / 10), AudioTrack.MODE_STREAM)
        try {
            track.play()
            while (open) {
                val chunk = queue.poll(100, TimeUnit.MILLISECONDS) ?: continue
                track.write(chunk, 0, chunk.size)
            }
        } finally { track.release() }
    }

    fun close() {
        open = false
        try { thread?.join(500) } catch (e: Exception) {}
    }

    companion object { private const val RATE = 44100 }
}
