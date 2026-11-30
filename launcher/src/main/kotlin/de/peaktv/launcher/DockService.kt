package de.peaktv.launcher

import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Handler
import android.os.IBinder
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout

/**
 * Replaces Android's navigation bar: a slim retro bar over every app. It appears when the mouse reaches the
 * bottom edge, or by command ("toggle", used by the keyboard key via the root daemon), and hides by itself.
 */
class DockService : Service() {
    private lateinit var windows: WindowManager
    private val handler = Handler()
    private var edge: View? = null
    private var topEdge: View? = null
    private var bar: View? = null
    private var pointerInside = false
    private val autoHide = Runnable { if (pointerInside) rearm() else hide() }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windows = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        // invisible strip of a few pixels that notices the mouse pointer
        val strip = View(this)
        strip.setOnHoverListener { _, e -> if (e.action == MotionEvent.ACTION_HOVER_ENTER) show(); false }
        val lp = params(-1, 3, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL)
        try { windows.addView(strip, lp); edge = strip } catch (e: Exception) { android.util.Log.w("PeakTV", "dock edge", e) }
        addPullStrip()
    }

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        when (i?.getStringExtra("cmd")) {
            "toggle" -> if (bar == null) show() else hide()
            "show" -> show()
            "hide" -> hide()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        hide()
        edge?.let { windows.removeView(it) }
        topEdge?.let { windows.removeView(it) }
        super.onDestroy()
    }

    /** Invisible strip at the top: press there and drag downwards to pull the control center down. */
    private fun addPullStrip() {
        val strip = View(this)
        var downY = 0f
        var pulled = false
        strip.setOnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_DOWN) { downY = e.rawY; pulled = false }
            else if (!pulled && e.rawY - downY > 40 * resources.displayMetrics.density) {
                pulled = true
                startActivity(Intent("de.peaktv.CONTROL_CENTER").setClass(this, ControlCenterActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            true
        }
        val lp = params(-1, (10 * resources.displayMetrics.density).toInt(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN)
        lp.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        try { windows.addView(strip, lp); topEdge = strip } catch (e: Exception) { android.util.Log.w("PeakTV", "pull strip", e) }
    }

    private fun params(w: Int, h: Int, flags: Int) = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_SYSTEM_ALERT, flags, PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL }

    private fun rearm() { handler.removeCallbacks(autoHide); handler.postDelayed(autoHide, 6000) }

    private fun show() {
        if (bar != null) { rearm(); return }
        val d = resources.displayMetrics.density
        // own container: closes with Esc/Back and keeps the bar open while it is being used
        val box = object : LinearLayout(this) {
            override fun dispatchKeyEvent(e: KeyEvent): Boolean {
                rearm()
                if (e.keyCode == KeyEvent.KEYCODE_BACK || e.keyCode == KeyEvent.KEYCODE_ESCAPE) {
                    if (e.action == KeyEvent.ACTION_UP) this@DockService.hide()
                    return true
                }
                return super.dispatchKeyEvent(e)
            }
            override fun dispatchHoverEvent(e: MotionEvent): Boolean {
                if (e.action == MotionEvent.ACTION_HOVER_MOVE) rearm()
                return super.dispatchHoverEvent(e)
            }
            override fun onInterceptHoverEvent(e: MotionEvent): Boolean {
                pointerInside = e.action != MotionEvent.ACTION_HOVER_EXIT
                return false
            }
            override fun onTouchEvent(e: MotionEvent): Boolean {
                if (e.action == MotionEvent.ACTION_OUTSIDE) this@DockService.hide()
                return super.onTouchEvent(e)
            }
        }
        box.orientation = LinearLayout.HORIZONTAL
        box.background = RetroFrame(20 * d, d)
        box.setPadding((12 * d).toInt(), (10 * d).toInt(), (12 * d).toInt(), (10 * d).toInt())
        fun button(label: String, action: () -> Unit): View {
            val b = Ui.button(this, label) { rearm(); action() }
            b.textSize = 15f
            b.maxLines = 1
            b.gravity = Gravity.CENTER
            b.setPadding((16 * d).toInt(), (8 * d).toInt(), (16 * d).toInt(), (8 * d).toInt())
            b.setOnHoverListener { v, e -> if (e.action == MotionEvent.ACTION_HOVER_ENTER) v.requestFocusFromTouch(); false }
            box.addView(b, LinearLayout.LayoutParams(-2, -2).also { it.setMargins((4 * d).toInt(), 0, (4 * d).toInt(), 0) })
            return b
        }
        val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        fun volume(direction: Int) = audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
        val first = button("←  Zurück") { hide(); pressLater(KeyEvent.KEYCODE_BACK) }
        button("Home") {
            hide()
            startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        button("Leiser") { volume(AudioManager.ADJUST_LOWER) }
        button("Lauter") { volume(AudioManager.ADJUST_RAISE) }
        button("Kontrollzentrum") {
            hide()
            startActivity(Intent(this, ControlCenterActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        button("Standby") { hide(); pressLater(RootKeys.POWER) }
        // the window would otherwise be too narrow and wrap the last button
        box.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val lp = params(box.measuredWidth, -2, WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH)
        lp.y = (14 * d).toInt()
        try {
            windows.addView(box, lp)
            bar = box
            first.isFocusableInTouchMode = true
            first.requestFocus()
            rearm()
        } catch (e: Exception) { android.util.Log.w("PeakTV", "dock", e) }
    }

    private fun hide() {
        handler.removeCallbacks(autoHide)
        pointerInside = false
        bar?.let { try { windows.removeView(it) } catch (e: Exception) {} }
        bar = null
    }

    /** The bar has to be gone first, otherwise it would receive the key itself. */
    private fun pressLater(key: Int) {
        val app = applicationContext
        Thread {
            Thread.sleep(500)
            RootKeys.press(app, key)
        }.start()
    }
}
