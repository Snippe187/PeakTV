package de.peaktv.launcher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.media.AudioManager
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View

/** Drawing of the pull-down control center, in the units of design/kontrollzentrum.ps1 (1920 x 1080). */
object QuickViews {
    private const val INK = 0xFF121829.toInt()
    private const val DARK = 0xFF1D2335.toInt()
    private const val LIGHT = 0xFFD5DAEA.toInt()

    private fun across(x1: Float, x2: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(x1, 0f, x2, 0f, Retro.YELLOW, Retro.RED, Shader.TileMode.CLAMP)
    }

    /** Symbols on a field from -30 to 30. */
    private fun icon(c: Canvas, name: String, color: Int) {
        val p = Retro.stroke(Retro.fill(color), 5f)
        val f = Retro.fill(color)
        fun line(vararg v: Float) {
            val path = Path(); path.moveTo(v[0], v[1])
            var i = 2
            while (i < v.size) { path.lineTo(v[i], v[i + 1]); i += 2 }
            c.drawPath(path, p)
        }
        fun speaker() = c.drawPath(Path().apply {
            moveTo(-22f, -8f); lineTo(-10f, -8f); lineTo(2f, -20f); lineTo(2f, 20f); lineTo(-10f, 8f); lineTo(-22f, 8f); close()
        }, f)
        when (name) {
            "sound" -> { speaker(); c.drawArc(RectF(-4f, -12f, 18f, 12f), -55f, 110f, false, p); c.drawArc(RectF(-6f, -22f, 30f, 22f), -55f, 110f, false, p) }
            "mute" -> { speaker(); line(9f, -10f, 27f, 10f); line(27f, -10f, 9f, 10f) }
            "lan" -> {
                c.drawRect(-9f, -22f, 9f, -9f, p); c.drawRect(-24f, 9f, -8f, 21f, p); c.drawRect(8f, 9f, 24f, 21f, p)
                line(-16f, 9f, -16f, 0f, 16f, 0f, 16f, 9f); line(0f, -9f, 0f, 0f)
            }
            "bt" -> line(-13f, -12f, 13f, 12f, 0f, 24f, 0f, -24f, 13f, -12f, -13f, 12f)
            "cast" -> {
                line(-22f, -6f, -22f, -18f, 22f, -18f, 22f, 18f, 6f, 18f)
                for (r in listOf(11f, 21f)) c.drawArc(RectF(-22f - r, 18f - r, -22f + r, 18f + r), 270f, 90f, false, p)
                c.drawCircle(-21.5f, 18.5f, 3.5f, f)
            }
            "perf" -> line(-24f, 6f, -12f, 6f, -5f, -16f, 5f, 18f, 12f, 0f, 24f, 0f)
            "profile" -> { c.drawCircle(0f, -12f, 10f, p); c.drawArc(RectF(-22f, 4f, 22f, 40f), 180f, 180f, false, p) }
            "settings" -> {
                for (y in listOf(-14f, 0f, 14f)) line(-22f, y, 22f, y)
                c.drawCircle(10f, -14f, 6f, f); c.drawCircle(-10f, 0f, 6f, f); c.drawCircle(6f, 14f, 6f, f)
            }
            "standby" -> { c.drawArc(RectF(-21f, -18f, 21f, 24f), -60f, 300f, false, p); line(0f, -24f, 0f, -2f) }
        }
    }

    /** The sheet itself: clock, date, weather, profile and the handle. Dragging it upwards closes it. */
    class Sheet(c: Context, private val time: String, private val date: String, private val right: String,
                private val name: String, private val close: () -> Unit) : View(c) {
        private var downY = 0f

        override fun onDraw(canvas: Canvas) {
            canvas.save(); canvas.scale(width / 1400f, height / 730f)
            val box = RectF(1f, -60f, 1399f, 729f)
            canvas.drawRoundRect(box, 56f, 56f, Retro.fill(0xF80F1320.toInt()))
            canvas.drawRoundRect(box, 56f, 56f, Retro.stroke(Retro.fill(0x6EFF8A5C), 2f))
            fun write(t: String, x: Float, y: Float, size: Float, color: Int, align: Paint.Align, bold: Boolean = false) =
                canvas.drawText(t, x, y, Retro.text(size, color, bold).apply { textAlign = align })
            write(time, 58f, 112f, 76f, Color.WHITE, Paint.Align.LEFT, true)
            write(date, 62f, 158f, 30f, Retro.SAND, Paint.Align.LEFT)
            write(right, 1340f, 98f, 40f, Retro.SAND, Paint.Align.RIGHT)
            write(name, 1340f, 148f, 30f, 0xFFC7CEDF.toInt(), Paint.Align.RIGHT)
            canvas.drawRoundRect(RectF(630f, 692f, 770f, 702f), 5f, 5f, Retro.fill(0xAAFF8A5C.toInt()))
            canvas.restore()
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            if (e.action == MotionEvent.ACTION_DOWN) downY = e.rawY
            else if (e.action == MotionEvent.ACTION_UP && downY - e.rawY > height * 0.08f) close()
            return true // clicks on the sheet must not reach the dimmed area behind it
        }
    }

