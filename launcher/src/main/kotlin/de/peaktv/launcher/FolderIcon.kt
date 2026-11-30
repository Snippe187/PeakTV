package de.peaktv.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable

/** 2x2 preview of the first four app icons. */
object FolderIcon {
    fun make(c: Context, apps: List<AppEntry>): Drawable {
        val size = 128; val half = size / 2; val pad = 4
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val plate = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFFFFF }
        canvas.drawRoundRect(android.graphics.RectF(0f, 0f, size.toFloat(), size.toFloat()), 22f, 22f, plate)
        apps.take(4).forEachIndexed { i, a ->
            val icon = a.icon.constantState?.newDrawable() ?: a.icon
            val x = (i % 2) * half; val y = (i / 2) * half
            icon.setBounds(x + pad, y + pad, x + half - pad, y + half - pad)
            icon.draw(canvas)
        }
        return BitmapDrawable(c.resources, bmp)
    }
}
