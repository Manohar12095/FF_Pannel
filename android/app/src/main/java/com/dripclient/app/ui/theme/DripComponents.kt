package com.dripclient.app.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** Duration helper: 0 when Reduce motion is on. */
@Composable
fun dripDuration(millis: Int): Int = if (LocalReduceMotion.current) 0 else millis

@Composable
fun DripSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    val duration = dripDuration(160)
    val accent = LocalDripAccent.current
    val thumbX by animateDpAsState(if (checked) 20.dp else 2.dp, tween(duration), label = "thumbX")
    val track by animateColorAsState(
        if (checked) accent else DripColors.SurfaceRaised, tween(duration), label = "track",
    )
    val edge by animateColorAsState(
        if (checked) accent else DripColors.Border, tween(duration), label = "edge",
    )
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier
            .heightIn(min = 40.dp)
            .semantics {
                if (label != null) contentDescription = label
                stateDescription = if (checked) "On" else "Off"
            }
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(width = 40.dp, height = 22.dp)
                .clip(shape)
                .background(track)
                .border(1.dp, edge, shape),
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
}

/** 20 dp rounded square with an animated check stroke (docs/DESIGN_SYSTEM.md). */
@Composable
fun DripCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
) {
    val duration = dripDuration(120)
    val accent = LocalDripAccent.current
    val fill by animateColorAsState(
        if (checked) accent else Color.Transparent, tween(duration), label = "checkFill",
    )
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier
            .heightIn(min = 40.dp)
            .semantics {
                if (label != null) contentDescription = label
                stateDescription = if (checked) "Checked" else "Not checked"
            }
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(20.dp)
                .clip(shape)
                .background(fill)
                .border(1.dp, if (checked) accent else DripColors.Border, shape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Text("✓", color = DripColors.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Fully custom slider (no Material look): 4 dp track, glowing thumb, value label on the right.
 * [value] is a Float so 0..1 and 8..96 both work; callers decide the label text.
 */
@Composable
fun DripSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: String? = null,
    valueText: String? = null,
    steps: Int = 0,
) {
    val accent = LocalDripAccent.current
    var widthPx by remember { mutableIntStateOf(0) }
    val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    fun emit(x: Float) {
        if (!enabled || widthPx <= 0) return
        val raw = (x / widthPx).coerceIn(0f, 1f)
        var next = valueRange.start + raw * span
        if (steps > 0) {
            val step = span / (steps + 1)
            next = valueRange.start + ((next - valueRange.start) / step).roundToInt() * step
        }
        onValueChange(next.coerceIn(valueRange.start, valueRange.endInclusive))
    }

    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .semantics {
                if (label != null) contentDescription = label
                if (valueText != null) stateDescription = valueText
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .weight(1f)
                .height(40.dp)
                .onSizeChanged { widthPx = it.width }
                .pointerInput(enabled, valueRange, steps) {
                    detectTapGestures { offset -> emit(offset.x) }
                }
                .pointerInput(enabled, valueRange, steps) {
                    detectDragGestures(
                        onDragStart = { offset -> emit(offset.x) },
                        onDrag = { change, _ -> emit(change.position.x) },
                    )
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Canvas(Modifier.fillMaxWidth().height(16.dp)) {
                val centreY = size.height / 2f
                val trackH = 4.dp.toPx()
                val radius = trackH / 2f
                drawRoundRect(
                    color = DripColors.Border,
                    topLeft = Offset(0f, centreY - radius),
                    size = androidx.compose.ui.geometry.Size(size.width, trackH),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius),
                )
                val filled = size.width * fraction
                if (filled > 0f) {
                    drawRoundRect(
                        color = accent,
                        topLeft = Offset(0f, centreY - radius),
                        size = androidx.compose.ui.geometry.Size(filled, trackH),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius),
                    )
                }
                drawCircle(color = DripColors.NeonGlow, radius = 10.dp.toPx(), center = Offset(filled, centreY))
                drawCircle(color = accent, radius = 7.dp.toPx(), center = Offset(filled, centreY))
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = 2.dp.toPx(),
                    center = Offset(filled, centreY),
                )
            }
        }
        if (valueText != null) {
            Spacer(Modifier.width(10.dp))
            Text(
                text = valueText,
                color = if (enabled) DripColors.TextPrimary else DripColors.TextDim,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.End,
                modifier = Modifier.width(52.dp),
            )
        }
    }
}

enum class NeonButtonStyle { Filled, Outlined }

@Composable
fun NeonButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: NeonButtonStyle = NeonButtonStyle.Filled,
    height: Int = 48,
) {
    val accent = LocalDripAccent.current
    val shape = RoundedCornerShape(10.dp)
    val background = when {
        !enabled -> DripColors.SurfaceRaised
        style == NeonButtonStyle.Filled -> accent
        else -> Color.Transparent
    }
    val textColor = when {
        !enabled -> DripColors.TextDim
        style == NeonButtonStyle.Filled -> DripColors.Black
        else -> accent
    }
    Box(
        modifier
            .heightIn(min = height.dp)
            .clip(shape)
            .background(background)
            .border(1.dp, if (enabled) accent else DripColors.Border, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = textColor, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
fun SectionHeader(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalDripAccent.current
    Column(modifier.fillMaxWidth().clickable(onClick = onToggle)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title.uppercase(),
                color = if (expanded) accent else DripColors.TextPrimary,
                fontSize = 12.sp,
                letterSpacing = 1.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = if (expanded) "▴" else "▾",
                color = if (expanded) accent else DripColors.TextDim,
                fontSize = 12.sp,
            )
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(if (expanded) accent else DripColors.Border),
        )
    }
}

@Composable
fun DripChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalDripAccent.current
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier
            .heightIn(min = 36.dp)
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.15f) else Color.Transparent)
            .border(1.dp, if (selected) accent else DripColors.Border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (selected) accent else DripColors.TextDim,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun StatusBadge(text: String, color: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier
            .clip(shape)
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color, shape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(text.uppercase(), color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
    }
}

@Composable
fun DripCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(DripColors.Surface)
            .border(1.dp, DripColors.Border, shape)
            .padding(12.dp),
    ) {
        content()
    }
}

/** Label left, control right. 40 dp in the overlay, 52 dp in the app. */
@Composable
fun DripRow(
    label: String,
    modifier: Modifier = Modifier,
    helper: String? = null,
    rowHeight: Int = 52,
    control: @Composable () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = rowHeight.dp).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(label, color = DripColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            if (helper != null) {
                Text(helper, color = DripColors.TextDim, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        control()
    }
}

/** Thin divider used between rows; not a shadow (docs/DESIGN_SYSTEM.md). */
@Composable
fun DripDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(DripColors.Border))
}

/** Section title inside app screens. */
@Composable
fun DripSectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        color = LocalDripAccent.current,
        fontSize = 12.sp,
        letterSpacing = 1.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier.padding(top = 8.dp, bottom = 6.dp),
    )
}

/** One-line helper paragraph (dim, wrapped). */
@Composable
fun DripHelper(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = DripColors.TextDim,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        modifier = modifier.padding(vertical = 4.dp),
    )
}
