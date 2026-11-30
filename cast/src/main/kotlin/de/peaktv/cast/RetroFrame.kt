package de.peaktv.cast

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable

/** Background of tiles and buttons: dark with a fine orange edge; focused with a yellow-to-red glowing edge. */
/** [bare]: nothing at all is drawn until focused (app tiles on the home screen). */
class RetroFrame(private val radius: Float, private val density: Float, private val bare: Boolean = false) : Drawable() {
    var focused = false
        set(v) { if (field != v) { field = v; invalidateSelf() } }
    private val box = RectF()
    private val fill = Retro.fill(0)
    private val thin = Retro.stroke(Retro.fill(0x50FF8A5C), 1.5f * density)
    private val edge = Retro.stroke(Retro.fill(Retro.YELLOW), 3.5f * density)
    private val glow = Retro.stroke(Retro.fill(0), density)

    override fun onBoundsChange(b: Rect) {
        edge.shader = LinearGradient(0f, b.top.toFloat(), 0f, b.bottom.toFloat(), Retro.YELLOW, Retro.RED, Shader.TileMode.CLAMP)
    }

    override fun draw(canvas: Canvas) {
        if (bare && !focused) return
        val inset = (if (focused) 2f else 1f) * density
        box.set(bounds); box.inset(inset, inset)
        if (focused) for (k in 3 downTo 1) {
            glow.color = ((60 - k * 15) shl 24) or 0xFF8A5C
            glow.strokeWidth = k * 4f * density
            canvas.drawRoundRect(box, radius, radius, glow)
        }
        fill.color = if (focused) 0xFF121829.toInt() else 0xD9121829.toInt()
        canvas.drawRoundRect(box, radius, radius, fill)
        canvas.drawRoundRect(box, radius, radius, if (focused) edge else thin)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(cf: ColorFilter?) {}
    override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** The few colours and paints PeakTV Cast needs from the retro look. */
object Retro {
    const val YELLOW = 0xFFFFD35C.toInt()
    const val RED = 0xFFFF5E62.toInt()
    const val SAND = 0xFFFFC38A.toInt()
    const val ORANGE = 0xFFFF8A5C.toInt()

    fun fill(color: Int) = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    fun stroke(p: android.graphics.Paint, width: Float) = p.apply { style = android.graphics.Paint.Style.STROKE; strokeWidth = width }
}
