package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.StudySchedule
import com.example.model.Subject
import com.example.ui.theme.LocalStudyColors
import com.example.util.DateTimeUtils
import com.example.util.StudyStrings
import com.example.util.SubjectVisuals
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScheduleFormBottomSheet(
    initialSchedule: StudySchedule?,
    defaultDateString: String,
    defaultWeekdayIso: Int,
    defaultReminderOffsetMinutes: Int,
    subjects: List<Subject>,
    existingSchedules: List<StudySchedule>,
    weekStartDayIso: Int,
    language: AppLanguage,
    strings: StudyStrings,
    onSave: (StudySchedule) -> Unit,
    onDelete: ((String) -> Unit)? = null,
    onRequestNotificationPermission: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedSubjectId by remember {
        mutableStateOf(
            initialSchedule?.subjectId?.takeIf { id -> subjects.any { it.id == id } }
                ?: subjects.firstOrNull()?.id.orEmpty()
        )
    }
    var recurring by remember { mutableStateOf(initialSchedule?.recurring ?: true) }
    var dateString by remember {
        mutableStateOf(
            initialSchedule?.dateString?.takeIf { it.length == 10 } ?: defaultDateString
        )
    }
    var selectedWeekdays by remember {
        mutableStateOf(
            if (initialSchedule != null && initialSchedule.weekdays.isNotEmpty()) {
                initialSchedule.weekdays.map { it.toInt() }.toSet()
            } else {
                setOf(defaultWeekdayIso)
            }
        )
    }
    var startMinute by remember {
        mutableIntStateOf(initialSchedule?.startMinuteOfDay?.toInt() ?: (16 * 60))
    }
    var endMinute by remember {
        mutableIntStateOf(initialSchedule?.endMinuteOfDay?.toInt() ?: (17 * 60))
    }
    var reminderEnabled by remember {
        mutableStateOf(initialSchedule?.reminderEnabled ?: true)
    }
    var reminderOffset by remember {
        mutableIntStateOf(
            initialSchedule?.reminderOffsetMinutes?.toInt() ?: defaultReminderOffsetMinutes
        )
    }
    var notes by remember { mutableStateOf(initialSchedule?.notes ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }

    val overlappingSchedule = remember(
        startMinute, endMinute, recurring, dateString, selectedWeekdays, existingSchedules
    ) {
        if (endMinute > startMinute) {
            DateTimeUtils.findOverlappingSchedule(
                candidateStartMin = startMinute,
                candidateEndMin = endMinute,
                candidateRecurring = recurring,
                candidateDateString = dateString,
                candidateWeekdays = selectedWeekdays.toList(),
                existingSchedules = existingSchedules,
                excludeScheduleId = initialSchedule?.id
            )
        } else null
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = LocalStudyColors.current.primarySurface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = if (initialSchedule == null) strings.newScheduleTitle else strings.editScheduleTitle,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            // 1. Subject picker
            Text(
                text = strings.selectSubject,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                subjects.forEach { subject ->
                    val isSelected = subject.id == selectedSubjectId
                    val color = SubjectVisuals.parseColor(subject.colorHex)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) color.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) color else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { selectedSubjectId = subject.id }
                            .heightIn(min = 48.dp)
                            .testTag("schedule_subject_chip_${subject.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(color)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = subject.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) color else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // 2. Schedule type: Recurring Weekly vs Single Date
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = recurring,
                    onClick = { recurring = true },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("schedule_type_recurring")
                ) {
                    Text(strings.recurringWeekly)
                }
                SegmentedButton(
                    selected = !recurring,
                    onClick = { recurring = false },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("schedule_type_single")
                ) {
                    Text(strings.singleDate)
                }
            }

            // 3. Date or Weekdays
            if (recurring) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = strings.selectWeekdays,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DateTimeUtils.orderedWeekdays(weekStartDayIso).forEach { isoDay ->
                            val selected = isoDay in selectedWeekdays
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedWeekdays = if (selected) {
                                        selectedWeekdays - isoDay
                                    } else {
                                        selectedWeekdays + isoDay
                                    }
                                },
                                label = {
                                    Text(DateTimeUtils.weekdayShortName(isoDay, language))
                                },
                                modifier = Modifier.testTag("weekday_chip_$isoDay")
                            )
                        }
                    }
                }
            } else {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("select_date_button")
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    val cal = DateTimeUtils.parseIsoDate(dateString) ?: Calendar.getInstance()
                    Text("${strings.selectDate}: ${DateTimeUtils.formatFullDate(cal, language)}")
                }
            }

            // 4. Start & End Time Pickers
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = { showStartTimePicker = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("start_time_button")
                ) {
                    Icon(Icons.Rounded.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(strings.startTime, style = MaterialTheme.typography.labelSmall)
                        Text(
                            DateTimeUtils.formatTime(startMinute, language),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                OutlinedButton(
                    onClick = { showEndTimePicker = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("end_time_button")
                ) {
                    Icon(Icons.Rounded.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(strings.endTime, style = MaterialTheme.typography.labelSmall)
                        Text(
                            DateTimeUtils.formatTime(endMinute, language),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Auto-calculated duration badge
            if (endMinute > startMinute) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${strings.calculatedDuration}: ${DateTimeUtils.formatDuration(endMinute - startMinute, language)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // Overlap Warning Banner
            if (overlappingSchedule != null) {
                val studyColors = LocalStudyColors.current
                Surface(
                    color = studyColors.warningContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = studyColors.warning
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        val overlapTime = "${DateTimeUtils.formatTime(overlappingSchedule.startMinuteOfDay.toInt(), language)}–${DateTimeUtils.formatTime(overlappingSchedule.endMinuteOfDay.toInt(), language)}"
                        Text(
                            text = "${strings.overlapWarningPrefix}: ${overlappingSchedule.subjectName} ($overlapTime)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // 5. Reminder Toggle & Lead Time
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = strings.enableReminder,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Switch(
                    checked = reminderEnabled,
                    onCheckedChange = { enabled ->
                        reminderEnabled = enabled
                        if (enabled) onRequestNotificationPermission()
                    },
                    modifier = Modifier.testTag("schedule_reminder_switch")
                )
            }

            if (reminderEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = strings.reminderTiming,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0, 5, 10, 15).forEach { offset ->
                            FilterChip(
                                selected = reminderOffset == offset,
                                onClick = { reminderOffset = offset },
                                label = { Text(strings.reminderOffsetLabel(offset, language)) },
                                modifier = Modifier.testTag("reminder_offset_chip_$offset")
                            )
                        }
                    }
                }
            }

            // 6. Optional Notes
            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 500) notes = it },
                label = { Text(strings.notesOrGoal) },
                placeholder = { Text(strings.notesPlaceholder) },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("schedule_notes_input")
            )

            if (validationError != null) {
                Text(
                    text = validationError ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (initialSchedule != null && onDelete != null) {
                    OutlinedButton(
                        onClick = { onDelete(initialSchedule.id) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .heightIn(min = 50.dp)
                            .testTag("delete_schedule_button")
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = strings.deleteSchedule)
                    }
                }
                Button(
                    onClick = {
                        val subject = subjects.firstOrNull { it.id == selectedSubjectId }
                        when {
                            subject == null -> validationError = strings.selectSubjectError
                            endMinute <= startMinute -> validationError = strings.invalidTimeError
                            recurring && selectedWeekdays.isEmpty() -> validationError = strings.selectWeekdayError
                            else -> {
                                validationError = null
                                onSave(
                                    StudySchedule(
                                        id = initialSchedule?.id ?: "",
                                        userId = initialSchedule?.userId ?: "",
                                        subjectId = subject.id,
                                        subjectName = subject.name,
                                        subjectColorHex = subject.colorHex,
                                        dateString = if (recurring) "" else dateString,
                                        weekdays = if (recurring) selectedWeekdays.sorted().map { it.toLong() } else emptyList(),
                                        startMinuteOfDay = startMinute.toLong(),
                                        endMinuteOfDay = endMinute.toLong(),
                                        reminderEnabled = reminderEnabled,
                                        reminderOffsetMinutes = reminderOffset.toLong(),
                                        recurring = recurring,
                                        notes = notes.trim()
                                    )
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("save_schedule_button")
                ) {
                    Text(strings.saveSchedule, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }

    if (showDatePicker) {
        val initCal = DateTimeUtils.parseIsoDate(dateString) ?: Calendar.getInstance()
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                initCal.get(Calendar.YEAR),
                initCal.get(Calendar.MONTH),
                initCal.get(Calendar.DAY_OF_MONTH)
            )
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = utcCal.timeInMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val chosen = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = millis
                            }
                            val localCal = Calendar.getInstance().apply {
                                set(
                                    chosen.get(Calendar.YEAR),
                                    chosen.get(Calendar.MONTH),
                                    chosen.get(Calendar.DAY_OF_MONTH)
                                )
                            }
                            dateString = DateTimeUtils.formatCalendarIso(localCal)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(strings.cancel) }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showStartTimePicker) {
        val state = rememberTimePickerState(
            initialHour = startMinute / 60,
            initialMinute = startMinute % 60,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showStartTimePicker = false },
            title = { Text(strings.startTime) },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    val chosen = state.hour * 60 + state.minute
                    startMinute = chosen.coerceIn(0, 1435)
                    if (endMinute <= startMinute) {
                        endMinute = (startMinute + 60).coerceAtMost(1440)
                    }
                    showStartTimePicker = false
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showStartTimePicker = false }) { Text(strings.cancel) }
            }
        )
    }

    if (showEndTimePicker) {
        val state = rememberTimePickerState(
            initialHour = (endMinute / 60).coerceIn(0, 23),
            initialMinute = endMinute % 60,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showEndTimePicker = false },
            title = { Text(strings.endTime) },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    val chosen = state.hour * 60 + state.minute
                    endMinute = if (chosen == 0) 1440 else chosen.coerceIn(1, 1440)
                    showEndTimePicker = false
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showEndTimePicker = false }) { Text(strings.cancel) }
            }
        )
    }
}
