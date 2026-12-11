package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppLanguage
import com.example.model.DailyScheduleItem
import com.example.model.ScheduleStatus
import com.example.model.Subject
import com.example.ui.theme.LocalStudyColors
import com.example.util.DateTimeUtils
import com.example.util.StudyStrings
import com.example.util.SubjectVisuals

@Composable
fun StudySurfaceCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    surfaceColor: Color = LocalStudyColors.current.primarySurface,
    borderColor: Color = LocalStudyColors.current.border,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(surfaceColor)
            .border(width = 1.dp, color = borderColor, shape = shape)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun AnimatedStudyProgressRing(
    progress: Float,
    centerTitle: String,
    centerSubtitle: String,
    modifier: Modifier = Modifier,
    size: Dp = 132.dp,
    strokeWidth: Dp = 13.dp,
    progressColor: Color = LocalStudyColors.current.primaryAccent,
    secondaryColor: Color = LocalStudyColors.current.secondaryAccent,
    trackColor: Color = LocalStudyColors.current.secondarySurface
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "ring_progress"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animatedProgress > 0.005f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(progressColor, secondaryColor, progressColor)
                    ),
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerTitle,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = centerSubtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun StatusBadgePill(
    status: ScheduleStatus,
    strings: StudyStrings,
    modifier: Modifier = Modifier
) {
    val studyColors = LocalStudyColors.current
    val (bgColor, textColor) = when (status) {
        ScheduleStatus.UPCOMING -> studyColors.infoContainer to studyColors.info
        ScheduleStatus.STARTING_SOON -> studyColors.warningContainer to studyColors.warning
        ScheduleStatus.IN_PROGRESS -> studyColors.primaryAccent.copy(alpha = 0.18f) to studyColors.primaryAccent
        ScheduleStatus.COMPLETED -> studyColors.successContainer to studyColors.success
        ScheduleStatus.MISSED -> studyColors.missedContainer to studyColors.missed
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(50),
        modifier = modifier.border(
            width = 0.75.dp,
            color = textColor.copy(alpha = 0.28f),
            shape = RoundedCornerShape(50)
        )
    ) {
        Text(
            text = strings.statusLabel(status),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun TimelineScheduleItemRow(
    item: DailyScheduleItem,
    subject: Subject?,
    isLast: Boolean,
    language: AppLanguage,
    strings: StudyStrings,
    onStartStudying: () -> Unit,
    onMarkCompleted: () -> Unit,
    onSkip: () -> Unit,
    onReschedule: () -> Unit,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val studyColors = LocalStudyColors.current
    val schedule = item.schedule
    val subjectColor = SubjectVisuals.parseColor(subject?.colorHex ?: schedule.subjectColorHex)
    val nodeColor = when (item.status) {
        ScheduleStatus.COMPLETED -> studyColors.success
        ScheduleStatus.IN_PROGRESS -> studyColors.primaryAccent
        ScheduleStatus.STARTING_SOON -> studyColors.warning
        ScheduleStatus.MISSED -> studyColors.missed
        ScheduleStatus.UPCOMING -> subjectColor
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        // Minimal vertical timeline spine
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(22.dp)
                .fillMaxHeight()
                .padding(top = 18.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(nodeColor.copy(alpha = 0.22f))
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(nodeColor)
                )
            }
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(1.5.dp)
                        .weight(1f)
                        .padding(top = 4.dp)
                        .background(studyColors.border)
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        DailyScheduleSessionCard(
            item = item,
            subject = subject,
            language = language,
            strings = strings,
            onStartStudying = onStartStudying,
            onMarkCompleted = onMarkCompleted,
            onSkip = onSkip,
            onReschedule = onReschedule,
            onDelete = onDelete,
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (isLast) 0.dp else 10.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyScheduleSessionCard(
    item: DailyScheduleItem,
    subject: Subject?,
    language: AppLanguage,
    strings: StudyStrings,
    onStartStudying: () -> Unit,
    onMarkCompleted: () -> Unit,
    onSkip: () -> Unit,
    onReschedule: () -> Unit,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val studyColors = LocalStudyColors.current
    val schedule = item.schedule
    val subjectColor = SubjectVisuals.parseColor(subject?.colorHex ?: schedule.subjectColorHex)
    val subjectIcon = SubjectVisuals.iconForKey(subject?.iconName ?: "menu_book")
    val isFinished = item.status == ScheduleStatus.COMPLETED || item.sessionForDate != null
    val cardShape = RoundedCornerShape(20.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(studyColors.primarySurface)
            .border(width = 1.dp, color = studyColors.border, shape = cardShape)
            .clickable(onClick = onReschedule)
            .padding(14.dp)
    ) {
        // Header: Subject Icon + Name + Time/Duration + Status Badge
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(subjectColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = subjectIcon,
                        contentDescription = subject?.name ?: schedule.subjectName,
                        tint = subjectColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = subject?.name ?: schedule.subjectName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        val startStr = DateTimeUtils.formatTime(schedule.startMinuteOfDay.toInt(), language)
                        val endStr = DateTimeUtils.formatTime(schedule.endMinuteOfDay.toInt(), language)
                        val durStr = DateTimeUtils.formatDurationCompact(schedule.durationMinutes, language)
                        Text(
                            text = "$startStr – $endStr · $durStr",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusBadgePill(status = item.status, strings = strings)
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Reminder indicator + optional compact action row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (schedule.reminderEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                    contentDescription = if (schedule.reminderEnabled) strings.reminderOn else strings.reminderOff,
                    tint = if (schedule.reminderEnabled) studyColors.secondaryAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = if (schedule.reminderEnabled) {
                        strings.reminderOffsetLabel(schedule.reminderOffsetMinutes.toInt(), language)
                    } else {
                        strings.reminderOff
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (onDelete != null) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("routine_delete_button_${schedule.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = strings.deleteSchedule,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!isFinished) {
                Button(
                    onClick = onStartStudying,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = studyColors.primaryAccent,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .heightIn(min = 42.dp)
                        .testTag("session_start_button_${schedule.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.startStudying, style = MaterialTheme.typography.labelMedium)
                }

                FilledTonalButton(
                    onClick = onMarkCompleted,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = studyColors.successContainer,
                        contentColor = studyColors.success
                    ),
                    modifier = Modifier
                        .heightIn(min = 42.dp)
                        .testTag("session_complete_button_${schedule.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.markCompleted, style = MaterialTheme.typography.labelMedium)
                }

                OutlinedButton(
                    onClick = onSkip,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 42.dp)
                        .testTag("session_skip_button_${schedule.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.skipSession, style = MaterialTheme.typography.labelMedium)
                }
            } else {
                TextButton(
                    onClick = onReschedule,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("session_reschedule_button_${schedule.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditCalendar,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.reschedule, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun EmptyRoutineCard(
    title: String,
    body: String,
    buttonLabel: String?,
    onActionClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val studyColors = LocalStudyColors.current
    StudySurfaceCard(
        modifier = modifier,
        contentPadding = PaddingValues(22.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_routine),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth(0.68f)
                    .height(136.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, studyColors.border, RoundedCornerShape(16.dp))
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (buttonLabel != null && onActionClick != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onActionClick,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = studyColors.primaryAccent,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("empty_state_action_button")
                ) {
                    Text(buttonLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun StudyConfirmDialog(
    title: String,
    body: String,
    confirmText: String,
    cancelText: String,
    isDestructive: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val studyColors = LocalStudyColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = studyColors.primarySurface,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (isDestructive) {
                    ButtonDefaults.buttonColors(containerColor = studyColors.missed, contentColor = Color.White)
                } else {
                    ButtonDefaults.buttonColors(containerColor = studyColors.primaryAccent, contentColor = Color.White)
                },
                modifier = Modifier.testTag("dialog_confirm_button")
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("dialog_cancel_button")
            ) {
                Text(cancelText)
            }
        }
    )
}
