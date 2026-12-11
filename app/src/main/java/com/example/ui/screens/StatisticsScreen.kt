package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.SessionStatus
import com.example.ui.components.EmptyRoutineCard
import com.example.ui.components.StudySurfaceCard
import com.example.ui.theme.LocalStudyColors
import com.example.util.DateTimeUtils
import com.example.util.StudyStrings
import com.example.util.SubjectVisuals
import com.example.viewmodel.StudyDashboardData

private enum class StatsPeriod {
    WEEKLY,
    MONTHLY,
    YEARLY
}

private data class ChartBarPoint(
    val label: String,
    val plannedMinutes: Int,
    val actualMinutes: Int
)

@Composable
fun StatisticsScreen(
    data: StudyDashboardData,
    strings: StudyStrings
) {
    val studyColors = LocalStudyColors.current
    val language = data.settings.languageEnum
    val todayDate = remember { DateTimeUtils.todayDateString() }
    val weekDates = remember(data.settings.weekStartDay) {
        DateTimeUtils.currentWeekDates(data.settings.weekStartDay.toInt())
    }
    val weekDateSet = remember(weekDates) { weekDates.map { it.second }.toSet() }

    var selectedPeriod by remember { mutableStateOf(StatsPeriod.WEEKLY) }

    val completedSessions = remember(data.sessions) {
        data.sessions.filter { it.statusEnum == SessionStatus.COMPLETED }
    }

    val todayMinutes = remember(completedSessions, todayDate) {
        completedSessions.filter { it.dateString == todayDate }.sumOf { it.actualMinutes.toInt() }
    }

    val weekMinutes = remember(completedSessions, weekDateSet) {
        completedSessions.filter { it.dateString in weekDateSet }.sumOf { it.actualMinutes.toInt() }
    }

    val streakDays = remember(completedSessions) {
        DateTimeUtils.computeStudyStreakDays(completedSessions)
    }

    val completionRatePercent = remember(data.sessions) {
        val finishedOrSkipped = data.sessions.filter {
            it.statusEnum == SessionStatus.COMPLETED || it.statusEnum == SessionStatus.SKIPPED
        }
        if (finishedOrSkipped.isEmpty()) 0
        else ((finishedOrSkipped.count { it.statusEnum == SessionStatus.COMPLETED } * 100f) / finishedOrSkipped.size).toInt()
    }

    val chartPoints = remember(selectedPeriod, weekDates, data.schedules, completedSessions, language) {
        when (selectedPeriod) {
            StatsPeriod.WEEKLY -> weekDates.map { (iso, dateStr) ->
                val planned = data.schedules
                    .filter { DateTimeUtils.scheduleAppliesToDate(it, dateStr, iso) }
                    .sumOf { it.durationMinutes }
                val actual = completedSessions
                    .filter { it.dateString == dateStr }
                    .sumOf { it.actualMinutes.toInt() }
                ChartBarPoint(
                    label = DateTimeUtils.weekdayShortName(iso, language),
                    plannedMinutes = planned,
                    actualMinutes = actual
                )
            }

            StatsPeriod.MONTHLY -> DateTimeUtils.lastFourWeekWindows(language).map { (label, days) ->
                val daySet = days.map { it.second }.toSet()
                val planned = days.sumOf { (iso, dateStr) ->
                    data.schedules
                        .filter { DateTimeUtils.scheduleAppliesToDate(it, dateStr, iso) }
                        .sumOf { it.durationMinutes }
                }
                val actual = completedSessions
                    .filter { it.dateString in daySet }
                    .sumOf { it.actualMinutes.toInt() }
                ChartBarPoint(label = label, plannedMinutes = planned, actualMinutes = actual)
            }

            StatsPeriod.YEARLY -> DateTimeUtils.recentMonthBuckets(language, count = 6).map { (monthPrefix, label, days) ->
                val planned = days.sumOf { (iso, dateStr) ->
                    data.schedules
                        .filter { DateTimeUtils.scheduleAppliesToDate(it, dateStr, iso) }
                        .sumOf { it.durationMinutes }
                }
                val actual = completedSessions
                    .filter { it.dateString.startsWith(monthPrefix) }
                    .sumOf { it.actualMinutes.toInt() }
                ChartBarPoint(label = label, plannedMinutes = planned, actualMinutes = actual)
            }
        }
    }

    val periodDateFilter: (String) -> Boolean = remember(selectedPeriod, weekDateSet, todayDate) {
        val currentMonthPrefix = todayDate.take(7)
        val currentYearPrefix = todayDate.take(4)
        when (selectedPeriod) {
            StatsPeriod.WEEKLY -> { date -> date in weekDateSet || completedSessions.none { it.dateString in weekDateSet } }
            StatsPeriod.MONTHLY -> { date -> date.startsWith(currentMonthPrefix) }
            StatsPeriod.YEARLY -> { date -> date.startsWith(currentYearPrefix) }
        }
    }

    val filteredCompleted = remember(completedSessions, selectedPeriod, periodDateFilter) {
        val scoped = completedSessions.filter { periodDateFilter(it.dateString) }
        scoped.ifEmpty { completedSessions }
    }

    val subjectTotals = remember(filteredCompleted, data.subjects) {
        filteredCompleted.groupBy { it.subjectId }.map { (subId, listForSub) ->
            val subject = data.subjects.firstOrNull { it.id == subId }
            val name = subject?.name ?: listForSub.firstOrNull()?.subjectName ?: "Subject"
            val colorHex = subject?.colorHex ?: listForSub.firstOrNull()?.subjectColorHex ?: "#8175FF"
            val mins = listForSub.sumOf { it.actualMinutes.toInt() }
            Triple(name, colorHex, mins)
        }.sortedByDescending { it.third }
    }
    val totalAllSubjectMinutes = remember(subjectTotals) {
        subjectTotals.sumOf { it.third }.coerceAtLeast(1)
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = strings.statsTitle,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        // Encouragement Strip
        item {
            val bannerShape = RoundedCornerShape(18.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(bannerShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                studyColors.primaryAccent.copy(alpha = 0.16f),
                                studyColors.secondaryAccent.copy(alpha = 0.10f)
                            )
                        )
                    )
                    .border(1.dp, studyColors.primaryAccent.copy(alpha = 0.25f), bannerShape)
                    .padding(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = studyColors.primaryAccent
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = strings.statsEncouragement,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StatKpiCard(
                        icon = Icons.Rounded.Schedule,
                        label = strings.todayStudied,
                        value = DateTimeUtils.formatDurationCompact(todayMinutes, language),
                        accent = studyColors.primaryAccent,
                        modifier = Modifier.weight(1f)
                    )
                    StatKpiCard(
                        icon = Icons.AutoMirrored.Rounded.TrendingUp,
                        label = strings.weekStudied,
                        value = DateTimeUtils.formatDurationCompact(weekMinutes, language),
                        accent = studyColors.secondaryAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StatKpiCard(
                        icon = Icons.Rounded.LocalFireDepartment,
                        label = strings.studyStreakLabel,
                        value = "${DateTimeUtils.formatNumber(streakDays, language)} ${strings.daysUnit}",
                        accent = studyColors.warning,
                        modifier = Modifier.weight(1f)
                    )
                    StatKpiCard(
                        icon = Icons.Rounded.CheckCircle,
                        label = strings.completionRateLabel,
                        value = "${DateTimeUtils.formatNumber(completionRatePercent, language)}%",
                        accent = studyColors.success,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Period Filter + Planned vs Completed Bar Chart
        item {
            StudySurfaceCard(contentPadding = PaddingValues(18.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(studyColors.secondarySurface)
                        .padding(4.dp)
                ) {
                    val periodItems = listOf(
                        StatsPeriod.WEEKLY to strings.statsPeriodWeekly,
                        StatsPeriod.MONTHLY to strings.statsPeriodMonthly,
                        StatsPeriod.YEARLY to strings.statsPeriodYearly
                    )
                    periodItems.forEach { (period, label) ->
                        val active = selectedPeriod == period
                        val pillShape = RoundedCornerShape(11.dp)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 40.dp)
                                .clip(pillShape)
                                .then(
                                    if (active) {
                                        Modifier.background(
                                            Brush.horizontalGradient(
                                                listOf(studyColors.primaryAccent, Color(0xFF5D50E6))
                                            )
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { selectedPeriod = period }
                                .testTag("stats_period_${period.name.lowercase()}")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = when (selectedPeriod) {
                        StatsPeriod.WEEKLY -> strings.weeklyChartTitle
                        StatsPeriod.MONTHLY -> strings.monthlyChartTitle
                        StatsPeriod.YEARLY -> strings.yearlyChartTitle
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    LegendDot(
                        color = studyColors.primaryAccent.copy(alpha = 0.28f),
                        label = strings.plannedLegend
                    )
                    LegendDot(
                        color = studyColors.secondaryAccent,
                        label = strings.actualLegend
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))

                val maxMinutes = chartPoints.maxOfOrNull {
                    maxOf(it.plannedMinutes, it.actualMinutes)
                }?.coerceAtLeast(30) ?: 60
                val plannedColor = studyColors.primaryAccent.copy(alpha = 0.26f)
                val actualBrush = Brush.verticalGradient(
                    colors = listOf(studyColors.secondaryAccent, studyColors.primaryAccent)
                )

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp)
                ) {
                    val slotWidth = size.width / chartPoints.size.coerceAtLeast(1)
                    val barWidth = (slotWidth * 0.26f).coerceIn(10f, 28f)
                    val maxBarHeight = size.height - 8f

                    chartPoints.forEachIndexed { idx, bar ->
                        val centerX = slotWidth * idx + slotWidth / 2f
                        val plannedH = (bar.plannedMinutes.toFloat() / maxMinutes) * maxBarHeight
                        val actualH = (bar.actualMinutes.toFloat() / maxMinutes) * maxBarHeight

                        if (plannedH > 0f) {
                            drawRoundRect(
                                color = plannedColor,
                                topLeft = Offset(centerX - barWidth - 3f, size.height - plannedH),
                                size = Size(barWidth, plannedH),
                                cornerRadius = CornerRadius(10f, 10f)
                            )
                        }
                        if (actualH > 0f) {
                            drawRoundRect(
                                brush = actualBrush,
                                topLeft = Offset(centerX + 3f, size.height - actualH),
                                size = Size(barWidth, actualH),
                                cornerRadius = CornerRadius(10f, 10f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    chartPoints.forEach { bar ->
                        Text(
                            text = bar.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Subject-wise Distribution
        item {
            Text(
                text = strings.subjectBreakdownTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (subjectTotals.isEmpty()) {
            item {
                EmptyRoutineCard(
                    title = strings.completedSessionsCount,
                    body = strings.noStatsYet,
                    buttonLabel = null,
                    onActionClick = null
                )
            }
        } else {
            item {
                StudySurfaceCard(contentPadding = PaddingValues(18.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        subjectTotals.forEach { (name, colorHex, mins) ->
                            val color = SubjectVisuals.parseColor(colorHex)
                            val pct = (mins.toFloat() / totalAllSubjectMinutes.toFloat()).coerceIn(0f, 1f)
                            Column {
                                Row(
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${DateTimeUtils.formatDurationCompact(mins, language)} (${DateTimeUtils.formatNumber((pct * 100).toInt(), language)}%)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = color
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { pct },
                                    color = color,
                                    trackColor = studyColors.secondarySurface,
                                    strokeCap = StrokeCap.Round,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.recentSessionsTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${DateTimeUtils.formatNumber(completedSessions.size, language)} ${strings.completedSessionsCount}",
                        style = MaterialTheme.typography.labelMedium,
                        color = studyColors.secondaryAccent
                    )
                }
            }

            items(completedSessions.take(15), key = { it.id }) { session ->
                val color = SubjectVisuals.parseColor(session.subjectColorHex)
                val rowShape = RoundedCornerShape(18.dp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(rowShape)
                        .background(studyColors.primarySurface)
                        .border(1.dp, studyColors.border, rowShape)
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(color)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = session.subjectName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = DateTimeUtils.formatTimestampDate(
                                    session.completedAtMillis.takeIf { it > 0L } ?: session.startedAtMillis,
                                    language
                                ).ifBlank { DateTimeUtils.formatShortDate(session.dateString, language) },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Surface(
                        color = studyColors.successContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = DateTimeUtils.formatDurationCompact(session.actualMinutes.toInt(), language),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = studyColors.success,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatKpiCard(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val studyColors = LocalStudyColors.current
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(studyColors.primarySurface)
            .border(1.dp, studyColors.border, shape)
            .padding(15.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
