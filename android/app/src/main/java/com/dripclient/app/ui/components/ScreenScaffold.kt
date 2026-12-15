package com.dripclient.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dripclient.app.ui.theme.DripColors
import com.dripclient.app.ui.theme.LocalDripAccent

/**
 * Full-screen app shell: black background, edge-to-edge safe insets, title row with optional back arrow.
 * Every screen uses this so back navigation and TalkBack behave the same everywhere.
 */
@Composable
fun ScreenScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    backDescription: String = "Back",
    actions: @Composable () -> Unit = {},
    scrollable: Boolean = true,
    content: @Composable (PaddingValues) -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(DripColors.Black)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (onBack != null) {
                Box(
                    Modifier
                        .size(44.dp)
                        .semantics { contentDescription = backDescription }
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("‹", color = LocalDripAccent.current, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(
                text = title,
                color = DripColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            actions()
        }
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 1.dp)
                .background(LocalDripAccent.current.copy(alpha = 0.5f)),
        )
        if (scrollable) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                content(PaddingValues(0.dp))
            }
        } else {
            Box(Modifier.fillMaxSize()) {
                content(PaddingValues(0.dp))
            }
        }
    }
}

/** Consistent loading / empty / error block so no screen invents its own (AGENTS.md code standards). */
@Composable
fun StateMessage(
    text: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    Box(
        modifier.fillMaxWidth().padding(vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (accent) LocalDripAccent.current else DripColors.TextDim,
            fontSize = 13.sp,
        )
    }
}
