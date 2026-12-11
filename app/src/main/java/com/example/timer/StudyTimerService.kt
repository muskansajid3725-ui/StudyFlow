package com.example.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.model.AppLanguage
import com.example.model.PomodoroPhase
import com.example.model.TimerUiState
import com.example.notifications.StudyReminderScheduler
import com.example.util.DateTimeUtils
import com.example.util.stringsFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground service that keeps the user-initiated StudyFlow countdown / Pomodoro timer running
 * reliably in the background and renders a persistent Live Update / Dynamic Island compatible
 * ongoing notification with Pause, Resume, Finish, and Reset controls.
 */
class StudyTimerService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null
    private var isForegroundActive = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isServiceRunning = true
        ensureTimerNotificationChannel(this)
        StudyTimerEngine.ensureInitialized(applicationContext)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        StudyTimerEngine.ensureInitialized(applicationContext)
        return when (intent?.action) {
            ACTION_START_OR_RESUME -> {
                if (!StudyTimerEngine.timerState.value.isRunning) {
                    StudyTimerEngine.startOrResume(applicationContext)
                }
                startForegroundWithNotification()
                startTicker()
                START_STICKY
            }

            ACTION_PAUSE -> {
                tickerJob?.cancel()
                if (StudyTimerEngine.timerState.value.isRunning) {
                    StudyTimerEngine.pause(applicationContext)
                }
                // Satisfy startForeground contract if launched via PendingIntent.getForegroundService
                if (!isForegroundActive) {
                    startForegroundWithNotification()
                }
                detachForegroundKeepPausedNotification()
                stopSelf()
                START_NOT_STICKY
            }

            ACTION_FINISH -> {
                tickerJob?.cancel()
                if (!isForegroundActive) {
                    startForegroundWithNotification()
                }
                StudyTimerEngine.finishEarly(applicationContext)
                stopForegroundCleanly()
                START_NOT_STICKY
            }

            ACTION_STOP -> {
                tickerJob?.cancel()
                if (!isForegroundActive) {
                    startForegroundWithNotification()
                }
                StudyTimerEngine.reset(applicationContext)
                stopForegroundCleanly()
                START_NOT_STICKY
            }

            else -> {
                // Process/service restarted by system (START_STICKY) — read authoritative state
                val state = StudyTimerEngine.timerState.value
                if (state.isRunning) {
                    val stillRunning = StudyTimerEngine.tickFromClock(applicationContext)
                    if (stillRunning) {
                        startForegroundWithNotification()
                        startTicker()
                        START_STICKY
                    } else {
                        stopForegroundCleanly()
                        START_NOT_STICKY
                    }
                } else if (state.isPaused) {
                    postNotificationDirectly(applicationContext, StudyTimerEngine.timerState.value)
                    stopSelf()
                    START_NOT_STICKY
                } else {
                    stopForegroundCleanly()
                    START_NOT_STICKY
                }
            }
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (isActive && StudyTimerEngine.timerState.value.isRunning) {
                delay(1000L)
                val stillRunning = StudyTimerEngine.tickFromClock(applicationContext)
                if (stillRunning) {
                    updateNotification()
                } else {
                    stopForegroundCleanly()
                    break
                }
            }
        }
    }

    private fun startForegroundWithNotification() {
        ensureTimerNotificationChannel(this)
        val notification = buildLiveTimerNotification(this, StudyTimerEngine.timerState.value)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            isForegroundActive = true
        } catch (_: Exception) {
            try {
                startForeground(NOTIFICATION_ID, notification)
                isForegroundActive = true
            } catch (_: Exception) {
            }
        }
    }

    private fun updateNotification() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val state = StudyTimerEngine.timerState.value
        if (!state.isRunning && !state.isPaused) {
            stopForegroundCleanly()
            return
        }
        try {
            manager.notify(NOTIFICATION_ID, buildLiveTimerNotification(this, state))
        } catch (_: SecurityException) {
        }
    }

    private fun detachForegroundKeepPausedNotification() {
        tickerJob?.cancel()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_DETACH)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(false)
        }
        isForegroundActive = false
        val state = StudyTimerEngine.timerState.value
        if (state.isPaused) {
            postNotificationDirectly(this, state)
        }
    }

    private fun stopForegroundCleanly() {
        tickerJob?.cancel()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        isForegroundActive = false
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(NOTIFICATION_ID)
        stopSelf()
    }

    override fun onDestroy() {
        isServiceRunning = false
        isForegroundActive = false
        tickerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ACTIVE_TIMER = "studyflow_active_timer"
        const val NOTIFICATION_ID = 9200

        const val ACTION_START_OR_RESUME = "com.example.timer.ACTION_START_OR_RESUME"
        const val ACTION_PAUSE = "com.example.timer.ACTION_PAUSE"
        const val ACTION_FINISH = "com.example.timer.ACTION_FINISH"
        const val ACTION_STOP = "com.example.timer.ACTION_STOP"

        @Volatile
        private var isServiceRunning = false

        fun ensureTimerNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (manager.getNotificationChannel(CHANNEL_ACTIVE_TIMER) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ACTIVE_TIMER,
                        "Active Study Timer (Live Updates)",
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = "Live countdown in notification panel and status chip while studying"
                        setSound(null, null)
                        enableVibration(false)
                        setShowBadge(false)
                    }
                    manager.createNotificationChannel(channel)
                }
            }
        }

        fun updateNotificationForPausedState(context: Context) {
            val appCtx = context.applicationContext
            val state = StudyTimerEngine.timerState.value
            if (!state.isPaused) return
            if (isServiceRunning) {
                try {
                    appCtx.startService(
                        Intent(appCtx, StudyTimerService::class.java).apply {
                            action = ACTION_PAUSE
                        }
                    )
                    return
                } catch (_: Exception) {
                }
            }
            postNotificationDirectly(appCtx, state)
        }

        fun postNotificationDirectly(context: Context, state: TimerUiState) {
            if (!state.isRunning && !state.isPaused) return
            ensureTimerNotificationChannel(context)
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            try {
                manager.notify(NOTIFICATION_ID, buildLiveTimerNotification(context, state))
            } catch (_: SecurityException) {
            }
        }

        private fun buildServicePendingIntent(
            context: Context,
            requestCode: Int,
            action: String
        ): PendingIntent {
            val intent = Intent(context, StudyTimerService::class.java).apply {
                this.action = action
            }
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } else {
                PendingIntent.getService(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
        }

        fun buildLiveTimerNotification(context: Context, state: TimerUiState): Notification {
            val settings = StudyTimerEngine.currentSettings()
            val language = settings.languageEnum
            val strings = stringsFor(language)
            val subject = StudyTimerEngine.activeSubject()
            val subjectName = subject?.name ?: strings.appName

            val phaseLabel = when {
                !state.pomodoroMode -> strings.customTimerMode
                state.phase == PomodoroPhase.FOCUS -> strings.focusPhase
                state.phase == PomodoroPhase.SHORT_BREAK -> strings.shortBreakPhase
                else -> strings.longBreakPhase
            }

            val clockAscii = formatAsciiClock(state.remainingSeconds)
            val localizedClock = DateTimeUtils.formatCountdown(state.remainingSeconds, language)
            val totalSec = state.totalSeconds.coerceAtLeast(1)
            val elapsedSec = (totalSec - state.remainingSeconds).coerceIn(0, totalSec)

            val title = "$subjectName • $phaseLabel"
            val body = if (state.isRunning) {
                if (language == AppLanguage.BN) {
                    "চলমান • $localizedClock বাকি আছে"
                } else {
                    "Running • $localizedClock remaining"
                }
            } else {
                if (language == AppLanguage.BN) {
                    "বিরতিতে আছে • $localizedClock বাকি"
                } else {
                    "Paused • $localizedClock remaining"
                }
            }

            val tapIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(StudyReminderScheduler.EXTRA_OPEN_TIMER, true)
                putExtra(StudyReminderScheduler.EXTRA_FROM_ACTIVE_TIMER, true)
                putExtra(StudyReminderScheduler.EXTRA_SUBJECT_ID, subject?.id.orEmpty())
                putExtra(StudyReminderScheduler.EXTRA_SCHEDULE_ID, state.linkedScheduleId)
            }
            val tapPendingIntent = PendingIntent.getActivity(
                context,
                9100,
                tapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val togglePi = buildServicePendingIntent(
                context = context,
                requestCode = 9101,
                action = if (state.isRunning) ACTION_PAUSE else ACTION_START_OR_RESUME
            )
            val toggleLabel = if (state.isRunning) strings.pauseBtn else strings.resumeBtn

            val finishPi = buildServicePendingIntent(
                context = context,
                requestCode = 9102,
                action = ACTION_FINISH
            )

            val stopPi = buildServicePendingIntent(
                context = context,
                requestCode = 9103,
                action = ACTION_STOP
            )

            val accentColorInt = parseHexColorInt(subject?.colorHex ?: "#8175FF")
            val targetEndEpoch = StudyTimerEngine.currentTargetEndEpochMillis()

            // Android 16 (API 36+): Native Live Update + ProgressStyle + Promoted Status Chip (Dynamic Island style)
            if (Build.VERSION.SDK_INT >= 36) {
                val progressStyle = Notification.ProgressStyle()
                    .setStyledByProgress(false)
                    .setProgress(elapsedSec)
                    .setProgressSegments(
                        listOf(
                            Notification.ProgressStyle.Segment(totalSec).setColor(accentColorInt)
                        )
                    )

                val builder = Notification.Builder(context, CHANNEL_ACTIVE_TIMER)
                    .setSmallIcon(R.drawable.ic_notification_study)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setSubText(strings.appName)
                    .setColor(accentColorInt)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setCategory(Notification.CATEGORY_PROGRESS)
                    .setVisibility(Notification.VISIBILITY_PUBLIC)
                    .setRequestPromotedOngoing(true)
                    .setShortCriticalText(clockAscii)
                    .setStyle(progressStyle)
                    .setContentIntent(tapPendingIntent)
                    .addAction(
                        Notification.Action.Builder(
                            Icon.createWithResource(context, R.drawable.ic_notification_study),
                            toggleLabel,
                            togglePi
                        ).build()
                    )
                    .addAction(
                        Notification.Action.Builder(
                            Icon.createWithResource(context, R.drawable.ic_notification_study),
                            strings.finishSessionBtn,
                            finishPi
                        ).build()
                    )
                    .addAction(
                        Notification.Action.Builder(
                            Icon.createWithResource(context, R.drawable.ic_notification_study),
                            strings.resetBtn,
                            stopPi
                        ).build()
                    )

                if (state.isRunning && targetEndEpoch > System.currentTimeMillis()) {
                    builder.setWhen(targetEndEpoch)
                        .setShowWhen(true)
                        .setUsesChronometer(true)
                        .setChronometerCountDown(true)
                } else {
                    builder.setShowWhen(false)
                        .setUsesChronometer(false)
                }

                return builder.build()
            }

            // Android 7 - 15 fallback: Rich ongoing live chronometer + progress notification
            val compat = NotificationCompat.Builder(context, CHANNEL_ACTIVE_TIMER)
                .setSmallIcon(R.drawable.ic_notification_study)
                .setContentTitle(title)
                .setContentText(body)
                .setSubText(strings.appName)
                .setColor(accentColorInt)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .setProgress(totalSec, elapsedSec, false)
                .setContentIntent(tapPendingIntent)
                .addAction(0, toggleLabel, togglePi)
                .addAction(0, strings.finishSessionBtn, finishPi)
                .addAction(0, strings.resetBtn, stopPi)

            compat.extras.putBoolean("android.requestPromotedOngoing", true)
            compat.extras.putString("android.shortCriticalText", clockAscii)

            if (state.isRunning && targetEndEpoch > System.currentTimeMillis()) {
                compat.setWhen(targetEndEpoch)
                    .setShowWhen(true)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true)
            } else {
                compat.setShowWhen(false)
                    .setUsesChronometer(false)
            }

            return compat.build()
        }

        private fun formatAsciiClock(totalSeconds: Int): String {
            val safe = totalSeconds.coerceAtLeast(0)
            val mins = safe / 60
            val secs = safe % 60
            return "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
        }

        private fun parseHexColorInt(hex: String): Int {
            return try {
                android.graphics.Color.parseColor(hex)
            } catch (_: Exception) {
                0xFF8175FF.toInt()
            }
        }
    }
}
