package com.dripclient.app.ui.screens

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dripclient.app.AppContainer
import com.dripclient.app.R
import com.dripclient.app.data.settings.Settings
import com.dripclient.app.domain.ScoreCalculator
import com.dripclient.app.domain.TrainingDifficulty
import com.dripclient.app.domain.TrainingResult
import com.dripclient.app.ui.components.ScreenScaffold
import com.dripclient.app.ui.theme.DripCard
import com.dripclient.app.ui.theme.DripChip
import com.dripclient.app.ui.theme.DripHelper
import com.dripclient.app.ui.theme.NeonButton
import com.dripclient.app.ui.theme.DripColors
import com.dripclient.app.ui.theme.LocalDripAccent
import com.dripclient.app.util.Haptics
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.random.Random

private const val SESSION_MS = 60_000L

private enum class Phase { Idle, Running, Finished }

private data class Target(val xDp: Float, val yDp: Float, val radiusDp: Float, val spawnedAtMs: Long)

/**
 * 60-second flick / reaction mini-game (docs/PRODUCT_SPEC.md 5.2).
 * The play area is DRIP CLIENT's own Compose surface; it never reads the game screen.
 */
@Composable
fun TrainingScreen(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(Settings.DEFAULT)
    val density = LocalDensity.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var difficulty by rememberSaveable { mutableStateOf(TrainingDifficulty.NORMAL.name) }
    val activeDifficulty = TrainingDifficulty.entries.firstOrNull { it.name == difficulty } ?: TrainingDifficulty.NORMAL
    var phase by remember { mutableStateOf(Phase.Idle) }
    var paused by remember { mutableStateOf(false) }
    var remainingMs by remember { mutableLongStateOf(SESSION_MS) }
    // Updated every frame but read only inside drawBehind, so it invalidates the 3 dp bar instead of
    // recomposing the screen (docs/PERF.md: no work per frame in the mini-game).
    val barProgress = remember { mutableFloatStateOf(1f) }
    var target by remember { mutableStateOf<Target?>(null) }
    val reactions = remember { mutableListOf<Int>() }
    var misses by remember { mutableStateOf(0) }
    var result by remember { mutableStateOf<TrainingResult?>(null) }
    var personalBestBefore by remember { mutableStateOf(0) }
    var isNewBest by remember { mutableStateOf(false) }

    fun reset() {
        phase = Phase.Idle
        paused = false
        remainingMs = SESSION_MS
        barProgress.floatValue = 1f
        target = null
        reactions.clear()
        misses = 0
        result = null
        isNewBest = false
    }

    fun finish() {
        val computed = ScoreCalculator.result(reactions.toList(), misses)
        result = computed
        phase = Phase.Finished
        target = null
        scope.launch {
            isNewBest = computed.score > personalBestBefore && computed.score > 0
            container.trainingRepository.save(
                difficulty = activeDifficulty.name,
                score = computed.score,
                accuracyPercent = computed.accuracyPercent,
                hits = computed.hits,
                misses = computed.misses,
                averageReactionMs = computed.averageReactionMs,
                bestReactionMs = computed.bestReactionMs,
                durationSeconds = (SESSION_MS / 1000L).toInt(),
            )
        }
    }

    val currentPhase by rememberUpdatedState(phase)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && currentPhase == Phase.Running) paused = true
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(phase, paused, activeDifficulty) {
        if (phase != Phase.Running || paused) return@LaunchedEffect
        var lastFrame = withFrameNanos { it }
        var leftMs = remainingMs
        var shownSeconds = ((leftMs + 999) / 1000).toInt()
        while (true) {
            val frame = withFrameNanos { it }
            val deltaMs = ((frame - lastFrame) / 1_000_000L).coerceAtLeast(0L)
            lastFrame = frame
            leftMs = (leftMs - deltaMs).coerceAtLeast(0L)
            barProgress.floatValue = leftMs / SESSION_MS.toFloat()
            val seconds = ((leftMs + 999) / 1000).toInt()
            if (seconds != shownSeconds) {
                shownSeconds = seconds
                remainingMs = leftMs   // one state write per second, not per frame
            }
            if (leftMs <= 0L) {
                remainingMs = 0L
                barProgress.floatValue = 0f
                finish()
                return@LaunchedEffect
            }
            val now = SystemClock.elapsedRealtime()
            val current = target
            if (current == null) {
                target = newTarget(activeDifficulty)
            } else if (now - current.spawnedAtMs > activeDifficulty.lifetimeMs) {
                misses += 1
                Haptics.light(context, settings.haptics)
                target = newTarget(activeDifficulty)
            }
        }
    }

    val liveScore = remember(reactions.size, misses) { ScoreCalculator.score(reactions.toList(), misses) }

    ScreenScaffold(title = stringResource(R.string.training_title), onBack = onBack) {
        DripHelper(stringResource(R.string.training_helper))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
            TrainingDifficulty.entries.forEach { option ->
                DripChip(
                    text = option.label,
                    selected = option == activeDifficulty,
                    onClick = {
                        if (phase != Phase.Running) {
                            difficulty = option.name
                            reset()
                        }
                    },
                )
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Metric(
                label = stringResource(R.string.training_time_left),
                value = ((remainingMs + 999) / 1000).toString() + "s",
                modifier = Modifier.weight(1f),
            )
            Metric(
                label = stringResource(R.string.training_score),
                value = liveScore.toString(),
                modifier = Modifier.weight(1f),
            )
            Metric(
                label = stringResource(R.string.training_hits),
                value = reactions.size.toString(),
                modifier = Modifier.weight(1f),
            )
            Metric(
                label = stringResource(R.string.training_misses),
                value = misses.toString(),
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(Modifier.height(10.dp))

        Box(
            Modifier
                .fillMaxWidth()
                .height(320.dp)
                .background(DripColors.Surface, RoundedCornerShape(12.dp))
                .border(1.dp, DripColors.Border, RoundedCornerShape(12.dp))
                .semantics { contentDescription = "Aim training area" }
                .pointerInput(phase, activeDifficulty, paused) {
                    detectTapGestures { offset ->
                        if (phase != Phase.Running || paused) return@detectTapGestures
                        val current = target
                        val tapX = offset.x / density.density
                        val tapY = offset.y / density.density
                        val distance = if (current == null) {
                            Float.MAX_VALUE
                        } else {
                            hypot((tapX - current.xDp).toDouble(), (tapY - current.yDp).toDouble()).toFloat()
                        }
                        if (current != null && distance <= current.radiusDp) {
                            reactions += (SystemClock.elapsedRealtime() - current.spawnedAtMs).toInt().coerceAtLeast(1)
                            Haptics.hit(context, settings.haptics)
                        } else {
                            misses += 1
                            Haptics.light(context, settings.haptics)
                        }
                        target = newTarget(activeDifficulty)
                    }
                },
        ) {
            val current = target
            if (phase == Phase.Running && current != null && !paused) {
                Box(
                    Modifier
                        .offset((current.xDp - current.radiusDp).dp, (current.yDp - current.radiusDp).dp)
                        .size((current.radiusDp * 2).dp)
                        .background(LocalDripAccent.current.copy(alpha = 0.18f), CircleShape)
                        .border(2.dp, LocalDripAccent.current, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .background(LocalDripAccent.current, CircleShape),
                    )
                }
            }
            when {
                phase == Phase.Idle -> Text(
                    text = stringResource(R.string.training_ready),
                    color = DripColors.TextDim,
                    fontSize = 13.sp,
                    modifier = Modifier.align(Alignment.Center),
                )

                paused -> Text(
                    text = stringResource(R.string.training_paused),
                    color = DripColors.Warning,
                    fontSize = 13.sp,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            if (phase == Phase.Running && !paused) {
                val accent = LocalDripAccent.current
                Box(
                    Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .drawBehind {
                            val width = size.width * barProgress.floatValue
                            if (width > 0f) drawRect(accent, size = Size(width, size.height))
                        },
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        when (phase) {
            Phase.Idle -> NeonButton(
                text = stringResource(R.string.training_start),
                onClick = {
                    reactions.clear()
                    misses = 0
                    result = null
                    isNewBest = false
                    remainingMs = SESSION_MS
                    barProgress.floatValue = 1f
                    paused = false
                    phase = Phase.Running
                    target = newTarget(activeDifficulty)
                    scope.launch { personalBestBefore = container.trainingRepository.personalBestScore() }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            Phase.Running -> {
                if (paused) {
                    NeonButton(
                        text = stringResource(R.string.action_retry),
                        onClick = { paused = false },
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    NeonButton(
                        text = stringResource(R.string.panel_minimize),
                        onClick = { paused = true },
                        modifier = Modifier.fillMaxWidth(),
                        height = 40,
                    )
                }
            }

            Phase.Finished -> {
                val shown = result
                if (shown != null) {
                    ResultsCard(shown, isNewBest, onRestart = { reset() })
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        DripHelper(stringResource(R.string.training_helper))
    }
}

@Composable
private fun ResultsCard(result: TrainingResult, isNewBest: Boolean, onRestart: () -> Unit) {
    DripCard {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.training_results),
                    color = DripColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (isNewBest) {
                    Text(stringResource(R.string.training_personal_best), color = DripColors.Success, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(6.dp))
            ResultRow(stringResource(R.string.training_score), result.score.toString())
            ResultRow(stringResource(R.string.training_accuracy), "${result.accuracyPercent}%")
            ResultRow(stringResource(R.string.training_hits), result.hits.toString())
            ResultRow(stringResource(R.string.training_misses), result.misses.toString())
            ResultRow(stringResource(R.string.training_avg_reaction), "${result.averageReactionMs} ms")
            ResultRow(stringResource(R.string.training_best_reaction), "${result.bestReactionMs} ms")
            Spacer(Modifier.height(10.dp))
            NeonButton(
                text = stringResource(R.string.training_restart),
                onClick = onRestart,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ResultRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = DripColors.TextDim, fontSize = 12.sp)
        Text(value, color = DripColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .background(DripColors.Surface, RoundedCornerShape(10.dp))
            .border(1.dp, DripColors.Border, RoundedCornerShape(10.dp))
            .padding(8.dp),
    ) {
        Text(label, color = DripColors.TextDim, fontSize = 9.sp, maxLines = 1)
        Text(value, color = DripColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

/** Random position with margin = radius + 8 dp (docs/PRODUCT_SPEC.md 5.2). */
private fun newTarget(difficulty: TrainingDifficulty): Target {
    val radius = difficulty.radiusDp.toFloat()
    val area = 296f // 320 dp height minus padding, conservative square-ish bounds
    val margin = radius + 8f
    val maxX = (area - margin).coerceAtLeast(margin + 1f)
    val x = margin + Random.nextFloat() * (maxX - margin)
    val y = margin + Random.nextFloat() * (maxX - margin)
    return Target(
        xDp = x,
        yDp = y,
        radiusDp = radius,
        spawnedAtMs = SystemClock.elapsedRealtime(),
    )
}
