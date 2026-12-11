package com.sasa.autoclicker

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlinx.coroutines.*
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.random.Random

class ClickerService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: ClickerService? = null
    }

    private class Marker(val act: Act, val role: Int, val view: TextView, val lp: WindowManager.LayoutParams)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private lateinit var wm: WindowManager
    private var panel: LinearLayout? = null
    private var lines: LinesView? = null
    private var counter: TextView? = null
    private var playBtn: TextView? = null
    private val markers = ArrayList<Marker>()
    private var sizeScale = 1f

    private fun px(dp: Int): Int = (dp * sizeScale * resources.displayMetrics.density).toInt()

    override fun onServiceConnected() {
        super.onServiceConnected()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        instance = this
        Session.serviceOn.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        hideOverlay()
        instance = null
        Session.serviceOn.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        scope.cancel()
        instance = null
        Session.serviceOn.value = false
        super.onDestroy()
    }

    // ---------- overlay ----------

    private fun lp(w: Int, h: Int, touchable: Boolean): WindowManager.LayoutParams {
        var f = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (!touchable) f = f or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        val p = WindowManager.LayoutParams(w, h, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, f, PixelFormat.TRANSLUCENT)
        p.gravity = Gravity.TOP or Gravity.START
        return p
    }

    fun showOverlay() {
        if (panel != null) return
        sizeScale = Store.uiSize / 100f
        val l = LinesView(this)
        wm.addView(l, lp(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, false))
        lines = l
        Session.acts.toList().forEach { addMarkersFor(it) }
        buildPanel()
        Session.overlayOn.value = true
    }

    fun hideOverlay() {
        job?.cancel()
        job = null
        markers.forEach { m -> try { wm.removeView(m.view) } catch (e: Exception) {} }
        markers.clear()
        panel?.let { v -> try { wm.removeView(v) } catch (e: Exception) {} }
        lines?.let { v -> try { wm.removeView(v) } catch (e: Exception) {} }
        panel = null; lines = null; counter = null; playBtn = null
        Session.running.value = false
        Session.overlayOn.value = false
    }

    fun rebuildOverlay() {
        if (panel != null) {
            hideOverlay()
            showOverlay()
        }
    }

    private fun makeMarker(a: Act, role: Int, label: String): Marker {
        val size = px(52)
        val tv = TextView(this)
        tv.text = label
        tv.gravity = Gravity.CENTER
        tv.setTextColor(0xFFD0527A.toInt())
        tv.setTypeface(tv.typeface, Typeface.BOLD)
        tv.textSize = 15f * sizeScale
        val bg = GradientDrawable()
        bg.shape = GradientDrawable.OVAL
        bg.setColor(0xE6FFFFFF.toInt())
        bg.setStroke(px(3), Store.accentArgb())
        tv.background = bg
        val cx = if (role == 2) a.x2 else a.x
        val cy = if (role == 2) a.y2 else a.y
        val p = lp(size, size, true)
        p.x = (cx - size / 2f).toInt()
        p.y = (cy - size / 2f).toInt()
        var dx = 0f
        var dy = 0f
        var sx = 0
        var sy = 0
        tv.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { dx = e.rawX; dy = e.rawY; sx = p.x; sy = p.y }
                MotionEvent.ACTION_MOVE -> {
                    p.x = sx + (e.rawX - dx).toInt()
                    p.y = sy + (e.rawY - dy).toInt()
                    wm.updateViewLayout(v, p)
                    val nx = p.x + size / 2f
                    val ny = p.y + size / 2f
                    if (role == 2) { a.x2 = nx; a.y2 = ny } else { a.x = nx; a.y = ny }
                    lines?.invalidate()
                }
            }
            true
        }
        wm.addView(tv, p)
        return Marker(a, role, tv, p)
    }

    private fun addMarkersFor(a: Act) {
        val n = Session.acts.indexOf(a) + 1
        if (a.type == 0) {
            markers.add(makeMarker(a, 0, "$n"))
        } else {
            markers.add(makeMarker(a, 1, "S$n"))
            markers.add(makeMarker(a, 2, "E$n"))
        }
    }

    private fun btn(sym: String, color: Int, onClick: () -> Unit): TextView {
        val t = TextView(this)
        t.text = sym
        t.gravity = Gravity.CENTER
        t.setTextColor(color)
        t.textSize = 22f * sizeScale
        t.layoutParams = LinearLayout.LayoutParams(px(46), px(46))
        t.setOnClickListener { onClick() }
        return t
    }

    private fun counterText(): String {
        val m = when (Store.stopMode) { 1 -> "x${Store.stopVal}"; 2 -> "${Store.stopVal}s"; else -> "∞" }
        return "$m\n${Session.cycles.value}"
    }

    private fun buildPanel() {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.gravity = Gravity.CENTER_HORIZONTAL
        col.setPadding(px(6), px(8), px(6), px(8))
        val bg = GradientDrawable()
        bg.setColor(0xF2EEF1F7.toInt())
        bg.cornerRadius = px(26).toFloat()
        col.background = bg

        val navy = 0xFF2B4C86.toInt()
        col.addView(btn("✕", navy) { hideOverlay() })
        col.addView(btn("⚙", navy) { openApp() })
        col.addView(btn("↗", 0xFFE8B230.toInt()) { addAct(1) })
        col.addView(btn("+", 0xFF4A9BD9.toInt()) { addAct(0) })
        col.addView(btn("−", 0xFFC0392B.toInt()) { removeLast() })
        val play = btn("▶", 0xFF2EAD4B.toInt()) { toggleRun() }
        col.addView(play)
        playBtn = play

        val cnt = TextView(this)
        cnt.text = counterText()
        cnt.gravity = Gravity.CENTER
        cnt.setTextColor(navy)
        cnt.setTypeface(cnt.typeface, Typeface.BOLD)
        cnt.textSize = 12f * sizeScale
        cnt.layoutParams = LinearLayout.LayoutParams(px(46), LinearLayout.LayoutParams.WRAP_CONTENT)
        col.addView(cnt)
        counter = cnt

        val p = lp(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, true)
        p.x = px(12)
        p.y = px(160)
        var dx = 0f
        var dy = 0f
        var sx = 0
        var sy = 0
        cnt.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { dx = e.rawX; dy = e.rawY; sx = p.x; sy = p.y }
                MotionEvent.ACTION_MOVE -> {
                    p.x = sx + (e.rawX - dx).toInt()
                    p.y = sy + (e.rawY - dy).toInt()
                    wm.updateViewLayout(col, p)
                }
            }
            true
        }
        wm.addView(col, p)
        panel = col
    }

    private fun openApp() {
        try {
            startActivity(Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
        } catch (e: Exception) {
        }
    }

    private fun addAct(type: Int) {
        if (Session.running.value) return
        val dm = resources.displayMetrics
        val off = (Session.acts.size % 6) * px(36)
        val cx = dm.widthPixels / 2f + off - px(60)
        val cy = dm.heightPixels / 2f + off - px(80)
        val a = if (type == 0) Act(0, cx, cy) else Act(1, cx - px(70), cy, cx + px(70), cy + px(90))
        Session.acts.add(a)
        Session.actCount.value = Session.acts.size
        addMarkersFor(a)
        lines?.invalidate()
    }

    private fun removeLast() {
        if (Session.running.value || Session.acts.isEmpty()) return
        val a = Session.acts.removeAt(Session.acts.size - 1)
        val iter = markers.iterator()
        while (iter.hasNext()) {
            val m = iter.next()
            if (m.act === a) {
                try { wm.removeView(m.view) } catch (e: Exception) {}
                iter.remove()
            }
        }
        Session.actCount.value = Session.acts.size
        lines?.invalidate()
    }

    private fun setTouchable(t: Boolean) {
        markers.forEach { m ->
            m.lp.flags = if (t) m.lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            else m.lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            try { wm.updateViewLayout(m.view, m.lp) } catch (e: Exception) {}
        }
    }

    private inner class LinesView(c: Context) : View(c) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        init {
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = 0xCC2B4C86.toInt()
        }

        override fun onDraw(canvas: Canvas) {
            paint.strokeWidth = px(14).toFloat()
            Session.acts.forEach { a ->
                if (a.type == 1) canvas.drawLine(a.x, a.y, a.x2, a.y2, paint)
            }
        }
    }

    // ---------- running ----------

    private fun toggleRun() {
        if (job?.isActive == true) job?.cancel() else startRun()
    }

    private fun startRun() {
        if (Session.acts.isEmpty()) {
            Toast.makeText(this, "Add a point first", Toast.LENGTH_SHORT).show()
            return
        }
        val interval = Store.intervalMs()
        val swipeMs = Store.swipeMs()
        val anti = Store.antiDetect
        val mode = Store.stopMode
        val limit = Store.stopVal
        Session.running.value = true
        Session.cycles.value = 0
        playBtn?.text = "■"
        counter?.text = counterText()
        setTouchable(false)
        job = scope.launch {
            try {
                val t0 = SystemClock.elapsedRealtime()
                var n = 0
                delay(300)
                while (isActive) {
                    if (mode == 1 && n >= limit) break
                    if (mode == 2 && SystemClock.elapsedRealtime() - t0 >= limit * 1000) break
                    for (a in Session.acts.toList()) {
                        if (!isActive) break
                        perform(a, swipeMs, anti)
                        val wait = if (anti) (interval * (0.8 + Random.nextDouble() * 0.4)).toLong() else interval
                        delay(max(1L, wait))
                    }
                    n++
                    Session.cycles.value = n
                    counter?.text = counterText()
                }
            } finally {
                finishRun()
            }
        }
    }

    private fun finishRun() {
        Session.running.value = false
        playBtn?.text = "▶"
        counter?.text = counterText()
        if (panel != null) setTouchable(true)
    }

    private suspend fun perform(a: Act, swipeMs: Long, anti: Boolean) {
        fun j(): Float = if (anti) Random.nextFloat() * 10f - 5f else 0f
        fun c(v: Float): Float = max(0f, v)
        val p = Path()
        if (a.type == 0) {
            p.moveTo(c(a.x + j()), c(a.y + j()))
            gesture(p, if (anti) Random.nextLong(40, 90) else 50L)
        } else {
            p.moveTo(c(a.x + j()), c(a.y + j()))
            p.lineTo(c(a.x2 + j()), c(a.y2 + j()))
            val d = if (anti) (swipeMs * (0.9 + Random.nextDouble() * 0.2)).toLong() else swipeMs
            gesture(p, d.coerceIn(1L, 60000L))
        }
    }

    private suspend fun gesture(path: Path, dur: Long): Boolean = suspendCancellableCoroutine { c ->
        try {
            val g = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, dur))
                .build()
            val ok = dispatchGesture(g, object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    if (c.isActive) c.resume(true)
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    if (c.isActive) c.resume(false)
                }
            }, null)
            if (!ok && c.isActive) c.resume(false)
        } catch (e: Exception) {
            if (c.isActive) c.resume(false)
        }
    }
}
