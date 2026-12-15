package com.dripclient.app.ui.screens

import android.app.KeyguardManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.dripclient.app.ui.theme.DripCard
import com.dripclient.app.ui.theme.DripColors
import com.dripclient.app.ui.theme.DripDivider
import com.dripclient.app.ui.theme.DripHelper
import com.dripclient.app.ui.theme.DripRow
import com.dripclient.app.ui.theme.DripSectionTitle
import com.dripclient.app.ui.theme.DripSwitch
import com.dripclient.app.ui.theme.StatusBadge
import kotlinx.coroutines.launch

/**
 * Account Safety Status: a LOCAL checklist (docs/PRODUCT_SPEC.md 5.10, GUARDRAILS wording rules).
 * It is not a ban checker and never contacts the game.
 */
@Composable
fun SafetyScreen(container: AppContainer, onBack: () -> Unit) {
    val context = LocalContext.current
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(Settings.DEFAULT)
    val license by container.licenseRepository.state.collectAsStateWithLifecycle(LicenseState.Unlicensed())
    val scope = rememberCoroutineScope()

    val overlayGranted = remember { OverlayPermission.isGranted(context) }
    val screenLock = remember {
        (context.getSystemService(KeyguardManager::class.java))?.isDeviceSecure == true
    }
    var upToDate by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) {
        val config = container.licenseRepository.appConfig()
        upToDate = config?.let { BuildConfig.VERSION_CODE >= it.latestVersionCode }
    }

    val automatic = listOf(
        stringResource(R.string.safety_overlay) to overlayGranted,
        stringResource(R.string.safety_screenlock) to screenLock,
        stringResource(R.string.safety_license) to license.allowsOverlay,
        stringResource(R.string.safety_uptodate) to (upToDate ?: false),
    )
    val manualCount = listOf(
        settings.safetyOfficialInstall,
        settings.safetyLoginSecured,
        settings.safetyNoSharedCredentials,
        settings.safetyNoThirdPartyTools,
    ).count { it }
    val totalChecked = automatic.count { it.second } + manualCount
    val totalItems = automatic.size + 4
    val allGood = totalChecked == totalItems

    ScreenScaffold(title = stringResource(R.string.safety_title), onBack = onBack) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                stringResource(R.string.safety_score) + " $totalChecked/$totalItems",
                color = DripColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            StatusBadge(
                text = if (allGood) {
                    stringResource(R.string.safety_badge_good)
                } else {
                    stringResource(R.string.safety_badge_review)
                },
                color = if (allGood) DripColors.Success else DripColors.Warning,
            )
        }

        DripSectionTitle(stringResource(R.string.safety_auto))
        DripCard {
            Column {
                automatic.forEachIndexed { index, (label, ok) ->
                    DripRow(label = label) {
                        Text(
                            text = if (ok) stringResource(R.string.on) else stringResource(R.string.off),
                            color = if (ok) DripColors.Success else DripColors.Warning,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (index != automatic.lastIndex) DripDivider()
                }
                if (upToDate == null) {
                    Text(
                        stringResource(R.string.safety_version_unknown),
                        color = DripColors.TextDim,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }

        DripSectionTitle(stringResource(R.string.safety_manual))
        DripCard {
            Column {
                ManualRow(stringResource(R.string.safety_official_install), settings.safetyOfficialInstall) { checked ->
                    scope.launch { container.settingsRepository.update { it.copy(safetyOfficialInstall = checked) } }
                }
                DripDivider()
                ManualRow(stringResource(R.string.safety_login), settings.safetyLoginSecured) { checked ->
                    scope.launch { container.settingsRepository.update { it.copy(safetyLoginSecured = checked) } }
                }
                DripDivider()
                ManualRow(stringResource(R.string.safety_credentials), settings.safetyNoSharedCredentials) { checked ->
                    scope.launch { container.settingsRepository.update { it.copy(safetyNoSharedCredentials = checked) } }
                }
                DripDivider()
                ManualRow(stringResource(R.string.safety_no_tools), settings.safetyNoThirdPartyTools) { checked ->
                    scope.launch { container.settingsRepository.update { it.copy(safetyNoThirdPartyTools = checked) } }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        DripHelper(stringResource(R.string.safety_footer))
    }
}

@Composable
private fun ManualRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    DripRow(label = label) {
        DripSwitch(checked = checked, onCheckedChange = onChange, label = label)
    }
}
