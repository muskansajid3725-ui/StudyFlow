package com.example.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.auth.AuthManager
import com.example.data.StudyRepository
import com.example.model.AppLanguage
import com.example.model.SessionStatus
import com.example.model.StudySchedule
import com.example.model.ThemeMode
import com.example.notifications.StudyReminderScheduler
import com.example.ui.components.LiquidGlassBottomNav
import com.example.ui.components.LiquidGlassNavigationRail
import com.example.ui.components.LiquidNavItem
import com.example.ui.components.LiveBackgroundTimerPill
import com.example.ui.components.ScheduleFormBottomSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.RoutineScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatisticsScreen
import com.example.ui.screens.SubjectsScreen
import com.example.ui.screens.TimerScreen
import com.example.ui.theme.LocalStudyColors
import com.example.ui.theme.StudyFlowTheme
import com.example.util.DateTimeUtils
import com.example.util.StudyStrings
import com.example.util.stringsFor
import com.example.viewmodel.StudyDashboardData
import com.example.viewmodel.StudyFlowViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

const val ROUTE_HOME = "home"
const val ROUTE_ROUTINE = "routine"
const val ROUTE_SUBJECTS = "subjects"
const val ROUTE_STATS = "stats"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_TIMER = "timer"

data class NotificationLaunchTarget(
    val scheduleId: String = "",
    val subjectId: String = "",
    val openTimer: Boolean = false,
    val fromActiveTimer: Boolean = false
)

