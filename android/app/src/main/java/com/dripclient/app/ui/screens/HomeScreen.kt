package com.dripclient.app.ui.screens

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dripclient.app.AppContainer
import com.dripclient.app.R
import com.dripclient.app.data.license.LicenseState
import com.dripclient.app.data.settings.Settings
import com.dripclient.app.domain.BuiltInPresets
import com.dripclient.app.domain.ProgressCalculator
import com.dripclient.app.domain.ProgressSnapshot
import com.dripclient.app.domain.SensitivityPreset
import com.dripclient.app.overlay.OverlayPermission
import com.dripclient.app.overlay.OverlayService
import com.dripclient.app.ui.components.ScreenScaffold
import com.dripclient.app.ui.theme.DripCard
import com.dripclient.app.ui.theme.DripHelper
import com.dripclient.app.ui.theme.NeonButton
import com.dripclient.app.ui.theme.NeonButtonStyle
import com.dripclient.app.ui.theme.StatusBadge
import com.dripclient.app.ui.nav.Routes
import com.dripclient.app.ui.theme.DripColors
import com.dripclient.app.ui.theme.LocalDripAccent
import java.text.DateFormat
import java.util.Date

/**
 * Home: license + overlay status, quick access to every feature screen.
 */
@Composable
fun HomeScreen(
    container: AppContainer,
    onNavigate: (String) -> Unit,
) {
    val context = LocalContext.current
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(Settings.DEFAULT)
    val license by container.licenseRepository.state.collectAsStateWithLifecycle(LicenseState.Unlicensed())
    val sessions by container.trainingRepository.observePoints().collectAsStateWithLifecycle(emptyList())
    val lessons by container.lessonRepository.observePoints().collectAsStateWithLifecycle(emptyList())
    val presets by container.presetRepository.observeAll().collectAsStateWithLifecycle(emptyList())

    val snapshot: ProgressSnapshot = remember(sessions, lessons, settings.weeklyGoalMinutes) {
        ProgressCalculator.snapshot(
            sessions = sessions,
            lessons = lessons,
            nowEpochSeconds = container.clock.nowEpochSeconds(),
            zone = container.clock.zone(),
            weeklyGoalMinutes = settings.weeklyGoalMinutes,
        )
    }
    val activePreset: SensitivityPreset? = presets.firstOrNull { it.isActive }
        ?: BuiltInPresets.find(settings.activePresetId)

    var overlayRunning by remember { mutableStateOf(OverlayService.isRunning) }
    var overlayGranted by remember { mutableStateOf(OverlayPermission.isGranted(context)) }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    ScreenScaffold(title = stringResource(R.string.panel_header)) {
        StatusCard(
            license = license,
            overlayRunning = overlayRunning,
            overlayGranted = overlayGranted,
            onStartOverlay = {
                overlayGranted = OverlayPermission.isGranted(context)
                if (!overlayGranted) {
                    OverlayPermission.openOverlaySettings(context)
                } else {
                    requestNotificationsIfNeeded(context, notificationLauncher::launch)
                    OverlayService.start(context)
                    overlayRunning = OverlayService.isRunning
                }
            },
            onStopOverlay = {
                OverlayService.stop(context)
                overlayRunning = false
            },
            onOpenSettings = { onNavigate(Routes.SETTINGS) },
        )

        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniStat(
                label = stringResource(R.string.home_streak),
                value = snapshot.streakDays.toString(),
                modifier = Modifier.weight(1f),
            )
            MiniStat(
                label = stringResource(R.string.home_level),
                value = snapshot.level.toString(),
                modifier = Modifier.weight(1f),
            )
            MiniStat(
                label = stringResource(R.string.home_active_preset),
                value = activePreset?.name ?: stringResource(R.string.panel_no_preset),
                modifier = Modifier.weight(1.4f),
            )
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.home_quick_actions).uppercase(),
            color = LocalDripAccent.current,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
        )
        Spacer(Modifier.height(8.dp))

        val entries = listOf(
            Feature(R.string.panel_sensitivity_presets, Routes.PRESETS),
            Feature(R.string.panel_aim_training, Routes.TRAINING),
            Feature(R.string.panel_headshot_guide, Routes.GUIDE),
            Feature(R.string.panel_hud, Routes.HUD),
            Feature(R.string.panel_crosshair, Routes.CROSSHAIR),
            Feature(R.string.panel_display, Routes.DISPLAY),
            Feature(R.string.panel_profile, Routes.PROFILE),
            Feature(R.string.panel_matches, Routes.MATCHES),
            Feature(R.string.panel_progress, Routes.PROGRESS),
            Feature(R.string.panel_safety, Routes.SAFETY),
        )
        entries.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { feature ->
                    FeatureTile(
                        title = stringResource(feature.titleRes),
                        onClick = { onNavigate(feature.route) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
        }

        Spacer(Modifier.height(10.dp))
        DripHelper(stringResource(R.string.home_helper_reference))
        DripHelper(stringResource(R.string.home_companion_note))
    }
}

