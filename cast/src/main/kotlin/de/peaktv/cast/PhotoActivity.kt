package de.peaktv.cast

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.Toast

/** Shows a received photo full screen, so Android does not ask which app to use. Click or Back closes it. */
class PhotoActivity : Activity() {
    private lateinit var picture: ImageView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        picture = ImageView(this).apply {
            setBackgroundColor(0xFF000000.toInt()); scaleType = ImageView.ScaleType.FIT_CENTER
            isFocusable = true; setOnClickListener { finish() }
        }
        setContentView(picture)
        show(intent)
    }

    /** Several photos in a row: the newest one is shown. */
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i); show(i) }

    private fun show(i: Intent) {
        val path = i.getStringExtra("path") ?: return finish()
        Thread {
            val bitmap = try { load(path) } catch (e: Throwable) { null }
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                if (bitmap == null) { Toast.makeText(this, "Foto kann nicht angezeigt werden", Toast.LENGTH_LONG).show(); finish() }
                else { picture.setImageBitmap(bitmap); picture.visibility = View.VISIBLE }
            }
        }.start()
    }

    /** Scaled down to screen size (phone photos are far larger) and turned the way the camera held it. */
    private fun load(path: String): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2200) sample *= 2
        val bitmap = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val degrees = when (ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) { 3 -> 180f; 6 -> 90f; 8 -> 270f; else -> 0f }
        if (degrees == 0f) return bitmap
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(degrees) }, true)
    }
}
