package com.dripclient.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dripclient.app.AppContainer
import com.dripclient.app.R
import com.dripclient.app.data.settings.PlayStyle
import com.dripclient.app.data.settings.Region
import com.dripclient.app.data.settings.Settings
import com.dripclient.app.ui.components.DripTextField
import com.dripclient.app.ui.components.ScreenScaffold
import com.dripclient.app.ui.theme.DripCard
import com.dripclient.app.ui.theme.DripChip
import com.dripclient.app.ui.theme.DripDivider
import com.dripclient.app.ui.theme.DripHelper
import com.dripclient.app.ui.theme.DripRow
import com.dripclient.app.ui.theme.DripSectionTitle
import com.dripclient.app.ui.theme.DripSwitch
import com.dripclient.app.ui.theme.NeonButton
import com.dripclient.app.ui.theme.NeonButtonStyle
import com.dripclient.app.ui.theme.StatusBadge
import kotlinx.coroutines.launch

/**
 * Local-only player profile (docs/PRODUCT_SPEC.md 5.7). Nothing here is sent to the server,
 * and there is deliberately no UID lookup.
 */
@Composable
fun ProfileScreen(container: AppContainer, onBack: () -> Unit) {
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(Settings.DEFAULT)
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var nickname by rememberSaveable(settings.nickname) { mutableStateOf(settings.nickname) }
    var uid by rememberSaveable(settings.uid) { mutableStateOf(settings.uid) }
    var region by remember(settings.region) { mutableStateOf(settings.region) }
    var playStyle by remember(settings.playStyle) { mutableStateOf(settings.playStyle) }
    var saved by remember { mutableStateOf(false) }

    val nicknameProblem = nickname.trim().length !in 1..20
    val uidProblem = uid.isNotBlank() && !Regex("^\\d{6,12}$").matches(uid.trim())

    ScreenScaffold(title = stringResource(R.string.profile_title), onBack = onBack) {
        DripHelper(stringResource(R.string.profile_local_only))

        DripSectionTitle(stringResource(R.string.profile_title))
        DripCard {
            Column {
                DripTextField(
                    value = nickname,
                    onValueChange = { nickname = it.take(20); saved = false },
                    label = stringResource(R.string.profile_nickname),
                    placeholder = stringResource(R.string.profile_nickname_hint),
                    isError = nicknameProblem,
                )
                if (nicknameProblem) {
                    ErrorLine(stringResource(R.string.profile_nickname_invalid))
                }
                Spacer(Modifier.height(8.dp))
                DripTextField(
                    value = uid,
                    onValueChange = { typed -> uid = typed.filter { it.isDigit() }.take(12); saved = false },
                    label = stringResource(R.string.profile_uid),
                    placeholder = stringResource(R.string.profile_uid_hint),
                    isError = uidProblem,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                if (uidProblem) {
                    ErrorLine(stringResource(R.string.profile_uid_invalid))
                }
                DripRow(label = stringResource(R.string.profile_hide_uid)) {
                    DripSwitch(
                        checked = settings.uidHidden,
                        onCheckedChange = { hidden ->
                            scope.launch { container.settingsRepository.update { it.copy(uidHidden = hidden) } }
                        },
                        label = stringResource(R.string.profile_hide_uid),
                    )
                }
                if (uid.isNotBlank()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NeonButton(
                            text = stringResource(R.string.profile_copy_uid),
                            onClick = { clipboard.setText(AnnotatedString(uid)) },
                            style = NeonButtonStyle.Outlined,
                            height = 40,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        DripSectionTitle(stringResource(R.string.profile_region))
        DripCard {
            Column(Modifier.padding(4.dp)) {
                Region.entries.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        row.forEach { option ->
                            DripChip(
                                text = option.label,
                                selected = option == region,
                                onClick = { region = option; saved = false },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }

        DripSectionTitle(stringResource(R.string.profile_play_style))
        DripCard {
            Column(Modifier.padding(4.dp)) {
                PlayStyle.entries.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        row.forEach { option ->
                            DripChip(
                                text = option.label,
                                selected = option == playStyle,
                                onClick = { playStyle = option; saved = false },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        NeonButton(
            text = stringResource(R.string.profile_save),
            enabled = !nicknameProblem && !uidProblem,
            onClick = {
                scope.launch {
                    container.settingsRepository.update {
                        it.copy(
                            nickname = nickname.trim(),
                            uid = uid.trim(),
                            region = region,
                            playStyle = playStyle,
                        )
                    }
                    saved = true
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        if (saved) {
            Text(
                stringResource(R.string.profile_saved),
                color = StatusOk,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        DripDivider()
        Spacer(Modifier.height(6.dp))
        DripHelper(stringResource(R.string.home_helper_reference))
    }
}

@Composable
internal fun ErrorLine(text: String) {
    Text(
        text = text,
        color = com.dripclient.app.ui.theme.DripColors.Danger,
        fontSize = 11.sp,
        modifier = Modifier.padding(top = 4.dp),
    )
}

private val StatusOk = com.dripclient.app.ui.theme.DripColors.Success
