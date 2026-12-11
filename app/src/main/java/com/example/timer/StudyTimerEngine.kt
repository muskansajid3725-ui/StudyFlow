package com.example.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.media.RingtoneManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.example.model.AppLanguage
import com.example.model.PomodoroPhase
import com.example.model.Subject
import com.example.model.TimerUiState
import com.example.model.UserSettings
import com.example.notifications.StudyReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Process-wide Android single source of truth for the StudyFlow countdown & Pomodoro timer.
 * Backed by [TimerEngineCore] + [SharedPreferences] + [StudyTimerService] + [AlarmManager]
 * so state survives backgrounding, screen-off, app switches, process death, and Pause/Resume.
 */
object StudyTimerEngine {

    private const val PREFS_NAME = "studyflow_timer_state_prefs"
    private const val KEY_HAS_SNAPSHOT = "has_snapshot"
    private const val KEY_SESSION_TYPE = "session_type"
    private const val KEY_ORIGINAL_DURATION_SEC = "original_duration_sec"
    private const val KEY_REMAINING_DURATION_SEC = "remaining_duration_sec"
    private const val KEY_REMAINING_MILLIS = "remaining_millis"
    private const val KEY_TARGET_END_EPOCH = "target_end_timestamp"
    private const val KEY_TARGET_END_ELAPSED = "target_end_elapsed"
    private const val KEY_SAVED_ELAPSED_ANCHOR = "saved_elapsed_anchor"
    private const val KEY_SAVED_EPOCH_ANCHOR = "saved_epoch_anchor"
    private const val KEY_IS_RUNNING = "is_running"
    private const val KEY_IS_PAUSED = "is_paused"
    private const val KEY_POMODORO_CYCLE = "pomodoro_cycle"
    private const val KEY_COMPLETED_SESSIONS = "completed_sessions"
    private const val KEY_SELECTED_SUBJECT_ID = "selected_subject_id"
    private const val KEY_LINKED_SCHEDULE_ID = "linked_schedule_id"
    private const val KEY_STARTED_AT_MILLIS = "started_at_millis"
    private const val KEY_SHOW_COMPLETION_DIALOG = "show_completion_dialog"
    private const val KEY_LAST_COMPLETED_MINUTES = "last_completed_minutes"
    private const val KEY_LAST_COMPLETED_SUBJECT_NAME = "last_completed_subject_name"
    private const val KEY_LAST_COMPLETED_SUBJECT_ID = "last_completed_subject_id"
    private const val KEY_LAST_COMPLETED_SCHEDULE_ID = "last_completed_schedule_id"

    private const val COMPLETION_ALARM_REQ_CODE = 9299

    @Volatile
    private var appContextRef: Context? = null

    private val fallbackScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var fallbackJob: Job? = null

    private val androidClock = object : TimerClock {
        override fun elapsedRealtimeMillis(): Long = SystemClock.elapsedRealtime()
        override fun currentTimeMillis(): Long = System.currentTimeMillis()
    }

