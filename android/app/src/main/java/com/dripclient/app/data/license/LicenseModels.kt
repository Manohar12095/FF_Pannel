package com.dripclient.app.data.license

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What the app knows about the license after the last successful server call.
 * All rules that turn this into a [LicenseState] live in [LicenseRules] and are unit-tested.
 */
data class LicenseSnapshot(
    val keyPrefix: String,
    val userLabel: String?,
    val expiresAtEpochSeconds: Long?,
    val lastServerStatus: String,
    val devicesUsed: Int,
    val devicesMax: Int,
    val lastValidatedAtEpochSeconds: Long,
)

sealed interface LicenseState {
    /** True only when the overlay may run (docs/PRODUCT_SPEC.md 6). */
    val allowsOverlay: Boolean

    /** No usable key: the activation screen is the only route. */
    data class Unlicensed(val reason: String? = null) : LicenseState {
        override val allowsOverlay: Boolean get() = false
    }

    /** Verified within the re-validation window. */
    data class Active(
        val keyPrefix: String,
        val userLabel: String?,
        val expiresAtEpochSeconds: Long?,
        val devicesUsed: Int,
        val devicesMax: Int,
        val lastValidatedAtEpochSeconds: Long,
    ) : LicenseState {
        override val allowsOverlay: Boolean get() = true
    }

    /** Validation is overdue but still inside the 72 h offline grace. */
    data class Grace(
        val keyPrefix: String,
        val userLabel: String?,
        val expiresAtEpochSeconds: Long?,
        val graceUntilEpochSeconds: Long,
    ) : LicenseState {
        override val allowsOverlay: Boolean get() = true
    }

    /** Server said no (disabled, expired, device limit, device not bound). */
    data class Blocked(val code: String) : LicenseState {
        override val allowsOverlay: Boolean get() = false
    }
}

/**
 * Offline grace and re-validation rules (docs/PRODUCT_SPEC.md 6, docs/ARCHITECTURE.md 6).
 */
object LicenseRules {
    const val OFFLINE_GRACE_SECONDS = 72L * 3600L
    const val REVALIDATE_AFTER_SECONDS = 12L * 3600L

    fun needsRevalidation(lastValidatedAtEpochSeconds: Long, nowEpochSeconds: Long): Boolean {
        if (lastValidatedAtEpochSeconds <= 0L) return true
        return nowEpochSeconds - lastValidatedAtEpochSeconds >= REVALIDATE_AFTER_SECONDS
    }

    fun derive(snapshot: LicenseSnapshot?, nowEpochSeconds: Long): LicenseState {
        if (snapshot == null || snapshot.keyPrefix.isBlank()) return LicenseState.Unlicensed()
        when (snapshot.lastServerStatus.uppercase()) {
            "DISABLED" -> return LicenseState.Blocked(LicenseErrorCode.KEY_DISABLED.code)
            "EXPIRED" -> return LicenseState.Blocked(LicenseErrorCode.KEY_EXPIRED.code)
        }
        val expiresAt = snapshot.expiresAtEpochSeconds
        if (expiresAt != null && expiresAt <= nowEpochSeconds) {
            return LicenseState.Blocked(LicenseErrorCode.KEY_EXPIRED.code)
        }
        val lastValidated = snapshot.lastValidatedAtEpochSeconds
        if (lastValidated <= 0L) return LicenseState.Unlicensed()
        val age = nowEpochSeconds - lastValidated
        if (age > OFFLINE_GRACE_SECONDS) {
            return LicenseState.Unlicensed(LicenseErrorCode.GRACE_EXPIRED.code)
        }
        if (age >= REVALIDATE_AFTER_SECONDS) {
            return LicenseState.Grace(
                keyPrefix = snapshot.keyPrefix,
                userLabel = snapshot.userLabel,
                expiresAtEpochSeconds = expiresAt,
                graceUntilEpochSeconds = lastValidated + OFFLINE_GRACE_SECONDS,
            )
        }
        return LicenseState.Active(
            keyPrefix = snapshot.keyPrefix,
            userLabel = snapshot.userLabel,
            expiresAtEpochSeconds = expiresAt,
            devicesUsed = snapshot.devicesUsed,
            devicesMax = snapshot.devicesMax,
            lastValidatedAtEpochSeconds = lastValidated,
        )
    }
}

/** Server error codes from docs/BACKEND_API.md 4 plus client-side failures. */
enum class LicenseErrorCode(val code: String, val httpStatus: Int?) {
    VALIDATION("VALIDATION", 400),
    KEY_INVALID("KEY_INVALID", 404),
    KEY_DISABLED("KEY_DISABLED", 403),
    KEY_EXPIRED("KEY_EXPIRED", 403),
    DEVICE_LIMIT("DEVICE_LIMIT", 403),
    DEVICE_NOT_BOUND("DEVICE_NOT_BOUND", 403),
    RATE_LIMITED("RATE_LIMITED", 429),
    MAINTENANCE("MAINTENANCE", 503),
    NETWORK("NETWORK", null),
    TIMEOUT("TIMEOUT", null),
    SERVER("SERVER", null),
    MALFORMED("MALFORMED", null),
    GRACE_EXPIRED("GRACE_EXPIRED", null);

    companion object {
        fun fromApiCode(code: String?): LicenseErrorCode? =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) }
    }
}

// ---------------------------------------------------------------- wire DTOs

@Serializable
data class LicenseUserDto(
    @SerialName("displayName") val displayName: String? = null,
)

@Serializable
data class LicenseDevicesDto(
    @SerialName("used") val used: Int = 0,
    @SerialName("max") val max: Int = 0,
)

@Serializable
data class LicenseResponseDto(
    @SerialName("status") val status: String,
    @SerialName("keyPrefix") val keyPrefix: String,
    @SerialName("user") val user: LicenseUserDto? = null,
    @SerialName("expiresAt") val expiresAt: Long? = null,
    @SerialName("serverTime") val serverTime: Long,
    @SerialName("devices") val devices: LicenseDevicesDto,
    @SerialName("receipt") val receipt: String,
)

@Serializable
data class LicenseRequestDto(
    @SerialName("key") val key: String,
    @SerialName("deviceId") val deviceId: String,
    @SerialName("deviceLabel") val deviceLabel: String? = null,
    @SerialName("appVersionCode") val appVersionCode: Int,
)

@Serializable
data class DeactivateRequestDto(
    @SerialName("key") val key: String,
    @SerialName("deviceId") val deviceId: String,
)

@Serializable
data class ApiErrorBody(
    @SerialName("code") val code: String = "",
    @SerialName("message") val message: String = "",
)

@Serializable
data class ApiErrorEnvelope(
    @SerialName("error") val error: ApiErrorBody = ApiErrorBody(),
)

@Serializable
data class AppConfigDto(
    @SerialName("minSupportedVersionCode") val minSupportedVersionCode: Int = 1,
    @SerialName("latestVersionCode") val latestVersionCode: Int = 1,
    @SerialName("maintenance") val maintenance: Boolean = false,
    @SerialName("message") val message: String? = null,
)

/** Receipt payload as signed by the backend (docs/BACKEND_API.md 4). */
@Serializable
data class ReceiptPayloadDto(
    @SerialName("keyPrefix") val keyPrefix: String = "",
    @SerialName("deviceHash") val deviceHash: String = "",
    @SerialName("expiresAt") val expiresAt: Long? = null,
    @SerialName("serverTime") val serverTime: Long = 0L,
    @SerialName("status") val status: String = "",
)
