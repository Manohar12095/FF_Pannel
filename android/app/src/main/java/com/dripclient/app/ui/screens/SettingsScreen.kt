package com.dripclient.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dripclient.app.AppContainer
import com.dripclient.app.BuildConfig
import com.dripclient.app.R
import com.dripclient.app.data.license.LicenseState
import com.dripclient.app.data.settings.Settings
import com.dripclient.app.overlay.OverlayPermission
import com.dripclient.app.ui.components.ScreenScaffold
import com.dripclient.app.ui.nav.Routes
import com.dripclient.app.ui.theme.DripCard
import com.dripclient.app.ui.theme.DripColors
import com.dripclient.app.ui.theme.DripDivider
import com.dripclient.app.ui.theme.DripHelper
import com.dripclient.app.ui.theme.DripRow
import com.dripclient.app.ui.theme.DripSectionTitle
import com.dripclient.app.ui.theme.LocalDripAccent
import com.dripclient.app.ui.theme.NeonButton
import com.dripclient.app.ui.theme.NeonButtonStyle
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** Settings: permissions, license, about (docs/PRODUCT_SPEC.md 7). */
@Composable
fun SettingsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
) {
    val context = LocalContext.current
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(Settings.DEFAULT)
    val license by container.licenseRepository.state.collectAsStateWithLifecycle(LicenseState.Unlicensed())
    val scope = rememberCoroutineScope()
    var showSignOut by rememberSaveable { mutableStateOf(false) }
    var overlayGranted by remember { mutableStateOf(OverlayPermission.isGranted(context)) }
    var notifications by remember { mutableStateOf(OverlayPermission.canPostNotifications(context)) }

    ScreenScaffold(title = stringResource(R.string.settings_title), onBack = onBack) {
        DripSectionTitle(stringResource(R.string.settings_permissions))
        DripCard {
            Column {
                PermissionRow(
                    label = stringResource(R.string.settings_overlay_permission),
                    granted = overlayGranted,
                    onOpen = {
                        OverlayPermission.openOverlaySettings(context)
                        overlayGranted = OverlayPermission.isGranted(context)
                    },
                )
                DripDivider()
                PermissionRow(
                    label = stringResource(R.string.settings_notification_permission),
                    granted = notifications,
                    onOpen = {
                        OverlayPermission.openNotificationSettings(context)
                        notifications = OverlayPermission.canPostNotifications(context)
                    },
                )
            }
        }

        DripSectionTitle(stringResource(R.string.settings_license))
        DripCard {
            Column {
                InfoRow(stringResource(R.string.settings_license_status), licenseLabel(license))
                InfoRow(
                    stringResource(R.string.settings_license_expiry),
                    when (val state = license) {
                        is LicenseState.Active -> state.expiresAtEpochSeconds?.let {
                            DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it * 1000L))
                        } ?: stringResource(R.string.settings_no_expiry)
                        is LicenseState.Grace -> DateFormat.getDateInstance(DateFormat.MEDIUM)
                            .format(Date(state.graceUntilEpochSeconds * 1000L))
                        else -> stringResource(R.string.settings_no_expiry)
                    },
                )
                InfoRow(
                    stringResource(R.string.settings_license_user),
                    settings.licenseUserLabel.ifBlank { settings.licenseKeyPrefix.ifBlank { "—" } },
                )
                InfoRow(
                    stringResource(R.string.settings_license_devices),
                    if (settings.licenseDevicesMax > 0) {
                        "${settings.licenseDevicesUsed} / ${settings.licenseDevicesMax}"
                    } else {
                        "—"
                    },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeonButton(
                text = stringResource(R.string.settings_sign_out),
                onClick = { showSignOut = true },
                style = NeonButtonStyle.Outlined,
                modifier = Modifier.weight(1f),
                height = 40,
            )
            NeonButton(
                text = stringResource(R.string.action_retry),
                onClick = { scope.launch { container.licenseRepository.validateNow() } },
                style = NeonButtonStyle.Outlined,
                modifier = Modifier.weight(1f),
                height = 40,
            )
        }

        DripSectionTitle(stringResource(R.string.settings_help))
        DripCard {
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NeonButton(
                        text = stringResource(R.string.help_title),
                        onClick = { onNavigate(Routes.HELP) },
                        style = NeonButtonStyle.Outlined,
                        modifier = Modifier.weight(1f),
                        height = 40,
                    )
                    NeonButton(
                        text = stringResource(R.string.help_open_app_settings),
                        onClick = { OverlayPermission.openAppDetails(context) },
                        style = NeonButtonStyle.Outlined,
                        modifier = Modifier.weight(1f),
                        height = 40,
                    )
                }
                DripHelper(stringResource(R.string.help_device_note))
            }
        }

        DripSectionTitle(stringResource(R.string.settings_about))
        DripCard {
            Column {
                Text(
                    stringResource(R.string.settings_about_body),
                    color = DripColors.TextDim,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "${stringResource(R.string.settings_version)} ${BuildConfig.VERSION_NAME}",
                    color = DripColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        DripHelper(stringResource(R.string.home_companion_note))
    }

    if (showSignOut) {
        AlertDialog(
            onDismissRequest = { showSignOut = false },
            containerColor = DripColors.Surface,
            title = { Text(stringResource(R.string.settings_sign_out), color = DripColors.TextPrimary) },
            text = { Text(stringResource(R.string.settings_sign_out_confirm), color = DripColors.TextDim) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOut = false
                        scope.launch { container.licenseRepository.signOutThisDevice() }
                    },
                ) { Text(stringResource(R.string.settings_sign_out), color = DripColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { showSignOut = false }) {
                    Text(stringResource(R.string.action_cancel), color = DripColors.TextDim)
                }
            },
        )
    }
}

@Composable
private fun PermissionRow(label: String, granted: Boolean, onOpen: () -> Unit) {
    DripRow(label = label) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(
                text = if (granted) {
                    stringResource(R.string.settings_granted)
                } else {
                    stringResource(R.string.settings_not_granted)
                },
                color = if (granted) DripColors.Success else DripColors.Warning,
                fontSize = 11.sp,
            )
            Spacer(Modifier.padding(start = 6.dp))
            TextButton(onClick = onOpen) {
                Text(stringResource(R.string.settings_open), color = LocalDripAccent.current, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = DripColors.TextDim, fontSize = 12.sp)
        Text(value, color = DripColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun licenseLabel(state: LicenseState): String = when (state) {
    is LicenseState.Active -> stringResource(R.string.home_status_active)
    is LicenseState.Grace -> stringResource(R.string.home_status_grace)
    is LicenseState.Blocked -> stringResource(R.string.home_status_blocked)
    is LicenseState.Unlicensed -> stringResource(R.string.home_status_unlicensed)
}

@Suppress("unused")
private fun shareIntent(payload: String): Intent = Intent(Intent.ACTION_SEND).apply {
    type = "text/plain"
    putExtra(Intent.EXTRA_TEXT, payload)
}
