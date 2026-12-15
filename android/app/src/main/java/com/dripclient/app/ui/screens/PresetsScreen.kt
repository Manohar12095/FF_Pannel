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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.annotation.StringRes
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dripclient.app.AppContainer
import com.dripclient.app.R
import com.dripclient.app.data.db.PresetSaveError
import com.dripclient.app.data.db.PresetValidationException
import com.dripclient.app.domain.ImportResult
import com.dripclient.app.domain.PresetValidator
import com.dripclient.app.domain.SensitivityPreset
import com.dripclient.app.ui.components.DripTextField
import com.dripclient.app.ui.components.ScreenScaffold
import com.dripclient.app.ui.components.StateMessage
import com.dripclient.app.ui.theme.DripCard
import com.dripclient.app.ui.theme.DripChip
import com.dripclient.app.ui.theme.DripDivider
import com.dripclient.app.ui.theme.DripHelper
import com.dripclient.app.ui.theme.DripSectionTitle
import com.dripclient.app.ui.theme.NeonButton
import com.dripclient.app.ui.theme.NeonButtonStyle
import com.dripclient.app.ui.theme.DripColors
import com.dripclient.app.ui.theme.LocalDripAccent
import kotlinx.coroutines.launch

/**
 * Sensitivity preset library (docs/PRODUCT_SPEC.md 5.1). Built-ins are read-only starter profiles.
 */
@Composable
fun PresetsScreen(
    container: AppContainer,
    onOpen: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val presets by container.presetRepository.observeAll().collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var messageRes by remember { mutableStateOf<Int?>(null) }
    var showCreate by rememberSaveable { mutableStateOf(false) }
    var showImport by rememberSaveable { mutableStateOf(false) }

    val builtIns = presets.filter { it.isBuiltIn }
    val custom = presets.filterNot { it.isBuiltIn }

    ScreenScaffold(title = stringResource(R.string.presets_title), onBack = onBack) {
        DripHelper(stringResource(R.string.presets_helper))
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeonButton(
                text = stringResource(R.string.presets_create),
                onClick = { showCreate = true },
                modifier = Modifier.weight(1f),
                height = 40,
            )
            NeonButton(
                text = stringResource(R.string.presets_import),
                onClick = { showImport = true },
                style = NeonButtonStyle.Outlined,
                modifier = Modifier.weight(1f),
                height = 40,
            )
        }
        messageRes?.let {
            Text(stringResource(it), color = LocalDripAccent.current, fontSize = 12.sp, modifier = Modifier.padding(vertical = 4.dp))
        }

        DripSectionTitle(stringResource(R.string.presets_custom_section))
        if (custom.isEmpty()) {
            StateMessage(stringResource(R.string.presets_empty))
        } else {
            DripCard {
                Column {
                    custom.forEachIndexed { index, preset ->
                        PresetRow(
                            preset = preset,
                            onClick = { onOpen(preset.id) },
                            onToggleActive = {
                                scope.launch {
                                    container.presetRepository.setActive(preset.id)
                                    messageRes = null
                                }
                            },
                            onDuplicate = {
                                scope.launch {
                                    val result = container.presetRepository.duplicate(
                                        preset,
                                        duplicateName(preset.name),
                                    )
                                    messageRes = presetErrorRes(result.exceptionOrNull())
                                }
                            },
                        )
                        if (index != custom.lastIndex) DripDivider()
                    }
                }
            }
        }

        DripSectionTitle(stringResource(R.string.presets_starter_section))
        DripCard {
            Column {
                builtIns.forEachIndexed { index, preset ->
                    PresetRow(
                        preset = preset,
                        onClick = { onOpen(preset.id) },
                        onToggleActive = {
                            scope.launch { container.presetRepository.setActive(preset.id) }
                        },
                        onDuplicate = {
                            scope.launch {
                                val result = container.presetRepository.duplicate(
                                    preset,
                                    duplicateName(preset.name),
                                )
                                messageRes = presetErrorRes(result.exceptionOrNull())
                            }
                        },
                    )
                    if (index != builtIns.lastIndex) DripDivider()
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        DripHelper(stringResource(R.string.presets_limit_hint))
    }

    if (showCreate) {
        PresetNameDialog(
            title = stringResource(R.string.presets_create),
            initialName = "",
            onDismiss = { showCreate = false },
            onConfirm = { name ->
                showCreate = false
                scope.launch {
                    val result = container.presetRepository.create(
                        name = name,
                        values = com.dripclient.app.domain.PresetValues.of(),
                    )
                    val error = result.exceptionOrNull()
                    messageRes = presetErrorRes(error)
                    result.getOrNull()?.let(onOpen)
                }
            },
        )
    }

    if (showImport) {
        ImportDialog(
            onDismiss = { showImport = false },
            onImport = { text, close ->
                when (val parsed = PresetValidator.importJson(text)) {
                    is ImportResult.Failure -> Unit
                    is ImportResult.Success -> {
                        scope.launch {
                            val result = container.presetRepository.create(parsed.name, parsed.values)
                            val error = result.exceptionOrNull()
                            messageRes = presetErrorRes(error)
                            if (error == null) close()
                        }
                    }
                }
            },
            onNeedsValidation = { text -> PresetValidator.importJson(text) is ImportResult.Success },
        )
    }
}

private fun duplicateName(name: String): String =
    (name + " copy").take(PresetValidator.MAX_NAME_LENGTH)

@StringRes
private fun presetErrorRes(error: Throwable?): Int? {
    val saveError = (error as? PresetValidationException)?.error ?: return null
    return when (saveError) {
        PresetSaveError.EMPTY_NAME -> R.string.presets_name
        PresetSaveError.NAME_TOO_LONG -> R.string.presets_name_too_long
        PresetSaveError.LIMIT_REACHED -> R.string.presets_limit_reached
        PresetSaveError.DUPLICATE_NAME -> R.string.presets_duplicate_name
        PresetSaveError.NOT_FOUND -> R.string.error_generic
    }
}

@Composable
private fun PresetRow(
    preset: SensitivityPreset,
    onClick: () -> Unit,
    onToggleActive: () -> Unit,
    onDuplicate: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(preset.name, color = DripColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                if (preset.isActive) {
                    Spacer(Modifier.size(6.dp))
                    DripChip(text = stringResource(R.string.presets_badge_active), selected = true, onClick = {})
                }
            }
            Text(
                text = if (preset.isBuiltIn) {
                    stringResource(R.string.presets_badge_starter)
                } else {
                    stringResource(R.string.presets_badge_custom)
                },
                color = DripColors.TextDim,
                fontSize = 11.sp,
            )
        }
        if (!preset.isActive) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, DripColors.Border, RoundedCornerShape(8.dp))
                    .clickable(onClick = onToggleActive)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(stringResource(R.string.presets_set_active), color = DripColors.TextDim, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.size(6.dp))
        Box(
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, DripColors.Border, RoundedCornerShape(8.dp))
                .clickable(onClick = onDuplicate)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Text(stringResource(R.string.presets_duplicate), color = DripColors.TextDim, fontSize = 11.sp)
        }
    }
}

