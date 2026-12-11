package com.example.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.StudySchedule
import com.example.ui.components.EmptyRoutineCard
import com.example.ui.components.StudyConfirmDialog
import com.example.ui.components.StudySurfaceCard
import com.example.ui.components.TimelineScheduleItemRow
import com.example.ui.theme.LocalStudyColors
import com.example.util.DateTimeUtils
import com.example.util.StudyStrings
import com.example.viewmodel.StudyDashboardData

@Composable
fun RoutineScreen(
    data: StudyDashboardData,
    strings: StudyStrings,
    onCreateSchedule: (defaultDate: String, defaultWeekday: Int) -> Unit,
    onEditSchedule: (StudySchedule) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    onCopyDayRoutine: (List<StudySchedule>, String, Int) -> Unit,
    onStartSession: (StudySchedule) -> Unit,
    onCompleteSession: (StudySchedule, String) -> Unit,
    onSkipSession: (StudySchedule, String) -> Unit
) {
    val studyColors = LocalStudyColors.current
    val language = data.settings.languageEnum
    val weekStartIso = data.settings.weekStartDay.toInt()
    val weekDates = remember(weekStartIso) { DateTimeUtils.currentWeekDates(weekStartIso) }
    val todayIso = remember { DateTimeUtils.todayIsoWeekday() }
    var selectedWeekdayIso by remember(todayIso) { mutableIntStateOf(todayIso) }

    val selectedDateString = remember(weekDates, selectedWeekdayIso) {
        weekDates.firstOrNull { it.first == selectedWeekdayIso }?.second
            ?: DateTimeUtils.todayDateString()
    }

    val dayItems = remember(data.schedules, data.sessions, selectedDateString, selectedWeekdayIso) {
        DateTimeUtils.buildDailyScheduleItems(
            schedules = data.schedules,
            sessions = data.sessions,
            dateString = selectedDateString,
            dayOfWeekIso = selectedWeekdayIso
        )
    }

    val dayTotalMinutes = remember(dayItems) {
        dayItems.sumOf { it.schedule.durationMinutes }
    }

    val weeklyTotalMinutes = remember(data.schedules, data.sessions, weekDates) {
        weekDates.sumOf { (iso, dateStr) ->
            DateTimeUtils.buildDailyScheduleItems(
                schedules = data.schedules,
                sessions = data.sessions,
                dateString = dateStr,
                dayOfWeekIso = iso
            ).sumOf { it.schedule.durationMinutes }
        }
    }

    var showCopyDialog by remember { mutableStateOf(false) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Header Summary Card
            item {
                StudySurfaceCard(contentPadding = PaddingValues(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.weeklyRoutineTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = studyColors.secondaryAccent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${strings.weeklyTotalLabel}: ${DateTimeUtils.formatDuration(weeklyTotalMinutes, language)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = { showCopyDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = studyColors.secondarySurface,
                                contentColor = studyColors.primaryAccent
                            ),
                            modifier = Modifier
                                .heightIn(min = 46.dp)
                                .testTag("copy_routine_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.copyDayRoutine, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            // Compact 7-Day Selector Strip with Violet Highlight
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(weekDates, key = { it.first }) { (isoDay, dateStr) ->
                        val isSelected = isoDay == selectedWeekdayIso
                        val isToday = isoDay == todayIso
                        val count = data.schedules.count {
                            DateTimeUtils.scheduleAppliesToDate(it, dateStr, isoDay)
                        }
                        val pillShape = RoundedCornerShape(16.dp)

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .width(72.dp)
                                .heightIn(min = 68.dp)
                                .clip(pillShape)
                                .then(
                                    if (isSelected) {
                                        Modifier.background(
                                            Brush.linearGradient(
                                                colors = listOf(
                                                    studyColors.primaryAccent,
                                                    Color(0xFF5D50E6)
                                                )
                                            )
                                        )
                                    } else {
                                        Modifier
                                            .background(studyColors.primarySurface)
                                            .border(
                                                width = if (isToday) 1.5.dp else 1.dp,
                                                color = if (isToday) studyColors.secondaryAccent.copy(alpha = 0.7f) else studyColors.border,
                                                shape = pillShape
                                            )
                                    }
                                )
                                .clickable { selectedWeekdayIso = isoDay }
                                .padding(vertical = 10.dp, horizontal = 6.dp)
                                .testTag("routine_day_tab_$isoDay")
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = DateTimeUtils.weekdayShortName(isoDay, language),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = DateTimeUtils.formatShortDate(dateStr, language),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) Color.White.copy(alpha = 0.88f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                if (count > 0) {
                                    Spacer(modifier = Modifier.height(5.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isSelected) Color.White
                                                else studyColors.secondaryAccent
                                            )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Day Total Header
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = DateTimeUtils.weekdayFullName(selectedWeekdayIso, language),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${strings.dayTotalLabel}: ${DateTimeUtils.formatDuration(dayTotalMinutes, language)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = studyColors.primaryAccent
                    )
                }
            }

            if (dayItems.isEmpty()) {
                item {
                    EmptyRoutineCard(
                        title = DateTimeUtils.weekdayFullName(selectedWeekdayIso, language),
                        body = strings.noRoutineThisDay,
                        buttonLabel = strings.createFirstRoutineBtn,
                        onActionClick = { onCreateSchedule(selectedDateString, selectedWeekdayIso) }
                    )
                }
            } else {
                itemsIndexed(dayItems, key = { _, item -> item.schedule.id }) { index, item ->
                    val subject = data.subjects.firstOrNull { it.id == item.schedule.subjectId }
                    TimelineScheduleItemRow(
                        item = item,
                        subject = subject,
                        isLast = index == dayItems.lastIndex,
                        language = language,
                        strings = strings,
                        onStartStudying = { onStartSession(item.schedule) },
                        onMarkCompleted = { onCompleteSession(item.schedule, selectedDateString) },
                        onSkip = { onSkipSession(item.schedule, selectedDateString) },
                        onReschedule = { onEditSchedule(item.schedule) },
                        onDelete = { pendingDeleteId = item.schedule.id }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { onCreateSchedule(selectedDateString, selectedWeekdayIso) },
            containerColor = studyColors.primaryAccent,
            contentColor = Color.White,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 18.dp, bottom = 94.dp)
                .testTag("add_routine_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = strings.createSchedule)
        }
    }

    if (showCopyDialog) {
        CopyDayRoutineDialog(
            weekDates = weekDates,
            initialFromIso = selectedWeekdayIso,
            language = language,
            strings = strings,
            onCopy = { fromIso, toIso ->
                val fromDate = weekDates.firstOrNull { it.first == fromIso }?.second ?: selectedDateString
                val toDate = weekDates.firstOrNull { it.first == toIso }?.second ?: selectedDateString
                val sourceSchedules = data.schedules.filter {
                    DateTimeUtils.scheduleAppliesToDate(it, fromDate, fromIso)
                }
                onCopyDayRoutine(sourceSchedules, toDate, toIso)
                showCopyDialog = false
            },
            onDismiss = { showCopyDialog = false }
        )
    }

    if (pendingDeleteId != null) {
        StudyConfirmDialog(
            title = strings.confirmDeleteTitle,
            body = strings.confirmDeleteBody,
            confirmText = strings.delete,
            cancelText = strings.cancel,
            onConfirm = {
                pendingDeleteId?.let(onDeleteSchedule)
                pendingDeleteId = null
            },
            onDismiss = { pendingDeleteId = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CopyDayRoutineDialog(
    weekDates: List<Pair<Int, String>>,
    initialFromIso: Int,
    language: AppLanguage,
    strings: StudyStrings,
    onCopy: (fromIso: Int, toIso: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val studyColors = LocalStudyColors.current
    var fromDay by remember { mutableIntStateOf(initialFromIso) }
    var toDay by remember { mutableIntStateOf(if (initialFromIso == 7) 6 else initialFromIso + 1) }
    var fromExpanded by remember { mutableStateOf(false) }
    var toExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = studyColors.primarySurface,
        title = { Text(strings.copyDayRoutine, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ExposedDropdownMenuBox(
                    expanded = fromExpanded,
                    onExpandedChange = { fromExpanded = it }
                ) {
                    OutlinedTextField(
                        value = DateTimeUtils.weekdayFullName(fromDay, language),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(strings.copyRoutineFrom) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = fromExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = fromExpanded,
                        onDismissRequest = { fromExpanded = false }
                    ) {
                        weekDates.forEach { (iso, _) ->
                            DropdownMenuItem(
                                text = { Text(DateTimeUtils.weekdayFullName(iso, language)) },
                                onClick = {
                                    fromDay = iso
                                    fromExpanded = false
                                }
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(
                    expanded = toExpanded,
                    onExpandedChange = { toExpanded = it }
                ) {
                    OutlinedTextField(
                        value = DateTimeUtils.weekdayFullName(toDay, language),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(strings.copyRoutineTo) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = toExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = toExpanded,
                        onDismissRequest = { toExpanded = false }
                    ) {
                        weekDates.forEach { (iso, _) ->
                            DropdownMenuItem(
                                text = { Text(DateTimeUtils.weekdayFullName(iso, language)) },
                                onClick = {
                                    toDay = iso
                                    toExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCopy(fromDay, toDay) },
                enabled = fromDay != toDay,
                modifier = Modifier.testTag("confirm_copy_routine_button")
            ) {
                Text(strings.copyRoutineBtn)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