@Composable
fun StudyFlowAppRoot(
    launchTarget: NotificationLaunchTarget?,
    onConsumeLaunchTarget: () -> Unit
) {
    val currentUser by AuthManager.authStateFlow(Firebase.auth)
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val user = currentUser
    if (user == null) {
        StudyFlowTheme {
            AuthScreen(
                onAuthSuccess = { /* authStateFlow updates automatically */ }
            )
        }
    } else {
        key(user.uid) {
            AuthenticatedStudyFlowShell(
                user = user,
                launchTarget = launchTarget,
                onConsumeLaunchTarget = onConsumeLaunchTarget
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedStudyFlowShell(
    user: FirebaseUser,
    launchTarget: NotificationLaunchTarget?,
    onConsumeLaunchTarget: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: StudyFlowViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                StudyFlowViewModel(
                    repository = StudyRepository(db),
                    appContext = app.applicationContext,
                    currentUserId = user.uid,
                    initialDisplayName = user.displayName,
                    initialEmail = user.email
                )
            }
        }
    )

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val loadedData = (dashboardState as? UiState.Success)?.data
    val activeSettings = loadedData?.settings ?: com.example.model.UserSettings(userId = user.uid)
    val language = activeSettings.languageEnum
    val strings = stringsFor(language)

    val isDarkTheme = when (activeSettings.themeModeEnum) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    var hasNotifPerm by remember {
        mutableStateOf(StudyReminderScheduler.hasNotificationPermission(context))
    }
    var askedNotifOnce by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted
        askedNotifOnce = true
    }

    fun requestNotificationPermission(explicitFromSettings: Boolean = false) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!StudyReminderScheduler.hasNotificationPermission(context)) {
                if (explicitFromSettings || !askedNotifOnce) {
                    askedNotifOnce = true
                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            } else {
                hasNotifPerm = true
            }
        }
    }

    // SAF Backup Export & Import launchers (zero-permission Play-compliant)
    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                val json = viewModel.buildBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                viewModel.emitToast(
                    if (language == AppLanguage.BN) "ব্যাকআপ সফলভাবে সংরক্ষিত হয়েছে!"
                    else "Backup exported successfully!"
                )
            } catch (e: Exception) {
                viewModel.emitToast(e.localizedMessage ?: "Export failed")
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!json.isNullOrBlank()) {
                    val msg = if (language == AppLanguage.BN) "ব্যাকআপ রিস্টোর সম্পন্ন হয়েছে!"
                    else "Backup restored successfully!"
                    viewModel.importBackupJson(json, msg)
                }
            } catch (e: Exception) {
                viewModel.emitToast(e.localizedMessage ?: "Import failed")
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_HOME
    val showChrome = currentRoute != ROUTE_TIMER

    fun navigateToTimer() {
        if (loadedData != null && navController.currentBackStackEntry != null && currentRoute != ROUTE_TIMER) {
            navController.navigate(ROUTE_TIMER) {
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(launchTarget, loadedData, navBackStackEntry) {
        if (launchTarget != null && loadedData != null && navBackStackEntry != null) {
            if (launchTarget.openTimer) {
                val activeOrPaused = timerState.isRunning || timerState.isPaused
                val sameLinkedSchedule = launchTarget.scheduleId.isNotBlank() &&
                    timerState.linkedScheduleId == launchTarget.scheduleId
                if (!launchTarget.fromActiveTimer && !(activeOrPaused && sameLinkedSchedule)) {
                    val matchedSchedule = loadedData.schedules.firstOrNull { it.id == launchTarget.scheduleId }
                    val subjectId = matchedSchedule?.subjectId
                        ?: launchTarget.subjectId.takeIf { it.isNotBlank() }
                        ?: loadedData.subjects.firstOrNull()?.id.orEmpty()
                    viewModel.prepareTimerForSession(
                        subjectId = subjectId,
                        scheduleId = launchTarget.scheduleId,
                        customMinutes = matchedSchedule?.durationMinutes
                    )
                }
                navigateToTimer()
            }
            onConsumeLaunchTarget()
        }
    }

    var showScheduleSheet by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<StudySchedule?>(null) }
    var sheetDefaultDate by remember { mutableStateOf(DateTimeUtils.todayDateString()) }
    var sheetDefaultWeekday by remember { mutableIntStateOf(DateTimeUtils.todayIsoWeekday()) }
    var triggerAddSubject by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }

    val navItems = remember(strings) {
        listOf(
            LiquidNavItem(ROUTE_HOME, Icons.Rounded.Home, Icons.Outlined.Home, strings.navHome),
            LiquidNavItem(ROUTE_ROUTINE, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, strings.navRoutine),
            LiquidNavItem(ROUTE_SUBJECTS, Icons.Rounded.Book, Icons.Outlined.Book, strings.navSubjects),
            LiquidNavItem(ROUTE_STATS, Icons.Rounded.BarChart, Icons.Outlined.BarChart, strings.navStats),
            LiquidNavItem(ROUTE_SETTINGS, Icons.Rounded.Settings, Icons.Outlined.Settings, strings.navSettings)
        )
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    StudyFlowTheme(
        darkTheme = isDarkTheme,
        useBengaliFont = language == AppLanguage.BN
    ) {
        val studyColors = LocalStudyColors.current
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            val useRail = maxWidth >= 680.dp

            Box(modifier = Modifier.fillMaxSize()) {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier
                                .navigationBarsPadding()
                                .padding(bottom = if (showChrome && !useRail) 84.dp else 12.dp)
                        )
                    },
                    topBar = {
                        if (showChrome) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.background)
                                    .statusBarsPadding()
                            ) {
                                StudyFlowCompactTopBar(
                                    strings = strings,
                                    timerActive = timerState.isRunning || timerState.isPaused,
                                    notificationsEnabled = activeSettings.notificationsEnabled && hasNotifPerm,
                                    timerButtonEnabled = loadedData != null,
                                    onNotificationsClick = {
                                        hasNotifPerm = StudyReminderScheduler.hasNotificationPermission(context)
                                        showNotificationsDialog = true
                                    },
                                    onTimerClick = { navigateToTimer() }
                                )
                                if (loadedData != null) {
                                    LiveBackgroundTimerPill(
                                        timerState = timerState,
                                        subjects = loadedData.subjects,
                                        language = language,
                                        runningHint = strings.liveTimerRunningHint,
                                        pausedHint = strings.liveTimerPausedHint,
                                        onOpenTimer = { navigateToTimer() },
                                        onTogglePauseResume = {
                                            if (timerState.isRunning) {
                                                viewModel.pauseTimer()
                                            } else {
                                                requestNotificationPermission(explicitFromSettings = false)
                                                viewModel.startOrResumeTimer()
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (showChrome && useRail) {
                            LiquidGlassNavigationRail(
                                items = navItems,
                                currentRoute = currentRoute,
                                onSelectRoute = ::navigateToTab
                            )
                        }

                        Box(
                            contentAlignment = Alignment.TopCenter,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.background)
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 760.dp)
                                    .fillMaxSize()
                            ) {
                                when (val state = dashboardState) {
                                    is UiState.Loading -> {
                                        Column(
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            CircularProgressIndicator(color = studyColors.primaryAccent)
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Text(
                                                text = strings.loadingText,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    is UiState.Error -> {
                                        Column(
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(24.dp)
                                        ) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.errorContainer,
                                                shape = RoundedCornerShape(16.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = state.message,
                                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                                    textAlign = TextAlign.Center,
                                                    modifier = Modifier.padding(16.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(16.dp))
                                            Button(onClick = {
                                                scope.launch {
                                                    // Retry handled automatically by auth/snapshot listeners
                                                }
                                            }) {
                                                Text(strings.retryBtn)
                                            }
                                        }
                                    }

                                    is UiState.Success -> {
                                        val data: StudyDashboardData = state.data
                                        NavHost(
                                            navController = navController,
                                            startDestination = ROUTE_HOME
                                        ) {
                                            composable(ROUTE_HOME) {
                                                HomeDashboardScreen(
                                                    data = data,
                                                    strings = strings,
                                                    onAddSubjectClick = {
                                                        triggerAddSubject = true
                                                        navigateToTab(ROUTE_SUBJECTS)
                                                    },
                                                    onCreateScheduleClick = {
                                                        editingSchedule = null
                                                        sheetDefaultDate = DateTimeUtils.todayDateString()
                                                        sheetDefaultWeekday = DateTimeUtils.todayIsoWeekday()
                                                        showScheduleSheet = true
                                                    },
                                                    onStartTimerClick = {
                                                        navigateToTimer()
                                                    },
                                                    onViewStatsClick = {
                                                        navigateToTab(ROUTE_STATS)
                                                    },
                                                    onStartSession = { schedule ->
                                                        viewModel.prepareTimerForSession(
                                                            subjectId = schedule.subjectId,
                                                            scheduleId = schedule.id,
                                                            customMinutes = schedule.durationMinutes
                                                        )
                                                        navigateToTimer()
                                                    },
                                                    onCompleteSession = { schedule, dateStr ->
                                                        viewModel.markScheduleSession(
                                                            schedule = schedule,
                                                            dateString = dateStr,
                                                            status = SessionStatus.COMPLETED
                                                        )
                                                    },
                                                    onSkipSession = { schedule, dateStr ->
                                                        viewModel.markScheduleSession(
                                                            schedule = schedule,
                                                            dateString = dateStr,
                                                            status = SessionStatus.SKIPPED
                                                        )
                                                    },
                                                    onEditSchedule = { schedule ->
                                                        editingSchedule = schedule
                                                        showScheduleSheet = true
                                                    }
                                                )
                                            }

                                            composable(ROUTE_ROUTINE) {
                                                RoutineScreen(
                                                    data = data,
                                                    strings = strings,
                                                    onCreateSchedule = { defaultDate, defaultWeekday ->
                                                        editingSchedule = null
                                                        sheetDefaultDate = defaultDate
                                                        sheetDefaultWeekday = defaultWeekday
                                                        showScheduleSheet = true
                                                    },
                                                    onEditSchedule = { schedule ->
                                                        editingSchedule = schedule
                                                        showScheduleSheet = true
                                                    },
                                                    onDeleteSchedule = viewModel::deleteSchedule,
                                                    onCopyDayRoutine = { list, targetDate, targetIso ->
                                                        val msg = if (language == AppLanguage.BN) {
                                                            "রুটিন সফলভাবে কপি হয়েছে!"
                                                        } else {
                                                            "Routine copied successfully!"
                                                        }
                                                        viewModel.copyDayRoutine(list, targetDate, targetIso, msg)
                                                    },
                                                    onStartSession = { schedule ->
                                                        viewModel.prepareTimerForSession(
                                                            subjectId = schedule.subjectId,
                                                            scheduleId = schedule.id,
                                                            customMinutes = schedule.durationMinutes
                                                        )
                                                        navigateToTimer()
                                                    },
                                                    onCompleteSession = { schedule, dateStr ->
                                                        viewModel.markScheduleSession(
                                                            schedule = schedule,
                                                            dateString = dateStr,
                                                            status = SessionStatus.COMPLETED
                                                        )
                                                    },
                                                    onSkipSession = { schedule, dateStr ->
                                                        viewModel.markScheduleSession(
                                                            schedule = schedule,
                                                            dateString = dateStr,
                                                            status = SessionStatus.SKIPPED
                                                        )
                                                    }
                                                )
                                            }

                                            composable(ROUTE_SUBJECTS) {
                                                SubjectsScreen(
                                                    data = data,
                                                    strings = strings,
                                                    openAddTrigger = triggerAddSubject,
                                                    onConsumeOpenAddTrigger = { triggerAddSubject = false },
                                                    onSaveSubject = { subject -> viewModel.saveSubject(subject) },
                                                    onDeleteSubject = viewModel::deleteSubject
                                                )
                                            }

                                            composable(ROUTE_STATS) {
                                                StatisticsScreen(
                                                    data = data,
                                                    strings = strings
                                                )
                                            }

                                            composable(ROUTE_SETTINGS) {
                                                SettingsScreen(
                                                    settings = data.settings,
                                                    userEmail = user.email,
                                                    strings = strings,
                                                    hasNotificationPermission = hasNotifPerm,
                                                    onRequestNotificationPermission = {
                                                        requestNotificationPermission(explicitFromSettings = true)
                                                    },
                                                    onUpdateSettings = viewModel::updateSettings,
                                                    onSendTestNotification = {
                                                        if (!StudyReminderScheduler.hasNotificationPermission(context)) {
                                                            requestNotificationPermission(explicitFromSettings = true)
                                                        } else {
                                                            val ok = StudyReminderScheduler.showTestNotification(
                                                                context = context,
                                                                language = language,
                                                                soundEnabled = data.settings.soundEnabled
                                                            )
                                                            if (ok) {
                                                                viewModel.emitToast(strings.notifTestSuccess)
                                                            }
                                                        }
                                                    },
                                                    onExportBackup = {
                                                        exportBackupLauncher.launch(
                                                            "studyflow_backup_${DateTimeUtils.todayDateString()}.json"
                                                        )
                                                    },
                                                    onImportBackup = {
                                                        importBackupLauncher.launch(
                                                            arrayOf("application/json", "text/plain")
                                                        )
                                                    },
                                                    onResetData = {
                                                        val msg = if (language == AppLanguage.BN) {
                                                            "সব ডেটা রিসেট করা হয়েছে।"
                                                        } else {
                                                            "All study data has been reset."
                                                        }
                                                        viewModel.resetAllData(msg)
                                                    },
                                                    onSignOut = {
                                                        AuthManager.signOut(credentialManager, scope)
                                                    }
                                                )
                                            }

                                            composable(ROUTE_TIMER) {
                                                TimerScreen(
                                                    timerState = timerState,
                                                    subjects = data.subjects,
                                                    settings = data.settings,
                                                    strings = strings,
                                                    onSelectSubject = viewModel::selectTimerSubject,
                                                    onTogglePomodoroMode = viewModel::setPomodoroMode,
                                                    onSelectPomodoroPhase = viewModel::selectPomodoroPhase,
                                                    onSetCustomMinutes = viewModel::setCustomTimerMinutes,
                                                    onStartOrResume = {
                                                        requestNotificationPermission(explicitFromSettings = false)
                                                        viewModel.startOrResumeTimer()
                                                    },
                                                    onPause = viewModel::pauseTimer,
                                                    onReset = viewModel::resetTimer,
                                                    onFinishEarly = viewModel::finishTimerEarly,
                                                    onSaveCompletedSession = {
                                                        viewModel.saveCompletedTimerSession {
                                                            val savedMsg = if (language == AppLanguage.BN) {
                                                                "সেশন ইতিহাসে সংরক্ষিত হয়েছে!"
                                                            } else {
                                                                "Study session saved!"
                                                            }
                                                            viewModel.emitToast(savedMsg)
                                                        }
                                                    },
                                                    onDismissCompletion = viewModel::dismissTimerCompletionDialog,
                                                    onBack = { navController.popBackStack() }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Floating Liquid Glass Bottom Navigation Dock overlaying scrollable content
                if (showChrome && !useRail) {
                    LiquidGlassBottomNav(
                        items = navItems,
                        currentRoute = currentRoute,
                        onSelectRoute = ::navigateToTab,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }

        if (showNotificationsDialog) {
            NotificationQuickDialog(
                strings = strings,
                language = language,
                hasPermission = hasNotifPerm,
                remindersEnabled = activeSettings.notificationsEnabled,
                onRequestPermission = {
                    requestNotificationPermission(explicitFromSettings = true)
                },
                onSendTest = {
                    if (!StudyReminderScheduler.hasNotificationPermission(context)) {
                        requestNotificationPermission(explicitFromSettings = true)
                    } else {
                        val ok = StudyReminderScheduler.showTestNotification(
                            context = context,
                            language = language,
                            soundEnabled = activeSettings.soundEnabled
                        )
                        if (ok) {
                            viewModel.emitToast(strings.notifTestSuccess)
                            showNotificationsDialog = false
                        }
                    }
                },
                onOpenSystemSettings = {
                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    }
                    try {
                        context.startActivity(intent)
                    } catch (_: Exception) {
                    }
                    showNotificationsDialog = false
                },
                onOpenAppSettings = {
                    showNotificationsDialog = false
                    navigateToTab(ROUTE_SETTINGS)
                },
                onDismiss = { showNotificationsDialog = false }
            )
        }

        if (showScheduleSheet && loadedData != null) {
            if (loadedData.subjects.isEmpty()) {
                showScheduleSheet = false
                triggerAddSubject = true
                navigateToTab(ROUTE_SUBJECTS)
            } else {
                ScheduleFormBottomSheet(
                    initialSchedule = editingSchedule,
                    defaultDateString = sheetDefaultDate,
                    defaultWeekdayIso = sheetDefaultWeekday,
                    defaultReminderOffsetMinutes = loadedData.settings.defaultReminderOffsetMinutes.toInt(),
                    subjects = loadedData.subjects,
                    existingSchedules = loadedData.schedules,
                    weekStartDayIso = loadedData.settings.weekStartDay.toInt(),
                    language = language,
                    strings = strings,
                    onSave = { schedule ->
                        if (schedule.reminderEnabled) {
                            requestNotificationPermission(explicitFromSettings = false)
                        }
                        viewModel.saveSchedule(schedule) {
                            showScheduleSheet = false
                        }
                    },
                    onDelete = { scheduleId ->
                        viewModel.deleteSchedule(scheduleId)
                        showScheduleSheet = false
                    },
                    onRequestNotificationPermission = {
                        requestNotificationPermission(explicitFromSettings = false)
                    },
                    onDismiss = { showScheduleSheet = false }
                )
            }
        }
    }
}

@Composable
private fun StudyFlowCompactTopBar(
    strings: StudyStrings,
    timerActive: Boolean,
    notificationsEnabled: Boolean,
    timerButtonEnabled: Boolean,
    onNotificationsClick: () -> Unit,
    onTimerClick: () -> Unit
) {
    val studyColors = LocalStudyColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_studyflow_logo),
                contentDescription = strings.appName,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, studyColors.border, RoundedCornerShape(10.dp))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = strings.appName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = strings.headerSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val iconBtnShape = RoundedCornerShape(14.dp)
            Box {
                IconButton(
                    onClick = onNotificationsClick,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(iconBtnShape)
                        .background(studyColors.primarySurface)
                        .border(1.dp, studyColors.border, iconBtnShape)
                        .testTag("topbar_notifications_button")
                ) {
                    Icon(
                        imageVector = if (notificationsEnabled) {
                            Icons.Rounded.NotificationsActive
                        } else {
                            Icons.Outlined.Notifications
                        },
                        contentDescription = strings.settingsHeaderNotifications,
                        tint = if (notificationsEnabled) studyColors.primaryAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (!notificationsEnabled) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = (-5).dp, y = 5.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(studyColors.warning)
                    )
                }
            }

            Box {
                IconButton(
                    onClick = onTimerClick,
                    enabled = timerButtonEnabled,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(iconBtnShape)
                        .background(
                            if (timerActive) {
                                studyColors.primaryAccent.copy(alpha = 0.22f)
                            } else {
                                studyColors.primarySurface
                            }
                        )
                        .border(
                            width = 1.dp,
                            color = if (timerActive) studyColors.secondaryAccent.copy(alpha = 0.6f) else studyColors.border,
                            shape = iconBtnShape
                        )
                        .testTag("topbar_timer_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = strings.timerTitle,
                        tint = if (timerActive) studyColors.secondaryAccent else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (timerActive) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = (-5).dp, y = 5.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(studyColors.secondaryAccent)
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationQuickDialog(
    strings: StudyStrings,
    language: AppLanguage,
    hasPermission: Boolean,
    remindersEnabled: Boolean,
    onRequestPermission: () -> Unit,
    onSendTest: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val studyColors = LocalStudyColors.current
    val statusText = when {
        !hasPermission -> strings.notificationPermissionNeeded
        remindersEnabled -> if (language == AppLanguage.BN) {
            "পড়াশোনার রিমাইন্ডার এবং ব্যাকগ্রাউন্ড লাইভ টাইমার নোটিফিকেশন সক্রিয় আছে।"
        } else {
            "Study reminders and background live timer notifications are active."
        }
        else -> if (language == AppLanguage.BN) {
            "রিমাইন্ডার বর্তমানে সেটিংস থেকে বন্ধ আছে, তবে লাইভ টাইমার নোটিফিকেশন চালু থাকবে।"
        } else {
            "Scheduled reminders are paused in settings; live timer notifications remain active."
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = studyColors.primarySurface,
        icon = {
            Icon(
                imageVector = Icons.Rounded.NotificationsActive,
                contentDescription = null,
                tint = studyColors.secondaryAccent
            )
        },
        title = {
            Text(
                text = strings.notificationSection,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!hasPermission) {
                    Button(
                        onClick = onRequestPermission,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = studyColors.warning,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.grantPermissionBtn)
                    }
                }
                FilledTonalButton(
                    onClick = onSendTest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(strings.testNotificationBtn)
                }
                OutlinedButton(
                    onClick = onOpenSystemSettings,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (language == AppLanguage.BN) "Android নোটিফিকেশন সেটিংস"
                        else "Android Notification Settings"
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenAppSettings) {
                Text(strings.navSettings)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.closeBtn)
            }
        }
    )
}
