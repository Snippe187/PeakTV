package de.peaktv.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.Shader
import android.os.SystemClock
import android.view.View

/**
 * Dark gradient + three translucent waves. Waves are pre-rendered once into small tileable
 * bitmaps and only scrolled horizontally, so each frame costs a few bitmap blits, not path fills.
 */
class BackgroundView(c: Context) : View(c) {
    var accent = 0xFF4F8CFF.toInt()
        set(v) { if (field != v) { field = v; rebuild() } }
    /** Evening colours of the retro look instead of the profile colour. */
    var retro = false
    private val base = Paint()
    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private var waves: Array<Bitmap>? = null
    private var yTop = FloatArray(3)
    private val src = Rect(); private val dst = Rect()
    private var running = false
    private val tick = object : Runnable {
        override fun run() { if (running) { invalidate(); postDelayed(this, 66) } }
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        base.shader = if (retro) LinearGradient(0f, 0f, 0f, h.toFloat(), 0xFF000000.toInt(), 0xFF0E0A16.toInt(), Shader.TileMode.CLAMP)
            else LinearGradient(0f, 0f, 0f, h.toFloat(), 0xFF0E1220.toInt(), 0xFF06070C.toInt(), Shader.TileMode.CLAMP)
        rebuild()
    }

    private fun rebuild() {
        val w = width; val h = height
        if (w == 0 || h == 0) return
        waves?.forEach { it.recycle() }
        val bw = w / SCALE; val bh = (h * 0.5f).toInt() / SCALE
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        waves = Array(3) { i ->
            val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            val cv = Canvas(bmp)
            p.color = if (retro) RETRO_WAVES[i] else (accent and 0xFFFFFF) or (ALPHAS[i] shl 24)
            val amp = bh * (0.12f + 0.04f * i)
            val n = i + 1 // integer cycles per tile -> seamless wrap
            val k = 2f * Math.PI.toFloat() * n / bw
            val path = Path()
            path.moveTo(0f, bh.toFloat())
            for (x in 0..bw step 4) path.lineTo(x.toFloat(), bh * 0.5f + amp * Math.sin((x * k).toDouble()).toFloat())
            path.lineTo(bw.toFloat(), bh.toFloat()); path.close()
            cv.drawPath(path, p)
            yTop[i] = h * (0.55f + 0.1f * i)
            bmp
        }
    }

    override fun onDraw(canvas: Canvas) {
        val w = width; val h = height
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), base)
        val ws = waves ?: return
        val t = SystemClock.uptimeMillis() / 1000f
        for (i in 0..2) {
            val bmp = ws[i]
            val off = (((t * SPEED[i]) % 1f + 1f) % 1f) * w // 0..w, direction via sign of SPEED
            val top = yTop[i].toInt()
            val bottom = minOf(h, top + bmp.height * SCALE)
            val sh = (bottom - top) / SCALE
            src.set(0, 0, bmp.width, sh)
            // draw twice for seamless wrap
            dst.set(off.toInt() - w, top, off.toInt(), bottom); canvas.drawBitmap(bmp, src, dst, bmpPaint)
            dst.set(off.toInt(), top, off.toInt() + w, bottom); canvas.drawBitmap(bmp, src, dst, bmpPaint)
        }
    }

    override fun onVisibilityChanged(changed: View, vis: Int) { super.onVisibilityChanged(changed, vis); update() }
    override fun onWindowVisibilityChanged(vis: Int) { super.onWindowVisibilityChanged(vis); update() }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); update() }
    override fun onDetachedFromWindow() { super.onDetachedFromWindow(); running = false }

    private fun update() {
        val should = isShown && windowVisibility == VISIBLE
        if (should && !running) { running = true; post(tick) } else if (!should) running = false
    }

    companion object {
        private const val SCALE = 4
        private val RETRO_WAVES = intArrayOf(0x16FF8A5C, 0x1CFF5E62, 0x379A3F6E)
        private val ALPHAS = intArrayOf(0x22, 0x1A, 0x12)
        private val SPEED = floatArrayOf(0.012f, -0.008f, 0.016f)
    }
}
