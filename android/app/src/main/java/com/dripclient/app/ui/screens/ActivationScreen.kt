package com.dripclient.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dripclient.app.AppContainer
import com.dripclient.app.R
import com.dripclient.app.domain.KeyFormat
import com.dripclient.app.ui.components.DripTextField
import com.dripclient.app.ui.components.ScreenScaffold
import com.dripclient.app.ui.theme.DripHelper
import com.dripclient.app.ui.theme.NeonButton
import com.dripclient.app.ui.theme.NeonButtonStyle
import com.dripclient.app.ui.messageRes
import com.dripclient.app.ui.theme.DripColors
import com.dripclient.app.ui.theme.LocalDripAccent
import kotlinx.coroutines.launch

/**
 * Activation gate (docs/PRODUCT_SPEC.md 6). Shown whenever the license is not usable.
 * Also reachable from settings after a sign-out.
 */
@Composable
fun ActivationScreen(
    container: AppContainer,
    onActivated: () -> Unit,
) {
    val busy by container.licenseRepository.busy.collectAsStateWithLifecycle()
    val lastError by container.licenseRepository.lastError.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var key by rememberSaveable { mutableStateOf("") }
    var localError by remember { mutableStateOf<Int?>(null) }

    ScreenScaffold(title = stringResource(R.string.activation_title)) {
        Text(
            text = stringResource(R.string.activation_subtitle),
            color = DripColors.TextPrimary,
            fontSize = 15.sp,
        )
        Spacer(Modifier.height(16.dp))
        DripTextField(
            value = key,
            onValueChange = { typed ->
                key = KeyFormat.formatWhileTyping(typed)
                localError = null
            },
            label = stringResource(R.string.activation_key_hint),
            placeholder = stringResource(R.string.activation_key_hint),
            isError = localError != null,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                keyboardType = KeyboardType.Ascii,
                autoCorrect = false,
            ),
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            NeonButton(
                text = stringResource(R.string.activation_paste),
                onClick = {
                    val pasted = clipboard.getText()?.text.orEmpty()
                    if (pasted.isNotBlank()) {
                        key = KeyFormat.formatWhileTyping(pasted)
                        localError = null
                    }
                },
                style = NeonButtonStyle.Outlined,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            NeonButton(
                text = stringResource(R.string.activation_activate),
                enabled = !busy && key.isNotBlank(),
                onClick = {
                    scope.launch {
                        val normalized = KeyFormat.normalize(key)
                        if (normalized == null) {
                            localError = R.string.activation_invalid_format
                            return@launch
                        }
                        val error = container.licenseRepository.activate(normalized)
                        if (error == null) {
                            onActivated()
                        } else {
                            localError = error.messageRes()
                        }
                    }
                },
                modifier = Modifier.weight(1f),
            )
        }
        val shownError = localError ?: lastError?.messageRes()
        if (shownError != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(shownError),
                color = DripColors.Danger,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (busy) {
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.state_loading), color = LocalDripAccent.current, fontSize = 12.sp)
        }
        Spacer(Modifier.height(20.dp))
        DripHelper(stringResource(R.string.activation_local_only))
        Spacer(Modifier.height(6.dp))
        DripHelper(stringResource(R.string.home_companion_note))
    }
}
