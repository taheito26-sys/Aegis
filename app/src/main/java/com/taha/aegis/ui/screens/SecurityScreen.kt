package com.taha.aegis.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.taha.aegis.data.CheckStatus
import com.taha.aegis.data.ScanRecord
import com.taha.aegis.ui.AegisViewModel
import com.taha.aegis.ui.components.AegisBackground
import com.taha.aegis.ui.components.AegisHeader
import com.taha.aegis.ui.components.CheckRow
import com.taha.aegis.ui.components.GlassCard
import com.taha.aegis.ui.components.ScoreRing
import com.taha.aegis.ui.theme.Mint
import com.taha.aegis.ui.theme.Blue
import com.taha.aegis.ui.theme.Border
import com.taha.aegis.ui.theme.SurfaceHigh
import com.taha.aegis.ui.theme.TextPrimary
import com.taha.aegis.ui.theme.TextSecondary
import com.taha.aegis.util.handleFix
import com.taha.aegis.util.toRelativeTime
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class CheckFilter { ALL, ISSUES, PASSED }

@Composable
fun SecurityScreen(viewModel: AegisViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var filter by remember { mutableStateOf(CheckFilter.ALL) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshSystemState()
    }

    val scoredChecks = state.checks.filter { it.status != CheckStatus.INFO }
    val filtered = when (filter) {
        CheckFilter.ALL -> state.checks
        CheckFilter.ISSUES -> state.checks.filter {
            it.status == CheckStatus.FAIL || it.status == CheckStatus.WARN
        }
        CheckFilter.PASSED -> state.checks.filter { it.status == CheckStatus.PASS }
    }

    AegisBackground {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, top = 14.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                AegisHeader(
                    title = "Security scan",
                    subtitle = "Last scan ${state.lastScanAt.toRelativeTime()}"
                ) {
                    IconButton(onClick = viewModel::refresh, enabled = !state.scanning) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Rescan",
                            tint = if (state.scanning) TextSecondary else Mint
                        )
                    }
                }
            }

            item {
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ScoreRing(score = state.score, grade = state.grade, diameter = 96.dp)
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(
                                text = "${state.passedCount} of ${scoredChecks.size} checks passed",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = if (state.issueCount == 0) {
                                    "Nothing needs your attention."
                                } else {
                                    "${state.issueCount} item${if (state.issueCount == 1) "" else "s"} to review."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "Heuristic score — not a guarantee.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            item { ScoreTrendCard(history = state.history) }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CheckFilter.entries.forEach { option ->
                        FilterChip(
                            selected = filter == option,
                            onClick = { filter = option },
                            label = {
                                Text(
                                    when (option) {
                                        CheckFilter.ALL -> "All"
                                        CheckFilter.ISSUES -> "Issues"
                                        CheckFilter.PASSED -> "Passed"
                                    }
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = SurfaceHigh,
                                labelColor = TextSecondary,
                                selectedContainerColor = Mint.copy(alpha = 0.16f),
                                selectedLabelColor = Mint
                            )
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = "No checks match this filter.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                items(filtered, key = { it.id }) { check ->
                    CheckRow(check = check, onFix = { context.handleFix(it) })
                }
            }

            item {
                GlassCard {
                    Text(
                        text = "About this scan",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Aegis reads settings that Android exposes to apps. It cannot detect every threat, and a good score does not replace keeping your system updated and installing apps from trusted sources.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun ScoreTrendCard(history: List<ScanRecord>) {
    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Score trend",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (history.isEmpty()) "No history yet" else "${history.size} scan${if (history.size == 1) "" else "s"}",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        Spacer(Modifier.height(10.dp))
        if (history.isEmpty()) {
            Text(
                text = "Run a scan to start a local trend. The last 90 results stay on this phone.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        } else {
            val points = history.takeLast(14)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
            ) {
                val stepX = size.width / (points.size.coerceAtLeast(2) - 1)
                val chartHeight = size.height - 8.dp.toPx()
                val gridColor = Border.copy(alpha = 0.5f)
                for (line in 0..4) {
                    val y = chartHeight * line / 4f
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f
                    )
                }
                val path = Path()
                points.forEachIndexed { index, record ->
                    val x = if (points.size == 1) size.width / 2 else stepX * index
                    val y = chartHeight - (record.score / 100f) * chartHeight
                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = Mint,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
                points.forEachIndexed { index, record ->
                    val x = if (points.size == 1) size.width / 2 else stepX * index
                    val y = chartHeight - (record.score / 100f) * chartHeight
                    drawCircle(color = if (record.issues == 0) Mint else Blue, radius = 3.5.dp.toPx(), center = Offset(x, y))
                }
            }
            Spacer(Modifier.height(8.dp))
            val latest = points.last()
            Text(
                text = "Latest ${latest.score}/100 (${latest.grade}) · ${latest.issues} issue(s)",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}
