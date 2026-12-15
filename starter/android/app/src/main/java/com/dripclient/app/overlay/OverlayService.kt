package com.dripclient.app.overlay

import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Point
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.Log
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.dripclient.app.ui.panel.PanelHost
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Owns the three overlay windows: bubble (always), panel (on demand), crosshair (optional).
 * STARTER CODE - not compiled when written. Compile, fix imports/versions, then extend per docs/ARCHITECTURE.md section 4.
 *
 * TODO(phase 2): collect OverlaySettingsBridge (bubble size/opacity, panel opacity, snap-to-edge, auto-collapse).
 * TODO(phase 3): collect crosshair settings and call applyCrosshair(); stop when license is blocked (phase 6).
 */
class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var geo: OverlayGeometryStore
    private val owner = OverlayLifecycleOwner()

    private var bubble: BubbleView? = null
    private var bubbleLp: WindowManager.LayoutParams? = null
    private var panel: PanelRoot? = null
    private var panelLp: WindowManager.LayoutParams? = null
    private var crosshair: CrosshairView? = null
    private var crosshairLp: WindowManager.LayoutParams? = null
    private var snapAnimator: ValueAnimator? = null

    // Compose-observed state (read inside PanelHost via setContent).
    private val panelVisible = mutableStateOf(false)
    private val panelMaximized = mutableStateOf(false)
    private var restoreRect: Rect? = null

    // Gesture start snapshot for the panel.
    private var gx0 = 0
    private var gy0 = 0
    private var gw0 = 0
    private var gh0 = 0

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).roundToInt()

    override fun onBind(intent: Intent?): IBinder? = null

    // ---------------------------------------------------------------- lifecycle

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        geo = OverlayGeometryStore(this)
        owner.start()
        createChannel()
        try {
            startAsForeground()
        } catch (e: Exception) {
            Log.e(TAG, "startForeground failed", e)
            stopSelf()
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            Log.w(TAG, "overlay permission missing")
            stopSelf()
            return
        }
        showBubble()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopSelf()
            ACTION_TOGGLE_PANEL -> togglePanel()
        }
        return START_NOT_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        bubbleLp?.let { lp -> restoreBubble(lp); bubble?.let { safeUpdate(it, lp) } }
        panelLp?.let { lp ->
            if (panelMaximized.value) applyMaximizedBounds(lp) else restorePanel(lp)
            panel?.let { safeUpdate(it, lp) }
        }
        crosshairLp?.let { lp -> positionCrosshair(lp); crosshair?.let { safeUpdate(it, lp) } }
    }

    override fun onDestroy() {
        snapAnimator?.cancel()
        safeRemove(crosshair); crosshair = null
        safeRemove(panel); panel = null
        safeRemove(bubble); bubble = null
        owner.destroy()
        super.onDestroy()
    }

    // ---------------------------------------------------------------- bubble

    private fun showBubble() {
        if (bubble != null) return
        val size = dp(BUBBLE_DP)
        val lp = baseParams(size, size, touchable = true)
        restoreBubble(lp)
        val view = BubbleView(this)
        view.setOnTouchListener(
            DragListener(
                lp = lp,
                view = view,
                onTap = ::togglePanel,
                onDragEnd = { snapBubble(lp, view) },
            )
        )
        if (safeAdd(view, lp)) {
            bubble = view
            bubbleLp = lp
        } else {
            stopSelf()
        }
    }

    private fun restoreBubble(lp: WindowManager.LayoutParams) {
        val o = orient()
        lp.x = geo.int("bubble_x_$o", dp(8))
        lp.y = geo.int("bubble_y_$o", screen().y / 3)
        clamp(lp)
    }

    private fun saveBubble(lp: WindowManager.LayoutParams) {
        val o = orient()
        geo.putInts("bubble_x_$o" to lp.x, "bubble_y_$o" to lp.y)
    }

    private fun snapBubble(lp: WindowManager.LayoutParams, view: View) {
        // TODO: respect the "Snap to edge" setting.
        val s = screen()
        val target = if (lp.x + lp.width / 2 < s.x / 2) 0 else s.x - lp.width
        snapAnimator?.cancel()
        snapAnimator = ValueAnimator.ofInt(lp.x, target).apply {
            duration = 160
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                lp.x = it.animatedValue as Int
                safeUpdate(view, lp)
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) = saveBubble(lp)
            })
            start()
        }
    }

    // ---------------------------------------------------------------- panel

    private fun togglePanel() {
        if (panel == null) showPanel() else hidePanel()
    }

    private fun showPanel() {
        if (panel != null) return
        val s = screen()
        val o = orient()
        val land = s.x > s.y
        val lp = baseParams(
            if (land) dp(380) else dp(300),
            if (land) dp(260) else dp(420),
            touchable = true,
        )
        if (geo.has("panel_x_$o")) {
            restorePanel(lp)
        } else {
            clampSize(lp)
            val b = bubbleLp
            if (b != null) {
                val onLeft = b.x + b.width / 2 < s.x / 2
                lp.x = if (onLeft) b.x + b.width + dp(8) else b.x - lp.width - dp(8)
                lp.y = b.y
            }
            clamp(lp)
        }

        val root = PanelRoot(this, panelCallbacks)
        val compose = ComposeView(this).apply {
            setContent {
                PanelHost(
                    visible = panelVisible.value,
                    maximized = panelMaximized.value,
                    onMinimize = ::hidePanel,
                    onToggleMaximize = ::toggleMaximize,
                    onClose = { stopSelf() },
                )
            }
        }
        root.addView(
            compose,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
        )
        root.setViewTreeLifecycleOwner(owner)
        root.setViewTreeSavedStateRegistryOwner(owner)
        root.setViewTreeViewModelStoreOwner(owner)

        panelVisible.value = false
        if (safeAdd(root, lp)) {
            panel = root
            panelLp = lp
            root.post { panelVisible.value = true }   // triggers the enter animation
        }
    }

    private fun hidePanel() {
        val root = panel ?: return
        panelVisible.value = false
        root.postDelayed({
            if (panel === root) {
                safeRemove(root)
                panel = null
                panelLp = null
                panelMaximized.value = false
            }
        }, 150)
    }

    private fun toggleMaximize() {
        val lp = panelLp ?: return
        val view = panel ?: return
        if (!panelMaximized.value) {
            restoreRect = Rect(lp.x, lp.y, lp.x + lp.width, lp.y + lp.height)
            applyMaximizedBounds(lp)
            panelMaximized.value = true
        } else {
            restoreRect?.let { lp.x = it.left; lp.y = it.top; lp.width = it.width(); lp.height = it.height() }
            panelMaximized.value = false
            clamp(lp)
            savePanel(lp)
        }
        safeUpdate(view, lp)
    }

    private fun applyMaximizedBounds(lp: WindowManager.LayoutParams) {
        val s = screen()
        lp.width = s.x * 92 / 100
        lp.height = s.y * 92 / 100
        lp.x = (s.x - lp.width) / 2
        lp.y = (s.y - lp.height) / 2
    }

    private fun restorePanel(lp: WindowManager.LayoutParams) {
        val o = orient()
        val land = screen().let { it.x > it.y }
        lp.width = geo.int("panel_w_$o", if (land) dp(380) else dp(300))
        lp.height = geo.int("panel_h_$o", if (land) dp(260) else dp(420))
        lp.x = geo.int("panel_x_$o", 0)
        lp.y = geo.int("panel_y_$o", 0)
        clampSize(lp)
        clamp(lp)
    }

    private fun savePanel(lp: WindowManager.LayoutParams) {
        val o = orient()
        geo.putInts(
            "panel_x_$o" to lp.x, "panel_y_$o" to lp.y,
            "panel_w_$o" to lp.width, "panel_h_$o" to lp.height,
        )
    }

    private val panelCallbacks = object : PanelRoot.Callbacks {
        override fun onGestureStart() {
            val lp = panelLp ?: return
            gx0 = lp.x; gy0 = lp.y; gw0 = lp.width; gh0 = lp.height
            panelMaximized.value = false   // any manual gesture leaves maximized state
        }

        override fun onMove(totalDx: Int, totalDy: Int) {
            val lp = panelLp ?: return
            val view = panel ?: return
            lp.x = gx0 + totalDx
            lp.y = gy0 + totalDy
            clamp(lp)
            safeUpdate(view, lp)
        }

        override fun onResize(totalDx: Int, totalDy: Int) {
            val lp = panelLp ?: return
            val view = panel ?: return
            val s = screen()
            val minW = dp(PANEL_MIN_W_DP)
            val minH = dp(PANEL_MIN_H_DP)
            val maxW = max(minW, min(s.x - lp.x, s.x * 92 / 100))
            val maxH = max(minH, min(s.y - lp.y, s.y * 92 / 100))
            lp.width = (gw0 + totalDx).coerceIn(minW, maxW)
            lp.height = (gh0 + totalDy).coerceIn(minH, maxH)
            safeUpdate(view, lp)
        }

        override fun onGestureEnd() {
            panelLp?.let { savePanel(it) }
        }
    }

    // ---------------------------------------------------------------- crosshair

    /** Pass null (or call when disabled/blocked) to remove the crosshair window. */
    fun applyCrosshair(config: CrosshairConfig?) {
        if (config == null) {
            safeRemove(crosshair); crosshair = null; crosshairLp = null
            return
        }
        val box = dp(config.sizeDp + 8)
        val existing = crosshair
        if (existing != null && crosshairLp != null) {
            val lp = crosshairLp!!
            lp.width = box; lp.height = box
            lp.alpha = min(config.opacity, MAX_UNTOUCHABLE_ALPHA)
            existing.config = config
            positionCrosshair(lp, config)
            safeUpdate(existing, lp)
            return
        }
        val lp = baseParams(box, box, touchable = false).apply {
            alpha = min(config.opacity, MAX_UNTOUCHABLE_ALPHA)   // Android 12+ untrusted-touch rule
        }
        positionCrosshair(lp, config)
        val view = CrosshairView(this).apply { this.config = config }
        if (safeAdd(view, lp)) {
            crosshair = view
            crosshairLp = lp
        }
    }

    private fun positionCrosshair(
        lp: WindowManager.LayoutParams,
        config: CrosshairConfig = crosshair?.config ?: CrosshairConfig(),
    ) {
        val s = screen()
        lp.x = (s.x - lp.width) / 2 + dp(config.offsetXDp)
        lp.y = (s.y - lp.height) / 2 + dp(config.offsetYDp)
    }

    // ---------------------------------------------------------------- window helpers

    private fun baseParams(w: Int, h: Int, touchable: Boolean): WindowManager.LayoutParams {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (!touchable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        return WindowManager.LayoutParams(
            w, h,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun clampSize(lp: WindowManager.LayoutParams) {
        val s = screen()
        val minW = dp(PANEL_MIN_W_DP)
        val minH = dp(PANEL_MIN_H_DP)
        lp.width = lp.width.coerceIn(minW, max(minW, s.x * 92 / 100))
        lp.height = lp.height.coerceIn(minH, max(minH, s.y * 92 / 100))
    }

    private fun clamp(lp: WindowManager.LayoutParams) {
        val s = screen()
        lp.x = lp.x.coerceIn(0, max(0, s.x - lp.width))
        lp.y = lp.y.coerceIn(0, max(0, s.y - lp.height))
    }

    @Suppress("DEPRECATION")
    private fun screen(): Point {
        val dm = DisplayMetrics()
        val display = (getSystemService(DISPLAY_SERVICE) as DisplayManager).getDisplay(Display.DEFAULT_DISPLAY)
        display.getRealMetrics(dm)
        return Point(dm.widthPixels, dm.heightPixels)
    }

    private fun orient(): String = screen().let { if (it.x > it.y) "l" else "p" }

    // NOTE: never guard these with isAttachedToWindow (false right after addView). Rely on try/catch.
    private fun safeAdd(v: View, lp: WindowManager.LayoutParams): Boolean = try {
        wm.addView(v, lp); true
    } catch (e: Exception) {
        Log.e(TAG, "addView failed", e); false
    }

    private fun safeUpdate(v: View, lp: WindowManager.LayoutParams) {
        try { wm.updateViewLayout(v, lp) } catch (e: IllegalArgumentException) { Log.w(TAG, "updateViewLayout failed", e) }
    }

    private fun safeRemove(v: View?) {
        if (v == null) return
        try { wm.removeViewImmediate(v) } catch (e: IllegalArgumentException) { Log.w(TAG, "removeView failed", e) }
    }

    // ---------------------------------------------------------------- bubble drag (raw coordinates)

    private inner class DragListener(
        private val lp: WindowManager.LayoutParams,
        private val view: View,
        private val onTap: () -> Unit,
        private val onDragEnd: () -> Unit,
    ) : View.OnTouchListener {
        private val slop = ViewConfiguration.get(this@OverlayService).scaledTouchSlop
        private var downX = 0f
        private var downY = 0f
        private var startX = 0
        private var startY = 0
        private var dragging = false

        override fun onTouch(v: View, e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    snapAnimator?.cancel()
                    downX = e.rawX; downY = e.rawY
                    startX = lp.x; startY = lp.y
                    dragging = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX
                    val dy = e.rawY - downY
                    if (!dragging && (abs(dx) > slop || abs(dy) > slop)) dragging = true
                    if (dragging) {
                        lp.x = startX + dx.toInt()
                        lp.y = startY + dy.toInt()
                        clamp(lp)
                        safeUpdate(view, lp)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (dragging) onDragEnd() else { v.performClick(); onTap() }
                }
                MotionEvent.ACTION_CANCEL -> if (dragging) onDragEnd()
            }
            return true
        }
    }

    // ---------------------------------------------------------------- notification

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Floating panel", NotificationManager.IMPORTANCE_LOW)
        )
    }

    private fun startAsForeground() {
        val n = buildNotification()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    private fun buildNotification(): Notification {
        fun pi(action: String, code: Int) = PendingIntent.getService(
            this, code,
            Intent(this, OverlayService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(applicationInfo.icon)          // TODO: replace with a monochrome vector icon
            .setContentTitle("DRIP CLIENT V1.7")
            .setContentText("Floating panel is active")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "Panel", pi(ACTION_TOGGLE_PANEL, 1))
            .addAction(0, "Stop", pi(ACTION_STOP, 2))
            .build()
    }

    companion object {
        const val TAG = "DripOverlay"
        const val ACTION_STOP = "com.dripclient.app.action.STOP"
        const val ACTION_TOGGLE_PANEL = "com.dripclient.app.action.TOGGLE_PANEL"
        private const val CHANNEL_ID = "overlay_status"
        private const val NOTIF_ID = 1001
        private const val BUBBLE_DP = 56
        private const val PANEL_MIN_W_DP = 260
        private const val PANEL_MIN_H_DP = 220
        private const val MAX_UNTOUCHABLE_ALPHA = 0.8f

        /** Call only from a visible Activity or direct user action. */
        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, OverlayService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayService::class.java))
        }
    }
}
