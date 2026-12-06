package com.kihra.browser

import android.content.Context
import android.os.SystemClock
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout

/**
 * Pull-to-refresh, made hard to trigger by accident.
 * mode 0 = off, 1 = only when the drag starts in the top edge, 2 = anywhere.
 * Needs a long pull, a page that is at the very top, and ~0.7 s without any page scrolling.
 */
class PullFrame @JvmOverloads constructor(ctx: Context, attrs: AttributeSet? = null) : FrameLayout(ctx, attrs) {
    var canPull: () -> Boolean = { false }
    var onRefresh: () -> Unit = {}
    var onPull: (Float) -> Unit = {}
    var mode: () -> Int = { 1 }
    var lastScroll: () -> Long = { 0L }
    var exclude: View? = null
    private var blocked = false
    private var armed = false
    @Volatile var lastTouch = 0L

    private var startY = 0f
    private var startX = 0f
    private var pulling = false
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private val density = ctx.resources.displayMetrics.density
    private val trigger = 150f * density
    private val edge = 80f * density
    private val settleMs = 700L

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN || ev.actionMasked == MotionEvent.ACTION_UP) {
            lastTouch = SystemClock.uptimeMillis()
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
                val m = mode()
                armed = m != 0 && (m == 2 || ev.y <= edge) && canPull()
            }
            MotionEvent.ACTION_MOVE -> {
                val dy = ev.y - startY
                if (!blocked && armed && !pulling && dy > slop * 2 && dy > Math.abs(ev.x - startX) * 1.5f &&
                    canPull() && SystemClock.uptimeMillis() - lastScroll() > settleMs) pulling = true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { pulling = false; armed = false }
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