private data class Feature(val titleRes: Int, val route: String)

@Composable
private fun StatusCard(
    license: LicenseState,
    overlayRunning: Boolean,
    overlayGranted: Boolean,
    onStartOverlay: () -> Unit,
    onStopOverlay: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    DripCard {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.home_subtitle).uppercase(),
                    color = DripColors.TextDim,
                    fontSize = 11.sp,
                    letterSpacing = 1.sp,
                    modifier = Modifier.weight(1f),
                )
                val (badge, color) = when (license) {
                    is LicenseState.Active -> stringResource(R.string.home_status_active) to DripColors.Success
                    is LicenseState.Grace -> stringResource(R.string.home_status_grace) to DripColors.Warning
                    is LicenseState.Blocked -> stringResource(R.string.home_status_blocked) to DripColors.Danger
                    is LicenseState.Unlicensed -> stringResource(R.string.home_status_unlicensed) to DripColors.TextDim
                }
                StatusBadge(text = badge, color = color)
            }
            Spacer(Modifier.height(6.dp))
            val detail = when (license) {
                is LicenseState.Active -> license.expiresAtEpochSeconds?.let {
                    DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it * 1000L))
                } ?: stringResource(R.string.settings_no_expiry)

                is LicenseState.Grace -> stringResource(
                    R.string.settings_grace_until,
                    DateFormat.getDateInstance(DateFormat.MEDIUM)
                        .format(Date(license.graceUntilEpochSeconds * 1000L)),
                )

                is LicenseState.Blocked -> stringResource(R.string.home_status_blocked)
                is LicenseState.Unlicensed -> stringResource(R.string.home_status_unlicensed)
            }
            Text(detail, color = DripColors.TextDim, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (overlayRunning) {
                    NeonButton(
                        text = stringResource(R.string.home_stop_overlay),
                        onClick = onStopOverlay,
                        style = NeonButtonStyle.Outlined,
                        height = 40,
                    )
                } else {
                    NeonButton(
                        text = if (overlayGranted) {
                            stringResource(R.string.home_start_overlay)
                        } else {
                            stringResource(R.string.home_grant_permission)
                        },
                        onClick = onStartOverlay,
                        height = 40,
                        enabled = license.allowsOverlay || !overlayGranted,
                    )
                }
                NeonButton(
                    text = stringResource(R.string.settings_title),
                    onClick = onOpenSettings,
                    style = NeonButtonStyle.Outlined,
                    height = 40,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (overlayRunning) {
                    stringResource(R.string.home_overlay_running)
                } else {
                    stringResource(R.string.home_overlay_stopped)
                },
                color = if (overlayRunning) DripColors.Success else DripColors.TextDim,
                fontSize = 11.sp,
            )
            if (!overlayGranted) {
                Text(
                    stringResource(R.string.home_overlay_permission_missing),
                    color = DripColors.Warning,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier
            .clip(shape)
            .background(DripColors.Surface)
            .border(1.dp, DripColors.Border, shape)
            .padding(10.dp),
    ) {
        Text(label, color = DripColors.TextDim, fontSize = 10.sp, maxLines = 1)
        Text(
            value,
            color = DripColors.TextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

@Composable
private fun FeatureTile(title: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier
            .height(56.dp)
            .clip(shape)
            .background(DripColors.Surface)
            .border(1.dp, DripColors.Border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(title, color = DripColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
    }
}

/** Android 13+: ask for POST_NOTIFICATIONS once; the overlay still works when it is denied. */
private fun requestNotificationsIfNeeded(context: Context, request: (String) -> Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !OverlayPermission.canPostNotifications(context)) {
        request(Manifest.permission.POST_NOTIFICATIONS)
    }
}
