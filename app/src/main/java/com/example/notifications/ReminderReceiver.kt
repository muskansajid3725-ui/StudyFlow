package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val scheduleId = intent.getStringExtra(StudyReminderScheduler.EXTRA_SCHEDULE_ID) ?: return
        val subjectId = intent.getStringExtra(StudyReminderScheduler.EXTRA_SUBJECT_ID) ?: ""
        val subjectName = intent.getStringExtra(StudyReminderScheduler.EXTRA_SUBJECT_NAME) ?: "StudyFlow"
        val offsetMinutes = intent.getIntExtra(StudyReminderScheduler.EXTRA_OFFSET_MINUTES, 0)
        val recurring = intent.getBooleanExtra(StudyReminderScheduler.EXTRA_RECURRING, false)

        if (!StudyReminderScheduler.wasRecentlyFired(context, scheduleId)) {
            StudyReminderScheduler.markFired(context, scheduleId)
            val language = StudyReminderScheduler.getPersistedLanguage(context)
            val soundEnabled = StudyReminderScheduler.isPersistedSoundEnabled(context)

            StudyReminderScheduler.showStudyReminderNotification(
                context = context,
                scheduleId = scheduleId,
                subjectId = subjectId,
                subjectName = subjectName,
                offsetMinutes = offsetMinutes,
                language = language,
                soundEnabled = soundEnabled
            )
        }

        // If recurring weekly, schedule the next upcoming occurrence automatically
        if (recurring) {
            val persisted = StudyReminderScheduler.readPersistedScheduleById(context, scheduleId)
            if (persisted != null && persisted.reminderEnabled) {
                StudyReminderScheduler.scheduleNextAlarm(context, persisted)
            }
        }
    }
}
