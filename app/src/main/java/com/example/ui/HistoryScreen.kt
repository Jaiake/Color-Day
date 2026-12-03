package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.BehaviorEvent
import com.example.model.CategoryPolarity
import com.example.model.DayHistorySummary
import com.example.model.Family
import com.example.model.InsightsEngine
import com.example.ui.theme.bandFor
import com.example.ui.theme.clipChartPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    family: Family,
    events: List<BehaviorEvent>,
    onExportCsv: () -> Unit,
) {
    var periodDays by remember { mutableIntStateOf(7) }
    var selectedDayKey by remember(family.currentDayKey) { mutableStateOf(family.currentDayKey) }

    val insights = remember(events, family.currentDayKey, periodDays, family.timeZoneId) {
        InsightsEngine.computePeriodInsights(
            events = events,
            todayDayKey = family.currentDayKey,
            periodDays = periodDays,
            timeZoneId = family.timeZoneId,
        )
    }

    val selectedDayEvents = remember(events, selectedDayKey) {
        events.filter { it.dayKey == selectedDayKey }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header + CSV export
        item {
            Row(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "History & Insights",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = "Parent-only observations for ${family.childName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FilledTonalButton(
                    onClick = onExportCsv,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("export_csv_button"),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("CSV")
                }
            }
        }

        // Observation vs Interpretation Transparency Note
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Recorded observations only: These summaries reflect what caregivers logged—not medical diagnoses, behavior scores, or comparisons to other children. Unlogged days are marked Unrecorded, never unsuccessful.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Weekly / Monthly Switch
        item {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
            ) {
                SegmentedButton(
                    selected = periodDays == 7,
                    onClick = { periodDays = 7 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    modifier = Modifier.testTag("history_period_weekly"),
                ) {
                    Text("Weekly (7 Days)")
                }
                SegmentedButton(
                    selected = periodDays == 30,
                    onClick = { periodDays = 30 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("history_period_monthly"),
                ) {
                    Text("Monthly (30 Days)")
                }
            }
        }

        // Key Summary Metrics
        item {
            Column(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SummaryMetricCard(
                        title = "Positive Choices",
                        value = "${insights.positiveEventsCount}",
                        subtitle = when {
                            insights.positiveTrendDelta > 0 -> "+${insights.positiveTrendDelta} vs earlier half"
                            insights.positiveTrendDelta < 0 -> "${insights.positiveTrendDelta} vs earlier half"
                            else -> "Steady observations"
                        },
                        icon = Icons.AutoMirrored.Rounded.TrendingUp,
                        modifier = Modifier.weight(1f),
                    )
                    SummaryMetricCard(
                        title = "Recoveries",
                        value = "${insights.recoveryEventsCount}",
                        subtitle = "${insights.strategyEventsCount} calming tools used",
                        icon = Icons.Rounded.AutoAwesome,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SummaryMetricCard(
                        title = "Days Recorded",
                        value = "${insights.recordedDaysCount}/${insights.totalDaysInPeriod}",
                        subtitle = "${insights.unrecordedDaysCount} unrecorded days",
                        icon = Icons.Rounded.Schedule,
                        modifier = Modifier.weight(1f),
                    )
                    SummaryMetricCard(
                        title = "Transitions",
                        value = "${insights.successfulTransitionCount} smooth",
                        subtitle = "${insights.transitionDifficultyCount} needed support",
                        icon = Icons.Rounded.SwapHoriz,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Calendar History Strip / Grid
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Calendar History",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Tap any day to inspect its timeline. Dashed neutral tiles mean no observations were logged (Unrecorded).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        insights.daySummaries.reversed().forEach { summary ->
                            CalendarDayTile(
                                summary = summary,
                                isSelected = summary.dayKey == selectedDayKey,
                                onClick = { selectedDayKey = summary.dayKey },
                            )
                        }
                    }
                }
            }
        }

        // Category Frequency Breakdown
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Observed Categories",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    if (insights.categoryFrequencies.isEmpty()) {
                        Text(
                            text = "No categorized observations recorded in this period yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val maxCount = insights.categoryFrequencies.maxOf { it.count }.coerceAtLeast(1)
                        insights.categoryFrequencies.take(8).forEach { freq ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = freq.category,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "${freq.count}×",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { freq.count.toFloat() / maxCount.toFloat() },
                                    color = when (freq.polarity) {
                                        CategoryPolarity.POSITIVE, CategoryPolarity.RECOVERY -> MaterialTheme.colorScheme.secondary
                                        CategoryPolarity.SUPPORT -> MaterialTheme.colorScheme.tertiary
                                        CategoryPolarity.NEUTRAL -> MaterialTheme.colorScheme.primary
                                    },
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Time-of-Day Patterns
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Time-of-Day Observations",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    insights.timeOfDayPatterns.forEach { pattern ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pattern.bucket.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = pattern.bucket.rangeHint,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(999.dp),
                                ) {
                                    Text(
                                        text = "${pattern.positiveCount} positive",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = RoundedCornerShape(999.dp),
                                ) {
                                    Text(
                                        text = "${pattern.supportCount} support",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Daily Behavior Timeline for Selected Day
        item {
            Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                Text(
                    text = "Timeline for $selectedDayKey",
                    style = MaterialTheme.typography.titleLarge,
                )
            }
        }

        if (selectedDayEvents.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                ) {
                    Text(
                        text = "Unrecorded day — no observations were logged on $selectedDayKey.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
        } else {
            items(selectedDayEvents, key = { it.id.ifBlank { it.clientRequestId } }) { event ->
                TimelineEventCard(
                    family = family,
                    event = event,
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun SummaryMetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CalendarDayTile(
    summary: DayHistorySummary,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val palette = MaterialTheme.clipChartPalette
    val dayNumber = summary.dayKey.takeLast(2)
    val endColor = summary.endingColor
    val bgColor = if (endColor != null) {
        palette.bandFor(endColor).softFill
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val dotColor = if (endColor != null) {
        palette.bandFor(endColor).fill
    } else {
        MaterialTheme.colorScheme.outline
    }
    val borderColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .size(width = 62.dp, height = 66.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(
                width = if (isSelected) 2.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .padding(4.dp)
            .testTag("calendar_day_${summary.dayKey}"),
    ) {
        Text(
            text = dayNumber,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(4.dp))
        if (summary.recorded) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${summary.observationCount} log",
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        } else {
            Text(
                text = "Unrec.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}
