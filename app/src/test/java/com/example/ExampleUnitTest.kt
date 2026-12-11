package com.example

import com.example.model.AppLanguage
import com.example.model.PomodoroPhase
import com.example.model.TimerUiState
import com.example.model.UserSettings
import com.example.timer.PersistedTimerSnapshot
import com.example.timer.TimerClock
import com.example.timer.TimerEngineCore
import com.example.timer.TimerPlatformAdapter
import com.example.timer.TimerSessionType
import com.example.timer.TimerStateStore
import com.example.ui.ROUTE_HOME
import com.example.ui.ROUTE_ROUTINE
import com.example.ui.ROUTE_SETTINGS
import com.example.ui.ROUTE_STATS
import com.example.ui.ROUTE_SUBJECTS
import com.example.ui.ROUTE_TIMER
import com.example.util.DateTimeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeTimerClock(
    var elapsedMs: Long = 1_000_000L,
    var wallMs: Long = 1_700_000_000_000L
) : TimerClock {
    override fun elapsedRealtimeMillis(): Long = elapsedMs
    override fun currentTimeMillis(): Long = wallMs

    fun advanceMinutes(minutes: Int) {
        advanceMillis(minutes * 60_000L)
    }

    fun advanceSeconds(seconds: Int) {
        advanceMillis(seconds * 1_000L)
    }

    fun advanceMillis(ms: Long) {
        elapsedMs += ms
        wallMs += ms
    }
}

private class InMemoryTimerStateStore : TimerStateStore {
    var saved: PersistedTimerSnapshot? = null
    override fun load(): PersistedTimerSnapshot? = saved
    override fun save(snapshot: PersistedTimerSnapshot) {
        saved = snapshot
    }
}

private class FakePlatformAdapter : TimerPlatformAdapter {
    var serviceStartCalls = 0
    var pausedNotificationCalls = 0
    var serviceStopCalls = 0
    var scheduledAlarmEpoch: Long? = null
    var cancelAlarmCalls = 0
    var finishedCount = 0
    var lastFinishedMinutes = 0

    override fun startOrResumeForegroundService(): Boolean {
        serviceStartCalls++
        return true
    }

    override fun updatePausedNotification() {
        pausedNotificationCalls++
    }

    override fun stopForegroundService() {
        serviceStopCalls++
    }

    override fun scheduleCompletionAlarm(targetEndEpochMillis: Long) {
        scheduledAlarmEpoch = targetEndEpochMillis
    }

    override fun cancelCompletionAlarm() {
        cancelAlarmCalls++
        scheduledAlarmEpoch = null
    }

    override fun startFallbackTicker() {}
    override fun cancelFallbackTicker() {}

    override fun onTimerFinished(
        subjectName: String,
        studiedMinutes: Int,
        isFocus: Boolean,
        soundEnabled: Boolean,
        language: AppLanguage
    ) {
        finishedCount++
        lastFinishedMinutes = studiedMinutes
    }
}

class ExampleUnitTest {

    @Test
    fun routeConstants_areDistinctAndNonBlank() {
        val routes = listOf(
            ROUTE_HOME,
            ROUTE_ROUTINE,
            ROUTE_SUBJECTS,
            ROUTE_STATS,
            ROUTE_SETTINGS,
            ROUTE_TIMER
        )
        assertEquals(6, routes.toSet().size)
        assertTrue(routes.all { it.isNotBlank() })
    }

    @Test
    fun countdownFormatting_handlesZeroAndBengaliDigits() {
        assertEquals("২৫:০০", DateTimeUtils.formatCountdown(25 * 60, AppLanguage.BN))
        assertEquals("25:00", DateTimeUtils.formatCountdown(25 * 60, AppLanguage.EN))
        assertEquals("০০:০০", DateTimeUtils.formatCountdown(-5, AppLanguage.BN))
    }

    @Test
    fun timerUiState_hasValidDefaults() {
        val state = TimerUiState()
        assertEquals(25 * 60, state.totalSeconds)
        assertEquals(25 * 60, state.remainingSeconds)
        assertTrue(state.pomodoroMode)
    }

    @Test
    fun monthlyAndYearlyBuckets_coverExpectedRanges() {
        val weeks = DateTimeUtils.lastFourWeekWindows(AppLanguage.EN)
        assertEquals(4, weeks.size)
        assertTrue(weeks.all { it.second.size == 7 })

        val months = DateTimeUtils.recentMonthBuckets(AppLanguage.BN, count = 6)
        assertEquals(6, months.size)
        assertTrue(months.all { it.third.size in 28..31 })
    }