    private val androidStore = object : TimerStateStore {
        override fun load(): PersistedTimerSnapshot? {
            val ctx = appContextRef ?: return null
            val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (!prefs.getBoolean(KEY_HAS_SNAPSHOT, false)) return null
            return PersistedTimerSnapshot(
                sessionType = TimerSessionType.fromRaw(prefs.getString(KEY_SESSION_TYPE, null)),
                originalDurationSeconds = prefs.getInt(KEY_ORIGINAL_DURATION_SEC, 25 * 60),
                remainingDurationSeconds = prefs.getInt(KEY_REMAINING_DURATION_SEC, 25 * 60),
                remainingMillis = prefs.getLong(KEY_REMAINING_MILLIS, 25 * 60 * 1000L),
                targetEndTimestampMillis = prefs.getLong(KEY_TARGET_END_EPOCH, 0L),
                targetEndElapsedMillis = prefs.getLong(KEY_TARGET_END_ELAPSED, 0L),
                savedElapsedAnchorMillis = prefs.getLong(KEY_SAVED_ELAPSED_ANCHOR, 0L),
                savedEpochAnchorMillis = prefs.getLong(KEY_SAVED_EPOCH_ANCHOR, 0L),
                isRunning = prefs.getBoolean(KEY_IS_RUNNING, false),
                isPaused = prefs.getBoolean(KEY_IS_PAUSED, false),
                pomodoroCycle = prefs.getInt(KEY_POMODORO_CYCLE, 0),
                completedSessions = prefs.getInt(KEY_COMPLETED_SESSIONS, 0),
                selectedSubjectId = prefs.getString(KEY_SELECTED_SUBJECT_ID, "").orEmpty(),
                linkedScheduleId = prefs.getString(KEY_LINKED_SCHEDULE_ID, "").orEmpty(),
                startedAtMillis = prefs.getLong(KEY_STARTED_AT_MILLIS, 0L),
                showCompletionDialog = prefs.getBoolean(KEY_SHOW_COMPLETION_DIALOG, false),
                lastCompletedMinutes = prefs.getInt(KEY_LAST_COMPLETED_MINUTES, 0),
                lastCompletedSubjectName = prefs.getString(KEY_LAST_COMPLETED_SUBJECT_NAME, "").orEmpty(),
                lastCompletedSubjectId = prefs.getString(KEY_LAST_COMPLETED_SUBJECT_ID, "").orEmpty(),
                lastCompletedScheduleId = prefs.getString(KEY_LAST_COMPLETED_SCHEDULE_ID, "").orEmpty()
            )
        }

        override fun save(snapshot: PersistedTimerSnapshot) {
            val ctx = appContextRef ?: return
            val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .putBoolean(KEY_HAS_SNAPSHOT, true)
                .putString(KEY_SESSION_TYPE, snapshot.sessionType.name)
                .putInt(KEY_ORIGINAL_DURATION_SEC, snapshot.originalDurationSeconds)
                .putInt(KEY_REMAINING_DURATION_SEC, snapshot.remainingDurationSeconds)
                .putLong(KEY_REMAINING_MILLIS, snapshot.remainingMillis)
                .putLong(KEY_TARGET_END_EPOCH, snapshot.targetEndTimestampMillis)
                .putLong(KEY_TARGET_END_ELAPSED, snapshot.targetEndElapsedMillis)
                .putLong(KEY_SAVED_ELAPSED_ANCHOR, snapshot.savedElapsedAnchorMillis)
                .putLong(KEY_SAVED_EPOCH_ANCHOR, snapshot.savedEpochAnchorMillis)
                .putBoolean(KEY_IS_RUNNING, snapshot.isRunning)
                .putBoolean(KEY_IS_PAUSED, snapshot.isPaused)
                .putInt(KEY_POMODORO_CYCLE, snapshot.pomodoroCycle)
                .putInt(KEY_COMPLETED_SESSIONS, snapshot.completedSessions)
                .putString(KEY_SELECTED_SUBJECT_ID, snapshot.selectedSubjectId)
                .putString(KEY_LINKED_SCHEDULE_ID, snapshot.linkedScheduleId)
                .putLong(KEY_STARTED_AT_MILLIS, snapshot.startedAtMillis)
                .putBoolean(KEY_SHOW_COMPLETION_DIALOG, snapshot.showCompletionDialog)
                .putInt(KEY_LAST_COMPLETED_MINUTES, snapshot.lastCompletedMinutes)
                .putString(KEY_LAST_COMPLETED_SUBJECT_NAME, snapshot.lastCompletedSubjectName)
                .putString(KEY_LAST_COMPLETED_SUBJECT_ID, snapshot.lastCompletedSubjectId)
                .putString(KEY_LAST_COMPLETED_SCHEDULE_ID, snapshot.lastCompletedScheduleId)
                .apply()
        }
    }

