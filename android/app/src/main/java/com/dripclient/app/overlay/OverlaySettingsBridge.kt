package com.dripclient.app.overlay

import com.dripclient.app.data.license.LicenseState
import com.dripclient.app.data.settings.PanelSizePreset
import com.dripclient.app.data.settings.Settings
import com.dripclient.app.data.settings.SettingsRepository
import com.dripclient.app.domain.CrosshairSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** Everything the overlay service needs, already resolved and clamped. */
data class OverlayConfig(
    val licenseAllowsOverlay: Boolean,
    val enabledFunctions: Boolean,
    val bubbleSizeDp: Int,
    val bubbleOpacity: Float,
    val bubbleColorArgb: Int,
    val panelOpacity: Float,
    val panelSizePreset: PanelSizePreset,
    val snapToEdge: Boolean,
    val haptics: Boolean,
    val autoCollapseSeconds: Int,
    val reduceMotion: Boolean,
    val crosshair: CrosshairConfig?,
)

/**
 * Single combined settings flow for the service (docs/ARCHITECTURE.md 3).
 * The crosshair is only produced when every condition of docs/PRODUCT_SPEC.md 5.5 holds.
 */
class OverlaySettingsBridge(
    private val settingsRepository: SettingsRepository,
    private val licenseState: Flow<LicenseState>,
) {
    val state: Flow<OverlayConfig> = combine(settingsRepository.settings, licenseState) { settings, license ->
        settings.toOverlayConfig(license.allowsOverlay)
    }.distinctUntilChanged()

    private fun Settings.toOverlayConfig(licenseAllows: Boolean): OverlayConfig {
        val showCrosshair = licenseAllows && enabledFunctions && crosshairEnabled
        return OverlayConfig(
            licenseAllowsOverlay = licenseAllows,
            enabledFunctions = enabledFunctions,
            bubbleSizeDp = bubbleSizeClamped,
            bubbleOpacity = bubbleOpacity,
            bubbleColorArgb = accent.argb.toInt(),
            panelOpacity = panelOpacity,
            panelSizePreset = panelSizePreset,
            snapToEdge = snapToEdge,
            haptics = haptics,
            autoCollapseSeconds = autoCollapse.seconds,
            reduceMotion = reduceMotion,
            crosshair = if (showCrosshair) CrosshairConfig(
                style = crosshairStyle,
                sizeDp = CrosshairSpec.clampSize(crosshairSizeDp),
                thicknessDp = CrosshairSpec.clampThickness(crosshairThicknessDp),
                gapDp = CrosshairSpec.clampGap(crosshairGapDp),
                colorArgb = crosshairColor,
                opacity = CrosshairSpec.clampOpacity(crosshairOpacity),
                offsetXDp = CrosshairSpec.clampOffset(crosshairOffsetXDp),
                offsetYDp = CrosshairSpec.clampOffset(crosshairOffsetYDp),
                outline = crosshairOutline,
            ) else null,
        )
    }
}
