package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.model.AppLanguage
import com.example.model.StudySchedule
import com.example.util.DateTimeUtils
import com.example.util.stringsFor
import org.json.JSONArray
import org.json.JSONObject

object StudyReminderScheduler {

    const val CHANNEL_REMINDERS = "studyflow_reminders"
    const val EXTRA_SCHEDULE_ID = "extra_schedule_id"
    const val EXTRA_SUBJECT_ID = "extra_subject_id"
    const val EXTRA_SUBJECT_NAME = "extra_subject_name"
    const val EXTRA_OFFSET_MINUTES = "extra_offset_minutes"
    const val EXTRA_RECURRING = "extra_recurring"
    const val EXTRA_OPEN_TIMER = "extra_open_timer"
    const val EXTRA_FROM_ACTIVE_TIMER = "extra_from_active_timer"

    private const val PREFS_NAME = "studyflow_alarm_prefs"
    private const val KEY_SCHEDULES_JSON = "persisted_schedules_json"
    private const val KEY_LANGUAGE = "persisted_language"
    private const val KEY_SOUND_ENABLED = "persisted_sound_enabled"
    private const val KEY_NOTIFS_ENABLED = "persisted_notifs_enabled"
    private const val KEY_FIRED_PREFIX = "fired_"

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = manager.getNotificationChannel(CHANNEL_REMINDERS)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_REMINDERS,
                    "StudyFlow Reminders",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Scheduled study session reminders and timer completion alerts"
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun canScheduleExactAlarms(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return alarmManager.canScheduleExactAlarms()
    }

