package com.dripclient.app.ui

import androidx.annotation.StringRes
import com.dripclient.app.R
import com.dripclient.app.data.license.LicenseErrorCode

/** One place that turns a license error code into user-facing text (no raw codes in the UI). */
@StringRes
fun LicenseErrorCode.messageRes(): Int = when (this) {
    LicenseErrorCode.VALIDATION -> R.string.err_validation
    LicenseErrorCode.KEY_INVALID -> R.string.err_key_invalid
    LicenseErrorCode.KEY_DISABLED -> R.string.err_key_disabled
    LicenseErrorCode.KEY_EXPIRED -> R.string.err_key_expired
    LicenseErrorCode.DEVICE_LIMIT -> R.string.err_device_limit
    LicenseErrorCode.DEVICE_NOT_BOUND -> R.string.err_device_not_bound
    LicenseErrorCode.RATE_LIMITED -> R.string.err_rate_limited
    LicenseErrorCode.MAINTENANCE -> R.string.err_maintenance
    LicenseErrorCode.NETWORK -> R.string.err_network
    LicenseErrorCode.TIMEOUT -> R.string.err_timeout
    LicenseErrorCode.SERVER -> R.string.err_server
    LicenseErrorCode.MALFORMED -> R.string.err_malformed
    LicenseErrorCode.GRACE_EXPIRED -> R.string.err_grace_expired
}
