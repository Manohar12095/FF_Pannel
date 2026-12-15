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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dripclient.app.AppContainer
import com.dripclient.app.R
import com.dripclient.app.data.settings.Settings
import com.dripclient.app.domain.CrosshairSpec
import com.dripclient.app.domain.CrosshairStyle
import com.dripclient.app.ui.components.CrosshairPreview
import com.dripclient.app.ui.components.DripTextField
import com.dripclient.app.ui.components.ScreenScaffold
import com.dripclient.app.ui.theme.DripCard
import com.dripclient.app.ui.theme.DripChip
import com.dripclient.app.ui.theme.DripDivider
import com.dripclient.app.ui.theme.DripHelper
import com.dripclient.app.ui.theme.DripRow
import com.dripclient.app.ui.theme.DripSlider
import com.dripclient.app.ui.theme.DripSwitch
import com.dripclient.app.ui.theme.DripColors
import com.dripclient.app.ui.theme.LocalDripAccent
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Custom Crosshair (docs/PRODUCT_SPEC.md 5.5). Default OFF, first-enable disclosure, opacity hard capped at 0.8.
 * Every value is coerced through [CrosshairSpec] before it reaches the overlay window.
 */
@Composable
fun CrosshairScreen(container: AppContainer, onBack: () -> Unit) {
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(Settings.DEFAULT)
    val scope = rememberCoroutineScope()

    var showDisclosure by rememberSaveable { mutableStateOf(false) }
    var customOpen by rememberSaveable { mutableStateOf(false) }
    var hexText by rememberSaveable { mutableStateOf(CrosshairSpec.toHex(settings.crosshairColor)) }
    var hexError by remember { mutableStateOf(false) }

    fun update(block: (Settings) -> Settings) {
        scope.launch { container.settingsRepository.update(block) }
    }

    ScreenScaffold(title = stringResource(R.string.crosshair_title), onBack = onBack) {
        DripCard {
            Column {
                DripRow(
                    label = stringResource(R.string.crosshair_enable),
                    helper = stringResource(R.string.crosshair_needs_overlay),
                ) {
                    DripSwitch(
                        checked = settings.crosshairEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && !settings.crosshairDisclosureAccepted) {
                                showDisclosure = true
                            } else {
                                update { it.copy(crosshairEnabled = enabled) }
                            }
                        },
                        label = stringResource(R.string.crosshair_enable),
                    )
                }
                DripDivider()
                CrosshairPreview(
                    style = settings.crosshairStyle,
                    sizeDp = settings.crosshairSizeDp,
                    thicknessDp = settings.crosshairThicknessDp,
                    gapDp = settings.crosshairGapDp,
                    colorArgb = settings.crosshairColor,
                    outline = settings.crosshairOutline,
                    opacity = settings.crosshairOpacity,
                )
                Text(
                    text = stringResource(R.string.crosshair_preview),
                    color = DripColors.TextDim,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        DripCard {
            Column {
                ControlLabel(stringResource(R.string.crosshair_style))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CrosshairStyle.entries.forEach { style ->
                        DripChip(
                            text = style.label,
                            selected = style == settings.crosshairStyle,
                            onClick = { update { it.copy(crosshairStyle = style) } },
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                DripSlider(
                    value = settings.crosshairSizeDp.toFloat(),
                    onValueChange = { value ->
                        update { it.copy(crosshairSizeDp = CrosshairSpec.clampSize(value.roundToInt())) }
                    },
                    valueRange = CrosshairSpec.SIZE_MIN_DP.toFloat()..CrosshairSpec.SIZE_MAX_DP.toFloat(),
                    valueText = "${settings.crosshairSizeDp} dp",
                    label = stringResource(R.string.crosshair_size),
                )
                DripSlider(
                    value = settings.crosshairThicknessDp.toFloat(),
                    onValueChange = { value ->
                        update { it.copy(crosshairThicknessDp = CrosshairSpec.clampThickness(value.roundToInt())) }
                    },
                    valueRange = CrosshairSpec.THICKNESS_MIN_DP.toFloat()..CrosshairSpec.THICKNESS_MAX_DP.toFloat(),
                    valueText = "${settings.crosshairThicknessDp} dp",
                    label = stringResource(R.string.crosshair_thickness),
                )
                DripSlider(
                    value = settings.crosshairGapDp.toFloat(),
                    onValueChange = { value ->
                        update { it.copy(crosshairGapDp = CrosshairSpec.clampGap(value.roundToInt())) }
                    },
                    valueRange = CrosshairSpec.GAP_MIN_DP.toFloat()..CrosshairSpec.GAP_MAX_DP.toFloat(),
                    valueText = "${settings.crosshairGapDp} dp",
                    label = stringResource(R.string.crosshair_gap),
                )
                DripSlider(
                    value = settings.crosshairOpacity,
                    onValueChange = { value ->
                        update { it.copy(crosshairOpacity = CrosshairSpec.clampOpacity(value)) }
                    },
                    valueRange = CrosshairSpec.OPACITY_MIN..CrosshairSpec.OPACITY_MAX,
                    valueText = "${(settings.crosshairOpacity * 100).roundToInt()}%",
                    label = stringResource(R.string.crosshair_opacity),
                )
                DripHelper(stringResource(R.string.crosshair_opacity_cap))
                DripSlider(
                    value = settings.crosshairOffsetXDp.toFloat(),
                    onValueChange = { value ->
                        update { it.copy(crosshairOffsetXDp = CrosshairSpec.clampOffset(value.roundToInt())) }
                    },
                    valueRange = CrosshairSpec.OFFSET_MIN_DP.toFloat()..CrosshairSpec.OFFSET_MAX_DP.toFloat(),
                    valueText = "${settings.crosshairOffsetXDp} dp",
                    label = stringResource(R.string.crosshair_offset_x),
                )
                DripSlider(
                    value = settings.crosshairOffsetYDp.toFloat(),
                    onValueChange = { value ->
                        update { it.copy(crosshairOffsetYDp = CrosshairSpec.clampOffset(value.roundToInt())) }
                    },
                    valueRange = CrosshairSpec.OFFSET_MIN_DP.toFloat()..CrosshairSpec.OFFSET_MAX_DP.toFloat(),
                    valueText = "${settings.crosshairOffsetYDp} dp",
                    label = stringResource(R.string.crosshair_offset_y),
                )
                DripRow(label = stringResource(R.string.crosshair_outline)) {
                    DripSwitch(
                        checked = settings.crosshairOutline,
                        onCheckedChange = { checked -> update { it.copy(crosshairOutline = checked) } },
                        label = stringResource(R.string.crosshair_outline),
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        DripCard {
            Column {
                ControlLabel(stringResource(R.string.crosshair_color))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CrosshairSpec.PRESET_COLORS.forEach { argb ->
                        val selected = settings.crosshairColor == argb && !customOpen
                        Box(
                            Modifier
                                .size(32.dp)
                                .background(Color(argb), CircleShape)
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) Color.White else DripColors.Border,
                                    shape = CircleShape,
                                )
                                .clickable {
                                    customOpen = false
                                    update { it.copy(crosshairColor = argb) }
                                }
                                .semantics { contentDescription = CrosshairSpec.toHex(argb) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                DripChip(
                    text = stringResource(R.string.crosshair_custom),
                    selected = customOpen,
                    onClick = {
                        customOpen = true
                        hexText = CrosshairSpec.toHex(settings.crosshairColor)
                    },
                )
                if (customOpen) {
                    Spacer(Modifier.height(8.dp))
                    val hsv = remember(settings.crosshairColor) { CrosshairSpec.colorToHsv(settings.crosshairColor) }
                    ColorSlider(
                        label = "Hue",
                        value = hsv[0],
                        onChange = { hue ->
                            val next = CrosshairSpec.hsvToColor(hue, hsv[1], hsv[2])
                            update { it.copy(crosshairColor = next) }
                        },
                    )
                    ColorSlider(
                        label = "Saturation",
                        value = hsv[1],
                        onChange = { saturation ->
                            val next = CrosshairSpec.hsvToColor(hsv[0], saturation, hsv[2])
                            update { it.copy(crosshairColor = next) }
                        },
                    )
                    ColorSlider(
                        label = "Brightness",
                        value = hsv[2],
                        onChange = { brightness ->
                            val next = CrosshairSpec.hsvToColor(hsv[0], hsv[1], brightness)
                            update { it.copy(crosshairColor = next) }
                        },
                    )
                    DripTextField(
                        value = hexText,
                        onValueChange = { text ->
                            hexText = text
                            val parsed = CrosshairSpec.parseHexColor(text)
                            hexError = parsed == null
                            if (parsed != null) update { it.copy(crosshairColor = parsed) }
                        },
                        label = stringResource(R.string.crosshair_hex),
                        isError = hexError,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    )
                    if (hexError) {
                        Text(
                            stringResource(R.string.crosshair_invalid_hex),
                            color = DripColors.Danger,
                            fontSize = 11.sp,
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(18.dp)
                            .background(Color(settings.crosshairColor), CircleShape),
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        CrosshairSpec.toHex(settings.crosshairColor),
                        color = DripColors.TextDim,
                        fontSize = 12.sp,
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        DripHelper(stringResource(R.string.crosshair_needs_overlay))
    }

    if (showDisclosure) {
        AlertDialog(
            onDismissRequest = { showDisclosure = false },
            containerColor = DripColors.Surface,
            title = { Text(stringResource(R.string.crosshair_disclosure_title), color = DripColors.TextPrimary) },
            text = { Text(stringResource(R.string.crosshair_disclosure_body), color = DripColors.TextDim) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDisclosure = false
                        update { it.copy(crosshairEnabled = true, crosshairDisclosureAccepted = true) }
                    },
                ) { Text(stringResource(R.string.crosshair_disclosure_accept), color = LocalDripAccent.current) }
            },
            dismissButton = {
                TextButton(onClick = { showDisclosure = false }) {
                    Text(stringResource(R.string.action_cancel), color = DripColors.TextDim)
                }
            },
        )
    }
}

@Composable
private fun ColorSlider(label: String, value: Float, onChange: (Float) -> Unit) {
    DripSlider(
        value = value,
        onValueChange = onChange,
        valueRange = 0f..1f,
        valueText = "${(value * 100).roundToInt()}%",
        label = label,
        modifier = Modifier.fillMaxWidth(),
    )
}
