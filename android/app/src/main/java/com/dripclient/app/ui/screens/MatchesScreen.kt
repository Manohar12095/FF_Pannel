package com.dripclient.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dripclient.app.AppContainer
import com.dripclient.app.R
import com.dripclient.app.domain.MatchMode
import com.dripclient.app.domain.MatchRecord
import com.dripclient.app.domain.StatsCalculator
import com.dripclient.app.domain.StatsSummary
import com.dripclient.app.domain.TrendWindow
import com.dripclient.app.ui.components.ScreenScaffold
import com.dripclient.app.ui.components.StateMessage
import com.dripclient.app.ui.theme.DripCard
import com.dripclient.app.ui.theme.DripChip
import com.dripclient.app.ui.theme.DripColors
import com.dripclient.app.ui.theme.DripDivider
import com.dripclient.app.ui.theme.DripHelper
import com.dripclient.app.ui.theme.DripSectionTitle
import com.dripclient.app.ui.theme.NeonButton
import com.dripclient.app.ui.theme.NeonButtonStyle
import com.dripclient.app.ui.theme.LocalDripAccent
import com.dripclient.app.ui.theme.StatusBadge
import java.text.DateFormat
import java.util.Date

/** Match logbook (docs/PRODUCT_SPEC.md 5.8). Everything is typed in by the user and stays local. */
@Composable
fun MatchesScreen(
    container: AppContainer,
    onOpen: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val matches by container.matchRepository.observeAll().collectAsStateWithLifecycle(emptyList())
    var modeFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var windowName by rememberSaveable { mutableStateOf(TrendWindow.THIRTY_DAYS.name) }
    val window = TrendWindow.entries.firstOrNull { it.name == windowName } ?: TrendWindow.THIRTY_DAYS
    val mode = modeFilter?.let { name -> MatchMode.entries.firstOrNull { it.name == name } }

    val filtered = remember(matches, mode, window) {
        StatsCalculator.filter(
            matches = matches,
            mode = mode,
            window = window,
            nowEpochSeconds = container.clock.nowEpochSeconds(),
        )
    }
    val summary: StatsSummary = remember(filtered) { StatsCalculator.summarize(filtered) }

    ScreenScaffold(title = stringResource(R.string.matches_title), onBack = onBack) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeonButton(
                text = stringResource(R.string.matches_add),
                onClick = { onOpen(0L) },
                modifier = Modifier.weight(1f),
                height = 40,
            )
            NeonButton(
                text = stringResource(R.string.matches_export),
                enabled = matches.isNotEmpty(),
                onClick = {
                    val csv = StatsCalculator.toCsv(matches)
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_TEXT, csv)
                        putExtra(Intent.EXTRA_SUBJECT, "DRIP CLIENT matches")
                    }
                    context.startActivity(Intent.createChooser(send, context.getString(R.string.matches_share_title)))
                },
                style = NeonButtonStyle.Outlined,
                modifier = Modifier.weight(1f),
                height = 40,
            )
        }

        DripSectionTitle(stringResource(R.string.matches_title))
        DripCard {
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatCell(stringResource(R.string.matches_stats_matches), summary.matches.toString(), Modifier.weight(1f))
                    StatCell(stringResource(R.string.matches_stats_wins), summary.wins.toString(), Modifier.weight(1f))
                    StatCell(stringResource(R.string.matches_stats_winrate), "${summary.winRatePercent}%", Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatCell(stringResource(R.string.matches_stats_kd), "%.2f".format(summary.kdRatio), Modifier.weight(1f))
                    StatCell(
                        stringResource(R.string.matches_stats_avg_kills),
                        "%.1f".format(summary.averageKills),
                        Modifier.weight(1f),
                    )
                    StatCell(
                        stringResource(R.string.matches_stats_headshot),
                        "${summary.headshotRatePercent}%",
                        Modifier.weight(1f),
                    )
                }
            }
        }

        DripSectionTitle(stringResource(R.string.matches_trend))
        DripCard {
            TrendBars(summary.killsTrend)
        }

        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.matches_filter_mode), color = DripColors.TextDim, fontSize = 11.sp)
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DripChip(
                text = stringResource(R.string.matches_all),
                selected = mode == null,
                onClick = { modeFilter = null },
            )
            MatchMode.entries.forEach { option ->
                DripChip(
                    text = option.label,
                    selected = mode == option,
                    onClick = { modeFilter = option.name },
                )
            }
        }
        Text(stringResource(R.string.matches_filter_window), color = DripColors.TextDim, fontSize = 11.sp)
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TrendWindow.entries.forEach { option ->
                DripChip(
                    text = option.label,
                    selected = window == option,
                    onClick = { windowName = option.name },
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        if (filtered.isEmpty()) {
            StateMessage(stringResource(R.string.matches_empty))
        } else {
            DripCard {
                Column {
                    filtered.sortedByDescending { it.playedAtEpochSeconds }.forEachIndexed { index, record ->
                        MatchRow(record) { onOpen(record.id) }
                        if (index != filtered.lastIndex) DripDivider()
                    }
                }
            }
        }
        DripHelper(stringResource(R.string.profile_local_only))
    }
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .background(DripColors.SurfaceRaised, RoundedCornerShape(8.dp))
            .padding(8.dp),
    ) {
        Text(label, color = DripColors.TextDim, fontSize = 10.sp, maxLines = 1)
        Text(value, color = DripColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TrendBars(kills: List<Int>) {
    val accent = LocalDripAccent.current
    if (kills.isEmpty()) {
        Text(stringResource(R.string.matches_empty), color = DripColors.TextDim, fontSize = 12.sp)
        return
    }
    val max = kills.max().coerceAtLeast(1)
    Row(
        Modifier.fillMaxWidth().height(80.dp).padding(top = 4.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        kills.forEach { value ->
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 2.dp)
                    .height((2 + (value.toFloat() / max) * 70).dp)
                    .background(accent.copy(alpha = 0.8f), RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)),
            )
        }
    }
}

@Composable
private fun MatchRow(record: MatchRecord, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                record.mode.label,
                color = DripColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                    .format(Date(record.playedAtEpochSeconds * 1000L)),
                color = DripColors.TextDim,
                fontSize = 11.sp,
            )
        }
        Text(
            "${record.kills} K",
            color = DripColors.TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.width(8.dp))
        StatusBadge(
            text = if (record.isWin) stringResource(R.string.matches_win) else stringResource(R.string.matches_loss),
            color = if (record.isWin) DripColors.Success else DripColors.TextDim,
        )
    }
}
