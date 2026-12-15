package com.dripclient.app.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.dripclient.app.domain.CrosshairSpec
import com.dripclient.app.domain.CrosshairStyle
import com.dripclient.app.domain.OverlayMath
import com.dripclient.app.domain.ProgressCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Typed DataStore-backed settings. Every read is coerced, so out-of-range values can never reach the UI.
 * Writes go through [update]; DataStore edits are atomic.
 */
class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    val settings: Flow<Settings> = dataStore.data
        .map { it.toSettings() }
        .distinctUntilChanged()

    suspend fun current(): Settings = settings.first()

    suspend fun update(transform: (Settings) -> Settings) {
        dataStore.edit { prefs ->
            val next = transform(prefs.toSettings())
            write(prefs, next)
        }
    }

    /** Random UUIDv4 created on first launch; not a hardware identifier (docs/ARCHITECTURE.md 6). */
    suspend fun deviceId(): String {
        var existing: String? = null
        dataStore.edit { prefs ->
            existing = prefs[KEY_DEVICE_ID]
            if (existing.isNullOrBlank()) {
                val created = UUID.randomUUID().toString()
                prefs[KEY_DEVICE_ID] = created
                existing = created
            }
        }
        return existing ?: UUID.randomUUID().toString()
    }

    // ---------------------------------------------------------------- mapping

    private fun Preferences.toSettings(): Settings {
        val defaults = Settings.DEFAULT
        return Settings(
            enabledFunctions = this[KEY_ENABLED_FUNCTIONS] ?: defaults.enabledFunctions,
            panelSizePreset = enumOr(this[KEY_PANEL_SIZE_PRESET], defaults.panelSizePreset),
            snapToEdge = this[KEY_SNAP_TO_EDGE] ?: defaults.snapToEdge,
            haptics = this[KEY_HAPTICS] ?: defaults.haptics,
            autoCollapse = enumOr(this[KEY_AUTO_COLLAPSE], defaults.autoCollapse),
            bubbleSizeDp = OverlayMath.clampBubbleSizeDp(this[KEY_BUBBLE_SIZE_DP] ?: defaults.bubbleSizeDp),
            rememberPosition = this[KEY_REMEMBER_POSITION] ?: defaults.rememberPosition,
            bubbleOpacityPercent = (this[KEY_BUBBLE_OPACITY] ?: defaults.bubbleOpacityPercent).coerceIn(30, 100),
            panelOpacityPercent = (this[KEY_PANEL_OPACITY] ?: defaults.panelOpacityPercent).coerceIn(50, 100),
            accent = enumOr(this[KEY_ACCENT], defaults.accent),
            fontScale = (this[KEY_FONT_SCALE] ?: defaults.fontScale).coerceIn(0.85f, 1.3f),
            reduceMotion = this[KEY_REDUCE_MOTION] ?: defaults.reduceMotion,
            crosshairEnabled = this[KEY_CROSSHAIR_ENABLED] ?: defaults.crosshairEnabled,
            crosshairStyle = enumOr(this[KEY_CROSSHAIR_STYLE], defaults.crosshairStyle),
            crosshairSizeDp = CrosshairSpec.clampSize(this[KEY_CROSSHAIR_SIZE] ?: defaults.crosshairSizeDp),
            crosshairThicknessDp = CrosshairSpec.clampThickness(
                this[KEY_CROSSHAIR_THICKNESS] ?: defaults.crosshairThicknessDp,
            ),
            crosshairGapDp = CrosshairSpec.clampGap(this[KEY_CROSSHAIR_GAP] ?: defaults.crosshairGapDp),
            crosshairColor = this[KEY_CROSSHAIR_COLOR] ?: defaults.crosshairColor,
            crosshairOpacity = CrosshairSpec.clampOpacity(this[KEY_CROSSHAIR_OPACITY] ?: defaults.crosshairOpacity),
            crosshairOffsetXDp = CrosshairSpec.clampOffset(this[KEY_CROSSHAIR_OFFSET_X] ?: 0),
            crosshairOffsetYDp = CrosshairSpec.clampOffset(this[KEY_CROSSHAIR_OFFSET_Y] ?: 0),
            crosshairOutline = this[KEY_CROSSHAIR_OUTLINE] ?: defaults.crosshairOutline,
            crosshairDisclosureAccepted = this[KEY_CROSSHAIR_DISCLOSURE] ?: false,
            nickname = (this[KEY_NICKNAME] ?: defaults.nickname).take(20),
            region = enumOr(this[KEY_REGION], defaults.region),
            playStyle = enumOr(this[KEY_PLAY_STYLE], defaults.playStyle),
            uid = (this[KEY_UID] ?: defaults.uid).take(12),
            uidHidden = this[KEY_UID_HIDDEN] ?: defaults.uidHidden,
            weeklyGoalMinutes = (this[KEY_WEEKLY_GOAL] ?: defaults.weeklyGoalMinutes).coerceIn(5, 600),
            activePresetId = this[KEY_ACTIVE_PRESET] ?: defaults.activePresetId,
            safetyOfficialInstall = this[KEY_SAFETY_OFFICIAL] ?: false,
            safetyLoginSecured = this[KEY_SAFETY_LOGIN] ?: false,
            safetyNoSharedCredentials = this[KEY_SAFETY_CREDENTIALS] ?: false,
            safetyNoThirdPartyTools = this[KEY_SAFETY_THIRD_PARTY] ?: false,
            encryptedLicenseKey = this[KEY_LICENSE_KEY] ?: "",
            encryptedReceipt = this[KEY_LICENSE_RECEIPT] ?: "",
            licenseKeyPrefix = this[KEY_LICENSE_PREFIX] ?: "",
            licenseUserLabel = this[KEY_LICENSE_USER] ?: "",
            licenseStatus = this[KEY_LICENSE_STATUS] ?: "",
            licenseExpiresAt = this[KEY_LICENSE_EXPIRES] ?: 0L,
            licenseDevicesUsed = this[KEY_LICENSE_DEVICES_USED] ?: 0,
            licenseDevicesMax = this[KEY_LICENSE_DEVICES_MAX] ?: 0,
            lastValidatedAtEpochSeconds = this[KEY_LAST_VALIDATED] ?: 0L,
        )
    }

    private fun write(prefs: MutablePreferences, next: Settings) {
        prefs[KEY_ENABLED_FUNCTIONS] = next.enabledFunctions
        prefs[KEY_PANEL_SIZE_PRESET] = next.panelSizePreset.name
        prefs[KEY_SNAP_TO_EDGE] = next.snapToEdge
        prefs[KEY_HAPTICS] = next.haptics
        prefs[KEY_AUTO_COLLAPSE] = next.autoCollapse.name
        prefs[KEY_BUBBLE_SIZE_DP] = OverlayMath.clampBubbleSizeDp(next.bubbleSizeDp)
        prefs[KEY_REMEMBER_POSITION] = next.rememberPosition
        prefs[KEY_BUBBLE_OPACITY] = next.bubbleOpacityPercent.coerceIn(30, 100)
        prefs[KEY_PANEL_OPACITY] = next.panelOpacityPercent.coerceIn(50, 100)
        prefs[KEY_ACCENT] = next.accent.name
        prefs[KEY_FONT_SCALE] = next.fontScale.coerceIn(0.85f, 1.3f)
        prefs[KEY_REDUCE_MOTION] = next.reduceMotion
        prefs[KEY_CROSSHAIR_ENABLED] = next.crosshairEnabled
        prefs[KEY_CROSSHAIR_STYLE] = next.crosshairStyle.name
        prefs[KEY_CROSSHAIR_SIZE] = CrosshairSpec.clampSize(next.crosshairSizeDp)
        prefs[KEY_CROSSHAIR_THICKNESS] = CrosshairSpec.clampThickness(next.crosshairThicknessDp)
        prefs[KEY_CROSSHAIR_GAP] = CrosshairSpec.clampGap(next.crosshairGapDp)
        prefs[KEY_CROSSHAIR_COLOR] = next.crosshairColor
        prefs[KEY_CROSSHAIR_OPACITY] = CrosshairSpec.clampOpacity(next.crosshairOpacity)
        prefs[KEY_CROSSHAIR_OFFSET_X] = CrosshairSpec.clampOffset(next.crosshairOffsetXDp)
        prefs[KEY_CROSSHAIR_OFFSET_Y] = CrosshairSpec.clampOffset(next.crosshairOffsetYDp)
        prefs[KEY_CROSSHAIR_OUTLINE] = next.crosshairOutline
        prefs[KEY_CROSSHAIR_DISCLOSURE] = next.crosshairDisclosureAccepted
        prefs[KEY_NICKNAME] = next.nickname.take(20)
        prefs[KEY_REGION] = next.region.name
        prefs[KEY_PLAY_STYLE] = next.playStyle.name
        prefs[KEY_UID] = next.uid.take(12)
        prefs[KEY_UID_HIDDEN] = next.uidHidden
        prefs[KEY_WEEKLY_GOAL] = next.weeklyGoalMinutes.coerceIn(5, 600)
        prefs[KEY_ACTIVE_PRESET] = next.activePresetId
        prefs[KEY_SAFETY_OFFICIAL] = next.safetyOfficialInstall
        prefs[KEY_SAFETY_LOGIN] = next.safetyLoginSecured
        prefs[KEY_SAFETY_CREDENTIALS] = next.safetyNoSharedCredentials
        prefs[KEY_SAFETY_THIRD_PARTY] = next.safetyNoThirdPartyTools
        prefs[KEY_LICENSE_KEY] = next.encryptedLicenseKey
        prefs[KEY_LICENSE_RECEIPT] = next.encryptedReceipt
        prefs[KEY_LICENSE_PREFIX] = next.licenseKeyPrefix
        prefs[KEY_LICENSE_USER] = next.licenseUserLabel
        prefs[KEY_LICENSE_STATUS] = next.licenseStatus
        prefs[KEY_LICENSE_EXPIRES] = next.licenseExpiresAt
        prefs[KEY_LICENSE_DEVICES_USED] = next.licenseDevicesUsed
        prefs[KEY_LICENSE_DEVICES_MAX] = next.licenseDevicesMax
        prefs[KEY_LAST_VALIDATED] = next.lastValidatedAtEpochSeconds
    }

    private inline fun <reified T : Enum<T>> enumOr(name: String?, fallback: T): T =
        name?.let { value -> enumValues<T>().firstOrNull { it.name == value } } ?: fallback

    private companion object {
        val KEY_ENABLED_FUNCTIONS = booleanPreferencesKey("enabled_functions")
        val KEY_PANEL_SIZE_PRESET = stringPreferencesKey("panel_size_preset")
        val KEY_SNAP_TO_EDGE = booleanPreferencesKey("snap_to_edge")
        val KEY_HAPTICS = booleanPreferencesKey("haptics")
        val KEY_AUTO_COLLAPSE = stringPreferencesKey("auto_collapse")
        val KEY_BUBBLE_SIZE_DP = intPreferencesKey("bubble_size_dp")
        val KEY_REMEMBER_POSITION = booleanPreferencesKey("remember_position")
        val KEY_BUBBLE_OPACITY = intPreferencesKey("bubble_opacity")
        val KEY_PANEL_OPACITY = intPreferencesKey("panel_opacity")
        val KEY_ACCENT = stringPreferencesKey("accent")
        val KEY_FONT_SCALE = floatPreferencesKey("font_scale")
        val KEY_REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val KEY_CROSSHAIR_ENABLED = booleanPreferencesKey("crosshair_enabled")
        val KEY_CROSSHAIR_STYLE = stringPreferencesKey("crosshair_style")
        val KEY_CROSSHAIR_SIZE = intPreferencesKey("crosshair_size")
        val KEY_CROSSHAIR_THICKNESS = intPreferencesKey("crosshair_thickness")
        val KEY_CROSSHAIR_GAP = intPreferencesKey("crosshair_gap")
        val KEY_CROSSHAIR_COLOR = intPreferencesKey("crosshair_color")
        val KEY_CROSSHAIR_OPACITY = floatPreferencesKey("crosshair_opacity")
        val KEY_CROSSHAIR_OFFSET_X = intPreferencesKey("crosshair_offset_x")
        val KEY_CROSSHAIR_OFFSET_Y = intPreferencesKey("crosshair_offset_y")
        val KEY_CROSSHAIR_OUTLINE = booleanPreferencesKey("crosshair_outline")
        val KEY_CROSSHAIR_DISCLOSURE = booleanPreferencesKey("crosshair_disclosure")
        val KEY_NICKNAME = stringPreferencesKey("nickname")
        val KEY_REGION = stringPreferencesKey("region")
        val KEY_PLAY_STYLE = stringPreferencesKey("play_style")
        val KEY_UID = stringPreferencesKey("uid")
        val KEY_UID_HIDDEN = booleanPreferencesKey("uid_hidden")
        val KEY_WEEKLY_GOAL = intPreferencesKey("weekly_goal")
        val KEY_ACTIVE_PRESET = longPreferencesKey("active_preset")
        val KEY_SAFETY_OFFICIAL = booleanPreferencesKey("safety_official")
        val KEY_SAFETY_LOGIN = booleanPreferencesKey("safety_login")
        val KEY_SAFETY_CREDENTIALS = booleanPreferencesKey("safety_credentials")
        val KEY_SAFETY_THIRD_PARTY = booleanPreferencesKey("safety_third_party")
        val KEY_LICENSE_KEY = stringPreferencesKey("license_key_enc")
        val KEY_LICENSE_RECEIPT = stringPreferencesKey("license_receipt_enc")
        val KEY_LICENSE_PREFIX = stringPreferencesKey("license_prefix")
        val KEY_LICENSE_USER = stringPreferencesKey("license_user")
        val KEY_LICENSE_STATUS = stringPreferencesKey("license_status")
        val KEY_LICENSE_EXPIRES = longPreferencesKey("license_expires")
        val KEY_LICENSE_DEVICES_USED = intPreferencesKey("license_devices_used")
        val KEY_LICENSE_DEVICES_MAX = intPreferencesKey("license_devices_max")
        val KEY_LAST_VALIDATED = longPreferencesKey("license_last_validated")
        val KEY_DEVICE_ID = stringPreferencesKey("device_id")
    }
}
