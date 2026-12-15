package com.dripclient.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dripclient.app.AppContainer
import com.dripclient.app.R
import com.dripclient.app.data.guide.GuideLesson
import com.dripclient.app.ui.components.ScreenScaffold
import com.dripclient.app.ui.components.StateMessage
import com.dripclient.app.ui.theme.DripCard
import com.dripclient.app.ui.theme.DripCheckbox
import com.dripclient.app.ui.theme.DripDivider
import com.dripclient.app.ui.theme.DripHelper
import com.dripclient.app.ui.theme.DripSectionTitle
import com.dripclient.app.ui.theme.NeonButton
import com.dripclient.app.ui.theme.NeonButtonStyle
import com.dripclient.app.ui.theme.StatusBadge
import com.dripclient.app.ui.theme.DripColors
import com.dripclient.app.ui.theme.LocalDripAccent
import kotlinx.coroutines.launch

/** Lesson list, read from `assets/guide/headshot_guide.json` (docs/PRODUCT_SPEC.md 5.3). */
@Composable
fun GuideScreen(
    container: AppContainer,
    onOpen: (String) -> Unit,
    onBack: () -> Unit,
) {
    val lessons = remember { container.guideRepository.lessons() }
    val completed by container.lessonRepository.observeCompleted().collectAsStateWithLifecycle(emptySet())

    ScreenScaffold(title = stringResource(R.string.guide_title), onBack = onBack) {
        if (lessons.isEmpty()) {
            StateMessage(stringResource(R.string.guide_empty))
            return@ScreenScaffold
        }
        Text(
            text = stringResource(R.string.guide_completed_count, completed.size, lessons.size),
            color = DripColors.TextDim,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(8.dp))
        DripCard {
            Column {
                lessons.forEachIndexed { index, lesson ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable { onOpen(lesson.id) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                lesson.title,
                                color = DripColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                "${lesson.estimatedMinutes} ${stringResource(R.string.guide_minutes)}",
                                color = DripColors.TextDim,
                                fontSize = 11.sp,
                            )
                        }
                        if (lesson.id in completed) {
                            StatusBadge(stringResource(R.string.guide_completed), DripColors.Success)
                        }
                    }
                    if (index != lessons.lastIndex) DripDivider()
                }
            }
        }
        DripHelper(stringResource(R.string.guide_offline))
    }
}

/** One lesson: steps, drill checklist, completion toggle. */
@Composable
fun GuideDetailScreen(
    container: AppContainer,
    lessonId: String,
    onBack: () -> Unit,
) {
    val lesson: GuideLesson? = remember(lessonId) { container.guideRepository.lesson(lessonId) }
    val completed by container.lessonRepository.observeCompleted().collectAsStateWithLifecycle(emptySet())
    val scope = rememberCoroutineScope()
    val ticks = remember(lessonId) { mutableStateMapOf<Int, Boolean>() }

    ScreenScaffold(title = lesson?.title ?: stringResource(R.string.guide_title), onBack = onBack) {
        if (lesson == null) {
            StateMessage(stringResource(R.string.guide_empty))
            return@ScreenScaffold
        }
        Text(
            text = lesson.summary,
            color = DripColors.TextDim,
            fontSize = 13.sp,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "${lesson.estimatedMinutes} ${stringResource(R.string.guide_minutes)}",
                color = LocalDripAccent.current,
                fontSize = 12.sp,
            )
            if (lesson.id in completed) {
                StatusBadge(stringResource(R.string.guide_completed), DripColors.Success)
            }
        }

        DripSectionTitle(stringResource(R.string.guide_steps))
        DripCard {
            Column {
                lesson.steps.forEachIndexed { index, step ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(
                            "${index + 1}.",
                            color = LocalDripAccent.current,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                        Text(step, color = DripColors.TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
            }
        }

        DripSectionTitle("${stringResource(R.string.guide_drill)} · ${lesson.drill.title}")
        DripCard {
            Column {
                lesson.drill.checklist.forEachIndexed { index, item ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 44.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(item, color = DripColors.TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        DripCheckbox(
                            checked = ticks[index] == true,
                            onCheckedChange = { isChecked -> ticks[index] = isChecked },
                            label = item,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        val isCompleted = lesson.id in completed
        NeonButton(
            text = if (isCompleted) {
                stringResource(R.string.guide_unmark)
            } else {
                stringResource(R.string.guide_mark_complete)
            },
            onClick = {
                scope.launch {
                    if (isCompleted) {
                        container.lessonRepository.clear(lesson.id)
                    } else {
                        container.lessonRepository.markComplete(lesson.id, container.clock.nowEpochSeconds())
                    }
                }
            },
            style = if (isCompleted) NeonButtonStyle.Outlined else NeonButtonStyle.Filled,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
