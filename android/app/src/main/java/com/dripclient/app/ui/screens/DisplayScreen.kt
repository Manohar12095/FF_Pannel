package com.dripclient.app.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dripclient.app.AppContainer
import com.dripclient.app.R
import com.dripclient.app.data.settings.AccentColor
import com.dripclient.app.data.settings.Settings
import com.dripclient.app.ui.components.ScreenScaffold
import com.dripclient.app.ui.theme.DripCard
import com.dripclient.app.ui.theme.DripDivider
import com.dripclient.app.ui.theme.DripHelper
import com.dripclient.app.ui.theme.DripRow
import com.dripclient.app.ui.theme.DripSlider
import com.dripclient.app.ui.theme.DripSwitch
import com.dripclient.app.ui.theme.DripColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Display Customization (docs/PRODUCT_SPEC.md 5.6): applied live to the panel and the app. */
@Composable
fun DisplayScreen(container: AppContainer, onBack: () -> Unit) {
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(Settings.DEFAULT)
    val scope = rememberCoroutineScope()

    fun update(block: (Settings) -> Settings) {
        scope.launch { container.settingsRepository.update(block) }
    }

    ScreenScaffold(title = stringResource(R.string.display_title), onBack = onBack) {
        DripHelper(stringResource(R.string.display_helper))

        DripCard {
            ControlLabel(stringResource(R.string.display_accent))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AccentColor.entries.forEach { accent ->
                    val selected = accent == settings.accent
                    Box(
                        Modifier
                            .size(40.dp)
                            .semantics { contentDescription = accent.label }
                            .background(
                                color = Color(accent.argb).copy(alpha = if (selected) 1f else 0.35f),
                                shape = CircleShape,
                            )
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) Color.White else DripColors.Border,
                                shape = CircleShape,
                            )
                            .clickable { update { it.copy(accent = accent) } },
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = settings.accent.label,
                color = DripColors.TextDim,
                fontSize = 11.sp,
            )
        }

        Spacer(Modifier.height(10.dp))
        DripCard {
            Column {
                DripRow(label = stringResource(R.string.display_panel_opacity)) {
                    Text("${settings.panelOpacityPercent}%", color = DripColors.TextDim, fontSize = 12.sp)
                }
                DripSlider(
                    value = settings.panelOpacityPercent.toFloat(),
                    onValueChange = { value ->
                        update { it.copy(panelOpacityPercent = value.roundToInt().coerceIn(50, 100)) }
                    },
                    valueRange = 50f..100f,
                    valueText = "${settings.panelOpacityPercent}%",
                    label = stringResource(R.string.display_panel_opacity),
                )
                DripDivider()
                DripRow(label = stringResource(R.string.display_bubble_opacity)) {
                    Text("${settings.bubbleOpacityPercent}%", color = DripColors.TextDim, fontSize = 12.sp)
                }
                DripSlider(
                    value = settings.bubbleOpacityPercent.toFloat(),
                    onValueChange = { value ->
                        update { it.copy(bubbleOpacityPercent = value.roundToInt().coerceIn(30, 100)) }
                    },
                    valueRange = 30f..100f,
                    valueText = "${settings.bubbleOpacityPercent}%",
                    label = stringResource(R.string.display_bubble_opacity),
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        DripCard {
            Column {
                DripRow(label = stringResource(R.string.display_font_scale)) {
                    Text(
                        "${(settings.fontScale * 100).roundToInt()}%",
                        color = DripColors.TextDim,
                        fontSize = 12.sp,
                    )
                }
                DripSlider(
                    value = settings.fontScale,
                    onValueChange = { value ->
                        update { it.copy(fontScale = (value * 100).roundToInt() / 100f) }
                    },
                    valueRange = 0.85f..1.3f,
                    valueText = "${(settings.fontScale * 100).roundToInt()}%",
                    label = stringResource(R.string.display_font_scale),
                )
                DripDivider()
                DripRow(
                    label = stringResource(R.string.display_reduce_motion),
                    helper = stringResource(R.string.display_reduce_motion_helper),
                ) {
                    DripSwitch(
                        checked = settings.reduceMotion,
                        onCheckedChange = { checked -> update { it.copy(reduceMotion = checked) } },
                        label = stringResource(R.string.display_reduce_motion),
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.display_helper),
            color = DripColors.TextDim,
            fontSize = 11.sp,
            fontWeight = FontWeight.Normal,
            modifier = Modifier.fillMaxWidth().padding(4.dp),
        )
    }
}