    @Test
    fun test1_backgroundSwitchFor5Minutes_preservesExactCountdownAndSurvivesProcessRecreation() {
        val clock = FakeTimerClock()
        val store = InMemoryTimerStateStore()
        val platform = FakePlatformAdapter()
        val engine = TimerEngineCore(clock, store, platform)

        engine.setCustomMinutes(30)
        engine.startOrResume()
        assertEquals(1800, engine.timerState.value.remainingSeconds)
        assertNotNull(platform.scheduledAlarmEpoch)

        // Simulate switching to another app for 5 minutes while process is recreated
        clock.advanceMinutes(5)
        val recreatedPlatform = FakePlatformAdapter()
        val recreatedEngine = TimerEngineCore(clock, store, recreatedPlatform)
        recreatedEngine.ensureLoaded()

        val state = recreatedEngine.timerState.value
        assertTrue(state.isRunning)
        assertFalse(state.isPaused)
        assertEquals(1500, state.remainingSeconds)
        assertEquals(1800, state.totalSeconds)
        assertEquals(1, recreatedPlatform.serviceStartCalls)
    }

    @Test
    fun test2_screenOffFor5Minutes_syncsRemainingTimeAndSchedulesCompletionAlarm() {
        val clock = FakeTimerClock()
        val store = InMemoryTimerStateStore()
        val platform = FakePlatformAdapter()
        val engine = TimerEngineCore(clock, store, platform)

        engine.setCustomMinutes(30)
        val expectedEndEpoch = clock.currentTimeMillis() + 30 * 60_000L
        engine.startOrResume()
        assertEquals(expectedEndEpoch, platform.scheduledAlarmEpoch)

        // Simulate 5 minutes with screen off (no per-second ticks fired in deep sleep)
        clock.advanceMinutes(5)
        engine.syncFromClockOnForeground()

        assertEquals(1500, engine.timerState.value.remainingSeconds)
        assertTrue(engine.timerState.value.isRunning)

        // Simulate device reboot or long sleep through remaining 25 minutes
        clock.advanceMinutes(25)
        engine.syncFromClockOnForeground()
        assertFalse(engine.timerState.value.isRunning)
        assertEquals(0, engine.timerState.value.remainingSeconds)
        assertEquals(1, platform.finishedCount)
        assertEquals(30, platform.lastFinishedMinutes)
        assertEquals(1, engine.timerState.value.completedSessionsCount)
    }

    @Test
    fun test3_pauseAt20Minutes_wait5Minutes_resumeContinuesFrom20MinutesNot30() {
        val clock = FakeTimerClock()
        val store = InMemoryTimerStateStore()
        val platform = FakePlatformAdapter()
        val engine = TimerEngineCore(clock, store, platform)

        engine.setCustomMinutes(30)
        engine.startOrResume()

        // 10 minutes elapse -> 20 minutes remaining -> Pause
        clock.advanceMinutes(10)
        engine.pause()

        assertFalse(engine.timerState.value.isRunning)
        assertTrue(engine.timerState.value.isPaused)
        assertEquals(1200, engine.timerState.value.remainingSeconds)
        assertEquals(1800, engine.timerState.value.totalSeconds)
        assertEquals(1, platform.cancelAlarmCalls)
        assertEquals(1, platform.pausedNotificationCalls)
        assertEquals(true, store.saved?.isPaused)
        assertEquals(1200, store.saved?.remainingDurationSeconds)

        // Wait 5 minutes while paused AND recreate engine from persistent store
        clock.advanceMinutes(5)
        val restoredEngine = TimerEngineCore(clock, store, FakePlatformAdapter())
        restoredEngine.syncFromClockOnForeground()

        // Must remain paused at 20:00 (never auto-resume or drift!)
        assertFalse(restoredEngine.timerState.value.isRunning)
        assertTrue(restoredEngine.timerState.value.isPaused)
        assertEquals(1200, restoredEngine.timerState.value.remainingSeconds)

        // Press Resume -> MUST continue from 20:00, NOT 30:00
        restoredEngine.startOrResume()
        assertTrue(restoredEngine.timerState.value.isRunning)
        assertFalse(restoredEngine.timerState.value.isPaused)
        assertEquals(1200, restoredEngine.timerState.value.remainingSeconds)
        assertEquals(1800, restoredEngine.timerState.value.totalSeconds)

        clock.advanceSeconds(1)
        assertTrue(restoredEngine.tickFromClock())
        assertEquals(1199, restoredEngine.timerState.value.remainingSeconds)
    }

