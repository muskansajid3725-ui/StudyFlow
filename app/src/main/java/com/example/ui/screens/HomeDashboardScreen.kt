package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ScheduleStatus
import com.example.model.SessionStatus
import com.example.model.StudySchedule
import com.example.ui.components.AnimatedStudyProgressRing
import com.example.ui.components.EmptyRoutineCard
import com.example.ui.components.StudySurfaceCard
import com.example.ui.components.TimelineScheduleItemRow
import com.example.ui.theme.LocalStudyColors
import com.example.util.DateTimeUtils
import com.example.util.StudyStrings
import com.example.viewmodel.StudyDashboardData
import java.util.Calendar

@Composable
fun HomeDashboardScreen(
    data: StudyDashboardData,
    strings: StudyStrings,
    onAddSubjectClick: () -> Unit,
    onCreateScheduleClick: () -> Unit,
    onStartTimerClick: () -> Unit,
    onViewStatsClick: () -> Unit,
    onStartSession: (StudySchedule) -> Unit,
    onCompleteSession: (StudySchedule, String) -> Unit,
    onSkipSession: (StudySchedule, String) -> Unit,
    onEditSchedule: (StudySchedule) -> Unit
) {
    val studyColors = LocalStudyColors.current
    val language = data.settings.languageEnum
    val todayDate = remember { DateTimeUtils.todayDateString() }
    val todayIso = remember { DateTimeUtils.todayIsoWeekday() }
    val todayItems = remember(data.schedules, data.sessions, todayDate, todayIso) {
        DateTimeUtils.buildDailyScheduleItems(
            schedules = data.schedules,
            sessions = data.sessions,
            dateString = todayDate,
            dayOfWeekIso = todayIso
        )
    }

    val plannedMinutes = remember(todayItems) {
        todayItems.sumOf { it.schedule.durationMinutes }
    }
    val completedScheduleMinutes = remember(todayItems) {
        todayItems.filter { it.status == ScheduleStatus.COMPLETED }
            .sumOf { it.sessionForDate?.actualMinutes?.toInt() ?: it.schedule.durationMinutes }
    }
    val freeTimerSessionsToday = remember(data.sessions, todayDate) {
        data.sessions.filter {
            it.dateString == todayDate &&
                it.statusEnum == SessionStatus.COMPLETED &&
                it.scheduleId.isBlank()
        }
    }
    val freeTimerMinutesToday = remember(freeTimerSessionsToday) {
        freeTimerSessionsToday.sumOf { it.actualMinutes.toInt() }
    }
    val completedSessionsCountToday = remember(todayItems, freeTimerSessionsToday) {
        todayItems.count { it.status == ScheduleStatus.COMPLETED } + freeTimerSessionsToday.size
    }
    val totalCompletedMinutes = completedScheduleMinutes + freeTimerMinutesToday
    val remainingMinutes = (plannedMinutes - completedScheduleMinutes).coerceAtLeast(0)
    val progressRatio = when {
        plannedMinutes > 0 -> (completedScheduleMinutes.toFloat() / plannedMinutes.toFloat()).coerceIn(0f, 1f)
        totalCompletedMinutes > 0 -> 1f
        else -> 0f
    }
    val percentInt = (progressRatio * 100).toInt()
    val quoteIndex = remember(todayDate) {
        (Calendar.getInstance().get(Calendar.DAY_OF_YEAR)) % strings.motivationalQuotes.size
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // 1. Welcome Card with Soft Purple-Blue Gradient & Subtle Illustration
        item {
            GreetingHeroCard(
                userName = data.settings.userName,
                greeting = strings.greetingForHour(DateTimeUtils.currentHourOfDay()),
                dateText = DateTimeUtils.formatFullDate(Calendar.getInstance(), language),
                quote = strings.motivationalQuotes[quoteIndex]
            )
        }

        // 2. Study Progress Dashboard
        item {
            StudySurfaceCard(contentPadding = PaddingValues(18.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.todaysOverview,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = studyColors.primaryAccent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "${DateTimeUtils.formatNumber(todayItems.size, language)} ${strings.totalSessionsLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = studyColors.primaryAccent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AnimatedStudyProgressRing(
                        progress = progressRatio,
                        centerTitle = "${DateTimeUtils.formatNumber(percentInt, language)}%",
                        centerSubtitle = strings.completedTime,
                        progressColor = if (percentInt >= 100) studyColors.success else studyColors.primaryAccent,
                        secondaryColor = if (percentInt >= 100) studyColors.secondaryAccent else studyColors.secondaryAccent
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OverviewMetricTile(
                                label = strings.completedTime,
                                value = DateTimeUtils.formatDurationCompact(totalCompletedMinutes, language),
                                accent = studyColors.success,
                                modifier = Modifier.weight(1f)
                            )
                            OverviewMetricTile(
                                label = strings.plannedTime,
                                value = DateTimeUtils.formatDurationCompact(plannedMinutes, language),
                                accent = studyColors.primaryAccent,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OverviewMetricTile(
                                label = strings.remainingTime,
                                value = DateTimeUtils.formatDurationCompact(remainingMinutes, language),
                                accent = studyColors.warning,
                                modifier = Modifier.weight(1f)
                            )
                            OverviewMetricTile(
                                label = strings.completedSessionsCount,
                                value = DateTimeUtils.formatNumber(completedSessionsCountToday, language),
                                accent = studyColors.secondaryAccent,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 3. Quick Actions (4 compact buttons in balanced 2x2 grid)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.quickActions,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QuickActionButton(
                        icon = Icons.Rounded.Add,
                        label = strings.quickNewRoutineShort,
                        accentColor = studyColors.primaryAccent,
                        testTag = "quick_create_schedule",
                        onClick = onCreateScheduleClick,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionButton(
                        icon = Icons.Rounded.LibraryAdd,
                        label = strings.addSubject,
                        accentColor = studyColors.secondaryAccent,
                        testTag = "quick_add_subject",
                        onClick = onAddSubjectClick,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QuickActionButton(
                        icon = Icons.Rounded.Timer,
                        label = strings.startTimer,
                        accentColor = studyColors.success,
                        testTag = "quick_start_timer",
                        onClick = onStartTimerClick,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionButton(
                        icon = Icons.Rounded.BarChart,
                        label = strings.quickStatsShort,
                        accentColor = studyColors.warning,
                        testTag = "quick_view_stats",
                        onClick = onViewStatsClick,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. Today's Schedule Vertical Timeline
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = strings.todaysSchedule,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${DateTimeUtils.formatNumber(todayItems.size, language)} ${strings.totalSessionsLabel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = studyColors.secondaryAccent
                )
            }
        }

        if (todayItems.isEmpty()) {
            item {
                EmptyRoutineCard(
                    title = strings.noScheduleTodayTitle,
                    body = strings.noScheduleTodayBody,
                    buttonLabel = strings.createFirstRoutineBtn,
                    onActionClick = onCreateScheduleClick
                )
            }
        } else {
            itemsIndexed(todayItems, key = { _, item -> item.schedule.id }) { index, item ->
                val subject = data.subjects.firstOrNull { it.id == item.schedule.subjectId }
                TimelineScheduleItemRow(
                    item = item,
                    subject = subject,
                    isLast = index == todayItems.lastIndex,
                    language = language,
                    strings = strings,
                    onStartStudying = { onStartSession(item.schedule) },
                    onMarkCompleted = { onCompleteSession(item.schedule, todayDate) },
                    onSkip = { onSkipSession(item.schedule, todayDate) },
                    onReschedule = { onEditSchedule(item.schedule) }
                )
            }
        }
    }
}

@Composable
private fun GreetingHeroCard(
    userName: String,
    greeting: String,
    dateText: String,
    quote: String
) {
    val fullGreeting = if (userName.isNotBlank()) "$greeting, $userName!" else "$greeting!"
    val shape = RoundedCornerShape(24.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF282166),
                        Color(0xFF1A2552),
                        Color(0xFF103454)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF8175FF).copy(alpha = 0.45f),
                        Color(0xFF20C4E8).copy(alpha = 0.35f)
                    )
                ),
                shape = shape
            )
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_study_hero),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.16f,
            modifier = Modifier.matchParentSize()
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Surface(
                color = Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(50)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WbSunny,
                        contentDescription = null,
                        tint = Color(0xFFFFD166),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFF4F6FC)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = fullGreeting,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFF4F6FC)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = quote,
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFD5DEF5)
            )
        }
    }
}

@Composable
private fun OverviewMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val studyColors = LocalStudyColors.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(studyColors.secondarySurface)
            .border(1.dp, studyColors.border, shape)
            .padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun QuickActionButton(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val studyColors = LocalStudyColors.current
    val shape = RoundedCornerShape(18.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(shape)
            .background(studyColors.primarySurface)
            .border(1.dp, studyColors.border, shape)
            .clickable(onClick = onClick)
            .heightIn(min = 54.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accentColor.copy(alpha = 0.16f))
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
