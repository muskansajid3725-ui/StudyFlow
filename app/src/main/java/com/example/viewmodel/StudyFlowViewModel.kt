package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.StudyRepository
import com.example.model.PomodoroPhase
import com.example.model.SessionStatus
import com.example.model.StudySchedule
import com.example.model.StudySession
import com.example.model.Subject
import com.example.model.TimerUiState
import com.example.model.UserSettings
import com.example.notifications.StudyReminderScheduler
import com.example.timer.StudyTimerEngine
import com.example.util.DateTimeUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class StudyDashboardData(
    val subjects: List<Subject> = emptyList(),
    val schedules: List<StudySchedule> = emptyList(),
    val sessions: List<StudySession> = emptyList(),
    val settings: UserSettings = UserSettings()
)

class StudyFlowViewModel(
    private val repository: StudyRepository,
    private val appContext: Context,
    private val currentUserId: String,
    initialDisplayName: String?,
    initialEmail: String?
) : ViewModel() {

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastMessage = _toastMessage.asSharedFlow()

    val timerState: StateFlow<TimerUiState> = StudyTimerEngine.timerState

    val dashboardState: StateFlow<UiState<StudyDashboardData>> = combine(
        repository.observeSubjects(currentUserId),
        repository.observeSchedules(currentUserId),
        repository.observeSessions(currentUserId),
        repository.observeSettings(currentUserId)
    ) { subjects, schedules, sessions, settings ->
        StudyDashboardData(
            subjects = subjects,
            schedules = schedules,
            sessions = sessions,
            settings = settings
        )
    }
        .map<StudyDashboardData, UiState<StudyDashboardData>> { data ->
            StudyReminderScheduler.syncAlarms(
                context = appContext,
                schedules = data.schedules,
                notificationsEnabled = data.settings.notificationsEnabled,
                soundEnabled = data.settings.soundEnabled,
                language = data.settings.languageEnum
            )
            StudyTimerEngine.syncMetadata(appContext, data.subjects, data.settings)
            UiState.Success(data)
        }
        .flowOn(Dispatchers.Default)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing StudyFlow data", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load study data"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            StudyTimerEngine.ensureInitialized(appContext)
        }
        viewModelScope.launch {
            repository.ensureUserInitialized(
                userId = currentUserId,
                displayName = initialDisplayName,
                email = initialEmail
            )
        }
    }

    private fun currentSettings(): UserSettings {
        return (dashboardState.value as? UiState.Success)?.data?.settings
            ?: UserSettings(userId = currentUserId)
    }

    private fun currentSubjects(): List<Subject> {
        return (dashboardState.value as? UiState.Success)?.data?.subjects ?: emptyList()
    }

    fun emitToast(message: String) {
        _toastMessage.tryEmit(message)
    }

    // --- SUBJECTS ---
    fun saveSubject(subject: Subject, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveSubject(subject)
                .onSuccess {
                    onSaved()
                }
                .onFailure { err ->
                    emitToast(err.localizedMessage ?: "Failed to save subject")
                }
        }
    }

    fun deleteSubject(subjectId: String) {
        viewModelScope.launch {
            repository.deleteSubject(subjectId)
                .onFailure { err ->
                    emitToast(err.localizedMessage ?: "Failed to delete subject")
                }
        }
    }

    // --- SCHEDULES ---
    fun saveSchedule(schedule: StudySchedule, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveSchedule(schedule)
                .onSuccess {
                    onSaved()
                }
                .onFailure { err ->
                    emitToast(err.localizedMessage ?: "Failed to save schedule")
                }
        }
    }

    fun deleteSchedule(scheduleId: String) {
        viewModelScope.launch {
            StudyReminderScheduler.cancelAlarm(appContext, scheduleId)
            repository.deleteSchedule(scheduleId)
                .onFailure { err ->
                    emitToast(err.localizedMessage ?: "Failed to delete schedule")
                }
        }
    }

    fun copyDayRoutine(
        schedulesToCopy: List<StudySchedule>,
        targetDateString: String,
        targetWeekdayIso: Int,
        successMsg: String
    ) {
        viewModelScope.launch {
            repository.copyDayRoutine(schedulesToCopy, targetDateString, targetWeekdayIso)
                .onSuccess { count ->
                    if (count > 0) emitToast(successMsg)
                }
                .onFailure { err ->
                    emitToast(err.localizedMessage ?: "Failed to copy routine")
                }
        }
    }

    // --- SESSIONS ---
    fun markScheduleSession(
        schedule: StudySchedule,
        dateString: String,
        status: SessionStatus,
        actualMinutesOverride: Int? = null,
        notes: String = ""
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val planned = schedule.durationMinutes.toLong().coerceIn(1L, 720L)
            val actual = when (status) {
                SessionStatus.COMPLETED -> (actualMinutesOverride ?: schedule.durationMinutes).toLong().coerceIn(1L, 720L)
                SessionStatus.SKIPPED -> 0L
                SessionStatus.IN_PROGRESS -> 0L
            }
            val session = StudySession(
                userId = currentUserId,
                scheduleId = schedule.id,
                subjectId = schedule.subjectId,
                subjectName = schedule.subjectName,
                subjectColorHex = schedule.subjectColorHex,
                dateString = dateString,
                plannedMinutes = planned,
                actualMinutes = actual,
                status = status.name,
                startedAtMillis = now - (actual * 60_000L),
                completedAtMillis = now,
                notes = notes
            )
            repository.logSession(session)
                .onFailure { err ->
                    emitToast(err.localizedMessage ?: "Failed to save session")
                }
        }
    }

    // --- SETTINGS ---
    fun updateSettings(updated: UserSettings) {
        viewModelScope.launch {
            repository.updateSettings(updated)
                .onFailure { err ->
                    emitToast(err.localizedMessage ?: "Failed to update settings")
                }
        }
    }

    fun buildBackupJson(): String {
        val data = (dashboardState.value as? UiState.Success)?.data ?: StudyDashboardData()
        return repository.buildBackupJson(
            subjects = data.subjects,
            schedules = data.schedules,
            sessions = data.sessions,
            settings = data.settings
        )
    }

    fun importBackupJson(jsonText: String, successMsg: String) {
        viewModelScope.launch {
            repository.importBackupJson(jsonText)
                .onSuccess { emitToast(successMsg) }
                .onFailure { err -> emitToast(err.localizedMessage ?: "Failed to restore backup") }
        }
    }

    fun resetAllData(successMsg: String) {
        viewModelScope.launch {
            val data = (dashboardState.value as? UiState.Success)?.data
            data?.schedules?.forEach { StudyReminderScheduler.cancelAlarm(appContext, it.id) }
            repository.resetAllUserData()
                .onSuccess { emitToast(successMsg) }
                .onFailure { err -> emitToast(err.localizedMessage ?: "Failed to reset data") }
        }
    }

    // --- STUDY TIMER / POMODORO ENGINE ---
    fun prepareTimerForSession(
        subjectId: String,
        scheduleId: String = "",
        customMinutes: Int? = null
    ) {
        StudyTimerEngine.prepareForSession(
            context = appContext,
            subjectId = subjectId,
            scheduleId = scheduleId,
            customMinutes = customMinutes,
            settings = currentSettings()
        )
    }

    fun selectTimerSubject(subjectId: String) {
        StudyTimerEngine.selectSubject(appContext, subjectId)
    }

    fun setPomodoroMode(enabled: Boolean) {
        StudyTimerEngine.setPomodoroMode(appContext, enabled, currentSettings())
    }

    fun setCustomTimerMinutes(minutes: Int) {
        StudyTimerEngine.setCustomMinutes(appContext, minutes)
    }

    fun selectPomodoroPhase(phase: PomodoroPhase) {
        StudyTimerEngine.selectPomodoroPhase(appContext, phase, currentSettings())
    }

    fun startOrResumeTimer() {
        StudyTimerEngine.startOrResume(appContext)
    }

    fun pauseTimer() {
        StudyTimerEngine.pause(appContext)
    }

    fun resetTimer() {
        StudyTimerEngine.reset(appContext)
    }

    fun finishTimerEarly() {
        StudyTimerEngine.finishEarly(appContext)
    }

    fun dismissTimerCompletionDialog() {
        StudyTimerEngine.dismissCompletionDialog(appContext)
    }

    fun saveCompletedTimerSession(onSaved: () -> Unit = {}) {
        val state = timerState.value
        val subjects = currentSubjects()
        val subject = subjects.firstOrNull { it.id == state.lastCompletedSubjectId }
            ?: subjects.firstOrNull()
        if (subject == null) {
            dismissTimerCompletionDialog()
            return
        }
        val now = System.currentTimeMillis()
        val mins = state.lastCompletedMinutes.coerceAtLeast(1).toLong()
        val planned = (state.totalSeconds / 60).coerceAtLeast(1).toLong()
        val session = StudySession(
            userId = currentUserId,
            scheduleId = state.lastCompletedScheduleId,
            subjectId = subject.id,
            subjectName = subject.name,
            subjectColorHex = subject.colorHex,
            dateString = DateTimeUtils.todayDateString(),
            plannedMinutes = planned,
            actualMinutes = mins,
            status = SessionStatus.COMPLETED.name,
            startedAtMillis = (now - mins * 60_000L).coerceAtLeast(0L),
            completedAtMillis = now,
            notes = ""
        )
        viewModelScope.launch {
            repository.logSession(session)
                .onSuccess {
                    dismissTimerCompletionDialog()
                    onSaved()
                }
                .onFailure { err ->
                    emitToast(err.localizedMessage ?: "Failed to save session")
                }
        }
    }

    private companion object {
        const val TAG = "StudyFlowVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
