package com.dripclient.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dripclient.app.AppContainer
import com.dripclient.app.R
import com.dripclient.app.data.settings.Settings
import com.dripclient.app.domain.ProgressCalculator
import com.dripclient.app.domain.ProgressSnapshot
import com.dripclient.app.ui.components.ScreenScaffold
import com.dripclient.app.ui.theme.DripCard
import com.dripclient.app.ui.theme.DripColors
import com.dripclient.app.ui.theme.DripHelper
import com.dripclient.app.ui.theme.DripSectionTitle
import com.dripclient.app.ui.theme.DripSlider
import com.dripclient.app.ui.theme.LocalDripAccent
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Training Progress (docs/PRODUCT_SPEC.md 5.9): XP, level, streak, weekly goal, 7-day chart. */
@Composable
fun ProgressScreen(container: AppContainer, onBack: () -> Unit) {
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(Settings.DEFAULT)
    val sessions by container.trainingRepository.observePoints().collectAsStateWithLifecycle(emptyList())
    val lessons by container.lessonRepository.observePoints().collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()

    val snapshot: ProgressSnapshot = remember(sessions, lessons, settings.weeklyGoalMinutes) {
        ProgressCalculator.snapshot(
            sessions = sessions,
            lessons = lessons,
            nowEpochSeconds = container.clock.nowEpochSeconds(),
            zone = container.clock.zone(),
            weeklyGoalMinutes = settings.weeklyGoalMinutes,
        )
    }

    ScreenScaffold(title = stringResource(R.string.progress_title), onBack = onBack) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BigStat(
                label = stringResource(R.string.progress_streak),
                value = "${snapshot.streakDays}",
                suffix = stringResource(R.string.progress_days),
                modifier = Modifier.weight(1f),
            )
            BigStat(
                label = stringResource(R.string.progress_level),
                value = "${snapshot.level}",
                suffix = stringResource(R.string.progress_xp),
                modifier = Modifier.weight(1f),
            )
            BigStat(
                label = stringResource(R.string.progress_best_reaction),
                value = if (snapshot.bestReactionMs > 0) "${snapshot.bestReactionMs}" else "—",
                suffix = "ms",
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(10.dp))
        DripCard {
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "${stringResource(R.string.progress_level)} ${snapshot.level}",
                        color = DripColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "${snapshot.xpIntoLevel} / ${snapshot.xpForNextLevel}",
                        color = DripColors.TextDim,
                        fontSize = 12.sp,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .background(DripColors.SurfaceRaised, RoundedCornerShape(4.dp)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(snapshot.xpIntoLevel.toFloat() / snapshot.xpForNextLevel)
                            .height(8.dp)
                            .background(LocalDripAccent.current, RoundedCornerShape(4.dp)),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "${snapshot.xp} ${stringResource(R.string.progress_xp)} · ${stringResource(R.string.progress_to_next)}",
                    color = DripColors.TextDim,
                    fontSize = 11.sp,
                )
            }
        }

        DripSectionTitle(stringResource(R.string.progress_last7))
        DripCard {
            WeekChart(snapshot)
        }

        DripSectionTitle(stringResource(R.string.progress_weekly_goal))
        DripCard {
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "${snapshot.minutesThisWeek} / ${snapshot.weeklyGoalMinutes} ${stringResource(R.string.progress_minutes)}",
                        color = DripColors.TextPrimary,
                        fontSize = 13.sp,
                    )
                    Text(
                        "${snapshot.sessionsThisWeek} ${stringResource(R.string.progress_total_sessions)}",
                        color = DripColors.TextDim,
                        fontSize = 11.sp,
                    )
                }
                DripSlider(
                    value = settings.weeklyGoalMinutes.toFloat(),
                    onValueChange = { value ->
                        val rounded = (value / 5f).roundToInt() * 5
                        scope.launch { container.settingsRepository.update { it.copy(weeklyGoalMinutes = rounded) } }
                    },
                    valueRange = 15f..300f,
                    valueText = "${settings.weeklyGoalMinutes} ${stringResource(R.string.progress_minutes_short)}",
                    label = stringResource(R.string.progress_weekly_goal),
                )
                DripHelper(stringResource(R.string.progress_goal_helper))
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallStat(stringResource(R.string.progress_total_sessions), snapshot.totalSessions.toString(), Modifier.weight(1f))
            SmallStat(stringResource(R.string.progress_lessons_done), snapshot.totalLessons.toString(), Modifier.weight(1f))
        }
    }
}

@Composable
private fun WeekChart(snapshot: ProgressSnapshot) {
    val accent = LocalDripAccent.current
    val labels = listOf("M", "T", "W", "T", "F", "S", "S")
    val maxMinutes = (snapshot.weekBars.maxOfOrNull { it.minutes } ?: 0).coerceAtLeast(1)
    Row(
        Modifier.fillMaxWidth().height(120.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        snapshot.weekBars.forEachIndexed { index, bar ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (bar.minutes > 0) bar.minutes.toString() else "",
                    color = DripColors.TextDim,
                    fontSize = 9.sp,
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 3.dp)
                        .height((3 + (bar.minutes.toFloat() / maxMinutes) * 70).dp)
                        .background(
                            if (bar.sessions > 0) accent.copy(alpha = 0.85f) else DripColors.SurfaceRaised,
                            RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
                        ),
                )
                Text(
                    labels.getOrElse(index) { "·" },
                    color = DripColors.TextDim,
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun BigStat(label: String, value: String, suffix: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .background(DripColors.Surface, RoundedCornerShape(10.dp))
            .padding(10.dp),
    ) {
        Text(label, color = DripColors.TextDim, fontSize = 10.sp, maxLines = 2)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, color = DripColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(" $suffix", color = DripColors.TextDim, fontSize = 10.sp)
        }
    }
}

@Composable
private fun SmallStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .background(DripColors.Surface, RoundedCornerShape(10.dp))
            .padding(10.dp),
    ) {
        Text(label, color = DripColors.TextDim, fontSize = 10.sp)
        Text(value, color = DripColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}
