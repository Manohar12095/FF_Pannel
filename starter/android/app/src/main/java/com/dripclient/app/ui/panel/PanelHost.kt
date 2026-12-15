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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dripclient.app.ui.theme.DripColors

/**
 * Panel content. PLACEHOLDER: header + three buttons + resize glyph. Phase 2/3 replaces the body with the
 * AIM SETTINGS / VISUAL SETTINGS / PLAYER TOOLS accordions (docs/PRODUCT_SPEC.md section 4).
 *
 * Geometry contract with PanelRoot: header height 44dp; three 40dp buttons + 12dp end padding = 132dp;
 * resize handle 36dp bottom-right. Dragging/resizing is handled by PanelRoot, not by Compose.
 * Panel must never contain a text field (no IME in overlay windows).
 */
@Composable
fun PanelHost(
    visible: Boolean,
    maximized: Boolean,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(160)) + scaleIn(tween(160), initialScale = 0.92f),
        exit = fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.92f),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(DripColors.Black, shape)
                .border(1.dp, DripColors.NeonPurple, shape),
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .padding(start = 12.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "DRIP CLIENT V1.7",
                        color = DripColors.NeonPurple,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    HeaderButton("–", "Minimize", onMinimize)
                    HeaderButton(if (maximized) "❐" else "□", if (maximized) "Restore" else "Maximize", onToggleMaximize)
                    HeaderButton("✕", "Close", onClose)
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(DripColors.Border))
                Box(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("TODO: sections", color = DripColors.TextDim, fontSize = 12.sp)
                }
            }
            Text(
                text = "◢",
                color = DripColors.NeonPurpleDim,
                fontSize = 14.sp,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 6.dp),
            )
        }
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
