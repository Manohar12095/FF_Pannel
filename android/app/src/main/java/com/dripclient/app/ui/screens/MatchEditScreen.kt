package com.dripclient.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dripclient.app.AppContainer
import com.dripclient.app.R
import com.dripclient.app.domain.MatchMode
import com.dripclient.app.domain.MatchOutcome
import com.dripclient.app.domain.MatchRecord
import com.dripclient.app.ui.components.DripTextField
import com.dripclient.app.ui.components.ScreenScaffold
import com.dripclient.app.ui.components.StateMessage
import com.dripclient.app.ui.theme.DripCard
import com.dripclient.app.ui.theme.DripChip
import com.dripclient.app.ui.theme.DripColors
import com.dripclient.app.ui.theme.DripHelper
import com.dripclient.app.ui.theme.DripRow
import com.dripclient.app.ui.theme.DripSectionTitle
import com.dripclient.app.ui.theme.DripSwitch
import com.dripclient.app.ui.theme.NeonButton
import com.dripclient.app.ui.theme.NeonButtonStyle
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** Add or edit one match (docs/PRODUCT_SPEC.md 5.8). matchId = 0 means a new record. */
@Composable
fun MatchEditScreen(
    container: AppContainer,
    matchId: Long,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(matchId != 0L) }
    var existing by remember { mutableStateOf<MatchRecord?>(null) }
    var showDelete by rememberSaveable { mutableStateOf(false) }
    var messageRes by remember { mutableStateOf<Int?>(null) }

    var mode by rememberSaveable { mutableStateOf(MatchMode.BR_RANKED.name) }
    var kills by rememberSaveable { mutableStateOf("0") }
    var headshots by rememberSaveable { mutableStateOf("") }
    var damage by rememberSaveable { mutableStateOf("") }
    var placement by rememberSaveable { mutableStateOf("") }
    var win by rememberSaveable { mutableStateOf(false) }
    var notes by rememberSaveable { mutableStateOf("") }
    var playedAt by rememberSaveable { mutableStateOf(0L) }

    LaunchedEffect(matchId) {
        if (matchId != 0L) {
            val loaded = container.matchRepository.byId(matchId)
            existing = loaded
            if (loaded != null) {
                mode = loaded.mode.name
                kills = loaded.kills.toString()
                headshots = loaded.headshots?.toString().orEmpty()
                damage = loaded.damage?.toString().orEmpty()
                placement = loaded.placement?.toString().orEmpty()
                win = loaded.outcome == MatchOutcome.WIN
                notes = loaded.notes
                playedAt = loaded.playedAtEpochSeconds
            }
            loading = false
        }
    }

    val activeMode = MatchMode.entries.firstOrNull { it.name == mode } ?: MatchMode.OTHER
    val killsValue = kills.toIntOrNull() ?: 0
    val headshotsValue = headshots.toIntOrNull()
    val damageValue = damage.toIntOrNull()
    val placementValue = placement.toIntOrNull()
    val killsProblem = kills.toIntOrNull() == null || killsValue !in 0..99
    val headshotProblem = headshots.isNotBlank() && (headshotsValue == null || headshotsValue !in 0..killsValue)
    val damageProblem = damage.isNotBlank() && (damageValue == null || damageValue !in 0..99_999)
    val placementProblem = activeMode.usesPlacement &&
        placement.isNotBlank() && (placementValue == null || placementValue !in 1..50)
    val notesProblem = notes.length > 200
    val valid = !killsProblem && !headshotProblem && !damageProblem && !placementProblem && !notesProblem

    ScreenScaffold(
        title = if (matchId == 0L) {
            stringResource(R.string.matches_add)
        } else {
            stringResource(R.string.matches_edit_title)
        },
        onBack = onBack,
    ) {
        if (loading) {
            StateMessage(stringResource(R.string.state_loading))
            return@ScreenScaffold
        }
        if (matchId != 0L && existing == null) {
            StateMessage(stringResource(R.string.error_generic))
            return@ScreenScaffold
        }

        Text(
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(
                Date((if (playedAt > 0L) playedAt else container.clock.nowEpochSeconds()) * 1000L),
            ),
            color = DripColors.TextDim,
            fontSize = 12.sp,
        )
        DripSectionTitle(stringResource(R.string.matches_mode))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            MatchMode.entries.forEach { option ->
                DripChip(
                    text = option.label,
                    selected = option == activeMode,
                    onClick = { mode = option.name },
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        DripCard {
            Column {
                NumberField(
                    label = stringResource(R.string.matches_kills),
                    value = kills,
                    onValueChange = { kills = it },
                    isError = killsProblem,
                    errorText = stringResource(R.string.matches_invalid_kills),
                )
                NumberField(
                    label = "${stringResource(R.string.matches_headshots)} (${stringResource(R.string.matches_optional)})",
                    value = headshots,
                    onValueChange = { headshots = it },
                    isError = headshotProblem,
                    errorText = stringResource(R.string.matches_invalid_headshots),
                )
                NumberField(
                    label = "${stringResource(R.string.matches_damage)} (${stringResource(R.string.matches_optional)})",
                    value = damage,
                    onValueChange = { damage = it },
                    isError = damageProblem,
                    errorText = stringResource(R.string.matches_invalid_damage),
                )
                if (activeMode.usesPlacement) {
                    NumberField(
                        label = "${stringResource(R.string.matches_placement)} (${stringResource(R.string.matches_optional)})",
                        value = placement,
                        onValueChange = { placement = it },
                        isError = placementProblem,
                        errorText = stringResource(R.string.matches_invalid_placement),
                    )
                } else {
                    DripRow(label = stringResource(R.string.matches_result)) {
                        DripSwitch(checked = win, onCheckedChange = { win = it }, label = stringResource(R.string.matches_win))
                    }
                    Text(
                        text = if (win) stringResource(R.string.matches_win) else stringResource(R.string.matches_loss),
                        color = if (win) DripColors.Success else DripColors.TextDim,
                        fontSize = 11.sp,
                    )
                }
                Spacer(Modifier.height(8.dp))
                DripTextField(
                    value = notes,
                    onValueChange = { notes = it.take(200) },
                    label = "${stringResource(R.string.matches_notes)} (${stringResource(R.string.matches_optional)})",
                    singleLine = false,
                    isError = notesProblem,
                )
                if (notesProblem) ErrorLine(stringResource(R.string.matches_invalid_notes))
            }
        }

        Spacer(Modifier.height(12.dp))
        messageRes?.let {
            Text(stringResource(it), color = DripColors.Success, fontSize = 12.sp)
        }
        NeonButton(
            text = stringResource(R.string.action_save),
            enabled = valid,
            onClick = {
                scope.launch {
                    container.matchRepository.save(
                        MatchRecord(
                            id = existing?.id ?: 0L,
                            playedAtEpochSeconds = if (playedAt > 0L) playedAt else container.clock.nowEpochSeconds(),
                            mode = activeMode,
                            kills = killsValue,
                            headshots = headshotsValue,
                            damage = damageValue,
                            placement = placementValue.takeIf { activeMode.usesPlacement },
                            outcome = if (activeMode.usesPlacement) {
                                placementValue?.takeIf { it == 1 }?.let { MatchOutcome.WIN }
                                    ?: MatchOutcome.LOSS
                            } else {
                                if (win) MatchOutcome.WIN else MatchOutcome.LOSS
                            },
                            notes = notes.trim(),
                        ),
                    )
                    messageRes = R.string.matches_saved
                    onBack()
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        if (matchId != 0L) {
            Spacer(Modifier.height(8.dp))
            NeonButton(
                text = stringResource(R.string.action_delete),
                onClick = { showDelete = true },
                style = NeonButtonStyle.Outlined,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        DripHelper(stringResource(R.string.profile_local_only))
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            containerColor = DripColors.Surface,
            title = { Text(stringResource(R.string.matches_delete_confirm), color = DripColors.TextPrimary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDelete = false
                        scope.launch {
                            container.matchRepository.delete(matchId)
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

@Composable
private fun NumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    isError: Boolean,
    errorText: String,
) {
    DripTextField(
        value = value,
        onValueChange = { typed -> onValueChange(typed.filter { it.isDigit() }.take(5)) },
        label = label,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        isError = isError,
        modifier = Modifier.padding(bottom = 6.dp),
    )
    if (isError) ErrorLine(errorText)
}