    /** Round quick button (300 x 170 units). Lit when [on] says so; white ring when selected. */
    class Toggle(c: Context, private val symbol: () -> String, private val label: () -> String,
                 private val on: () -> Boolean) : View(c) {
        init {
            isFocusable = true; isClickable = true
            // the mouse pointer shows the same white ring as the keyboard selection
            setOnHoverListener { v, _ -> v.invalidate(); false }
        }

        override fun onFocusChanged(gain: Boolean, direction: Int, previous: Rect?) {
            super.onFocusChanged(gain, direction, previous)
            if (gain) Sounds.click(context)
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            canvas.save(); canvas.scale(width / 300f, height / 170f)
            val lit = on()
            canvas.drawCircle(150f, 70f, 58f, if (lit) across(92f, 208f) else Retro.fill(DARK))
            if (isFocused || isHovered) canvas.drawCircle(150f, 70f, 66f, Retro.stroke(Retro.fill(Color.WHITE), 5f))
            canvas.save(); canvas.translate(150f, 70f); icon(canvas, symbol(), if (lit) INK else LIGHT); canvas.restore()
            canvas.drawText(label(), 150f, 164f, Retro.text(26f, 0xFFE8EBF5.toInt(), isFocused))
            canvas.restore()
        }
    }

    /** Wide volume slider (1264 x 100 units): click or drag with the mouse, left and right with the keyboard. */
    class Volume(c: Context, private val audio: AudioManager, private val changed: () -> Unit) : View(c) {
        private val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        private val level get() = audio.getStreamVolume(AudioManager.STREAM_MUSIC)

        init { isFocusable = true }

        private fun set(value: Int) {
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, value.coerceIn(0, max), 0)
            invalidate(); changed()
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            val x = e.x * 1264f / width - 12f
            set(Math.round((x - 76f) / (1240f - 76f) * max))
            return true
        }

        override fun onKeyDown(code: Int, e: KeyEvent): Boolean = when (code) {
            KeyEvent.KEYCODE_DPAD_LEFT -> { set(level - 1); true }
            KeyEvent.KEYCODE_DPAD_RIGHT -> { set(level + 1); true }
            else -> super.onKeyDown(code, e)
        }

        override fun onFocusChanged(gain: Boolean, direction: Int, previous: Rect?) {
            super.onFocusChanged(gain, direction, previous)
            if (gain) Sounds.click(context)
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            canvas.save(); canvas.scale(width / 1264f, height / 100f); canvas.translate(12f, 12f)
            val knob = 38f + (1240f - 76f) * level / max + 14f
            canvas.drawRoundRect(RectF(0f, 0f, 1240f, 76f), 38f, 38f, Retro.fill(DARK))
            canvas.drawRoundRect(RectF(0f, 0f, knob + 24f, 76f), 38f, 38f, across(0f, maxOf(300f, knob)))
            canvas.save(); canvas.translate(52f, 38f); icon(canvas, if (level == 0) "mute" else "sound", INK); canvas.restore()
            canvas.drawCircle(maxOf(104f, knob), 38f, 26f, Retro.fill(Color.WHITE))
            canvas.drawText("$level / $max", 1208f, 49f, Retro.text(30f, Color.WHITE).apply { textAlign = Paint.Align.RIGHT })
            if (isFocused) canvas.drawRoundRect(RectF(-6f, -6f, 1246f, 82f), 44f, 44f, Retro.stroke(Retro.fill(Color.WHITE), 5f))
            canvas.restore()
        }
    }
}
