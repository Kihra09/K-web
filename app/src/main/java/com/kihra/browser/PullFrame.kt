package com.kihra.browser

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout

/** FrameLayout that turns a downward drag at the top of the page into "pull to refresh". */
class PullFrame @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null) : FrameLayout(ctx, attrs) {
    var canPull: () -> Boolean = { false }
    var onRefresh: () -> Unit = {}
    var onPull: (Float) -> Unit = {}
    var exclude: View? = null
    private var blocked = false
    @Volatile var lastTouch = 0L

    private var startY = 0f
    private var startX = 0f
    private var pulling = false
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private val trigger = 110f * ctx.resources.displayMetrics.density

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN || ev.actionMasked == MotionEvent.ACTION_UP) {
            lastTouch = android.os.SystemClock.uptimeMillis()
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startY = ev.y; startX = ev.x; pulling = false
                val v = exclude
                blocked = v != null && v.visibility == View.VISIBLE &&
                    ev.x >= v.x && ev.x <= v.x + v.width && ev.y >= v.y && ev.y <= v.y + v.height
            }
            MotionEvent.ACTION_MOVE -> {
                val dy = ev.y - startY
                if (!blocked && !pulling && dy > slop * 2 && dy > Math.abs(ev.x - startX) * 1.5f && canPull()) pulling = true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> pulling = false
        }
        return pulling
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (!pulling) return super.onTouchEvent(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> onPull(((ev.y - startY) / trigger).coerceIn(0f, 1.3f))
            MotionEvent.ACTION_UP -> {
                val hit = (ev.y - startY) >= trigger
                pulling = false
                onPull(0f)
                if (hit) onRefresh()
            }
            MotionEvent.ACTION_CANCEL -> { pulling = false; onPull(0f) }
        }
        return true
    }
}
