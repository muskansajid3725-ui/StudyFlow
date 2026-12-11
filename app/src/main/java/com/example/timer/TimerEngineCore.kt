package com.example.timer

import com.example.model.AppLanguage
import com.example.model.PomodoroPhase
import com.example.model.Subject
import com.example.model.TimerUiState
import com.example.model.UserSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

enum class TimerSessionType {
    POMODORO_FOCUS,
    POMODORO_SHORT_BREAK,
    POMODORO_LONG_BREAK,
    CUSTOM;

    fun toPomodoroMode(): Boolean = this != CUSTOM

    fun toPomodoroPhase(): PomodoroPhase = when (this) {
        POMODORO_SHORT_BREAK -> PomodoroPhase.SHORT_BREAK
        POMODORO_LONG_BREAK -> PomodoroPhase.LONG_BREAK
        POMODORO_FOCUS, CUSTOM -> PomodoroPhase.FOCUS
    }

    companion object {
        fun from(pomodoroMode: Boolean, phase: PomodoroPhase): TimerSessionType = when {
            !pomodoroMode -> CUSTOM
            phase == PomodoroPhase.SHORT_BREAK -> POMODORO_SHORT_BREAK
            phase == PomodoroPhase.LONG_BREAK -> POMODORO_LONG_BREAK
            else -> POMODORO_FOCUS
        }

        fun fromRaw(raw: String?): TimerSessionType =
            entries.firstOrNull { it.name == raw } ?: POMODORO_FOCUS
    }
}

data class PersistedTimerSnapshot(
    val sessionType: TimerSessionType = TimerSessionType.POMODORO_FOCUS,
    val originalDurationSeconds: Int = 25 * 60,
    val remainingDurationSeconds: Int = 25 * 60,
    val remainingMillis: Long = 25 * 60 * 1000L,
    val targetEndTimestampMillis: Long = 0L,
    val targetEndElapsedMillis: Long = 0L,
    val savedElapsedAnchorMillis: Long = 0L,
    val savedEpochAnchorMillis: Long = 0L,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val pomodoroCycle: Int = 0,
    val completedSessions: Int = 0,
    val selectedSubjectId: String = "",
    val linkedScheduleId: String = "",
    val startedAtMillis: Long = 0L,
    val showCompletionDialog: Boolean = false,
    val lastCompletedMinutes: Int = 0,
    val lastCompletedSubjectName: String = "",
    val lastCompletedSubjectId: String = "",
    val lastCompletedScheduleId: String = ""
)

interface TimerClock {
    fun elapsedRealtimeMillis(): Long
    fun currentTimeMillis(): Long
}

interface TimerStateStore {
    fun load(): PersistedTimerSnapshot?
    fun save(snapshot: PersistedTimerSnapshot)
}

interface TimerPlatformAdapter {
    fun startOrResumeForegroundService(): Boolean
    fun updatePausedNotification()
    fun stopForegroundService()
    fun scheduleCompletionAlarm(targetEndEpochMillis: Long)
    fun cancelCompletionAlarm()
    fun startFallbackTicker()
    fun cancelFallbackTicker()
    fun onTimerFinished(
        subjectName: String,
        studiedMinutes: Int,
        isFocus: Boolean,
        soundEnabled: Boolean,
        language: AppLanguage
    )
}

/**
 * Pure Kotlin single source of truth for the StudyFlow timer state machine.
 * Uses timestamp-based countdown math + persistent snapshot storage so background execution,
 * screen-off periods, app switches, process recreation, and Pause/Resume preserve exact time.
 */
