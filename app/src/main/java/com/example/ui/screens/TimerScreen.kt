package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.PomodoroPhase
import com.example.model.Subject
import com.example.model.TimerUiState
import com.example.model.UserSettings
import com.example.ui.theme.LocalStudyColors
import com.example.util.DateTimeUtils
import com.example.util.StudyStrings
import com.example.util.SubjectVisuals
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimerScreen(
    timerState: TimerUiState,
    subjects: List<Subject>,
    settings: UserSettings,
    strings: StudyStrings,
    onSelectSubject: (String) -> Unit,
    onTogglePomodoroMode: (Boolean) -> Unit,
    onSelectPomodoroPhase: (PomodoroPhase) -> Unit,
    onSetCustomMinutes: (Int) -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onReset: () -> Unit,
    onFinishEarly: () -> Unit,
    onSaveCompletedSession: () -> Unit,
    onDismissCompletion: () -> Unit,
    onBack: () -> Unit
) {
    val studyColors = LocalStudyColors.current
    val language = settings.languageEnum
    val selectedSubject = subjects.firstOrNull { it.id == timerState.selectedSubjectId }
        ?: subjects.firstOrNull()
    val accentColor = SubjectVisuals.parseColor(
        selectedSubject?.colorHex ?: "#8175FF",
        fallback = studyColors.primaryAccent
    )
    val phasePrimaryColor = when (timerState.phase) {
        PomodoroPhase.FOCUS -> accentColor
        PomodoroPhase.SHORT_BREAK -> studyColors.success
        PomodoroPhase.LONG_BREAK -> studyColors.secondaryAccent
    }

    val rawProgress = if (timerState.totalSeconds > 0) {
        timerState.remainingSeconds.toFloat() / timerState.totalSeconds.toFloat()
    } else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 300, easing = LinearEasing),
        label = "timer_ring"
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = strings.timerTitle,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("timer_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.closeBtn
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            // Mode Switch: Pomodoro vs Custom
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = timerState.pomodoroMode,
                    onClick = { onTogglePomodoroMode(true) },
                    enabled = !timerState.isRunning,
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("timer_mode_pomodoro")
                ) {
                    Text(strings.pomodoroMode)
                }
                SegmentedButton(
                    selected = !timerState.pomodoroMode,
                    onClick = { onTogglePomodoroMode(false) },
                    enabled = !timerState.isRunning,
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("timer_mode_custom")
                ) {
                    Text(strings.customTimerMode)
                }
            }

            // Subject Horizontal Selector
            if (subjects.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    subjects.forEach { subject ->
                        val isSelected = subject.id == selectedSubject?.id
                        val subColor = SubjectVisuals.parseColor(subject.colorHex)
                        val chipShape = RoundedCornerShape(50)
                        Surface(
                            color = if (isSelected) subColor.copy(alpha = 0.20f) else studyColors.primarySurface,
                            shape = chipShape,
                            modifier = Modifier
                                .clip(chipShape)
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) subColor.copy(alpha = 0.65f) else studyColors.border,
                                    shape = chipShape
                                )
                                .clickable(enabled = !timerState.isRunning) { onSelectSubject(subject.id) }
                                .heightIn(min = 44.dp)
                                .testTag("timer_subject_chip_${subject.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(subColor)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = subject.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Pomodoro Phase Selector or Custom Duration Presets
            if (timerState.pomodoroMode) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = timerState.phase == PomodoroPhase.FOCUS,
                        onClick = { onSelectPomodoroPhase(PomodoroPhase.FOCUS) },
                        enabled = !timerState.isRunning,
                        label = { Text(strings.focusPhase) },
                        modifier = Modifier.testTag("pomodoro_phase_focus")
                    )
                    FilterChip(
                        selected = timerState.phase == PomodoroPhase.SHORT_BREAK,
                        onClick = { onSelectPomodoroPhase(PomodoroPhase.SHORT_BREAK) },
                        enabled = !timerState.isRunning,
                        label = { Text(strings.shortBreakPhase) },
                        modifier = Modifier.testTag("pomodoro_phase_short")
                    )
                    FilterChip(
                        selected = timerState.phase == PomodoroPhase.LONG_BREAK,
                        onClick = { onSelectPomodoroPhase(PomodoroPhase.LONG_BREAK) },
                        enabled = !timerState.isRunning,
                        label = { Text(strings.longBreakPhase) },
                        modifier = Modifier.testTag("pomodoro_phase_long")
                    )
                }
            } else if (!timerState.isRunning && !timerState.isPaused) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val currentMinutes = (timerState.totalSeconds / 60).coerceIn(5, 120)
                    Text(
                        text = "${strings.customMinutesLabel}: ${DateTimeUtils.formatNumber(currentMinutes, language)}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Slider(
                        value = currentMinutes.toFloat(),
                        onValueChange = { onSetCustomMinutes(it.roundToInt()) },
                        valueRange = 5f..120f,
                        steps = 22
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 30, 45, 60).forEach { preset ->
                            FilterChip(
                                selected = currentMinutes == preset,
                                onClick = { onSetCustomMinutes(preset) },
                                label = { Text("${DateTimeUtils.formatNumber(preset, language)}m") }
                            )
                        }
                    }
                }
            }

            // Large Circular Countdown Ring with Gradient Sweep
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(268.dp)
                    .padding(10.dp)
            ) {
                val trackColor = studyColors.secondarySurface
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 16.dp.toPx()
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    if (animatedProgress > 0.004f) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    phasePrimaryColor,
                                    studyColors.secondaryAccent,
                                    phasePrimaryColor
                                )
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
                        text = selectedSubject?.name ?: strings.appName,
                        style = MaterialTheme.typography.labelLarge,
                        color = phasePrimaryColor
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = DateTimeUtils.formatCountdown(timerState.remainingSeconds, language),
                        style = MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (timerState.pomodoroMode) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${strings.cycleLabel}: ${DateTimeUtils.formatNumber(timerState.completedPomodoroCycles, language)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Live Background & Notification Panel Indicator Pill
            if (timerState.isRunning || timerState.isPaused) {
                Surface(
                    color = studyColors.primarySurface,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.border(
                        1.dp,
                        studyColors.secondaryAccent.copy(alpha = 0.35f),
                        RoundedCornerShape(50)
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = if (timerState.isRunning) studyColors.secondaryAccent else studyColors.warning,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (timerState.isRunning) strings.liveTimerRunningHint else strings.liveTimerPausedHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Controls
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onReset,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .heightIn(min = 54.dp)
                        .testTag("timer_reset_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = strings.resetBtn)
                }

                Button(
                    onClick = { if (timerState.isRunning) onPause() else onStartOrResume() },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = studyColors.primaryAccent,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .testTag("timer_primary_action_button")
                ) {
                    Icon(
                        imageVector = if (timerState.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            timerState.isRunning -> strings.pauseBtn
                            timerState.isPaused -> strings.resumeBtn
                            else -> strings.startBtn
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                if (timerState.isRunning || timerState.isPaused) {
                    FilledTonalButton(
                        onClick = onFinishEarly,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = studyColors.successContainer,
                            contentColor = studyColors.success
                        ),
                        modifier = Modifier
                            .heightIn(min = 54.dp)
                            .testTag("timer_finish_button")
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = strings.finishSessionBtn)
                    }
                }
            }
        }
    }

    if (timerState.showCompletionDialog) {
        AlertDialog(
            onDismissRequest = onDismissCompletion,
            containerColor = studyColors.primarySurface,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = studyColors.success,
                    modifier = Modifier.size(40.dp)
                )
            },
            title = {
                Text(
                    text = strings.timerCompletedTitle,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${timerState.lastCompletedSubjectName} • ${DateTimeUtils.formatDuration(timerState.lastCompletedMinutes, language)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = studyColors.secondaryAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = strings.timerCompletedBody,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onSaveCompletedSession,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = studyColors.primaryAccent,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("timer_save_completed_button")
                ) {
                    Text(strings.saveCompletedSession)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissCompletion) {
                    Text(strings.closeBtn)
                }
            }
        )
    }
}
