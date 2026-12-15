package com.dripclient.app.data.settings

import com.dripclient.app.domain.BuiltInPresets
import com.dripclient.app.domain.CrosshairSpec
import com.dripclient.app.domain.CrosshairStyle
import com.dripclient.app.domain.OverlayMath
import com.dripclient.app.domain.ProgressCalculator

/** Panel size presets, docs/PRODUCT_SPEC.md 5.4 (portrait; landscape is scaled by height). */
enum class PanelSizePreset(val label: String, val widthDp: Int, val heightDp: Int) {
    COMPACT("Compact", 260, 300),
    STANDARD("Standard", 300, 420),
    LARGE("Large", 360, 520),
}

enum class AccentColor(val label: String, val argb: Long) {
    NEON_PURPLE("Neon Purple", 0xFFB026FF),
    VIOLET("Violet", 0xFF8A5CFF),
    MAGENTA("Magenta", 0xFFFF2DD1),
    ULTRAMARINE("Ultramarine", 0xFF4D6BFF),
    MINT("Mint", 0xFF2DFFB4),
}

enum class AutoCollapse(val label: String, val seconds: Int) {
    OFF("Off", 0),
    TEN("10 s", 10),
    TWENTY("20 s", 20),
    THIRTY("30 s", 30),
}

enum class Region(val label: String) {
    INDIA("India"),
    SOUTHEAST_ASIA("Southeast Asia"),
    BRAZIL("Brazil"),
    LATIN_AMERICA("Latin America"),
    MIDDLE_EAST("Middle East"),
    EUROPE("Europe"),
    NORTH_AMERICA("North America"),
    OTHER("Other"),
}

enum class PlayStyle(val label: String) {
    RUSHER("Rusher"),
    SNIPER("Sniper"),
    SUPPORT("Support"),
    BALANCED("Balanced"),
}

/**
 * Every user-facing setting, with the defaults of docs/PRODUCT_SPEC.md §2-§3 and §5.4-§5.9.
 * Values are coerced on read so a corrupted preference file can never break the UI.
 */
data class Settings(
    // Panel / bubble (section 3, 5.4)
    val enabledFunctions: Boolean = true,
    val panelSizePreset: PanelSizePreset = PanelSizePreset.STANDARD,
    val snapToEdge: Boolean = true,
    val haptics: Boolean = true,
    val autoCollapse: AutoCollapse = AutoCollapse.OFF,
    val bubbleSizeDp: Int = OverlayMath.BUBBLE_DEFAULT_DP,
    val rememberPosition: Boolean = true,
    val bubbleOpacityPercent: Int = 100,
    val panelOpacityPercent: Int = 96,
    // Display customization (section 5.6)
    val accent: AccentColor = AccentColor.NEON_PURPLE,
    val fontScale: Float = 1.0f,
    val reduceMotion: Boolean = false,
    // Custom crosshair (section 5.5)
    val crosshairEnabled: Boolean = false,
    val crosshairStyle: CrosshairStyle = CrosshairStyle.CROSS_GAP,
    val crosshairSizeDp: Int = CrosshairSpec.SIZE_DEFAULT_DP,
    val crosshairThicknessDp: Int = CrosshairSpec.THICKNESS_DEFAULT_DP,
    val crosshairGapDp: Int = CrosshairSpec.GAP_DEFAULT_DP,
    val crosshairColor: Int = CrosshairSpec.DEFAULT_COLOR,
    val crosshairOpacity: Float = CrosshairSpec.OPACITY_DEFAULT,
    val crosshairOffsetXDp: Int = 0,
    val crosshairOffsetYDp: Int = 0,
    val crosshairOutline: Boolean = true,
    val crosshairDisclosureAccepted: Boolean = false,
    // Player profile (section 5.7)
    val nickname: String = "",
    val region: Region = Region.INDIA,
    val playStyle: PlayStyle = PlayStyle.BALANCED,
    val uid: String = "",
    val uidHidden: Boolean = true,
    // Progress (section 5.9)
    val weeklyGoalMinutes: Int = ProgressCalculator.DEFAULT_WEEKLY_GOAL_MINUTES,
    // Active sensitivity preset; negative ids are the built-in starter profiles.
    val activePresetId: Long = BuiltInPresets.all.first().id,
    // Account Safety manual ticks (section 5.10)
    val safetyOfficialInstall: Boolean = false,
    val safetyLoginSecured: Boolean = false,
    val safetyNoSharedCredentials: Boolean = false,
    val safetyNoThirdPartyTools: Boolean = false,
    // License (section 6). The key and receipt are stored encrypted by SecureStore.
    val encryptedLicenseKey: String = "",
    val encryptedReceipt: String = "",
    val licenseKeyPrefix: String = "",
    val licenseUserLabel: String = "",
    val licenseStatus: String = "",
    val licenseExpiresAt: Long = 0L,
    val licenseDevicesUsed: Int = 0,
    val licenseDevicesMax: Int = 0,
    val lastValidatedAtEpochSeconds: Long = 0L,
) {
    /** Derived, so the overlay never has to recompute defaults. */
    val bubbleSizeClamped: Int get() = OverlayMath.clampBubbleSizeDp(bubbleSizeDp)

    val bubbleOpacity: Float get() = bubbleOpacityPercent.coerceIn(30, 100) / 100f

    val panelOpacity: Float get() = panelOpacityPercent.coerceIn(50, 100) / 100f

    val crosshairVisible: Boolean get() = crosshairEnabled && enabledFunctions

    val regionLabel: String get() = region.label

    companion object {
        val DEFAULT = Settings()
    }
}