class TimerEngineCore(
    private val clock: TimerClock,
    private val store: TimerStateStore,
    private val platform: TimerPlatformAdapter
) {
    private val lock = Any()
    private val _timerState = MutableStateFlow(TimerUiState())
    val timerState: StateFlow<TimerUiState> = _timerState.asStateFlow()

    @Volatile
    private var loadedFromStore = false

    @Volatile
    private var cachedSubjects: List<Subject> = emptyList()

    @Volatile
    private var cachedSettings: UserSettings = UserSettings()

    @Volatile
    private var targetEndElapsedMillis: Long = 0L

    @Volatile
    private var targetEndEpochMillis: Long = 0L

    @Volatile
    private var remainingMillis: Long = 25 * 60 * 1000L

    fun ensureLoaded() {
        if (loadedFromStore) return
        synchronized(lock) {
            if (loadedFromStore) return
            val snapshot = store.load()
            loadedFromStore = true
            if (snapshot == null) return

            val safeTotal = snapshot.originalDurationSeconds.coerceAtLeast(60)
            val pomodoroMode = snapshot.sessionType.toPomodoroMode()
            val phase = snapshot.sessionType.toPomodoroPhase()

            if (snapshot.isRunning) {
                val nowElapsed = clock.elapsedRealtimeMillis()
                val nowEpoch = clock.currentTimeMillis()
                val remMs = resolveRunningRemainingMillis(
                    snapshot = snapshot,
                    nowElapsed = nowElapsed,
                    nowEpoch = nowEpoch
                )
                if (remMs <= 0L) {
                    _timerState.value = TimerUiState(
                        isRunning = true,
                        isPaused = false,
                        pomodoroMode = pomodoroMode,
                        phase = phase,
                        completedPomodoroCycles = snapshot.pomodoroCycle,
                        completedSessionsCount = snapshot.completedSessions,
                        selectedSubjectId = snapshot.selectedSubjectId,
                        linkedScheduleId = snapshot.linkedScheduleId,
                        totalSeconds = safeTotal,
                        remainingSeconds = 0,
                        startedAtMillis = snapshot.startedAtMillis
                    )
                    remainingMillis = 0L
                    targetEndElapsedMillis = 0L
                    targetEndEpochMillis = 0L
                    completeTimerLocked(studiedSecondsOverride = safeTotal)
                } else {
                    remainingMillis = remMs
                    targetEndElapsedMillis = nowElapsed + remMs
                    targetEndEpochMillis = nowEpoch + remMs
                    val displaySec = millisToDisplaySeconds(remMs).coerceIn(1, safeTotal)
                    _timerState.value = TimerUiState(
                        isRunning = true,
                        isPaused = false,
                        pomodoroMode = pomodoroMode,
                        phase = phase,
                        completedPomodoroCycles = snapshot.pomodoroCycle,
                        completedSessionsCount = snapshot.completedSessions,
                        selectedSubjectId = snapshot.selectedSubjectId,
                        linkedScheduleId = snapshot.linkedScheduleId,
                        totalSeconds = safeTotal,
                        remainingSeconds = displaySec,
                        startedAtMillis = snapshot.startedAtMillis
                    )
                    persistCurrentLocked()
                    platform.scheduleCompletionAlarm(targetEndEpochMillis)
                    val started = platform.startOrResumeForegroundService()
                    if (!started) {
                        platform.startFallbackTicker()
                    }
                }
            } else if (snapshot.isPaused) {
                val restoredMillis = when {
                    snapshot.remainingMillis > 0L -> snapshot.remainingMillis
                    snapshot.remainingDurationSeconds > 0 -> snapshot.remainingDurationSeconds * 1000L
                    else -> safeTotal * 1000L
                }
                remainingMillis = restoredMillis
                targetEndElapsedMillis = 0L
                targetEndEpochMillis = 0L
                val displaySec = millisToDisplaySeconds(restoredMillis).coerceIn(1, safeTotal)
                _timerState.value = TimerUiState(
                    isRunning = false,
                    isPaused = true,
                    pomodoroMode = pomodoroMode,
                    phase = phase,
                    completedPomodoroCycles = snapshot.pomodoroCycle,
                    completedSessionsCount = snapshot.completedSessions,
                    selectedSubjectId = snapshot.selectedSubjectId,
                    linkedScheduleId = snapshot.linkedScheduleId,
                    totalSeconds = safeTotal,
                    remainingSeconds = displaySec,
                    startedAtMillis = snapshot.startedAtMillis
                )
            } else {
                val restoredMillis = when {
                    snapshot.showCompletionDialog -> 0L
                    snapshot.remainingMillis > 0L -> snapshot.remainingMillis
                    else -> safeTotal * 1000L
                }
                remainingMillis = restoredMillis
                targetEndElapsedMillis = 0L
                targetEndEpochMillis = 0L
                val displaySec = if (snapshot.showCompletionDialog) {
                    0
                } else {
                    millisToDisplaySeconds(restoredMillis).coerceIn(0, safeTotal)
                }
                _timerState.value = TimerUiState(
                    isRunning = false,
                    isPaused = false,
                    pomodoroMode = pomodoroMode,
                    phase = phase,
                    completedPomodoroCycles = snapshot.pomodoroCycle,
                    completedSessionsCount = snapshot.completedSessions,
                    selectedSubjectId = snapshot.selectedSubjectId,
                    linkedScheduleId = snapshot.linkedScheduleId,
                    totalSeconds = safeTotal,
                    remainingSeconds = displaySec,
                    startedAtMillis = snapshot.startedAtMillis,
                    showCompletionDialog = snapshot.showCompletionDialog,
                    lastCompletedMinutes = snapshot.lastCompletedMinutes,
                    lastCompletedSubjectName = snapshot.lastCompletedSubjectName,
                    lastCompletedSubjectId = snapshot.lastCompletedSubjectId,
                    lastCompletedScheduleId = snapshot.lastCompletedScheduleId
                )
            }
        }
    }

    fun syncMetadata(subjects: List<Subject>, settings: UserSettings) {
        synchronized(lock) {
            ensureLoaded()
            cachedSubjects = subjects
            cachedSettings = settings
            val current = _timerState.value
            if (current.selectedSubjectId.isBlank() && subjects.isNotEmpty()) {
                _timerState.value = current.copy(selectedSubjectId = subjects.first().id)
                persistCurrentLocked()
            }
        }
    }

    fun currentSubjects(): List<Subject> = cachedSubjects
    fun currentSettings(): UserSettings = cachedSettings
    fun currentTargetEndEpochMillis(): Long = targetEndEpochMillis

    fun activeSubject(): Subject? {
        val id = _timerState.value.selectedSubjectId
        return cachedSubjects.firstOrNull { it.id == id } ?: cachedSubjects.firstOrNull()
    }

    fun prepareForSession(
        subjectId: String,
        scheduleId: String = "",
        customMinutes: Int? = null,
        settings: UserSettings = cachedSettings
    ) {
        synchronized(lock) {
            ensureLoaded()
            val current = _timerState.value
            // Preserve an active or paused session that is already running for the exact same schedule
            if ((current.isRunning || current.isPaused) &&
                scheduleId.isNotBlank() &&
                current.linkedScheduleId == scheduleId
            ) {
                return
            }

            platform.cancelFallbackTicker()
            platform.cancelCompletionAlarm()
            platform.stopForegroundService()

            val usePomodoro = customMinutes == null
            val durationMin = (customMinutes ?: settings.pomodoroStudyMinutes.toInt()).coerceIn(1, 240)
            val totalSec = durationMin * 60
            targetEndElapsedMillis = 0L
            targetEndEpochMillis = 0L
            remainingMillis = totalSec * 1000L

            _timerState.value = current.copy(
                isRunning = false,
                isPaused = false,
                pomodoroMode = usePomodoro,
                phase = PomodoroPhase.FOCUS,
                selectedSubjectId = subjectId,
                linkedScheduleId = scheduleId,
                totalSeconds = totalSec,
                remainingSeconds = totalSec,
                startedAtMillis = 0L,
                showCompletionDialog = false
            )
            persistCurrentLocked()
        }
    }

    fun selectSubject(subjectId: String) {
        synchronized(lock) {
            ensureLoaded()
            val current = _timerState.value
            if (current.isRunning) return
            _timerState.value = current.copy(selectedSubjectId = subjectId)
            persistCurrentLocked()
        }
    }

    fun setPomodoroMode(enabled: Boolean, settings: UserSettings = cachedSettings) {
        synchronized(lock) {
            ensureLoaded()
            val current = _timerState.value
            if (current.isRunning) return
            if (current.isPaused && current.pomodoroMode == enabled) return
            val durationMin = if (enabled) settings.pomodoroStudyMinutes.toInt().coerceIn(1, 240) else 30
            val totalSec = durationMin * 60
            targetEndElapsedMillis = 0L
            targetEndEpochMillis = 0L
            remainingMillis = totalSec * 1000L
            _timerState.value = current.copy(
                pomodoroMode = enabled,
                phase = PomodoroPhase.FOCUS,
                totalSeconds = totalSec,
                remainingSeconds = totalSec,
                isPaused = false,
                startedAtMillis = 0L,
                showCompletionDialog = false
            )
            platform.cancelCompletionAlarm()
            platform.stopForegroundService()
            persistCurrentLocked()
        }
    }

    fun setCustomMinutes(minutes: Int) {
        synchronized(lock) {
            ensureLoaded()
            val current = _timerState.value
            if (current.isRunning || current.isPaused) return
            val totalSec = minutes.coerceIn(1, 180) * 60
            targetEndElapsedMillis = 0L
            targetEndEpochMillis = 0L
            remainingMillis = totalSec * 1000L
            _timerState.value = current.copy(
                pomodoroMode = false,
                phase = PomodoroPhase.FOCUS,
                totalSeconds = totalSec,
                remainingSeconds = totalSec,
                isPaused = false,
                startedAtMillis = 0L,
                showCompletionDialog = false
            )
            persistCurrentLocked()
        }
    }

    fun selectPomodoroPhase(phase: PomodoroPhase, settings: UserSettings = cachedSettings) {
        synchronized(lock) {
            ensureLoaded()
            val current = _timerState.value
            if (current.isRunning) return
            if (current.isPaused && current.pomodoroMode && current.phase == phase) return
            val mins = when (phase) {
                PomodoroPhase.FOCUS -> settings.pomodoroStudyMinutes.toInt()
                PomodoroPhase.SHORT_BREAK -> settings.pomodoroShortBreakMinutes.toInt()
                PomodoroPhase.LONG_BREAK -> settings.pomodoroLongBreakMinutes.toInt()
            }.coerceIn(1, 240)
            val totalSec = mins * 60
            targetEndElapsedMillis = 0L
            targetEndEpochMillis = 0L
            remainingMillis = totalSec * 1000L
            _timerState.value = current.copy(
                pomodoroMode = true,
                phase = phase,
                totalSeconds = totalSec,
                remainingSeconds = totalSec,
                isPaused = false,
                startedAtMillis = 0L,
                showCompletionDialog = false
            )
            platform.cancelCompletionAlarm()
            platform.stopForegroundService()
            persistCurrentLocked()
        }
    }

    fun startOrResume() {
        var shouldStartService = false
        var endEpochToSchedule = 0L
        synchronized(lock) {
            ensureLoaded()
            val current = _timerState.value
            if (current.isRunning) {
                // Already running — do NOT start a duplicate countdown or reset timestamps
                return
            }
            val safeTotal = current.totalSeconds.coerceAtLeast(60)
            val resumeMillis: Long
            val isFreshStart: Boolean

            if (current.isPaused) {
                // RESUME PATH: strictly continue from saved remaining time, never original duration
                val savedMillis = when {
                    remainingMillis > 0L -> remainingMillis
                    current.remainingSeconds > 0 -> current.remainingSeconds * 1000L
                    else -> safeTotal * 1000L
                }
                resumeMillis = savedMillis.coerceAtMost(safeTotal * 1000L)
                isFreshStart = false
            } else if (current.remainingSeconds in 1..safeTotal && remainingMillis > 0L && current.startedAtMillis > 0L) {
                resumeMillis = remainingMillis.coerceAtMost(safeTotal * 1000L)
                isFreshStart = false
            } else if (current.remainingSeconds <= 0) {
                resumeMillis = safeTotal * 1000L
                isFreshStart = true
            } else {
                resumeMillis = current.remainingSeconds * 1000L
                isFreshStart = current.startedAtMillis == 0L
            }

            val nowElapsed = clock.elapsedRealtimeMillis()
            val nowWall = clock.currentTimeMillis()
            val startedAt = if (current.startedAtMillis == 0L || isFreshStart) nowWall else current.startedAtMillis

            remainingMillis = resumeMillis
            targetEndElapsedMillis = nowElapsed + resumeMillis
            targetEndEpochMillis = nowWall + resumeMillis
            endEpochToSchedule = targetEndEpochMillis

            val nextRemainingSec = millisToDisplaySeconds(resumeMillis).coerceIn(1, safeTotal)

            _timerState.value = current.copy(
                isRunning = true,
                isPaused = false,
                totalSeconds = safeTotal,
                remainingSeconds = nextRemainingSec,
                startedAtMillis = startedAt,
                showCompletionDialog = false
            )
            persistCurrentLocked()
            shouldStartService = true
        }

        if (shouldStartService) {
            platform.scheduleCompletionAlarm(endEpochToSchedule)
            val startedService = platform.startOrResumeForegroundService()
            if (!startedService) {
                platform.startFallbackTicker()
            } else {
                platform.cancelFallbackTicker()
            }
        }
    }

    fun pause() {
        var didPause = false
        var completedInstead = false
        synchronized(lock) {
            ensureLoaded()
            val current = _timerState.value
            if (!current.isRunning) return

            platform.cancelFallbackTicker()
            val safeTotal = current.totalSeconds.coerceAtLeast(60)
            val exactRemMs = computeRunningRemainingMillisLocked(current)
            if (exactRemMs <= 0L) {
                targetEndElapsedMillis = 0L
                targetEndEpochMillis = 0L
                remainingMillis = 0L
                completeTimerLocked(studiedSecondsOverride = safeTotal)
                completedInstead = true
            } else {
                remainingMillis = exactRemMs
                targetEndElapsedMillis = 0L
                targetEndEpochMillis = 0L
                val remainingSec = millisToDisplaySeconds(exactRemMs).coerceIn(1, safeTotal)
                _timerState.value = current.copy(
                    isRunning = false,
                    isPaused = true,
                    remainingSeconds = remainingSec
                )
                persistCurrentLocked()
                didPause = true
            }
        }

        if (completedInstead) {
            platform.cancelCompletionAlarm()
            platform.stopForegroundService()
        } else if (didPause) {
            platform.cancelCompletionAlarm()
            platform.updatePausedNotification()
        }
    }

    fun reset() {
        synchronized(lock) {
            ensureLoaded()
            platform.cancelFallbackTicker()
            targetEndElapsedMillis = 0L
            targetEndEpochMillis = 0L
            val current = _timerState.value
            val safeTotal = current.totalSeconds.coerceAtLeast(60)
            remainingMillis = safeTotal * 1000L
            _timerState.value = current.copy(
                isRunning = false,
                isPaused = false,
                totalSeconds = safeTotal,
                remainingSeconds = safeTotal,
                startedAtMillis = 0L,
                showCompletionDialog = false
            )
            persistCurrentLocked()
        }
        platform.cancelCompletionAlarm()
        platform.stopForegroundService()
    }

    fun finishEarly() {
        synchronized(lock) {
            ensureLoaded()
            platform.cancelFallbackTicker()
            val current = _timerState.value
            val exactRemMs = if (current.isRunning) {
                computeRunningRemainingMillisLocked(current)
            } else {
                remainingMillis.coerceAtLeast(current.remainingSeconds * 1000L)
            }
            val safeTotal = current.totalSeconds.coerceAtLeast(60)
            val remSec = millisToDisplaySeconds(exactRemMs).coerceIn(0, safeTotal)
            val elapsedSeconds = (safeTotal - remSec).coerceAtLeast(60)
            targetEndElapsedMillis = 0L
            targetEndEpochMillis = 0L
            remainingMillis = 0L
            completeTimerLocked(studiedSecondsOverride = elapsedSeconds)
        }
        platform.cancelCompletionAlarm()
        platform.stopForegroundService()
    }

    fun dismissCompletionDialog() {
        synchronized(lock) {
            ensureLoaded()
            val current = _timerState.value
            val safeTotal = current.totalSeconds.coerceAtLeast(60)
            remainingMillis = safeTotal * 1000L
            targetEndElapsedMillis = 0L
            targetEndEpochMillis = 0L
            _timerState.value = current.copy(
                showCompletionDialog = false,
                remainingSeconds = safeTotal,
                startedAtMillis = 0L
            )
            persistCurrentLocked()
        }
    }

    /**
     * Recalculates remaining time from the monotonic / epoch target timestamp.
     * Returns true if still actively running, false if paused/idle or newly completed.
     */
    fun tickFromClock(): Boolean {
        var shouldStopService = false
        val stillRunning: Boolean
        synchronized(lock) {
            ensureLoaded()
            val current = _timerState.value
            if (!current.isRunning) {
                return false
            }

            val remMs = computeRunningRemainingMillisLocked(current)
            if (remMs <= 0L) {
                targetEndElapsedMillis = 0L
                targetEndEpochMillis = 0L
                remainingMillis = 0L
                completeTimerLocked(studiedSecondsOverride = current.totalSeconds.coerceAtLeast(60))
                shouldStopService = true
                stillRunning = false
            } else {
                remainingMillis = remMs
                val nextSec = millisToDisplaySeconds(remMs).coerceIn(1, current.totalSeconds.coerceAtLeast(60))
                if (nextSec != current.remainingSeconds) {
                    _timerState.value = current.copy(remainingSeconds = nextSec)
                }
                stillRunning = true
            }
        }
        if (shouldStopService) {
            platform.cancelCompletionAlarm()
            platform.stopForegroundService()
        }
        return stillRunning
    }

    /**
     * Synchronizes immediately when returning to the app or waking from screen-off/Doze.
     * Guarantees paused timers stay paused and running timers reflect exact elapsed time.
     */
    fun syncFromClockOnForeground() {
        var startService = false
        synchronized(lock) {
            ensureLoaded()
            val current = _timerState.value
            if (!current.isRunning) return

            val remMs = computeRunningRemainingMillisLocked(current)
            if (remMs <= 0L) {
                targetEndElapsedMillis = 0L
                targetEndEpochMillis = 0L
                remainingMillis = 0L
                completeTimerLocked(studiedSecondsOverride = current.totalSeconds.coerceAtLeast(60))
                platform.cancelCompletionAlarm()
                platform.stopForegroundService()
                return
            }

            remainingMillis = remMs
            val nextSec = millisToDisplaySeconds(remMs).coerceIn(1, current.totalSeconds.coerceAtLeast(60))
            if (nextSec != current.remainingSeconds) {
                _timerState.value = current.copy(remainingSeconds = nextSec)
            }
            startService = true
        }
        if (startService) {
            val started = platform.startOrResumeForegroundService()
            if (!started) {
                platform.startFallbackTicker()
            } else {
                platform.cancelFallbackTicker()
            }
        }
    }

    fun onBootCompleted() {
        var scheduleAlarmEpoch: Long? = null
        synchronized(lock) {
            ensureLoaded()
            val current = _timerState.value
            if (!current.isRunning) return
            val remMs = computeRunningRemainingMillisLocked(current)
            if (remMs <= 0L) {
                targetEndElapsedMillis = 0L
                targetEndEpochMillis = 0L
                remainingMillis = 0L
                completeTimerLocked(studiedSecondsOverride = current.totalSeconds.coerceAtLeast(60))
                return
            }
            scheduleAlarmEpoch = targetEndEpochMillis
        }
        if (scheduleAlarmEpoch != null) {
            platform.scheduleCompletionAlarm(scheduleAlarmEpoch)
            platform.startOrResumeForegroundService()
        }
    }

    private fun computeRunningRemainingMillisLocked(current: TimerUiState): Long {
        val nowElapsed = clock.elapsedRealtimeMillis()
        val nowEpoch = clock.currentTimeMillis()
        return when {
            targetEndElapsedMillis > 0L -> (targetEndElapsedMillis - nowElapsed).coerceAtLeast(0L)
            targetEndEpochMillis > 0L -> (targetEndEpochMillis - nowEpoch).coerceAtLeast(0L)
            else -> (current.remainingSeconds * 1000L).coerceAtLeast(0L)
        }
    }

    private fun resolveRunningRemainingMillis(
        snapshot: PersistedTimerSnapshot,
        nowElapsed: Long,
        nowEpoch: Long
    ): Long {
        val sameBoot = snapshot.targetEndElapsedMillis > 0L &&
            snapshot.savedElapsedAnchorMillis > 0L &&
            nowElapsed >= snapshot.savedElapsedAnchorMillis &&
            abs((nowElapsed - snapshot.savedElapsedAnchorMillis) - (nowEpoch - snapshot.savedEpochAnchorMillis)) < 15_000L

        return if (sameBoot) {
            (snapshot.targetEndElapsedMillis - nowElapsed).coerceAtLeast(0L)
        } else if (snapshot.targetEndTimestampMillis > 0L) {
            (snapshot.targetEndTimestampMillis - nowEpoch).coerceAtLeast(0L)
        } else {
            snapshot.remainingMillis.coerceAtLeast(0L)
        }
    }

    private fun completeTimerLocked(studiedSecondsOverride: Int) {
        val current = _timerState.value
        val settings = cachedSettings
        val subject = activeSubject()
        val subjectName = subject?.name
            ?: if (settings.languageEnum == AppLanguage.BN) "স্টাডি সেশন" else "StudyFlow"
        val studiedMinutes = (studiedSecondsOverride / 60).coerceAtLeast(1)
        val isFocus = current.phase == PomodoroPhase.FOCUS

        val nextCycles = if (current.pomodoroMode && isFocus) {
            current.completedPomodoroCycles + 1
        } else {
            current.completedPomodoroCycles
        }
        val nextCompletedSessions = if (isFocus) {
            current.completedSessionsCount + 1
        } else {
            current.completedSessionsCount
        }
        val safeTotal = current.totalSeconds.coerceAtLeast(60)
        remainingMillis = if (isFocus) 0L else safeTotal * 1000L

        _timerState.value = current.copy(
            isRunning = false,
            isPaused = false,
            remainingSeconds = if (isFocus) 0 else safeTotal,
            startedAtMillis = if (isFocus) current.startedAtMillis else 0L,
            completedPomodoroCycles = nextCycles,
            completedSessionsCount = nextCompletedSessions,
            showCompletionDialog = isFocus,
            lastCompletedMinutes = studiedMinutes,
            lastCompletedSubjectName = subjectName,
            lastCompletedSubjectId = subject?.id ?: "",
            lastCompletedScheduleId = current.linkedScheduleId
        )
        persistCurrentLocked()

        platform.onTimerFinished(
            subjectName = subjectName,
            studiedMinutes = studiedMinutes,
            isFocus = isFocus,
            soundEnabled = settings.soundEnabled,
            language = settings.languageEnum
        )
    }

    private fun persistCurrentLocked() {
        val current = _timerState.value
        store.save(
            PersistedTimerSnapshot(
                sessionType = TimerSessionType.from(current.pomodoroMode, current.phase),
                originalDurationSeconds = current.totalSeconds.coerceAtLeast(60),
                remainingDurationSeconds = current.remainingSeconds.coerceAtLeast(0),
                remainingMillis = remainingMillis.coerceAtLeast(0L),
                targetEndTimestampMillis = targetEndEpochMillis,
                targetEndElapsedMillis = targetEndElapsedMillis,
                savedElapsedAnchorMillis = clock.elapsedRealtimeMillis(),
                savedEpochAnchorMillis = clock.currentTimeMillis(),
                isRunning = current.isRunning,
                isPaused = current.isPaused,
                pomodoroCycle = current.completedPomodoroCycles,
                completedSessions = current.completedSessionsCount,
                selectedSubjectId = current.selectedSubjectId,
                linkedScheduleId = current.linkedScheduleId,
                startedAtMillis = current.startedAtMillis,
                showCompletionDialog = current.showCompletionDialog,
                lastCompletedMinutes = current.lastCompletedMinutes,
                lastCompletedSubjectName = current.lastCompletedSubjectName,
                lastCompletedSubjectId = current.lastCompletedSubjectId,
                lastCompletedScheduleId = current.lastCompletedScheduleId
            )
        )
    }

    companion object {
        fun millisToDisplaySeconds(millis: Long): Int {
            if (millis <= 0L) return 0
            return ((millis + 500L) / 1000L).toInt().coerceAtLeast(1)
        }
    }
}
