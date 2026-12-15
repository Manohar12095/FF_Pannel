package com.dripclient.app.data.license

import com.dripclient.app.data.settings.Settings
import com.dripclient.app.data.settings.SettingsRepository
import com.dripclient.app.domain.KeyFormat
import com.dripclient.app.util.AppError
import com.dripclient.app.util.AppResult
import com.dripclient.app.util.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Owns the license lifecycle: activate, re-validate, offline grace, sign-out (docs/PRODUCT_SPEC.md 6).
 * The server is always authoritative; the receipt is only a tamper deterrent.
 */
class LicenseRepository(
    private val settings: SettingsRepository,
    private val api: LicenseApi,
    private val secureStore: SecureStore,
    private val verifier: ReceiptVerifier,
    private val clock: Clock,
    private val appVersionCode: Int,
    private val deviceLabel: String,
) {
    private val _state = MutableStateFlow<LicenseState>(LicenseState.Unlicensed())
    val state: StateFlow<LicenseState> = _state.asStateFlow()

    /**
     * False until the stored snapshot has been read at least once. "Not loaded yet" must never be
     * treated as "not licensed": that would flash the activation screen and stop the overlay on a
     * cold start. The UI shows a blank frame and the overlay waits for the first real config.
     */
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _lastError = MutableStateFlow<LicenseErrorCode?>(null)
    val lastError: StateFlow<LicenseErrorCode?> = _lastError.asStateFlow()

    /** Reads the stored snapshot and derives the state. Safe to call on every screen resume. */
    suspend fun refresh() {
        try {
            _state.value = LicenseRules.derive(snapshotOf(settings.current()), clock.nowEpochSeconds())
        } finally {
            _ready.value = true
        }
    }

    /** Used when the very first refresh fails: the UI must leave the loading state anyway. */
    fun markReady() {
        _ready.value = true
    }

    /** Re-validates only when the 12 h window has passed (docs/ARCHITECTURE.md 6). */
    suspend fun revalidateIfNeeded() {
        refresh()
        val current = settings.current()
        if (current.licenseKeyPrefix.isBlank()) return
        if (!LicenseRules.needsRevalidation(current.lastValidatedAtEpochSeconds, clock.nowEpochSeconds())) return
        validateNow()
    }

    /** Returns null on success, otherwise the error to show. */
    suspend fun activate(rawKey: String): LicenseErrorCode? = withContext(Dispatchers.IO) {
        _busy.value = true
        _lastError.value = null
        try {
            val normalized = KeyFormat.normalize(rawKey)
                ?: return@withContext fail(LicenseErrorCode.VALIDATION)
            val deviceId = settings.deviceId()
            val request = LicenseRequestDto(
                key = normalized,
                deviceId = deviceId,
                deviceLabel = deviceLabel,
                appVersionCode = appVersionCode,
            )
            when (val result = api.activate(request)) {
                is AppResult.Err -> return@withContext fail(codeFor(result.error))
                is AppResult.Ok -> {
                    val error = persistResponse(normalized, result.value)
                    if (error != null) return@withContext fail(error)
                    _state.value = LicenseRules.derive(snapshotOf(settings.current()), clock.nowEpochSeconds())
                    if (_state.value !is LicenseState.Active && _state.value !is LicenseState.Grace) {
                        return@withContext fail(LicenseErrorCode.SERVER)
                    }
                    null
                }
            }
        } finally {
            _busy.value = false
        }
    }

    /** Returns null when the license is still usable (including when offline inside the grace window). */
    suspend fun validateNow(): LicenseErrorCode? = withContext(Dispatchers.IO) {
        _busy.value = true
        _lastError.value = null
        try {
            val current = settings.current()
            if (current.licenseKeyPrefix.isBlank()) {
                refresh()
                return@withContext LicenseErrorCode.KEY_INVALID
            }
            val plainKey = secureStore.decrypt(current.encryptedLicenseKey)
            if (plainKey.isNullOrBlank()) {
                clearLicense()
                refresh()
                return@withContext LicenseErrorCode.KEY_INVALID
            }
            val deviceId = settings.deviceId()
            val request = LicenseRequestDto(
                key = plainKey,
                deviceId = deviceId,
                deviceLabel = deviceLabel,
                appVersionCode = appVersionCode,
            )
            when (val result = api.validate(request)) {
                is AppResult.Ok -> {
                    val error = persistResponse(plainKey, result.value)
                    _state.value = LicenseRules.derive(snapshotOf(settings.current()), clock.nowEpochSeconds())
                    error
                }
                is AppResult.Err -> {
                    val code = codeFor(result.error)
                    if (isHardBlock(code)) {
                        markBlocked(code)
                        _state.value = LicenseState.Blocked(code.code)
                    } else {
                        // Offline, timeout, server down, maintenance: stay in the grace window.
                        _state.value = LicenseRules.derive(snapshotOf(settings.current()), clock.nowEpochSeconds())
                    }
                    fail(code)
                }
            }
        } finally {
            _busy.value = false
        }
    }

    /** "Sign out this device": unbinds on the server (best effort), then clears local state. */
    suspend fun signOutThisDevice(): LicenseErrorCode? = withContext(Dispatchers.IO) {
        val current = settings.current()
        val plainKey = secureStore.decrypt(current.encryptedLicenseKey)
        var error: LicenseErrorCode? = null
        if (!plainKey.isNullOrBlank()) {
            val deviceId = settings.deviceId()
            val result = api.deactivate(DeactivateRequestDto(key = plainKey, deviceId = deviceId))
            if (result is AppResult.Err) {
                error = codeFor(result.error)
            }
        }
        clearLicense()
        refresh()
        error
    }

    suspend fun appConfig(): AppConfigDto? = withContext(Dispatchers.IO) {
        when (val result = api.appConfig()) {
            is AppResult.Ok -> result.value
            is AppResult.Err -> null
        }
    }

    // ---------------------------------------------------------------- internals

    private suspend fun persistResponse(plainKey: String, response: LicenseResponseDto): LicenseErrorCode? {
        val payload = verifier.verify(response.receipt, response.keyPrefix)
        if (payload == null) {
            // A receipt that does not verify (or belongs to another key) is not usable.
            return LicenseErrorCode.MALFORMED
        }
        if (payload.status.uppercase() != "ACTIVE") {
            markBlocked(LicenseErrorCode.KEY_DISABLED)
            return LicenseErrorCode.KEY_DISABLED
        }
        val encryptedKey = secureStore.encrypt(plainKey)
        val encryptedReceipt = secureStore.encrypt(response.receipt)
        if (encryptedKey == null || encryptedReceipt == null) return LicenseErrorCode.MALFORMED

        settings.update { s ->
            s.copy(
                encryptedLicenseKey = encryptedKey,
                encryptedReceipt = encryptedReceipt,
                licenseKeyPrefix = response.keyPrefix,
                licenseUserLabel = response.user?.displayName.orEmpty(),
                licenseStatus = response.status.uppercase(),
                licenseExpiresAt = response.expiresAt ?: 0L,
                licenseDevicesUsed = response.devices.used,
                licenseDevicesMax = response.devices.max,
                lastValidatedAtEpochSeconds = response.serverTime,
            )
        }
        return null
    }

    private suspend fun markBlocked(code: LicenseErrorCode) {
        settings.update { s ->
            s.copy(
                licenseStatus = if (code == LicenseErrorCode.KEY_EXPIRED) "EXPIRED" else s.licenseStatus,
            )
        }
    }

    private suspend fun clearLicense() {
        settings.update { s ->
            s.copy(
                encryptedLicenseKey = "",
                encryptedReceipt = "",
                licenseKeyPrefix = "",
                licenseUserLabel = "",
                licenseStatus = "",
                licenseExpiresAt = 0L,
                licenseDevicesUsed = 0,
                licenseDevicesMax = 0,
                lastValidatedAtEpochSeconds = 0L,
            )
        }
        _lastError.value = null
    }

    private suspend fun snapshotOf(current: Settings): LicenseSnapshot? {
        if (current.licenseKeyPrefix.isBlank()) return null
        return LicenseSnapshot(
            keyPrefix = current.licenseKeyPrefix,
            userLabel = current.licenseUserLabel.ifBlank { null },
            expiresAtEpochSeconds = current.licenseExpiresAt.takeIf { it > 0L },
            lastServerStatus = current.licenseStatus,
            devicesUsed = current.licenseDevicesUsed,
            devicesMax = current.licenseDevicesMax,
            lastValidatedAtEpochSeconds = current.lastValidatedAtEpochSeconds,
        )
    }

    private fun isHardBlock(code: LicenseErrorCode): Boolean = when (code) {
        LicenseErrorCode.KEY_INVALID,
        LicenseErrorCode.KEY_DISABLED,
        LicenseErrorCode.KEY_EXPIRED,
        LicenseErrorCode.DEVICE_LIMIT,
        LicenseErrorCode.DEVICE_NOT_BOUND,
        -> true

        else -> false
    }

    private fun codeFor(error: AppError): LicenseErrorCode = when (error) {
        is AppError.Api -> LicenseErrorCode.fromApiCode(error.code) ?: LicenseErrorCode.SERVER
        is AppError.Timeout -> LicenseErrorCode.TIMEOUT
        is AppError.Network -> LicenseErrorCode.NETWORK
        is AppError.Malformed -> LicenseErrorCode.MALFORMED
        is AppError.Server -> if (error.status == 503) LicenseErrorCode.MAINTENANCE else LicenseErrorCode.SERVER
    }

    private fun fail(code: LicenseErrorCode): LicenseErrorCode {
        _lastError.value = code
        return code
    }
}
