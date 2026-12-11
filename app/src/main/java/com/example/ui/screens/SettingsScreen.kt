package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.ThemeMode
import com.example.model.UserSettings
import com.example.notifications.StudyReminderScheduler
import com.example.ui.components.StudyConfirmDialog
import com.example.ui.components.StudySurfaceCard
import com.example.ui.theme.LocalStudyColors
import com.example.util.DateTimeUtils
import com.example.util.StudyStrings
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    userEmail: String?,
    strings: StudyStrings,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onUpdateSettings: (UserSettings) -> Unit,
    onSendTestNotification: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onResetData: () -> Unit,
    onSignOut: () -> Unit
) {
    val studyColors = LocalStudyColors.current
    val context = LocalContext.current
    val language = settings.languageEnum
    var nameDraft by remember(settings.userName) { mutableStateOf(settings.userName) }
    var showResetDialog by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = strings.settingsTitle,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        // 1. PROFILE (Student Name + Account Info)
        item {
            SettingsSectionBlock(
                header = strings.settingsHeaderProfile,
                icon = Icons.Rounded.Person,
                accent = studyColors.primaryAccent
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(studyColors.primaryAccent.copy(alpha = 0.16f))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = studyColors.primaryAccent
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = settings.userName.ifBlank { "StudyFlow Student" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (!userEmail.isNullOrBlank()) {
                                Text(
                                    text = userEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .heightIn(min = 46.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.signOut, style = MaterialTheme.typography.labelMedium)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = studyColors.border)
                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { if (it.length <= 60) nameDraft = it },
                    label = { Text(strings.studentNameLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    trailingIcon = {
                        if (nameDraft != settings.userName) {
                            TextButton(
                                onClick = { onUpdateSettings(settings.copy(userName = nameDraft.trim())) }
                            ) {
                                Text(strings.save)
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_name_input")
                )
            }
        }

        // 2. PREFERENCES (Language, Theme, Week Start Day)
        item {
            SettingsSectionBlock(
                header = strings.settingsHeaderPreferences,
                icon = Icons.Rounded.Language,
                accent = studyColors.secondaryAccent
            ) {
                SettingsRowHeader(icon = Icons.Rounded.Language, title = strings.languageLabel)
                Spacer(modifier = Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = language == AppLanguage.BN,
                        onClick = { onUpdateSettings(settings.copy(language = AppLanguage.BN.name)) },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("settings_lang_bn")
                    ) {
                        Text(strings.bengaliLang)
                    }
                    SegmentedButton(
                        selected = language == AppLanguage.EN,
                        onClick = { onUpdateSettings(settings.copy(language = AppLanguage.EN.name)) },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("settings_lang_en")
                    ) {
                        Text(strings.englishLang)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                SettingsRowHeader(icon = Icons.Rounded.DarkMode, title = strings.themeLabel)
                Spacer(modifier = Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val modes = listOf(
                        ThemeMode.SYSTEM to strings.themeSystem,
                        ThemeMode.LIGHT to strings.themeLight,
                        ThemeMode.DARK to strings.themeDark
                    )
                    modes.forEachIndexed { idx, (mode, label) ->
                        SegmentedButton(
                            selected = settings.themeModeEnum == mode,
                            onClick = { onUpdateSettings(settings.copy(themeMode = mode.name)) },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = modes.size),
                            modifier = Modifier.testTag("settings_theme_${mode.name}")
                        ) {
                            Text(label, maxLines = 1)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                SettingsRowHeader(icon = Icons.Rounded.CalendarToday, title = strings.weekStartDayLabel)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(6, 7, 1).forEach { isoDay ->
                        FilterChip(
                            selected = settings.weekStartDay.toInt() == isoDay,
                            onClick = { onUpdateSettings(settings.copy(weekStartDay = isoDay.toLong())) },
                            label = { Text(DateTimeUtils.weekdayFullName(isoDay, language)) },
                            modifier = Modifier.testTag("settings_week_start_$isoDay")
                        )
                    }
                }
            }
        }

        // 3. NOTIFICATIONS
        item {
            SettingsSectionBlock(
                header = strings.settingsHeaderNotifications,
                icon = Icons.Rounded.NotificationsActive,
                accent = studyColors.warning
            ) {
                if (!hasNotificationPermission) {
                    Surface(
                        color = studyColors.missedContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .border(1.dp, studyColors.missed.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Text(
                                text = strings.notificationPermissionNeeded,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = onRequestNotificationPermission,
                                modifier = Modifier.testTag("settings_grant_notif_button")
                            ) {
                                Text(strings.grantPermissionBtn)
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.enableNotifications,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = settings.notificationsEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && !hasNotificationPermission) {
                                onRequestNotificationPermission()
                            }
                            onUpdateSettings(settings.copy(notificationsEnabled = enabled))
                        },
                        modifier = Modifier.testTag("settings_notif_switch")
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.notificationSound,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Switch(
                        checked = settings.soundEnabled,
                        onCheckedChange = { onUpdateSettings(settings.copy(soundEnabled = it)) },
                        modifier = Modifier.testTag("settings_sound_switch")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(strings.defaultReminderTime, style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 5, 10, 15).forEach { mins ->
                        FilterChip(
                            selected = settings.defaultReminderOffsetMinutes.toInt() == mins,
                            onClick = {
                                onUpdateSettings(settings.copy(defaultReminderOffsetMinutes = mins.toLong()))
                            },
                            label = { Text(strings.reminderOffsetLabel(mins, language)) }
                        )
                    }
                }

                if (!StudyReminderScheduler.canScheduleExactAlarms(context)) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = strings.exactAlarmInfo,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onSendTestNotification,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = studyColors.primaryAccent,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("test_notification_button")
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.testNotificationBtn)
                }
            }
        }

        // 4. STUDY TIMER (Pomodoro Settings)
        item {
            SettingsSectionBlock(
                header = strings.settingsHeaderTimer,
                icon = Icons.Rounded.Timer,
                accent = studyColors.success
            ) {
                Text(
                    text = "${strings.studyDurationMin}: ${DateTimeUtils.formatNumber(settings.pomodoroStudyMinutes, language)}",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = settings.pomodoroStudyMinutes.toFloat(),
                    onValueChange = {
                        onUpdateSettings(settings.copy(pomodoroStudyMinutes = it.roundToInt().toLong()))
                    },
                    valueRange = 10f..90f,
                    steps = 15
                )

                Text(
                    text = "${strings.shortBreakMin}: ${DateTimeUtils.formatNumber(settings.pomodoroShortBreakMinutes, language)}",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = settings.pomodoroShortBreakMinutes.toFloat(),
                    onValueChange = {
                        onUpdateSettings(settings.copy(pomodoroShortBreakMinutes = it.roundToInt().toLong()))
                    },
                    valueRange = 1f..20f,
                    steps = 18
                )

                Text(
                    text = "${strings.longBreakMin}: ${DateTimeUtils.formatNumber(settings.pomodoroLongBreakMinutes, language)}",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = settings.pomodoroLongBreakMinutes.toFloat(),
                    onValueChange = {
                        onUpdateSettings(settings.copy(pomodoroLongBreakMinutes = it.roundToInt().toLong()))
                    },
                    valueRange = 5f..45f,
                    steps = 7
                )
            }
        }

        // 5. DATA (Backup, Export, Restore, Reset)
        item {
            SettingsSectionBlock(
                header = strings.settingsHeaderData,
                icon = Icons.Rounded.Download,
                accent = studyColors.missed
            ) {
                OutlinedButton(
                    onClick = onExportBackup,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("export_backup_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.exportBackupBtn)
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onImportBackup,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("import_backup_button")
                ) {
                    Icon(Icons.Rounded.Upload, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.importBackupBtn)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { showResetDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = studyColors.missed,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("reset_data_button")
                ) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.resetDataBtn)
                }
            }
        }
    }

    if (showResetDialog) {
        StudyConfirmDialog(
            title = strings.resetConfirmTitle,
            body = strings.resetConfirmBody,
            confirmText = strings.resetDataBtn,
            cancelText = strings.cancel,
            isDestructive = true,
            onConfirm = {
                onResetData()
                showResetDialog = false
            },
            onDismiss = { showResetDialog = false }
        )
    }
}

@Composable
private fun SettingsSectionBlock(
    header: String,
    icon: ImageVector,
    accent: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = header,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
        StudySurfaceCard(
            contentPadding = PaddingValues(16.dp),
            content = content
        )
    }
}

@Composable
private fun SettingsRowHeader(
    icon: ImageVector,
    title: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}
