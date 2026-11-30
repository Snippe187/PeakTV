package de.peaktv.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Region
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.view.View

/** "Retro sun" look of logo 8.2. All sizes are design units of a 1920 x 1080 screen (design/login-retro.ps1). */
object Retro {
    const val YELLOW = 0xFFFFD35C.toInt()
    const val RED = 0xFFFF5E62.toInt()
    const val ORANGE = 0xFFFF8A5C.toInt()
    const val SAND = 0xFFFFC38A.toInt()
    private const val BLACK = 0xFF000000.toInt()

    fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    fun fade(y1: Float, y2: Float, a: Int = YELLOW, b: Int = RED) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, y1, 0f, y2, a, b, Shader.TileMode.CLAMP) }
    fun stroke(p: Paint, width: Float) = p.apply {
        style = Paint.Style.STROKE; strokeWidth = width; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    fun text(size: Float, color: Int, bold: Boolean = true) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size; this.color = color; textAlign = Paint.Align.CENTER
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    private fun path(vararg v: Float) = Path().apply {
        moveTo(v[0], v[1])
        var i = 2
        while (i < v.size) { lineTo(v[i], v[i + 1]); i += 2 }
    }

    /** Logo at the top, heading and horizon at the bottom. */
    private fun scene(c: Canvas, title: String) {
        c.save(); c.translate(960f, 40f); c.scale(1.9f, 1.9f)
        c.save(); c.clipRect(-200f, -60f, 200f, 104f)
        for (k in 3 downTo 1) c.drawCircle(0f, 105f, 85f + k * 10, fill(0x0AFF8A5C))
        c.restore()
        c.save()
        c.clipPath(Path().apply { addCircle(0f, 105f, 86f, Path.Direction.CW) })
        c.clipRect(-200f, -60f, 200f, 105f, Region.Op.INTERSECT)
        c.drawCircle(0f, 105f, 85f, fade(0f, 120f))
        val gap = fill(BLACK)
        for ((y, h) in listOf(58f to 3f, 72f to 5f, 87f to 7f, 100f to 6f)) c.drawRect(-120f, y, 120f, y + h, gap)
        c.restore()
        c.drawPath(path(-112f, 112.5f, -40f, 56f, -8f, 88f, 28f, 62f, 112f, 112.5f), gap)
        c.drawPath(path(-140f, 112f, -112f, 112f, -40f, 56f, -8f, 88f, 28f, 62f, 112f, 112f, 140f, 112f), stroke(fade(40f, 130f), 6f))
        c.drawLine(-100f, 128f, 100f, 128f, stroke(fill(RED), 5f))
        c.drawLine(-60f, 142f, 60f, 142f, stroke(fill(0x82FF5E62.toInt()), 4f))
        c.restore()

        c.drawText(title, 960f, 434f, text(58f, SAND))

        c.drawPath(path(-10f, 1000f, 250f, 1000f, 470f, 900f, 580f, 955f, 700f, 915f, 880f, 1000f, 1040f, 1000f,
            1220f, 915f, 1350f, 975f, 1480f, 885f, 1720f, 1000f, 1930f, 1000f), stroke(fade(880f, 1000f, ORANGE, RED), 4f))
        c.drawLine(360f, 1030f, 1560f, 1030f, stroke(fill(0x96FF5E62.toInt()), 3f))
        c.drawLine(660f, 1056f, 1260f, 1056f, stroke(fill(0x50FF5E62), 3f))
    }

    /** Pixels per design unit, so the whole 1920 x 1080 picture fits into the visible area. */
    fun scaleFor(width: Int, height: Int) = minOf(width / 1920f, height / 1080f)

    /** Static background, rendered once into a bitmap: nothing to redraw while navigating. */
    class Scene(c: Context, private val title: String) : View(c) {
        private var bitmap: Bitmap? = null

        override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
            if (w == 0 || h == 0) return
            bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
                val canvas = Canvas(it)
                canvas.drawColor(BLACK)
                val s = scaleFor(w, h)
                canvas.translate((w - 1920 * s) / 2, 0f); canvas.scale(s, s)
                scene(canvas, title)
            }
        }

        override fun onDraw(canvas: Canvas) { bitmap?.let { canvas.drawBitmap(it, 0f, 0f, null) } }
    }

    /** One profile (or "Neu" when letter is null). Drawn on a 340 x 340 field including the glow. */
    class Card(c: Context, private val name: String, private val letter: String?) : View(c) {
        override fun onFocusChanged(gain: Boolean, direction: Int, previous: android.graphics.Rect?) {
            super.onFocusChanged(gain, direction, previous)
            if (gain) Sounds.click(context)
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            canvas.save(); canvas.scale(width / 340f, height / 340f)
            val on = isFocused
            val box = if (on) RectF(12f, 12f, 328f, 328f) else RectF(22f, 22f, 318f, 318f)
            if (on) for (k in 4 downTo 1)
                canvas.drawRoundRect(box, 48f, 48f, stroke(fill(((46 - k * 9) shl 24) or 0xFF8A5C), k * 5.5f))
            canvas.drawRoundRect(box, 46f, 46f, fill(if (on) 0xFF121829.toInt() else 0xFF0C101C.toInt()))
            canvas.drawRoundRect(box, 46f, 46f,
                if (on) stroke(fade(12f, 328f), 8f) else stroke(fill(0x64FF8A5C), 3f))
            if (letter != null) {
                canvas.drawCircle(170f, 140f, 80f, fade(60f, 220f))
                canvas.drawText(letter, 170f, 169f, text(80f, 0xFF121829.toInt()))
            } else {
                val plus = stroke(fill(ORANGE), 10f)
                canvas.drawLine(130f, 140f, 210f, 140f, plus); canvas.drawLine(170f, 100f, 170f, 180f, plus)
            }
            val label = text(if (on) 46f else 40f, if (on) 0xFFFFFFFF.toInt() else 0xFFC7CEDF.toInt(), on)
            canvas.drawText(TextUtils.ellipsize(name, label, 270f, TextUtils.TruncateAt.END).toString(), 170f, 282f, label)
            canvas.restore()
        }
    }
}
