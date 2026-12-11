package com.example.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Triggered by AlarmManager at [targetEndEpochMillis] so running study timers still complete
 * accurately even if the phone screen is turned off or the CPU entered deep sleep / Doze.
 */
class TimerCompletionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val appCtx = context.applicationContext
        StudyTimerEngine.ensureInitialized(appCtx)
        StudyTimerEngine.syncFromClockOnForeground(appCtx)
    }
}
