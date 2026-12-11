package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppLanguage {
    BN, EN;

    companion object {
        fun fromRaw(raw: String?): AppLanguage =
            entries.firstOrNull { it.name == raw } ?: BN
    }
}

enum class ThemeMode {
    SYSTEM, LIGHT, DARK;

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class SubjectPriority {
    HIGH, MEDIUM, LOW;

    companion object {
        fun fromRaw(raw: String?): SubjectPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class SessionStatus {
    IN_PROGRESS, COMPLETED, SKIPPED;

    companion object {
        fun fromRaw(raw: String?): SessionStatus =
            entries.firstOrNull { it.name == raw } ?: COMPLETED
    }
}

enum class ScheduleStatus {
    UPCOMING,
    STARTING_SOON,
    IN_PROGRESS,
    COMPLETED,
    MISSED
}

enum class PomodoroPhase {
    FOCUS,
    SHORT_BREAK,
    LONG_BREAK
}

@Keep
@IgnoreExtraProperties
data class Subject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val iconName: String = "book",
    val colorHex: String = "#4F46E5",
    val description: String = "",
    val weeklyGoalHours: Double = 4.0,
    val priority: String = SubjectPriority.MEDIUM.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val priorityEnum: SubjectPriority
        get() = SubjectPriority.fromRaw(priority)
}

@Keep
@IgnoreExtraProperties
data class StudySchedule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subjectId: String = "",
    val subjectName: String = "",
    val subjectColorHex: String = "#4F46E5",
    val dateString: String = "",
    val weekdays: List<Long> = emptyList(),
    val startMinuteOfDay: Long = 960L,
    val endMinuteOfDay: Long = 1020L,
    val reminderEnabled: Boolean = true,
    val reminderOffsetMinutes: Long = 5L,
    val recurring: Boolean = false,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val durationMinutes: Int
        get() = (endMinuteOfDay - startMinuteOfDay).toInt().coerceAtLeast(1)
}

@Keep
@IgnoreExtraProperties
data class StudySession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val scheduleId: String = "",
    val subjectId: String = "",
    val subjectName: String = "",
    val subjectColorHex: String = "#4F46E5",
    val dateString: String = "",
    val plannedMinutes: Long = 25L,
    val actualMinutes: Long = 0L,
    val status: String = SessionStatus.COMPLETED.name,
    val startedAtMillis: Long = 0L,
    val completedAtMillis: Long = 0L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: SessionStatus
        get() = SessionStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class UserSettings(
    @DocumentId val id: String = "preferences",
    val userId: String = "",
    val userName: String = "",
    val language: String = AppLanguage.BN.name,
    val themeMode: String = ThemeMode.DARK.name,
    val notificationsEnabled: Boolean = true,
    val defaultReminderOffsetMinutes: Long = 5L,
    val soundEnabled: Boolean = true,
    val pomodoroStudyMinutes: Long = 25L,
    val pomodoroShortBreakMinutes: Long = 5L,
    val pomodoroLongBreakMinutes: Long = 15L,
    val weekStartDay: Long = 6L, // 6 = Saturday (ISO DayOfWeek)
    val defaultsSeeded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val languageEnum: AppLanguage
        get() = AppLanguage.fromRaw(language)

    val themeModeEnum: ThemeMode
        get() = ThemeMode.fromRaw(themeMode)
}

data class DailyScheduleItem(
    val schedule: StudySchedule,
    val sessionForDate: StudySession?,
    val status: ScheduleStatus,
    val dateString: String
)

data class TimerUiState(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val pomodoroMode: Boolean = true,
    val phase: PomodoroPhase = PomodoroPhase.FOCUS,
    val completedPomodoroCycles: Int = 0,
    val completedSessionsCount: Int = 0,
    val selectedSubjectId: String = "",
    val linkedScheduleId: String = "",
    val totalSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val startedAtMillis: Long = 0L,
    val showCompletionDialog: Boolean = false,
    val lastCompletedMinutes: Int = 0,
    val lastCompletedSubjectName: String = "",
    val lastCompletedSubjectId: String = "",
    val lastCompletedScheduleId: String = ""
)

data class SubjectWeeklyStat(
    val subject: Subject,
    val actualMinutes: Int,
    val goalMinutes: Int
)

data class DailyStatBar(
    val dateString: String,
    val dayOfWeekIso: Int,
    val plannedMinutes: Int,
    val actualMinutes: Int
)
