package com.example.util

import com.example.model.AppLanguage
import com.example.model.DailyScheduleItem
import com.example.model.ScheduleStatus
import com.example.model.SessionStatus
import com.example.model.StudySchedule
import com.example.model.StudySession
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateTimeUtils {

    private val bnDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    private val bnMonths = arrayOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
    )

    private val enMonths = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    // ISO weekday: 1=Monday .. 7=Sunday
    fun isoDayOfWeek(cal: Calendar): Int {
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 1
        }
    }

    fun toBengaliDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(bnDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun formatNumber(value: Number, language: AppLanguage): String {
        val str = value.toString()
        return if (language == AppLanguage.BN) toBengaliDigits(str) else str
    }

    fun todayDateString(): String = formatCalendarIso(Calendar.getInstance())

    fun formatCalendarIso(cal: Calendar): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(cal.time)
    }

    fun parseIsoDate(dateString: String): Calendar? {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            val date = sdf.parse(dateString) ?: return null
            Calendar.getInstance().apply { time = date }
        } catch (_: Exception) {
            null
        }
    }

    fun todayIsoWeekday(): Int = isoDayOfWeek(Calendar.getInstance())

    fun currentMinuteOfDay(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun currentHourOfDay(): Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

    fun weekdayFullName(isoDay: Int, language: AppLanguage): String {
        return if (language == AppLanguage.BN) {
            when (isoDay) {
                1 -> "সোমবার"
                2 -> "মঙ্গলবার"
                3 -> "বুধবার"
                4 -> "বৃহস্পতিবার"
                5 -> "শুক্রবার"
                6 -> "শনিবার"
                7 -> "রবিবার"
                else -> "সোমবার"
            }
        } else {
            when (isoDay) {
                1 -> "Monday"
                2 -> "Tuesday"
                3 -> "Wednesday"
                4 -> "Thursday"
                5 -> "Friday"
                6 -> "Saturday"
                7 -> "Sunday"
                else -> "Monday"
            }
        }
    }

    fun weekdayShortName(isoDay: Int, language: AppLanguage): String {
        return if (language == AppLanguage.BN) {
            when (isoDay) {
                1 -> "সোম"
                2 -> "মঙ্গল"
                3 -> "বুধ"
                4 -> "বৃহঃ"
                5 -> "শুক্র"
                6 -> "শনি"
                7 -> "রবি"
                else -> "সোম"
            }
        } else {
            when (isoDay) {
                1 -> "Mon"
                2 -> "Tue"
                3 -> "Wed"
                4 -> "Thu"
                5 -> "Fri"
                6 -> "Sat"
                7 -> "Sun"
                else -> "Mon"
            }
        }
    }

    fun orderedWeekdays(startDayIso: Int): List<Int> {
        val normalized = if (startDayIso in 1..7) startDayIso else 6
        return (0 until 7).map { offset -> ((normalized - 1 + offset) % 7) + 1 }
    }

    /**
     * Returns the Calendar dates for the current week ordered by [weekStartDayIso].
     */
    fun currentWeekDates(weekStartDayIso: Int): List<Pair<Int, String>> {
        val today = Calendar.getInstance()
        val todayIso = isoDayOfWeek(today)
        val ordered = orderedWeekdays(weekStartDayIso)
        val todayIndex = ordered.indexOf(todayIso).coerceAtLeast(0)
        return ordered.mapIndexed { idx, isoDay ->
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, idx - todayIndex)
            }
            isoDay to formatCalendarIso(cal)
        }
    }

    fun formatFullDate(cal: Calendar, language: AppLanguage): String {
        val iso = isoDayOfWeek(cal)
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val monthIdx = cal.get(Calendar.MONTH).coerceIn(0, 11)
        val year = cal.get(Calendar.YEAR)
        return if (language == AppLanguage.BN) {
            "${weekdayFullName(iso, language)}, ${toBengaliDigits(day.toString())} ${bnMonths[monthIdx]} ${toBengaliDigits(year.toString())}"
        } else {
            "${weekdayShortName(iso, language)}, ${enMonths[monthIdx]} $day, $year"
        }
    }

    fun formatShortDate(dateString: String, language: AppLanguage): String {
        val cal = parseIsoDate(dateString) ?: return dateString
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val monthIdx = cal.get(Calendar.MONTH).coerceIn(0, 11)
        return if (language == AppLanguage.BN) {
            "${toBengaliDigits(day.toString())} ${bnMonths[monthIdx]}"
        } else {
            "${enMonths[monthIdx]} $day"
        }
    }

    fun formatTime(minuteOfDay: Int, language: AppLanguage): String {
        val safe = minuteOfDay.coerceIn(0, 1439)
        val hour24 = safe / 60
        val minute = safe % 60
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        val minPadded = minute.toString().padStart(2, '0')
        return if (language == AppLanguage.BN) {
            val period = when {
                hour24 < 4 -> "রাত"
                hour24 < 12 -> "সকাল"
                hour24 < 16 -> "দুপুর"
                hour24 < 18 -> "বিকাল"
                hour24 < 20 -> "সন্ধ্যা"
                else -> "রাত"
            }
            "$period ${toBengaliDigits(hour12.toString())}:${toBengaliDigits(minPadded)}"
        } else {
            val amPm = if (hour24 < 12) "AM" else "PM"
            "$hour12:$minPadded $amPm"
        }
    }

    fun formatDuration(minutes: Int, language: AppLanguage): String {
        val safe = minutes.coerceAtLeast(0)
        val hrs = safe / 60
        val mins = safe % 60
        return if (language == AppLanguage.BN) {
            when {
                hrs > 0 && mins > 0 -> "${toBengaliDigits(hrs.toString())} ঘ. ${toBengaliDigits(mins.toString())} মি."
                hrs > 0 -> "${toBengaliDigits(hrs.toString())} ঘণ্টা"
                else -> "${toBengaliDigits(mins.toString())} মিনিট"
            }
        } else {
            when {
                hrs > 0 && mins > 0 -> "${hrs}h ${mins}m"
                hrs > 0 -> "${hrs}h"
                else -> "${mins}m"
            }
        }
    }

    fun formatDurationCompact(minutes: Int, language: AppLanguage): String {
        val safe = minutes.coerceAtLeast(0)
        val hrs = safe / 60
        val mins = safe % 60
        return if (language == AppLanguage.BN) {
            when {
                hrs > 0 && mins > 0 -> "${toBengaliDigits(hrs.toString())}ঘ ${toBengaliDigits(mins.toString())}মি"
                hrs > 0 -> "${toBengaliDigits(hrs.toString())}ঘ"
                else -> "${toBengaliDigits(mins.toString())}মি"
            }
        } else {
            when {
                hrs > 0 && mins > 0 -> "${hrs}h ${mins}m"
                hrs > 0 -> "${hrs}h"
                else -> "${mins}m"
            }
        }
    }

    fun formatCountdown(totalSeconds: Int, language: AppLanguage): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        val raw = "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
        return if (language == AppLanguage.BN) toBengaliDigits(raw) else raw
    }

    fun scheduleAppliesToDate(
        schedule: StudySchedule,
        dateString: String,
        dayOfWeekIso: Int
    ): Boolean {
        return if (schedule.recurring) {
            schedule.weekdays.any { it.toInt() == dayOfWeekIso }
        } else {
            schedule.dateString == dateString
        }
    }

    fun computeScheduleStatus(
        schedule: StudySchedule,
        sessionForDate: StudySession?,
        targetDateString: String,
        todayDateString: String = todayDateString(),
        nowMinuteOfDay: Int = currentMinuteOfDay()
    ): ScheduleStatus {
        if (sessionForDate?.statusEnum == SessionStatus.COMPLETED) {
            return ScheduleStatus.COMPLETED
        }
        if (sessionForDate?.statusEnum == SessionStatus.IN_PROGRESS) {
            return ScheduleStatus.IN_PROGRESS
        }
        if (sessionForDate?.statusEnum == SessionStatus.SKIPPED) {
            return ScheduleStatus.MISSED
        }
        return when {
            targetDateString < todayDateString -> ScheduleStatus.MISSED
            targetDateString > todayDateString -> ScheduleStatus.UPCOMING
            else -> {
                val start = schedule.startMinuteOfDay.toInt()
                val end = schedule.endMinuteOfDay.toInt()
                when {
                    nowMinuteOfDay >= end -> ScheduleStatus.MISSED
                    nowMinuteOfDay in start until end -> ScheduleStatus.IN_PROGRESS
                    start - nowMinuteOfDay in 1..15 -> ScheduleStatus.STARTING_SOON
                    else -> ScheduleStatus.UPCOMING
                }
            }
        }
    }

    fun buildDailyScheduleItems(
        schedules: List<StudySchedule>,
        sessions: List<StudySession>,
        dateString: String,
        dayOfWeekIso: Int
    ): List<DailyScheduleItem> {
        val todayStr = todayDateString()
        val nowMin = currentMinuteOfDay()
        val matching = schedules
            .filter { scheduleAppliesToDate(it, dateString, dayOfWeekIso) }
            .sortedBy { it.startMinuteOfDay }

        val sessionsOnDate = sessions.filter { it.dateString == dateString }
        return matching.map { sched ->
            val matchedSession = sessionsOnDate
                .filter { it.scheduleId == sched.id }
                .maxByOrNull { it.completedAtMillis.coerceAtLeast(it.startedAtMillis) }
            val status = computeScheduleStatus(
                schedule = sched,
                sessionForDate = matchedSession,
                targetDateString = dateString,
                todayDateString = todayStr,
                nowMinuteOfDay = nowMin
            )
            DailyScheduleItem(
                schedule = sched,
                sessionForDate = matchedSession,
                status = status,
                dateString = dateString
            )
        }
    }

    fun findOverlappingSchedule(
        candidateStartMin: Int,
        candidateEndMin: Int,
        candidateRecurring: Boolean,
        candidateDateString: String,
        candidateWeekdays: List<Int>,
        existingSchedules: List<StudySchedule>,
        excludeScheduleId: String? = null
    ): StudySchedule? {
        for (other in existingSchedules) {
            if (excludeScheduleId != null && other.id == excludeScheduleId) continue
            val timesOverlap = candidateStartMin < other.endMinuteOfDay.toInt() &&
                candidateEndMin > other.startMinuteOfDay.toInt()
            if (!timesOverlap) continue

            val datesOverlap = when {
                candidateRecurring && other.recurring -> {
                    val otherDays = other.weekdays.map { it.toInt() }.toSet()
                    candidateWeekdays.any { it in otherDays }
                }
                !candidateRecurring && !other.recurring -> {
                    candidateDateString == other.dateString
                }
                candidateRecurring && !other.recurring -> {
                    val cal = parseIsoDate(other.dateString)
                    val otherIso = cal?.let { isoDayOfWeek(it) }
                    otherIso != null && otherIso in candidateWeekdays
                }
                else -> {
                    val cal = parseIsoDate(candidateDateString)
                    val candIso = cal?.let { isoDayOfWeek(it) }
                    val otherDays = other.weekdays.map { it.toInt() }.toSet()
                    candIso != null && candIso in otherDays
                }
            }
            if (datesOverlap) return other
        }
        return null
    }

    fun computeStudyStreakDays(sessions: List<StudySession>): Int {
        val completedDates = sessions
            .filter { it.statusEnum == SessionStatus.COMPLETED && it.actualMinutes > 0L }
            .map { it.dateString }
            .toSet()
        if (completedDates.isEmpty()) return 0

        val cal = Calendar.getInstance()
        val today = formatCalendarIso(cal)
        if (today !in completedDates) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
            val yesterday = formatCalendarIso(cal)
            if (yesterday !in completedDates) return 0
        }

        var streak = 0
        while (true) {
            val dateStr = formatCalendarIso(cal)
            if (dateStr in completedDates) {
                streak++
                cal.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        }
        return streak
    }

    fun nextTriggerMillisForSchedule(schedule: StudySchedule, nowMillis: Long = System.currentTimeMillis()): Long? {
        if (!schedule.reminderEnabled) return null
        val triggerMinute = (schedule.startMinuteOfDay.toInt() - schedule.reminderOffsetMinutes.toInt())
        val offsetDaysFromMidnight = if (triggerMinute < 0) -1 else 0
        val normalizedMinute = ((triggerMinute % 1440) + 1440) % 1440
        val hour = normalizedMinute / 60
        val minute = normalizedMinute % 60

        if (!schedule.recurring) {
            val baseCal = parseIsoDate(schedule.dateString) ?: return null
            baseCal.add(Calendar.DAY_OF_YEAR, offsetDaysFromMidnight)
            baseCal.set(Calendar.HOUR_OF_DAY, hour)
            baseCal.set(Calendar.MINUTE, minute)
            baseCal.set(Calendar.SECOND, 0)
            baseCal.set(Calendar.MILLISECOND, 0)
            return if (baseCal.timeInMillis > nowMillis) baseCal.timeInMillis else null
        }

        val targetWeekdays = schedule.weekdays.map { it.toInt() }.toSet()
        if (targetWeekdays.isEmpty()) return null

        var bestMillis: Long? = null
        for (dayOffset in 0..8) {
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            val iso = isoDayOfWeek(cal)
            if (iso !in targetWeekdays) continue
            val triggerCal = (cal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offsetDaysFromMidnight)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val candidate = triggerCal.timeInMillis
            if (candidate > nowMillis && (bestMillis == null || candidate < bestMillis)) {
                bestMillis = candidate
            }
        }
        return bestMillis
    }

    fun formatTimestampDate(millis: Long, language: AppLanguage): String {
        if (millis <= 0L) return ""
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        val sdf = SimpleDateFormat("hh:mm a", Locale.US)
        val timeText = sdf.format(Date(millis))
        val dateText = formatShortDate(formatCalendarIso(cal), language)
        return if (language == AppLanguage.BN) {
            "$dateText • ${toBengaliDigits(timeText)}"
        } else {
            "$dateText • $timeText"
        }
    }

    /**
     * Returns 4 consecutive 7-day windows covering the last 28 days (for Monthly chart).
     * Each entry is (label, list of (isoWeekday, yyyy-MM-dd)).
     */
    fun lastFourWeekWindows(language: AppLanguage): List<Pair<String, List<Pair<Int, String>>>> {
        val result = mutableListOf<Pair<String, List<Pair<Int, String>>>>()
        val endCal = Calendar.getInstance()
        for (weekIdx in 3 downTo 0) {
            val days = mutableListOf<Pair<Int, String>>()
            val startOffset = -(weekIdx * 7 + 6)
            for (d in 0..6) {
                val c = (endCal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, startOffset + d)
                }
                days += isoDayOfWeek(c) to formatCalendarIso(c)
            }
            val label = if (language == AppLanguage.BN) {
                "স.${toBengaliDigits((4 - weekIdx).toString())}"
            } else {
                "W${4 - weekIdx}"
            }
            result += label to days
        }
        return result
    }

    /**
     * Returns the last [count] calendar months ending with the current month.
     * Each entry is Triple(yyyy-MM prefix, shortMonthLabel, daysInMonth as List<Pair<Int, String>>).
     */
    fun recentMonthBuckets(
        language: AppLanguage,
        count: Int = 6
    ): List<Triple<String, String, List<Pair<Int, String>>>> {
        val shortBn = arrayOf("জানু", "ফেব", "মার্চ", "এপ্রি", "মে", "জুন", "জুলা", "আগ", "সেপ্টে", "অক্টো", "নভে", "ডিসে")
        val now = Calendar.getInstance()
        val list = mutableListOf<Triple<String, String, List<Pair<Int, String>>>>()
        for (offset in (count - 1) downTo 0) {
            val monthCal = (now.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, -offset)
            }
            val year = monthCal.get(Calendar.YEAR)
            val monthZero = monthCal.get(Calendar.MONTH).coerceIn(0, 11)
            val monthPrefix = "%04d-%02d".format(Locale.US, year, monthZero + 1)
            val label = if (language == AppLanguage.BN) shortBn[monthZero] else enMonths[monthZero]
            val maxDay = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val days = (1..maxDay).map { day ->
                val dayCal = (monthCal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, day) }
                isoDayOfWeek(dayCal) to formatCalendarIso(dayCal)
            }
            list += Triple(monthPrefix, label, days)
        }
        return list
    }
}
