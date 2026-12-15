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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dripclient.app.R
import com.dripclient.app.overlay.OverlayPermission
import com.dripclient.app.ui.components.ScreenScaffold
import com.dripclient.app.ui.theme.DripCard
import com.dripclient.app.ui.theme.DripColors
import com.dripclient.app.ui.theme.DripHelper
import com.dripclient.app.ui.theme.DripSectionTitle
import com.dripclient.app.ui.theme.LocalDripAccent
import com.dripclient.app.ui.theme.NeonButton
import com.dripclient.app.ui.theme.NeonButtonStyle

/** Troubleshooting: overlay, battery and per-brand background restrictions (docs/PRODUCT_SPEC.md 7). */
@Composable
fun HelpScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    ScreenScaffold(title = stringResource(R.string.help_title), onBack = onBack) {
        Step(stringResource(R.string.help_overlay_step))
        Step(stringResource(R.string.help_battery_step))
        Step(stringResource(R.string.help_notifications_step))

        DripSectionTitle("Samsung")
        DripCard { Text(stringResource(R.string.help_brand_samsung), color = DripColors.TextDim, fontSize = 12.sp) }
        Spacer(Modifier.height(8.dp))
        DripSectionTitle("Xiaomi / Redmi / Poco")
        DripCard { Text(stringResource(R.string.help_brand_xiaomi), color = DripColors.TextDim, fontSize = 12.sp) }
        Spacer(Modifier.height(8.dp))
        DripSectionTitle("Oppo / Realme / Vivo")
        DripCard { Text(stringResource(R.string.help_brand_oppo), color = DripColors.TextDim, fontSize = 12.sp) }
        Spacer(Modifier.height(8.dp))
        DripSectionTitle("Huawei / Honor")
        DripCard { Text(stringResource(R.string.help_brand_huawei), color = DripColors.TextDim, fontSize = 12.sp) }

        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeonButton(
                text = stringResource(R.string.help_open_overlay_settings),
                onClick = { OverlayPermission.openOverlaySettings(context) },
                style = NeonButtonStyle.Outlined,
                modifier = Modifier.weight(1f),
                height = 44,
            )
            NeonButton(
                text = stringResource(R.string.help_open_battery_settings),
                onClick = { OverlayPermission.openBatterySettings(context) },
                style = NeonButtonStyle.Outlined,
                modifier = Modifier.weight(1f),
                height = 44,
            )
        }
        Spacer(Modifier.height(8.dp))
        DripHelper(stringResource(R.string.help_device_note))
    }
}

@Composable
private fun Step(text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text("•", color = LocalDripAccent.current, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(
            text = text,
            color = DripColors.TextPrimary,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}
