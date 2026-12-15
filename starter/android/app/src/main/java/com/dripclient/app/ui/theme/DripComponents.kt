package com.dripclient.app.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/**
 * Animated toggle switch (reference implementation for the rest of the component set).
 * Visual size 40x22dp. In the overlay wrap it in a row with >= 40dp height so the touch target is large enough.
 * TODO: honor the Reduce motion setting by passing durationMillis = 0.
 */
@Composable
fun DripSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val thumbX by animateDpAsState(if (checked) 20.dp else 2.dp, tween(160), label = "thumbX")
    val track by animateColorAsState(
        if (checked) DripColors.NeonPurple else DripColors.SurfaceRaised, tween(160), label = "track",
    )
    val edge by animateColorAsState(
        if (checked) DripColors.NeonPurple else DripColors.Border, tween(160), label = "edge",
    )
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier
            .size(width = 40.dp, height = 22.dp)
            .clip(shape)
            .background(track)
            .border(1.dp, edge, shape)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
    ) {
        Box(
            Modifier
                .offset(x = thumbX, y = 2.dp)
                .size(18.dp)
                .clip(CircleShape)
                .background(if (checked) DripColors.Black else DripColors.TextDim),
        )
    }
}