    fun syncAlarms(
        context: Context,
        schedules: List<StudySchedule>,
        notificationsEnabled: Boolean,
        soundEnabled: Boolean,
        language: AppLanguage
    ) {
        val appCtx = context.applicationContext
        ensureNotificationChannel(appCtx)

        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prevIds = parsePersistedScheduleIds(prefs.getString(KEY_SCHEDULES_JSON, "[]") ?: "[]")

        // Cancel previously scheduled alarms first so deleted/disabled ones never linger
        prevIds.forEach { cancelAlarm(appCtx, it) }

        val jsonArr = JSONArray()
        schedules.forEach { s ->
            if (s.id.isNotBlank()) {
                jsonArr.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("subjectId", s.subjectId)
                        put("subjectName", s.subjectName)
                        put("dateString", s.dateString)
                        put("weekdays", JSONArray(s.weekdays))
                        put("startMinuteOfDay", s.startMinuteOfDay)
                        put("endMinuteOfDay", s.endMinuteOfDay)
                        put("reminderEnabled", s.reminderEnabled)
                        put("reminderOffsetMinutes", s.reminderOffsetMinutes)
                        put("recurring", s.recurring)
                    }
                )
            }
        }

        prefs.edit()
            .putString(KEY_SCHEDULES_JSON, jsonArr.toString())
            .putString(KEY_LANGUAGE, language.name)
            .putBoolean(KEY_SOUND_ENABLED, soundEnabled)
            .putBoolean(KEY_NOTIFS_ENABLED, notificationsEnabled)
            .apply()

        if (!notificationsEnabled) return

        schedules.forEach { schedule ->
            scheduleNextAlarm(appCtx, schedule)
        }
    }

    fun rescheduleFromPrefs(context: Context) {
        val appCtx = context.applicationContext
        ensureNotificationChannel(appCtx)
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(KEY_NOTIFS_ENABLED, true)
        if (!enabled) return

        val raw = prefs.getString(KEY_SCHEDULES_JSON, "[]") ?: "[]"
        val list = parsePersistedSchedules(raw)
        list.forEach { schedule ->
            scheduleNextAlarm(appCtx, schedule)
        }
    }

    fun scheduleNextAlarm(context: Context, schedule: StudySchedule) {
        if (!schedule.reminderEnabled || schedule.id.isBlank()) return
        val triggerMillis = DateTimeUtils.nextTriggerMillisForSchedule(schedule) ?: return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = buildReminderPendingIntent(context, schedule)

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            try {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerMillis,
                    pendingIntent
                )
            } catch (_: Exception) {
            }
        } catch (_: Exception) {
        }
    }

    fun cancelAlarm(context: Context, scheduleId: String) {
        if (scheduleId.isBlank()) return
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, ReminderReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context,
                scheduleId.hashCode(),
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

    private fun buildReminderPendingIntent(context: Context, schedule: StudySchedule): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_SCHEDULE_ID, schedule.id)
            putExtra(EXTRA_SUBJECT_ID, schedule.subjectId)
            putExtra(EXTRA_SUBJECT_NAME, schedule.subjectName)
            putExtra(EXTRA_OFFSET_MINUTES, schedule.reminderOffsetMinutes.toInt())
            putExtra(EXTRA_RECURRING, schedule.recurring)
        }
        return PendingIntent.getBroadcast(
            context,
            schedule.id.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun wasRecentlyFired(context: Context, scheduleId: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "$KEY_FIRED_PREFIX${scheduleId}_${DateTimeUtils.todayDateString()}"
        val lastFired = prefs.getLong(key, 0L)
        // Prevent duplicate notification within 15 minutes for the same schedule on the same day
        return lastFired > 0L && (System.currentTimeMillis() - lastFired) < 15 * 60 * 1000L
    }

    fun markFired(context: Context, scheduleId: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "$KEY_FIRED_PREFIX${scheduleId}_${DateTimeUtils.todayDateString()}"
        prefs.edit().putLong(key, System.currentTimeMillis()).apply()
    }

    fun readPersistedScheduleById(context: Context, scheduleId: String): StudySchedule? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_SCHEDULES_JSON, "[]") ?: "[]"
        return parsePersistedSchedules(raw).firstOrNull { it.id == scheduleId }
    }

    fun getPersistedLanguage(context: Context): AppLanguage {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return AppLanguage.fromRaw(prefs.getString(KEY_LANGUAGE, AppLanguage.BN.name))
    }

    fun isPersistedSoundEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_SOUND_ENABLED, true)
    }

    fun showStudyReminderNotification(
        context: Context,
        scheduleId: String,
        subjectId: String,
        subjectName: String,
        offsetMinutes: Int,
        language: AppLanguage,
        soundEnabled: Boolean
    ) {
        if (!hasNotificationPermission(context)) return
        ensureNotificationChannel(context)

        val str = stringsFor(language)
        val body = if (offsetMinutes > 0) {
            if (language == AppLanguage.BN) {
                "তোমার $subjectName পড়ার সেশন আর ${DateTimeUtils.formatNumber(offsetMinutes, language)} মিনিট পর শুরু হবে। প্রস্তুত হও!"
            } else {
                "Your $subjectName study session starts in $offsetMinutes minutes. Get ready!"
            }
        } else {
            String.format(str.notifBodyTemplate, subjectName)
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_SCHEDULE_ID, scheduleId)
            putExtra(EXTRA_SUBJECT_ID, subjectId)
            putExtra(EXTRA_OPEN_TIMER, true)
        }
        val tapPendingIntent = PendingIntent.getActivity(
            context,
            (scheduleId + "_tap").hashCode(),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification_study)
            .setContentTitle(str.notifTitle)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(tapPendingIntent)

        if (soundEnabled) {
            builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
        } else {
            builder.setSilent(true)
        }

        try {
            NotificationManagerCompat.from(context).notify(
                scheduleId.ifBlank { "studyflow_test" }.hashCode(),
                builder.build()
            )
        } catch (_: SecurityException) {
            // Permission revoked between check and notify
        }
    }

    fun showTestNotification(
        context: Context,
        language: AppLanguage,
        soundEnabled: Boolean
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        val sampleSubject = if (language == AppLanguage.BN) "গণিত" else "Mathematics"
        showStudyReminderNotification(
            context = context,
            scheduleId = "studyflow_test_notification",
            subjectId = "default_math",
            subjectName = sampleSubject,
            offsetMinutes = 0,
            language = language,
            soundEnabled = soundEnabled
        )
        return true
    }

    fun showTimerCompletionNotification(
        context: Context,
        subjectName: String,
        minutesStudied: Int,
        language: AppLanguage,
        soundEnabled: Boolean
    ) {
        if (!hasNotificationPermission(context)) return
        ensureNotificationChannel(context)
        val str = stringsFor(language)
        val body = if (language == AppLanguage.BN) {
            "$subjectName — ${DateTimeUtils.formatDuration(minutesStudied, language)} মনোযোগ সহকারে সম্পন্ন হয়েছে!"
        } else {
            "$subjectName — ${DateTimeUtils.formatDuration(minutesStudied, language)} completed with focus!"
        }
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val tapPi = PendingIntent.getActivity(
            context,
            9001,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification_study)
            .setContentTitle(str.notifTimerCompleteTitle)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(tapPi)

        if (soundEnabled) {
            builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
        } else {
            builder.setSilent(true)
        }

        try {
            NotificationManagerCompat.from(context).notify(9001, builder.build())
        } catch (_: SecurityException) {
        }
    }

    private fun parsePersistedScheduleIds(raw: String): List<String> {
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                arr.optJSONObject(idx)?.optString("id")?.takeIf { it.isNotBlank() }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parsePersistedSchedules(raw: String): List<StudySchedule> {
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val weekdaysJson = obj.optJSONArray("weekdays") ?: JSONArray()
                val weekdays = (0 until weekdaysJson.length()).map { wIdx ->
                    weekdaysJson.optLong(wIdx)
                }
                StudySchedule(
                    id = obj.optString("id"),
                    subjectId = obj.optString("subjectId"),
                    subjectName = obj.optString("subjectName"),
                    dateString = obj.optString("dateString"),
                    weekdays = weekdays,
                    startMinuteOfDay = obj.optLong("startMinuteOfDay", 960L),
                    endMinuteOfDay = obj.optLong("endMinuteOfDay", 1020L),
                    reminderEnabled = obj.optBoolean("reminderEnabled", true),
                    reminderOffsetMinutes = obj.optLong("reminderOffsetMinutes", 5L),
                    recurring = obj.optBoolean("recurring", false)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