    private val platformAdapter = object : TimerPlatformAdapter {
        override fun startOrResumeForegroundService(): Boolean {
            val ctx = appContextRef ?: return false
            return dispatchForegroundServiceAction(ctx, StudyTimerService.ACTION_START_OR_RESUME)
        }

        override fun updatePausedNotification() {
            val ctx = appContextRef ?: return
            StudyTimerService.updateNotificationForPausedState(ctx)
        }

        override fun stopForegroundService() {
            val ctx = appContextRef ?: return
            stopBackgroundService(ctx)
        }

        override fun scheduleCompletionAlarm(targetEndEpochMillis: Long) {
            val ctx = appContextRef ?: return
            if (targetEndEpochMillis <= System.currentTimeMillis()) return
            try {
                val alarmManager = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val pi = buildCompletionPendingIntent(ctx)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        targetEndEpochMillis,
                        pi
                    )
                } else {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        targetEndEpochMillis,
                        pi
                    )
                }
            } catch (_: SecurityException) {
                try {
                    val alarmManager = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        targetEndEpochMillis,
                        buildCompletionPendingIntent(ctx)
                    )
                } catch (_: Exception) {
                }
            } catch (_: Exception) {
            }
        }

        override fun cancelCompletionAlarm() {
            val ctx = appContextRef ?: return
            try {
                val alarmManager = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                val intent = Intent(ctx, TimerCompletionReceiver::class.java)
                val pi = PendingIntent.getBroadcast(
                    ctx,
                    COMPLETION_ALARM_REQ_CODE,
                    intent,
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                )
                if (pi != null) {
                    alarmManager.cancel(pi)
                    pi.cancel()
                }
            } catch (_: Exception) {
            }
        }

        override fun startFallbackTicker() {
            val ctx = appContextRef ?: return
            fallbackJob?.cancel()
            fallbackJob = fallbackScope.launch {
                while (core.timerState.value.isRunning) {
                    delay(1000L)
                    if (!core.tickFromClock()) break
                }
            }
        }

        override fun cancelFallbackTicker() {
            fallbackJob?.cancel()
            fallbackJob = null
        }

        override fun onTimerFinished(
            subjectName: String,
            studiedMinutes: Int,
            isFocus: Boolean,
            soundEnabled: Boolean,
            language: AppLanguage
        ) {
            val appCtx = appContextRef ?: return
            if (soundEnabled) {
                try {
                    val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    if (uri != null) {
                        val ringtone = RingtoneManager.getRingtone(appCtx, uri)
                        ringtone?.play()
                    }
                } catch (_: Exception) {
                }
            }
            if (isFocus) {
                StudyReminderScheduler.showTimerCompletionNotification(
                    context = appCtx,
                    subjectName = subjectName,
                    minutesStudied = studiedMinutes,
                    language = language,
                    soundEnabled = false
                )
            }
        }
    }

    private val core: TimerEngineCore = TimerEngineCore(
        clock = androidClock,
        store = androidStore,
        platform = platformAdapter
    )

    val timerState: StateFlow<TimerUiState> = core.timerState

    fun ensureInitialized(context: Context) {
        if (appContextRef == null) {
            appContextRef = context.applicationContext
        }
        core.ensureLoaded()
    }

    fun syncMetadata(context: Context, subjects: List<Subject>, settings: UserSettings) {
        ensureInitialized(context)
        core.syncMetadata(subjects, settings)
    }

    fun currentSubjects(): List<Subject> = core.currentSubjects()
    fun currentSettings(): UserSettings = core.currentSettings()
    fun currentTargetEndEpochMillis(): Long = core.currentTargetEndEpochMillis()
    fun activeSubject(): Subject? = core.activeSubject()

    fun prepareForSession(
        context: Context,
        subjectId: String,
        scheduleId: String = "",
        customMinutes: Int? = null,
        settings: UserSettings = currentSettings()
    ) {
        ensureInitialized(context)
        core.prepareForSession(
            subjectId = subjectId,
            scheduleId = scheduleId,
            customMinutes = customMinutes,
            settings = settings
        )
    }

    fun selectSubject(context: Context, subjectId: String) {
        ensureInitialized(context)
        core.selectSubject(subjectId)
    }

    fun setPomodoroMode(context: Context, enabled: Boolean, settings: UserSettings = currentSettings()) {
        ensureInitialized(context)
        core.setPomodoroMode(enabled, settings)
    }

    fun setCustomMinutes(context: Context, minutes: Int) {
        ensureInitialized(context)
        core.setCustomMinutes(minutes)
    }

    fun selectPomodoroPhase(context: Context, phase: PomodoroPhase, settings: UserSettings = currentSettings()) {
        ensureInitialized(context)
        core.selectPomodoroPhase(phase, settings)
    }

    fun startOrResume(context: Context) {
        ensureInitialized(context)
        core.startOrResume()
    }

    fun pause(context: Context) {
        ensureInitialized(context)
        core.pause()
    }

    fun reset(context: Context) {
        ensureInitialized(context)
        core.reset()
    }

    fun finishEarly(context: Context) {
        ensureInitialized(context)
        core.finishEarly()
    }

    fun dismissCompletionDialog(context: Context) {
        ensureInitialized(context)
        core.dismissCompletionDialog()
    }

    fun tickFromClock(context: Context): Boolean {
        ensureInitialized(context)
        return core.tickFromClock()
    }

    fun syncFromClockOnForeground(context: Context) {
        ensureInitialized(context)
        core.syncFromClockOnForeground()
    }

    fun onBootCompleted(context: Context) {
        ensureInitialized(context)
        core.onBootCompleted()
    }

    private fun buildCompletionPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, TimerCompletionReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            COMPLETION_ALARM_REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun dispatchForegroundServiceAction(context: Context, action: String): Boolean {
        return try {
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, StudyTimerService::class.java).apply {
                this.action = action
            }
            ContextCompat.startForegroundService(appCtx, intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun stopBackgroundService(context: Context) {
        try {
            val appCtx = context.applicationContext
            appCtx.stopService(Intent(appCtx, StudyTimerService::class.java))
        } catch (_: Exception) {
        }
    }
}