    @Test
    fun test4_pauseAndNavigateTabs_preservesPausedStateAndRemainingSeconds() {
        val clock = FakeTimerClock()
        val store = InMemoryTimerStateStore()
        val platform = FakePlatformAdapter()
        val engine = TimerEngineCore(clock, store, platform)

        engine.setPomodoroMode(true, UserSettings(pomodoroStudyMinutes = 25L))
        engine.startOrResume()
        clock.advanceMinutes(7)
        engine.pause()

        assertEquals(18 * 60, engine.timerState.value.remainingSeconds)
        // Simulate tab switches / foreground syncs / tapping already-selected mode chip
        clock.advanceMinutes(3)
        engine.syncFromClockOnForeground()
        engine.setPomodoroMode(true, UserSettings(pomodoroStudyMinutes = 25L))
        engine.selectPomodoroPhase(PomodoroPhase.FOCUS, UserSettings(pomodoroStudyMinutes = 25L))

        assertTrue(engine.timerState.value.isPaused)
        assertFalse(engine.timerState.value.isRunning)
        assertEquals(18 * 60, engine.timerState.value.remainingSeconds)
    }

    @Test
    fun test5_pauseDuringShortBreak_andResume_continuesFromSavedBreakRemaining() {
        val clock = FakeTimerClock()
        val store = InMemoryTimerStateStore()
        val platform = FakePlatformAdapter()
        val engine = TimerEngineCore(clock, store, platform)
        val settings = UserSettings(
            pomodoroStudyMinutes = 25L,
            pomodoroShortBreakMinutes = 5L,
            pomodoroLongBreakMinutes = 15L
        )

        engine.selectPomodoroPhase(PomodoroPhase.SHORT_BREAK, settings)
        assertEquals(PomodoroPhase.SHORT_BREAK, engine.timerState.value.phase)
        assertEquals(300, engine.timerState.value.totalSeconds)

        engine.startOrResume()
        clock.advanceSeconds(90) // 1m30s elapsed -> 3m30s (210s) remaining
        engine.pause()

        assertTrue(engine.timerState.value.isPaused)
        assertEquals(PomodoroPhase.SHORT_BREAK, engine.timerState.value.phase)
        assertEquals(210, engine.timerState.value.remainingSeconds)
        assertEquals(TimerSessionType.POMODORO_SHORT_BREAK, store.saved?.sessionType)

        // Wait 4 minutes while paused and recreate process
        clock.advanceMinutes(4)
        val recreated = TimerEngineCore(clock, store, FakePlatformAdapter())
        recreated.ensureLoaded()
        assertTrue(recreated.timerState.value.isPaused)
        assertEquals(PomodoroPhase.SHORT_BREAK, recreated.timerState.value.phase)
        assertEquals(210, recreated.timerState.value.remainingSeconds)

        // Resume short break -> must continue from 03:30, not 05:00 or 25:00
        recreated.startOrResume()
        assertTrue(recreated.timerState.value.isRunning)
        assertFalse(recreated.timerState.value.isPaused)
        assertEquals(PomodoroPhase.SHORT_BREAK, recreated.timerState.value.phase)
        assertEquals(300, recreated.timerState.value.totalSeconds)
        assertEquals(210, recreated.timerState.value.remainingSeconds)

        clock.advanceSeconds(10)
        assertTrue(recreated.tickFromClock())
        assertEquals(200, recreated.timerState.value.remainingSeconds)
    }

    @Test
    fun duplicateStartOrResumeCalls_doNotStartMultipleTimersOrResetTimestamp() {
        val clock = FakeTimerClock()
        val store = InMemoryTimerStateStore()
        val platform = FakePlatformAdapter()
        val engine = TimerEngineCore(clock, store, platform)

        engine.setCustomMinutes(20)
        engine.startOrResume()
        val initialTarget = engine.currentTargetEndEpochMillis()
        assertEquals(1, platform.serviceStartCalls)

        clock.advanceSeconds(30)
        engine.startOrResume() // duplicate call while running
        assertEquals(initialTarget, engine.currentTargetEndEpochMillis())
        assertEquals(1, platform.serviceStartCalls)
    }
}
