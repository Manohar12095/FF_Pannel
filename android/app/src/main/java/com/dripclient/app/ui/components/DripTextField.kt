package com.dripclient.app.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.dripclient.app.ui.theme.DripColors
import com.dripclient.app.ui.theme.LocalDripAccent

/** Themed single-line input. Text entry only exists in the app, never in the overlay. */
@Composable
fun DripTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    isError: Boolean = false,
) {
    val accent = LocalDripAccent.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label, color = DripColors.TextDim) },
        placeholder = placeholder?.let { { Text(it, color = DripColors.TextDim) } },
        singleLine = singleLine,
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        isError = isError,
        shape = RoundedCornerShape(10.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = DripColors.TextPrimary,
            unfocusedTextColor = DripColors.TextPrimary,
            cursorColor = accent,
            focusedBorderColor = accent,
            unfocusedBorderColor = DripColors.Border,
            errorBorderColor = DripColors.Danger,
            focusedContainerColor = DripColors.SurfaceRaised,
            unfocusedContainerColor = DripColors.SurfaceRaised,
            errorContainerColor = DripColors.SurfaceRaised,
        ),
    )
}

/** Small caption above a control group. */
@Composable
fun FieldHint(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = DripColors.TextDim,
        modifier = modifier.padding(top = 2.dp, bottom = 6.dp),
    )
}
