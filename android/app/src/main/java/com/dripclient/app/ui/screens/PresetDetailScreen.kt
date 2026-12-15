package com.dripclient.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dripclient.app.AppContainer
import com.dripclient.app.R
import com.dripclient.app.domain.PresetValidator
import com.dripclient.app.domain.PresetValues
import com.dripclient.app.domain.SensitivityField
import com.dripclient.app.domain.SensitivityPreset
import com.dripclient.app.ui.components.ScreenScaffold
import com.dripclient.app.ui.components.StateMessage
import com.dripclient.app.ui.theme.DripCard
import com.dripclient.app.ui.theme.DripCheckbox
import com.dripclient.app.ui.theme.DripChip
import com.dripclient.app.ui.theme.DripHelper
import com.dripclient.app.ui.theme.DripSectionTitle
import com.dripclient.app.ui.theme.DripSlider
import com.dripclient.app.ui.theme.NeonButton
import com.dripclient.app.ui.theme.NeonButtonStyle
import com.dripclient.app.ui.theme.DripColors
import com.dripclient.app.ui.theme.LocalDripAccent
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Preset detail: sliders, "copy into Free Fire manually" checklist, export, delete (docs/PRODUCT_SPEC.md 5.1).
 * Built-in starter profiles are read-only and can be duplicated.
 */
