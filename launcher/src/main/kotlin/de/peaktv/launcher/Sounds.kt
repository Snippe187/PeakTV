package de.peaktv.launcher

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock

/** Quiet system click for navigation; throttled so fast scrolling doesn't stutter. */
object Sounds {
    private var last = 0L
    fun click(c: Context) {
        val now = SystemClock.uptimeMillis()
        if (now - last < 70) return
        last = now
        (c.getSystemService(Context.AUDIO_SERVICE) as AudioManager).playSoundEffect(AudioManager.FX_FOCUS_NAVIGATION_DOWN, 0.25f)
    }
}
