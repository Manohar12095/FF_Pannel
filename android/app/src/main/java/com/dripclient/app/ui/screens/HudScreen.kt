package com.dripclient.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dripclient.app.AppContainer
import com.dripclient.app.R
import com.dripclient.app.data.settings.AutoCollapse
import com.dripclient.app.data.settings.PanelSizePreset
import com.dripclient.app.data.settings.Settings
import com.dripclient.app.domain.OverlayMath
import com.dripclient.app.ui.components.ScreenScaffold
import com.dripclient.app.ui.theme.DripCard
import com.dripclient.app.ui.theme.DripChip
import com.dripclient.app.ui.theme.DripDivider
import com.dripclient.app.ui.theme.DripHelper
import com.dripclient.app.ui.theme.DripRow
import com.dripclient.app.ui.theme.DripSlider
import com.dripclient.app.ui.theme.DripSwitch
import com.dripclient.app.ui.theme.DripColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Custom HUD Settings (docs/PRODUCT_SPEC.md 5.4): DRIP CLIENT's own bubble and panel only. */
@Composable
fun HudScreen(container: AppContainer, onBack: () -> Unit) {
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(Settings.DEFAULT)
    val scope = rememberCoroutineScope()

    fun update(block: (Settings) -> Settings) {
        scope.launch { container.settingsRepository.update(block) }
    }

    ScreenScaffold(title = stringResource(R.string.hud_title), onBack = onBack) {
        DripHelper(stringResource(R.string.hud_helper))

        DripCard {
            Column {
                ControlLabel(stringResource(R.string.hud_panel_size))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PanelSizePreset.entries.forEach { preset ->
                        DripChip(
                            text = preset.label,
                            selected = preset == settings.panelSizePreset,
                            onClick = { update { it.copy(panelSizePreset = preset) } },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                ControlLabel(stringResource(R.string.hud_autocollapse))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AutoCollapse.entries.forEach { option ->
                        DripChip(
                            text = option.label,
                            selected = option == settings.autoCollapse,
                            onClick = { update { it.copy(autoCollapse = option) } },
                        )
                    }
                }
                DripHelper(stringResource(R.string.hud_autocollapse_helper))
            }
        }

        Spacer(Modifier.height(10.dp))
        DripCard {
            Column {
                DripRow(label = stringResource(R.string.hud_snap)) {
                    DripSwitch(
                        checked = settings.snapToEdge,
                        onCheckedChange = { checked -> update { it.copy(snapToEdge = checked) } },
                        label = stringResource(R.string.hud_snap),
                    )
                }
                DripDivider()
                DripRow(label = stringResource(R.string.hud_haptics)) {
                    DripSwitch(
                        checked = settings.haptics,
                        onCheckedChange = { checked -> update { it.copy(haptics = checked) } },
                        label = stringResource(R.string.hud_haptics),
                    )
                }
                DripDivider()
                DripRow(label = stringResource(R.string.hud_remember_position)) {
                    DripSwitch(
                        checked = settings.rememberPosition,
                        onCheckedChange = { checked -> update { it.copy(rememberPosition = checked) } },
                        label = stringResource(R.string.hud_remember_position),
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        DripCard {
            ControlLabel(stringResource(R.string.hud_bubble_size))
            DripSlider(
                value = settings.bubbleSizeDp.toFloat(),
                onValueChange = { value ->
                    update { it.copy(bubbleSizeDp = OverlayMath.clampBubbleSizeDp(value.roundToInt())) }
                },
                valueRange = OverlayMath.BUBBLE_MIN_DP.toFloat()..OverlayMath.BUBBLE_MAX_DP.toFloat(),
                valueText = "${settings.bubbleSizeDp} dp",
                label = stringResource(R.string.hud_bubble_size),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
internal fun ControlLabel(text: String) {
    Text(
        text = text,
        color = DripColors.TextPrimary,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}
