package com.dripclient.app.ui.panel

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dripclient.app.R
import com.dripclient.app.domain.CrosshairSpec
import com.dripclient.app.ui.theme.DripColors
import com.dripclient.app.ui.theme.DripSwitch
import com.dripclient.app.ui.theme.LocalDripAccent
import com.dripclient.app.ui.theme.SectionHeader

/**
 * Panel body: AIM SETTINGS / VISUAL SETTINGS / PLAYER TOOLS accordions, exactly the labels of
 * docs/PRODUCT_SPEC.md 4. The overlay never contains a text field (no IME in overlay windows):
 * "EDIT" opens the full screen through [onOpenRoute].
 * Geometry contract with PanelRoot: header 44dp, resize handle 36dp bottom-right.
 */
@Composable
fun PanelHost(
    visible: Boolean,
    maximized: Boolean,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    onOpenRoute: (String) -> Unit,
    onToggleFunctions: (Boolean) -> Unit,
    onToggleCrosshair: (Boolean) -> Unit,
    onColorPick: (Int) -> Unit,
    onSizeChange: (Int) -> Unit,
    functionsEnabled: Boolean = false,
    crosshairEnabled: Boolean = false,
    crosshairColor: Int = CrosshairSpec.DEFAULT_COLOR,
    crosshairSizeDp: Int = CrosshairSpec.SIZE_DEFAULT_DP,
    panelOpacity: Float = 1f,
    reduceMotion: Boolean = false,
    presetName: String? = null,
    uidText: String? = null,
    nickname: String? = null,
) {
    val shape = RoundedCornerShape(14.dp)
    val duration = if (reduceMotion) 0 else 160
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(duration)) + scaleIn(tween(duration), initialScale = 0.92f),
        exit = fadeOut(tween(if (reduceMotion) 0 else 140)) +
            scaleOut(tween(if (reduceMotion) 0 else 140), targetScale = 0.92f),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(DripColors.Black.copy(alpha = panelOpacity.coerceIn(0.5f, 1f)), shape)
                .border(1.dp, LocalDripAccent.current, shape),
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().height(44.dp).padding(start = 12.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.panel_header),
                            color = LocalDripAccent.current,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                        Text(
                            text = nickname?.takeIf { it.isNotBlank() }
                                ?: presetName?.takeIf { it.isNotBlank() }
                                ?: stringResource(R.string.panel_no_preset),
                            color = DripColors.TextDim,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    HeaderButton(
                        label = "–",
                        description = stringResource(R.string.panel_minimize),
                        onClick = onMinimize,
                    )
                    HeaderButton(
                        label = if (maximized) "❐" else "□",
                        description = stringResource(
                            if (maximized) R.string.panel_restore else R.string.panel_maximize,
                        ),
                        onClick = onToggleMaximize,
                    )
                    HeaderButton(
                        label = "✕",
                        description = stringResource(R.string.panel_close),
                        onClick = onClose,
                    )
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(DripColors.Border))

                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Accordion(title = stringResource(R.string.panel_section_aim)) {
                        PanelRow(
                            label = stringResource(R.string.panel_enable_functions),
                            helper = stringResource(R.string.panel_enable_functions_helper),
                        ) {
                            DripSwitch(
                                checked = functionsEnabled,
                                onCheckedChange = onToggleFunctions,
                                label = stringResource(R.string.panel_enable_functions),
                            )
                        }
                        PanelLink(
                            label = stringResource(R.string.panel_sensitivity_presets),
                            value = presetName,
                            action = stringResource(R.string.panel_edit),
                            onClick = { onOpenRoute("presets") },
                        )
                        PanelLink(
                            label = stringResource(R.string.panel_aim_training),
                            onClick = { onOpenRoute("training") },
                        )
                        PanelLink(
                            label = stringResource(R.string.panel_headshot_guide),
                            onClick = { onOpenRoute("guide") },
                        )
                    }

                    Accordion(title = stringResource(R.string.panel_section_visual)) {
                        PanelLink(
                            label = stringResource(R.string.panel_hud),
                            onClick = { onOpenRoute("hud") },
                        )
                        PanelRow(label = stringResource(R.string.panel_crosshair)) {
                            DripSwitch(
                                checked = crosshairEnabled,
                                onCheckedChange = onToggleCrosshair,
                                label = stringResource(R.string.panel_crosshair),
                            )
                        }
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 40.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.panel_crosshair_color),
                                color = DripColors.TextPrimary,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f),
                            )
                            CrosshairSpec.PRESET_COLORS.take(5).forEach { argb ->
                                val selected = argb == crosshairColor
                                Box(
                                    Modifier
                                        .size(if (selected) 24.dp else 20.dp)
                                        .background(Color(argb), CircleShape)
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) Color.White else DripColors.Border,
                                            shape = CircleShape,
                                        )
                                        .clickable { onColorPick(argb) }
                                        .semantics { contentDescription = CrosshairSpec.toHex(argb) },
                                )
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 40.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.panel_crosshair_size),
                                color = DripColors.TextPrimary,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f),
                            )
                            SizeStepper(
                                value = crosshairSizeDp,
                                onChange = onSizeChange,
                            )
                        }
                        PanelLink(
                            label = stringResource(R.string.panel_display),
                            onClick = { onOpenRoute("display") },
                        )
                    }

                    Accordion(title = stringResource(R.string.panel_section_player)) {
                        PanelLink(
                            label = stringResource(R.string.panel_profile),
                            value = uidText,
                            action = stringResource(R.string.panel_edit),
                            onClick = { onOpenRoute("profile") },
                        )
                        PanelLink(
                            label = stringResource(R.string.panel_matches),
                            onClick = { onOpenRoute("matches") },
                        )
                        PanelLink(
                            label = stringResource(R.string.panel_progress),
                            onClick = { onOpenRoute("progress") },
                        )
                        PanelLink(
                            label = stringResource(R.string.panel_safety),
                            onClick = { onOpenRoute("safety") },
                        )
                    }

                    Text(
                        text = stringResource(R.string.panel_reference_note),
                        color = DripColors.TextDim,
                        fontSize = 9.sp,
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                }
            }
            Text(
                text = "◢",
                color = DripColors.TextDim,
                fontSize = 14.sp,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 6.dp),
            )
        }
    }
}

