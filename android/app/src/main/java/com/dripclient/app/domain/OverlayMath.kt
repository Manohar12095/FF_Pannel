package com.dripclient.app.domain

/**
 * Pure overlay geometry (px). Kept out of [com.dripclient.app.overlay.OverlayService] so the
 * clamping rules of docs/ARCHITECTURE.md 4.4 / docs/PRODUCT_SPEC.md §2-§3 and §5.5 are unit-tested.
 */
data class SizeI(val width: Int, val height: Int) {
    init {
        require(width >= 0 && height >= 0) { "Size must be non-negative" }
    }
}

data class PointI(val x: Int, val y: Int)

data class RectI(val x: Int, val y: Int, val width: Int, val height: Int) {
    val right: Int get() = x + width
    val bottom: Int get() = y + height
}

object OverlayMath {
    const val BUBBLE_MIN_DP = 40
    const val BUBBLE_MAX_DP = 72
    const val BUBBLE_DEFAULT_DP = 56

    const val PANEL_MIN_W_DP = 260
    const val PANEL_MIN_H_DP = 220

    /** Panel may never cover more than this share of the screen. */
    const val MAX_SCREEN_PERCENT = 92

    const val DEFAULT_PANEL_PORTRAIT_W_DP = 300
    const val DEFAULT_PANEL_PORTRAIT_H_DP = 420
    const val DEFAULT_PANEL_LANDSCAPE_W_DP = 380
    const val DEFAULT_PANEL_LANDSCAPE_H_DP = 260

    const val CROSSHAIR_OPACITY_CAP = 0.8f
    const val CROSSHAIR_BOX_PADDING_DP = 8

    fun clampBubbleSizeDp(value: Int): Int = value.coerceIn(BUBBLE_MIN_DP, BUBBLE_MAX_DP)

    fun clampOpacityPercent(value: Int, min: Int, max: Int): Int = value.coerceIn(min, max)

    fun clampCrosshairOpacity(value: Float): Float = value.coerceIn(0.2f, CROSSHAIR_OPACITY_CAP)

    /** Max width/height a window may occupy: [MAX_SCREEN_PERCENT] of the real display. */
    fun maxWindowSize(screen: SizeI): SizeI = SizeI(
        width = screen.width * MAX_SCREEN_PERCENT / 100,
        height = screen.height * MAX_SCREEN_PERCENT / 100,
    )

    /** Minimum panel size that always fits (small screens or huge font scales). */
    fun minimumPanelSize(screen: SizeI, minWidthPx: Int, minHeightPx: Int): SizeI {
        val max = maxWindowSize(screen)
        return SizeI(
            width = minOf(minWidthPx, max.width),
            height = minOf(minHeightPx, max.height),
        )
    }

    fun clampPanelSize(screen: SizeI, width: Int, height: Int, minWidthPx: Int, minHeightPx: Int): SizeI {
        val min = minimumPanelSize(screen, minWidthPx, minHeightPx)
        val max = maxWindowSize(screen)
        return SizeI(
            width = width.coerceIn(min.width, maxOf(min.width, max.width)),
            height = height.coerceIn(min.height, maxOf(min.height, max.height)),
        )
    }

    /** Keeps a window fully on screen. Larger-than-screen windows are pinned to the origin. */
    fun clampPosition(screen: SizeI, x: Int, y: Int, width: Int, height: Int): PointI = PointI(
        x = x.coerceIn(0, (screen.width - width).coerceAtLeast(0)),
        y = y.coerceIn(0, (screen.height - height).coerceAtLeast(0)),
    )

    fun clampRect(screen: SizeI, rect: RectI): RectI {
        val size = clampPanelSize(
            screen,
            rect.width,
            rect.height,
            minWidthPx = 0,
            minHeightPx = 0,
        )
        val position = clampPosition(screen, rect.x, rect.y, size.width, size.height)
        return RectI(position.x, position.y, size.width, size.height)
    }

    /** Nearest horizontal edge, no animation. The service animates towards this value. */
    fun snapTargetX(screen: SizeI, x: Int, width: Int): Int {
        val maxX = (screen.width - width).coerceAtLeast(0)
        val leftDistance = x.coerceAtLeast(0)
        val rightDistance = (maxX - x.coerceAtLeast(0)).coerceAtLeast(0)
        return if (leftDistance <= rightDistance) 0 else maxX
    }

    /** Bubble snapped to the nearest horizontal edge, vertically clamped only. */
    fun snappedBubblePosition(screen: SizeI, x: Int, y: Int, size: Int): PointI {
        val targetX = snapTargetX(screen, x, size)
        val clampedY = y.coerceIn(0, (screen.height - size).coerceAtLeast(0))
        return PointI(targetX, clampedY)
    }

    /**
     * Maximize: 92 % of the display, centred, never under the status bar / cutout.
     * [insetTopPx] is the status bar height (0 when unknown).
     */
    fun maximizedBounds(screen: SizeI, insetTopPx: Int): RectI {
        val max = maxWindowSize(screen)
        val x = (screen.width - max.width) / 2
        val centredY = (screen.height - max.height) / 2
        val y = centredY.coerceAtLeast(insetTopPx.coerceIn(0, (screen.height - max.height).coerceAtLeast(0)))
        return RectI(x, y, max.width, max.height)
    }

    /** Default panel rectangle anchored next to the bubble, fully on screen. */
    fun defaultPanelRect(screen: SizeI, bubble: RectI, gapPx: Int, isLandscape: Boolean): RectI {
        val width = if (isLandscape) DEFAULT_PANEL_LANDSCAPE_W_DP else DEFAULT_PANEL_PORTRAIT_W_DP
        val height = if (isLandscape) DEFAULT_PANEL_LANDSCAPE_H_DP else DEFAULT_PANEL_PORTRAIT_H_DP
        val bubbleOnLeft = bubble.x + bubble.width / 2 < screen.width / 2
        val x = if (bubbleOnLeft) bubble.x + bubble.width + gapPx else bubble.x - width - gapPx
        val y = bubble.y
        return RectI(x, y, width, height)
    }

    fun crosshairBoxSize(sizeDp: Int, paddingDp: Int): Int = sizeDp.coerceIn(8, 96) + paddingDp

    /** Crosshair window position: centred on the display, shifted by the offsets, clamped. */
    fun crosshairPosition(screen: SizeI, boxPx: Int, offsetXPx: Int, offsetYPx: Int): PointI {
        val centred = PointI((screen.width - boxPx) / 2, (screen.height - boxPx) / 2)
        return clampPosition(
            screen = screen,
            x = centred.x + offsetXPx,
            y = centred.y + offsetYPx,
            width = boxPx,
            height = boxPx,
        )
    }

    fun isLandscape(screen: SizeI): Boolean = screen.width > screen.height
}
