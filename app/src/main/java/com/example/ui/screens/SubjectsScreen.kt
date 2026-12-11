package com.example.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.SessionStatus
import com.example.model.Subject
import com.example.model.SubjectPriority
import com.example.ui.components.EmptyRoutineCard
import com.example.ui.components.StudyConfirmDialog
import com.example.ui.theme.LocalStudyColors
import com.example.util.DateTimeUtils
import com.example.util.StudyStrings
import com.example.util.SubjectVisuals
import com.example.viewmodel.StudyDashboardData
import kotlin.math.roundToInt

@Composable
fun SubjectsScreen(
    data: StudyDashboardData,
    strings: StudyStrings,
    openAddTrigger: Boolean,
    onConsumeOpenAddTrigger: () -> Unit,
    onSaveSubject: (Subject) -> Unit,
    onDeleteSubject: (String) -> Unit
) {
    val studyColors = LocalStudyColors.current
    val language = data.settings.languageEnum
    val weekDates = remember(data.settings.weekStartDay) {
        DateTimeUtils.currentWeekDates(data.settings.weekStartDay.toInt()).map { it.second }.toSet()
    }

    var editingSubject by remember { mutableStateOf<Subject?>(null) }
    var showFormDialog by remember { mutableStateOf(false) }
    var pendingDeleteSubject by remember { mutableStateOf<Subject?>(null) }

    if (openAddTrigger) {
        editingSubject = null
        showFormDialog = true
        onConsumeOpenAddTrigger()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                ) {
                    Text(
                        text = strings.subjectsTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = studyColors.primaryAccent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.border(
                            1.dp,
                            studyColors.primaryAccent.copy(alpha = 0.30f),
                            RoundedCornerShape(50)
                        )
                    ) {
                        Text(
                            text = DateTimeUtils.formatNumber(data.subjects.size, language),
                            style = MaterialTheme.typography.labelLarge,
                            color = studyColors.primaryAccent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (data.subjects.isEmpty()) {
                item {
                    EmptyRoutineCard(
                        title = strings.noSubjectsTitle,
                        body = strings.noSubjectsBody,
                        buttonLabel = strings.addSubjectTitle,
                        onActionClick = {
                            editingSubject = null
                            showFormDialog = true
                        }
                    )
                }
            } else {
                items(data.subjects, key = { it.id }) { subject ->
                    val actualMinutesWeek = remember(data.sessions, subject.id, weekDates) {
                        data.sessions
                            .filter {
                                it.subjectId == subject.id &&
                                    it.statusEnum == SessionStatus.COMPLETED &&
                                    it.dateString in weekDates
                            }
                            .sumOf { it.actualMinutes.toInt() }
                    }
                    SubjectCard(
                        subject = subject,
                        actualMinutesThisWeek = actualMinutesWeek,
                        language = language,
                        strings = strings,
                        onEdit = {
                            editingSubject = subject
                            showFormDialog = true
                        },
                        onDelete = { pendingDeleteSubject = subject }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingSubject = null
                showFormDialog = true
            },
            containerColor = studyColors.primaryAccent,
            contentColor = Color.White,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 18.dp, bottom = 94.dp)
                .testTag("add_subject_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = strings.addSubject)
        }
    }

    if (showFormDialog) {
        SubjectFormDialog(
            initialSubject = editingSubject,
            language = language,
            strings = strings,
            onSave = { subject ->
                onSaveSubject(subject)
                showFormDialog = false
            },
            onDismiss = { showFormDialog = false }
        )
    }

    pendingDeleteSubject?.let { target ->
        StudyConfirmDialog(
            title = strings.confirmDeleteTitle,
            body = "${strings.confirmDeleteBody} (${target.name})",
            confirmText = strings.delete,
            cancelText = strings.cancel,
            onConfirm = {
                onDeleteSubject(target.id)
                pendingDeleteSubject = null
            },
            onDismiss = { pendingDeleteSubject = null }
        )
    }
}

@Composable
private fun SubjectCard(
    subject: Subject,
    actualMinutesThisWeek: Int,
    language: AppLanguage,
    strings: StudyStrings,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val studyColors = LocalStudyColors.current
    val color = SubjectVisuals.parseColor(subject.colorHex)
    val icon = SubjectVisuals.iconForKey(subject.iconName)
    val goalMinutes = (subject.weeklyGoalHours * 60.0).toInt().coerceAtLeast(1)
    val progress = (actualMinutesThisWeek.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1f)
    val shape = RoundedCornerShape(20.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(studyColors.primarySurface)
            .border(1.dp, studyColors.border, shape)
            .clickable(onClick = onEdit)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("subject_card_${subject.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(color.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = subject.name,
                    tint = color,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = subject.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        color = color.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = strings.priorityLabel(subject.priorityEnum),
                            style = MaterialTheme.typography.labelSmall,
                            color = color,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                if (subject.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subject.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.testTag("edit_subject_button_${subject.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = strings.editSubjectTitle,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_subject_button_${subject.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = strings.delete,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        if (subject.weeklyGoalHours > 0.0) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = DateTimeUtils.formatDurationCompact(actualMinutesThisWeek, language),
                    style = MaterialTheme.typography.labelMedium,
                    color = color,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${DateTimeUtils.formatNumber(subject.weeklyGoalHours.toInt(), language)} ${strings.ofGoalHours}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = color,
                trackColor = studyColors.secondarySurface,
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubjectFormDialog(
    initialSubject: Subject?,
    language: AppLanguage,
    strings: StudyStrings,
    onSave: (Subject) -> Unit,
    onDismiss: () -> Unit
) {
    val studyColors = LocalStudyColors.current
    var name by remember { mutableStateOf(initialSubject?.name ?: "") }
    var description by remember { mutableStateOf(initialSubject?.description ?: "") }
    var selectedColorHex by remember { mutableStateOf(initialSubject?.colorHex ?: SubjectVisuals.colorPresets.first()) }
    var selectedIconKey by remember { mutableStateOf(initialSubject?.iconName ?: SubjectVisuals.iconOptions.first().key) }
    var weeklyGoal by remember { mutableFloatStateOf((initialSubject?.weeklyGoalHours ?: 4.0).toFloat()) }
    var priority by remember { mutableStateOf(initialSubject?.priorityEnum ?: SubjectPriority.MEDIUM) }
    var nameError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = studyColors.primarySurface,
        title = {
            Text(
                text = if (initialSubject == null) strings.addSubjectTitle else strings.editSubjectTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        if (it.length <= 60) {
                            name = it
                            nameError = false
                        }
                    },
                    label = { Text(strings.subjectNameLabel) },
                    isError = nameError,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subject_name_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 300) description = it },
                    label = { Text(strings.subjectDescLabel) },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subject_desc_input")
                )

                Column {
                    Text(
                        text = "${strings.weeklyGoalHoursLabel}: ${DateTimeUtils.formatNumber(weeklyGoal.roundToInt(), language)}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = weeklyGoal,
                        onValueChange = { weeklyGoal = it },
                        valueRange = 1f..30f,
                        steps = 28
                    )
                }

                Text(strings.priorityLabel, style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SubjectPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(strings.priorityLabel(p)) },
                            modifier = Modifier.testTag("subject_priority_${p.name}")
                        )
                    }
                }

                Text(strings.pickColor, style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SubjectVisuals.colorPresets.forEach { hex ->
                        val color = SubjectVisuals.parseColor(hex)
                        val selected = selectedColorHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (selected) 3.dp else 0.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { selectedColorHex = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = hex,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Text(strings.pickIcon, style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SubjectVisuals.iconOptions.forEach { option ->
                        val selected = selectedIconKey == option.key
                        val activeColor = SubjectVisuals.parseColor(selectedColorHex)
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) activeColor.copy(alpha = 0.2f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    width = if (selected) 2.dp else 0.dp,
                                    color = if (selected) activeColor else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { selectedIconKey = option.key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = option.icon,
                                contentDescription = option.key,
                                tint = if (selected) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        nameError = true
                    } else {
                        onSave(
                            Subject(
                                id = initialSubject?.id ?: "",
                                userId = initialSubject?.userId ?: "",
                                name = name.trim(),
                                iconName = selectedIconKey,
                                colorHex = selectedColorHex,
                                description = description.trim(),
                                weeklyGoalHours = weeklyGoal.roundToInt().toDouble(),
                                priority = priority.name
                            )
                        )
                    }
                },
                modifier = Modifier.testTag("save_subject_button")
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