@Composable
private fun Accordion(title: String, content: @Composable () -> Unit) {
    var expanded by remember { mutableStateOf(true) }
    Column(Modifier.fillMaxWidth()) {
        SectionHeader(title = title, expanded = expanded, onToggle = { expanded = !expanded })
        AnimatedVisibility(visible = expanded, enter = fadeIn(tween(120)), exit = fadeOut(tween(120))) {
            Column(Modifier.fillMaxWidth()) { content() }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun PanelLink(
    label: String,
    value: String? = null,
    action: String? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = DripColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            if (!value.isNullOrBlank()) {
                Text(value, color = DripColors.TextDim, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (action != null) {
            Text(action, color = LocalDripAccent.current, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(6.dp))
        }
        Text("›", color = DripColors.TextDim, fontSize = 16.sp)
    }
}

@Composable
private fun PanelRow(label: String, helper: String? = null, control: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(label, color = DripColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            if (helper != null) {
                Text(helper, color = DripColors.TextDim, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        control()
    }
}

/** − / value / + stepper keeps the overlay free of sliders that need long drags. */
@Composable
private fun SizeStepper(value: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StepButton("−") { onChange(CrosshairSpec.clampSize(value - 2)) }
        Text(
            "$value",
            color = DripColors.TextPrimary,
            fontSize = 12.sp,
            modifier = Modifier.width(28.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        StepButton("+") { onChange(CrosshairSpec.clampSize(value + 2)) }
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(32.dp)
            .border(1.dp, DripColors.Border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = LocalDripAccent.current, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun HeaderButton(label: String, description: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .semantics { contentDescription = description }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = DripColors.TextPrimary, fontSize = 16.sp)
    }
}