@Composable
fun PresetDetailScreen(
    container: AppContainer,
    presetId: Long,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val duplicateSuffix = stringResource(R.string.presets_duplicate_suffix)

    var preset by remember(presetId) { mutableStateOf<SensitivityPreset?>(null) }
    var loading by remember(presetId) { mutableStateOf(true) }
    var values by remember(presetId) { mutableStateOf<Map<SensitivityField, Int>>(emptyMap()) }
    var name by rememberSaveable(presetId) { mutableStateOf("") }
    val checked = remember(presetId) { mutableStateMapOf<SensitivityField, Boolean>() }
    var messageRes by remember { mutableStateOf<Int?>(null) }
    var showRename by rememberSaveable { mutableStateOf(false) }
    var showExport by rememberSaveable { mutableStateOf(false) }
    var showDelete by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(presetId) {
        val loaded = container.presetRepository.byId(presetId)
        preset = loaded
        if (loaded != null) {
            name = loaded.name
            values = loaded.values.asMap()
        }
        loading = false
    }

    val editable = preset?.isBuiltIn == false
    val current = preset

    ScreenScaffold(
        title = current?.name ?: stringResource(R.string.presets_title),
        onBack = onBack,
        actions = {
            if (current != null) {
                DripChip(
                    text = stringResource(R.string.presets_export),
                    selected = false,
                    onClick = { showExport = true },
                )
            }
        },
    ) {
        if (loading) {
            StateMessage(stringResource(R.string.state_loading))
            return@ScreenScaffold
        }
        if (current == null) {
            StateMessage(stringResource(R.string.error_generic))
            return@ScreenScaffold
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            if (current.isBuiltIn) {
                DripChip(text = stringResource(R.string.presets_badge_starter), selected = true, onClick = {})
            }
            if (current.isActive) {
                DripChip(text = stringResource(R.string.presets_badge_active), selected = true, onClick = {})
            }
        }

        DripHelper(stringResource(R.string.presets_helper))
        Spacer(Modifier.height(6.dp))

        DripCard {
            Column {
                SensitivityField.entries.forEach { field ->
                    val value = values[field] ?: PresetValues.DEFAULT_VALUE
                    Column(Modifier.padding(vertical = 4.dp)) {
                        Text(
                            text = field.label,
                            color = DripColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        DripSlider(
                            value = value.toFloat(),
                            onValueChange = { newValue ->
                                if (editable) {
                                    values = values.toMutableMap().apply { put(field, newValue.roundToInt()) }
                                }
                            },
                            valueRange = 0f..100f,
                            enabled = editable,
                            label = field.label,
                            valueText = value.toString(),
                        )
                    }
                }
            }
        }

        if (messageRes != null) {
            Text(
                stringResource(messageRes ?: R.string.presets_saved),
                color = LocalDripAccent.current,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        Spacer(Modifier.height(12.dp))
        if (editable) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NeonButton(
                    text = stringResource(R.string.action_save),
                    onClick = {
                        scope.launch {
                            val result = container.presetRepository.update(
                                id = current.id,
                                name = name,
                                values = PresetValues.of(*values.map { (k, v) -> k to v }.toTypedArray()),
                            )
                            messageRes = if (result.isSuccess) R.string.presets_saved else R.string.error_generic
                            preset = container.presetRepository.byId(current.id)
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                NeonButton(
                    text = stringResource(R.string.action_edit),
                    onClick = { showRename = true },
                    style = NeonButtonStyle.Outlined,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!current.isActive) {
                    NeonButton(
                        text = stringResource(R.string.presets_set_active),
                        onClick = {
                            scope.launch {
                                container.presetRepository.setActive(current.id)
                                preset = container.presetRepository.byId(current.id)
                                messageRes = R.string.presets_saved
                            }
                        },
                        style = NeonButtonStyle.Outlined,
                        modifier = Modifier.weight(1f),
                    )
                }
                NeonButton(
                    text = stringResource(R.string.action_delete),
                    onClick = { showDelete = true },
                    style = NeonButtonStyle.Outlined,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NeonButton(
                    text = stringResource(R.string.presets_duplicate),
                    onClick = {
                        scope.launch {
                            val result = container.presetRepository.duplicate(
                                current,
                                (current.name + " " + duplicateSuffix).take(PresetValidator.MAX_NAME_LENGTH),
                            )
                            result.getOrNull()?.let { newId ->
                                preset = container.presetRepository.byId(newId)
                                name = preset?.name.orEmpty()
                                values = preset?.values?.asMap() ?: values
                                messageRes = R.string.presets_saved
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                if (!current.isActive) {
                    NeonButton(
                        text = stringResource(R.string.presets_set_active),
                        onClick = {
                            scope.launch {
                                container.presetRepository.setActive(current.id)
                                preset = container.presetRepository.byId(current.id)
                            }
                        },
                        style = NeonButtonStyle.Outlined,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        DripSectionTitle(stringResource(R.string.presets_detail_checklist))
        DripHelper(stringResource(R.string.presets_copy_helper))
        DripCard {
            Column {
                SensitivityField.entries.forEach { field ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text(
                            field.label,
                            color = DripColors.TextPrimary,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            (values[field] ?: PresetValues.DEFAULT_VALUE).toString(),
                            color = LocalDripAccent.current,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.width(6.dp))
                        DripCheckbox(
                            checked = checked[field] == true,
                            onCheckedChange = { isChecked -> checked[field] = isChecked },
                            label = field.label,
                        )
                    }
                }
            }
        }
    }

    if (showRename) {
        PresetNameDialog(
            title = stringResource(R.string.action_edit),
            initialName = name,
            onDismiss = { showRename = false },
            onConfirm = { newName ->
                name = newName
                showRename = false
                scope.launch {
                    val result = container.presetRepository.update(
                        id = current?.id ?: 0L,
                        name = newName,
                        values = PresetValues.of(*values.map { (k, v) -> k to v }.toTypedArray()),
                    )
                    messageRes = if (result.isSuccess) R.string.presets_saved else R.string.error_generic
                    preset = current?.id?.let { container.presetRepository.byId(it) }
                }
            },
        )
    }

    if (showExport && current != null) {
        val json = PresetValidator.exportJson(
            name = name.ifBlank { current.name },
            values = PresetValues.of(*values.map { (k, v) -> k to v }.toTypedArray()),
        )
        AlertDialog(
            onDismissRequest = { showExport = false },
            containerColor = DripColors.Surface,
            title = { Text(stringResource(R.string.presets_export_title), color = DripColors.TextPrimary) },
            text = {
                Column(Modifier.height(240.dp).verticalScroll(rememberScrollState())) {
                    Text(json, color = DripColors.TextDim, fontSize = 11.sp)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, json)
                            putExtra(Intent.EXTRA_SUBJECT, current.name)
                        }
                        context.startActivity(Intent.createChooser(send, json))
                        showExport = false
                    },
                ) { Text(stringResource(R.string.presets_share), color = LocalDripAccent.current) }
            },
            dismissButton = {
                TextButton(onClick = { showExport = false }) {
                    Text(stringResource(R.string.action_close), color = DripColors.TextDim)
                }
            },
        )
    }

    if (showDelete && current != null) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            containerColor = DripColors.Surface,
            title = { Text(stringResource(R.string.presets_delete_confirm), color = DripColors.TextPrimary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDelete = false
                        scope.launch {
                            container.presetRepository.delete(current.id)
                            onBack()
                        }
                    },
                ) { Text(stringResource(R.string.action_delete), color = DripColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) {
                    Text(stringResource(R.string.action_cancel), color = DripColors.TextDim)
                }
            },
        )
    }
}
