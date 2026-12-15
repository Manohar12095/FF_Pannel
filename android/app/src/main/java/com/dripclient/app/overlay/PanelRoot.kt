package com.dripclient.app.overlay

import android.content.Context
import android.view.MotionEvent
import android.widget.FrameLayout

enum class PanelZone { NONE, HEADER, RESIZE }

/**
 * Window root for the panel. Decides on ACTION_DOWN whether the touch starts a window drag (header),
 * a resize (bottom-right handle) or belongs to Compose. Reports TOTAL deltas in raw screen px since the
 * gesture started, so the window can move under the finger without feedback jitter.
 *
 * Keep the dp constants in sync with PanelHost (header height, buttons width, handle size).
 */
class PanelRoot(context: Context, private val callbacks: Callbacks) : FrameLayout(context) {

    interface Callbacks {
        fun onGestureStart()
        fun onMove(totalDx: Int, totalDy: Int)
        fun onResize(totalDx: Int, totalDy: Int)
        fun onGestureEnd()
    }

    private val density = context.resources.displayMetrics.density
    private val headerPx = HEADER_DP * density
    private val buttonsPx = BUTTONS_DP * density
    private val handlePx = RESIZE_DP * density

    private var zone = PanelZone.NONE
    private var downRawX = 0f
    private var downRawY = 0f

    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) {
            zone = when {
                e.x > width - handlePx && e.y > height - handlePx -> PanelZone.RESIZE
                e.y < headerPx && e.x < width - buttonsPx -> PanelZone.HEADER
                else -> PanelZone.NONE
            }
            if (zone != PanelZone.NONE) {
                downRawX = e.rawX
                downRawY = e.rawY
                callbacks.onGestureStart()
            }
        }
        return zone != PanelZone.NONE
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (zone == PanelZone.NONE) return false
        when (e.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                val dx = (e.rawX - downRawX).toInt()
                val dy = (e.rawY - downRawY).toInt()
                if (zone == PanelZone.HEADER) callbacks.onMove(dx, dy) else callbacks.onResize(dx, dy)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                zone = PanelZone.NONE
                callbacks.onGestureEnd()
            }
        }
        return true
    }

    companion object {
        const val HEADER_DP = 44
        const val BUTTONS_DP = 132
        const val RESIZE_DP = 36
    }
}
