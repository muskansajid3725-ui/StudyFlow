package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.example.notifications.StudyReminderScheduler
import com.example.timer.StudyTimerEngine
import com.example.timer.StudyTimerService
import com.example.ui.NotificationLaunchTarget
import com.example.ui.StudyFlowAppRoot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var launchTargetState by mutableStateOf<NotificationLaunchTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        parseIntent(intent)

        lifecycleScope.launch(Dispatchers.IO) {
            StudyReminderScheduler.ensureNotificationChannel(applicationContext)
            StudyTimerService.ensureTimerNotificationChannel(applicationContext)
            StudyTimerEngine.ensureInitialized(applicationContext)
        }

        setContent {
            StudyFlowAppRoot(
                launchTarget = launchTargetState,
                onConsumeLaunchTarget = { launchTargetState = null }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch(Dispatchers.Default) {
            StudyTimerEngine.syncFromClockOnForeground(applicationContext)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseIntent(intent)
    }

    private fun parseIntent(intent: Intent?) {
        if (intent == null) return
        val openTimer = intent.getBooleanExtra(StudyReminderScheduler.EXTRA_OPEN_TIMER, false)
        val fromActiveTimer = intent.getBooleanExtra(StudyReminderScheduler.EXTRA_FROM_ACTIVE_TIMER, false)
        val scheduleId = intent.getStringExtra(StudyReminderScheduler.EXTRA_SCHEDULE_ID).orEmpty()
        val subjectId = intent.getStringExtra(StudyReminderScheduler.EXTRA_SUBJECT_ID).orEmpty()
        if (openTimer || fromActiveTimer || scheduleId.isNotBlank() || subjectId.isNotBlank()) {
            launchTargetState = NotificationLaunchTarget(
                scheduleId = scheduleId,
                subjectId = subjectId,
                openTimer = openTimer,
                fromActiveTimer = fromActiveTimer
            )
        }
    }
}