@Composable
fun PresetNameDialog(
    title: String,
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by rememberSaveable(initialName) { mutableStateOf(initialName) }
    val problem = PresetValidator.nameProblem(name)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DripColors.Surface,
        title = { Text(title, color = DripColors.TextPrimary) },
        text = {
            Column {
                DripTextField(
                    value = name,
                    onValueChange = { name = it.take(PresetValidator.MAX_NAME_LENGTH + 4) },
                    label = stringResource(R.string.presets_name),
                    placeholder = stringResource(R.string.presets_name_hint),
                )
                if (problem != null) {
                    Text(problem, color = DripColors.Warning, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
        },
        confirmButton = {
            TextButton(enabled = problem == null, onClick = { onConfirm(name.trim()) }) {
                Text(stringResource(R.string.action_save), color = LocalDripAccent.current)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = DripColors.TextDim)
            }
        },
    )
}

@Composable
private fun ImportDialog(
    onDismiss: () -> Unit,
    onImport: (String, () -> Unit) -> Unit,
    onNeedsValidation: (String) -> Boolean,
) {
    var text by rememberSaveable { mutableStateOf("") }
    val valid = onNeedsValidation(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DripColors.Surface,
        title = { Text(stringResource(R.string.presets_import), color = DripColors.TextPrimary) },
        text = {
            Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                DripTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = stringResource(R.string.presets_import_hint),
                    singleLine = false,
                    isError = text.isNotBlank() && !valid,
                )
                if (text.isNotBlank() && !valid) {
                    Text(
                        stringResource(R.string.presets_import_failed),
                        color = DripColors.Danger,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                Box(Modifier.fillMaxWidth().height(8.dp).background(DripColors.Surface))
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onImport(text, onDismiss) }) {
                Text(stringResource(R.string.presets_import), color = LocalDripAccent.current)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = DripColors.TextDim)
            }
        },
    )
}
