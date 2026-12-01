package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ai.GeminiModelConfig
import com.example.data.local.BackupPayload
import com.example.data.local.ExamSettingsEntity
import com.example.data.local.RevisionScheduleMode
import com.example.data.local.ThemeMode
import com.example.data.repository.OperationResult
import com.example.domain.DateUtils
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.JsonPasteImportDialog
import com.example.ui.components.StudyDatePickerDialog
import com.example.ui.state.CloudSyncUiState
import com.example.ui.state.GeminiKeyVerificationState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    examSettings: ExamSettingsEntity,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetExamDeadline: (Long?, String?) -> Unit,
    onSetRoutineStartDate: (Long) -> Unit,
    onUndoShiftDay: () -> Unit,
    onResetRoutineAndLab: () -> Unit,
    onExportBackupJson: suspend () -> String,
    onValidateBackupJson: (String) -> OperationResult<BackupPayload>,
    onRestoreBackup: (BackupPayload, (Boolean, String) -> Unit) -> Unit,
    onResetToDefaults: () -> Unit,
    onShowMessage: (String) -> Unit,
    userGeminiApiKey: String = "",
    keyVerificationState: GeminiKeyVerificationState = GeminiKeyVerificationState.Idle,
    onVerifyAndSaveGeminiApiKey: (String) -> Unit = {},
    cloudSyncState: CloudSyncUiState = CloudSyncUiState(),
    onSignInWithGoogle: () -> Unit = {},
    onSignOutFromGoogle: () -> Unit = {},
    onSyncWithCloudNow: () -> Unit = {},
    revisionScheduleMode: RevisionScheduleMode = RevisionScheduleMode.AUTO_WEEKLY_7D,
    revisionReminderEnabled: Boolean = false,
    revisionReminderTime: Pair<Int, Int> = 20 to 0,
    onSetRevisionScheduleMode: (RevisionScheduleMode) -> Unit = {},
    onToggleRevisionReminder: (Boolean) -> Unit = {},
    onSetRevisionReminderTime: (Int, Int) -> Unit = { _, _ -> },
    onTestRevisionNotification: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showExamDatePicker by remember { mutableStateOf(false) }
    var showRoutineStartDatePicker by remember { mutableStateOf(false) }
    var examTitleDraft by remember(examSettings.examTitle) { mutableStateOf(examSettings.examTitle) }

    var showPasteImportDialog by remember { mutableStateOf(false) }
    var exportedPreviewJson by remember { mutableStateOf<String?>(null) }
    var pendingFileRestorePayload by remember { mutableStateOf<BackupPayload?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showResetRoutineLabConfirm by remember { mutableStateOf(false) }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = onExportBackupJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        } ?: throw IllegalStateException("Could not open output stream.")
                    }
                    onShowMessage("Backup exported successfully.")
                } catch (e: Exception) {
                    onShowMessage("Export failed: ${e.message}")
                }
            }
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val content = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            input.bufferedReader(Charsets.UTF_8).readText()
                        } ?: throw IllegalStateException("Could not read selected file.")
                    }
                    when (val res = onValidateBackupJson(content)) {
                        is OperationResult.Success -> {
                            pendingFileRestorePayload = res.data
                        }
                        is OperationResult.Error -> {
                            onShowMessage(res.message)
                        }
                    }
                } catch (e: Exception) {
                    onShowMessage("Import failed: ${e.message}")
                }
            }
        }
    }

    if (showExamDatePicker) {
        StudyDatePickerDialog(
            initialEpochDay = examSettings.examDateEpochDay,
            title = "HSC Exam Date",
            onDateSelected = { newEpochDay ->
                onSetExamDeadline(newEpochDay, examTitleDraft)
            },
            onDismiss = { showExamDatePicker = false }
        )
    }

    if (showRoutineStartDatePicker) {
        StudyDatePickerDialog(
            initialEpochDay = examSettings.routineStartEpochDay,
            title = "154-Day Routine Start Date",
            onDateSelected = { newStartDay ->
                onSetRoutineStartDate(newStartDay)
            },
            onDismiss = { showRoutineStartDatePicker = false }
        )
    }

    if (showPasteImportDialog) {
        JsonPasteImportDialog(
            onValidate = { raw ->
                when (val res = onValidateBackupJson(raw)) {
                    is OperationResult.Success -> res.data
                    is OperationResult.Error -> null
                }
            },
            validationErrorProvider = { raw ->
                when (val res = onValidateBackupJson(raw)) {
                    is OperationResult.Success -> null
                    is OperationResult.Error -> res.message
                }
            },
            onConfirmRestore = { payload ->
                onRestoreBackup(payload) { _, msg -> onShowMessage(msg) }
            },
            onDismiss = { showPasteImportDialog = false }
        )
    }

    pendingFileRestorePayload?.let { payload ->
        ConfirmActionDialog(
            title = "Restore Backup?",
            message = "This will replace current subjects, chapters, and missions with ${payload.subjects.size} subjects, ${payload.totalChaptersCount} chapters, and ${payload.missions.size} missions.",
            confirmLabel = "Restore",
            isDestructive = false,
            onConfirm = {
                onRestoreBackup(payload) { _, msg -> onShowMessage(msg) }
                pendingFileRestorePayload = null
            },
            onDismiss = { pendingFileRestorePayload = null }
        )
    }

    exportedPreviewJson?.let { json ->
        AlertDialog(
            onDismissRequest = { exportedPreviewJson = null },
            title = { Text("JSON Backup Data") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = json,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        if (clipboard != null) {
                            clipboard.setPrimaryClip(ClipData.newPlainText("HSC Mission Backup", json))
                            onShowMessage("Backup JSON copied to clipboard.")
                        } else {
                            onShowMessage("Clipboard unavailable on this device.")
                        }
                    }
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Copy All")
                }
            },
            dismissButton = {
                TextButton(onClick = { exportedPreviewJson = null }) {
                    Text("Close")
                }
            }
        )
    }

    if (showResetConfirm) {
        ConfirmActionDialog(
            title = "Reset Syllabus?",
            message = "This will restore the default 4 HSC Science subjects and 46 Bengali chapters and clear custom missions and progress. Your exam date will be kept.",
            confirmLabel = "Reset",
            isDestructive = true,
            onConfirm = {
                onResetToDefaults()
                showResetConfirm = false
            },
            onDismiss = { showResetConfirm = false }
        )
    }

    if (showResetRoutineLabConfirm) {
        ConfirmActionDialog(
            title = "Reset Routine & Study Lab?",
            message = "সব ১৫৪ দিনের চেকলিস্ট, শিফট, ফোকাস টাইম, Extra Mission, Spaced Revision, পরীক্ষার নম্বর ও Weak Topic মুছে যাবে।",
            confirmLabel = "Reset All",
            isDestructive = true,
            onConfirm = {
                onResetRoutineAndLab()
                showResetRoutineLabConfirm = false
            },
            onDismiss = { showResetRoutineLabConfirm = false }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "Settings & Backup",
                    style = MaterialTheme.typography.headlineMedium
                )
            }

            // Google Account & Offline-First Cloud Sync Card
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_cloud_sync_card"),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudSync,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Google Cloud Sync",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        if (!cloudSyncState.isSignedIn) {
                            Text(
                                text = "Sign in with Google to securely sync your syllabus progress, 154-day routine, Focus Watch playlists, Anas Pir chats, and study memories across devices. Works offline anytime.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                enabled = !cloudSyncState.isSigningIn,
                                onClick = onSignInWithGoogle,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_google_sign_in_button")
                            ) {
                                if (cloudSyncState.isSigningIn) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(Modifier.size(8.dp))
                                    Text("Signing in...")
                                } else {
                                    Icon(Icons.Outlined.AccountCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.size(8.dp))
                                    Text("Sign in with Google")
                                }
                            }
                        } else {
                            Text(
                                text = cloudSyncState.userDisplayName?.takeIf { it.isNotBlank() }
                                    ?: cloudSyncState.userEmail
                                    ?: "Google Account Connected",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            cloudSyncState.userEmail?.takeIf { it.isNotBlank() }?.let { email ->
                                Text(
                                    text = email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val lastSyncedText = if (cloudSyncState.lastSyncAtMs > 0L) {
                                val fmt = remember { SimpleDateFormat("MMM d, hh:mm a", Locale.US) }
                                "Last synced: ${fmt.format(Date(cloudSyncState.lastSyncAtMs))}"
                            } else {
                                "Ready to sync with Firebase Cloud Firestore"
                            }
                            Text(
                                text = lastSyncedText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    enabled = !cloudSyncState.isSyncing,
                                    onClick = onSyncWithCloudNow,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_cloud_sync_now_button")
                                ) {
                                    if (cloudSyncState.isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                        Spacer(Modifier.size(6.dp))
                                        Text("Syncing...")
                                    } else {
                                        Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.size(6.dp))
                                        Text("Sync Now")
                                    }
                                }
                                OutlinedButton(
                                    enabled = !cloudSyncState.isSyncing,
                                    onClick = onSignOutFromGoogle,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_google_sign_out_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.size(6.dp))
                                    Text("Sign Out")
                                }
                            }
                        }

                        cloudSyncState.syncError?.takeIf { it.isNotBlank() }?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // Theme Card
            item {
                SettingsSectionCard(title = "Appearance") {
                    Text(
                        text = "Choose light, dark, or match your device theme.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("theme_mode_selector")
                    ) {
                        val modes = listOf(
                            ThemeMode.SYSTEM to "System",
                            ThemeMode.LIGHT to "Light",
                            ThemeMode.DARK to "Dark"
                        )
                        modes.forEachIndexed { idx, (mode, label) ->
                            SegmentedButton(
                                selected = themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
                                modifier = Modifier.testTag("theme_option_${mode.name.lowercase()}")
                            ) {
                                Text(label)
                            }
                        }
                    }
                }
            }

            // Exam Deadline Card
            item {
                SettingsSectionCard(title = "HSC Exam Deadline", icon = Icons.Outlined.CalendarToday) {
                    OutlinedTextField(
                        value = examTitleDraft,
                        onValueChange = { examTitleDraft = it },
                        label = { Text("Exam Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = examSettings.examDateEpochDay?.let {
                            "Current Exam Date: ${DateUtils.formatEpochDay(it)}"
                        } ?: "No exam date set yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showExamDatePicker = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_pick_exam_date_button")
                        ) {
                            Text(if (examSettings.examDateEpochDay == null) "Set Date" else "Change Date")
                        }
                        if (examSettings.examDateEpochDay != null) {
                            OutlinedButton(
                                onClick = { onSetExamDeadline(null, examTitleDraft) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Clear Date")
                            }
                        }
                    }
                }
            }

            // Routine Shift & Start Date Card
            item {
                SettingsSectionCard(title = "154-Day Routine & Shift", icon = Icons.Outlined.Schedule) {
                    Text(
                        text = "Start Date: ${DateUtils.formatBnDate(examSettings.routineStartEpochDay, includeYear = true)} (${DateUtils.formatEpochDay(examSettings.routineStartEpochDay)})",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Current Shift: +${DateUtils.toBnNum(examSettings.shiftDays)} দিন",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (examSettings.shiftDays > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showRoutineStartDatePicker = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_pick_routine_start_button")
                        ) {
                            Text("Change Start Date")
                        }
                        if (examSettings.shiftDays > 0) {
                            OutlinedButton(
                                onClick = onUndoShiftDay,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_undo_shift_button")
                            ) {
                                Text("শিফট -1 Day")
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { showResetRoutineLabConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reset_routine_lab_button")
                    ) {
                        Text("Reset Routine & Study Lab")
                    }
                }
            }

            // Weekly Revision & Daily Reminder Card
            item {
                val isWeekly = revisionScheduleMode == RevisionScheduleMode.AUTO_WEEKLY_7D
                SettingsSectionCard(
                    title = "Weekly Revision & Reminders",
                    icon = Icons.Outlined.NotificationsActive
                ) {
                    Text(
                        text = "অধ্যায় শেষ হলে প্রতি ৭ দিন পর পর Auto Weekly Revision নাকি 1-3-7-15-30 দিনের Spaced Revision চলবে তা ঠিক করো।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = isWeekly,
                            onClick = { onSetRevisionScheduleMode(RevisionScheduleMode.AUTO_WEEKLY_7D) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                        ) {
                            Text("Auto 7-Day")
                        }
                        SegmentedButton(
                            selected = !isWeekly,
                            onClick = { onSetRevisionScheduleMode(RevisionScheduleMode.CLASSIC_SPACED) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                        ) {
                            Text("1-3-7-15-30d")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Daily Revision Notification", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "Daily check at %02d:%02d",
                                    revisionReminderTime.first,
                                    revisionReminderTime.second
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = revisionReminderEnabled,
                            onCheckedChange = onToggleRevisionReminder,
                            modifier = Modifier.testTag("settings_reminder_switch")
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            (8 to 0) to "08:00 AM",
                            (14 to 0) to "02:00 PM",
                            (20 to 0) to "08:00 PM",
                            (22 to 0) to "10:00 PM"
                        ).forEach { (pair, label) ->
                            FilterChip(
                                selected = revisionReminderTime == pair,
                                onClick = { onSetRevisionReminderTime(pair.first, pair.second) },
                                label = { Text(label) }
                            )
                        }
                        OutlinedButton(onClick = onTestRevisionNotification) {
                            Text("Send Test Alert")
                        }
                    }
                }
            }

            // Backup & Recovery Card
            item {
                SettingsSectionCard(title = "Backup & Recovery (JSON)", icon = Icons.Outlined.Backup) {
                    Text(
                        text = "Export all subjects, Bengali chapters, 154-day routine progress, daily Pomodoro & Video study logs, revisions, playlists, exam marks, weak topics, missions, Anas Pir chats, and memories to JSON (v5), or restore from v1–v5 backup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val todayStr = DateUtils.formatEpochDay(DateUtils.todayEpochDay(), "yyyy-MM-dd")
                                exportFileLauncher.launch("hsc_mission_backup_$todayStr.json")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_json_file_button")
                        ) {
                            Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Export File")
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    exportedPreviewJson = onExportBackupJson()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("preview_copy_json_button")
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("View / Copy")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                importFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_json_file_button")
                        ) {
                            Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Import File")
                        }
                        OutlinedButton(
                            onClick = { showPasteImportDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("paste_json_restore_button")
                        ) {
                            Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Paste JSON")
                        }
                    }
                }
            }

            // Reset Syllabus Card
            item {
                SettingsSectionCard(title = "Syllabus Maintenance", icon = Icons.Outlined.Restore) {
                    Text(
                        text = "Restore the preloaded Physics, Chemistry, Mathematics, and Biology 1st & 2nd Paper syllabus.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { showResetConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.testTag("reset_syllabus_button")
                    ) {
                        Text("Reset to Default Syllabus")
                    }
                }
            }

            // Anas Pir Personal Gemini API Key Card
            item {
                var apiKeyDraft by remember(userGeminiApiKey) { mutableStateOf(userGeminiApiKey) }
                var revealApiKey by remember { mutableStateOf(false) }
                val isVerifyingKey = keyVerificationState is GeminiKeyVerificationState.Verifying

                SettingsSectionCard(title = "Anas Pir AI Key (Google AI Studio)", icon = Icons.Outlined.Key) {
                    Text(
                        text = "aistudio.google.com/apikey থেকে তোমার ফ্রি Gemini API Key এখানে দিলে ${GeminiModelConfig.PRIMARY_TEXT_MODEL} ও ${GeminiModelConfig.FALLBACK_TEXT_MODEL} সরাসরি x-goog-api-key হেডারে ভেরিফাই হয়ে সেভ হবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = apiKeyDraft,
                        onValueChange = { apiKeyDraft = it },
                        enabled = !isVerifyingKey,
                        label = { Text("Google AI Studio API Key (Optional)") },
                        placeholder = { Text("Paste Gemini API key") },
                        singleLine = true,
                        visualTransformation = if (revealApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(onClick = { revealApiKey = !revealApiKey }) {
                                Text(if (revealApiKey) "Hide" else "Show")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_api_key_input")
                    )

                    when (keyVerificationState) {
                        is GeminiKeyVerificationState.Verifying -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text(
                                    text = "Verifying key & testing model access...",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        is GeminiKeyVerificationState.Valid -> {
                            Text(
                                text = "Verified! Active model: ${keyVerificationState.activeModel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        is GeminiKeyVerificationState.Error -> {
                            Text(
                                text = keyVerificationState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        GeminiKeyVerificationState.Idle -> Unit
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            enabled = !isVerifyingKey,
                            onClick = { onVerifyAndSaveGeminiApiKey(apiKeyDraft) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_api_key_save_button")
                        ) {
                            Text(if (isVerifyingKey) "Verifying..." else "Verify & Save")
                        }
                        if (userGeminiApiKey.isNotBlank()) {
                            OutlinedButton(
                                enabled = !isVerifyingKey,
                                onClick = {
                                    apiKeyDraft = ""
                                    onVerifyAndSaveGeminiApiKey("")
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Clear")
                            }
                        }
                    }
                }
            }

            // Usage & Offline Guide Card
            item {
                SettingsSectionCard(title = "Offline & Usage Guide", icon = Icons.Outlined.Info) {
                    Text(
                        text = "• Works 100% offline with local Room SQLite storage.\n" +
                            "• Toggle any chapter in Subjects or Missions to update overall, paper-wise, and mission progress instantly.\n" +
                            "• Set your HSC Exam Date to monitor remaining days and required daily chapter pace.\n" +
                            "• Export a JSON backup periodically so you can safely transfer or recover your study records.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium
                )
            }
            content()
        }
    }
}
