package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.RevisionScheduleMode
import com.example.data.local.RevisionTaskEntity
import com.example.domain.DateUtils
import com.example.domain.Master154Routine
import com.example.domain.RoutineSummary
import com.example.domain.StudyLabSummary
import com.example.domain.StudyReportSummary
import com.example.ui.state.FocusTimerState
import java.util.Locale

@Composable
fun StudyLabHeroCard(
    studyLab: StudyLabSummary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("study_lab_hero_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                Text(
                    text = "STUDY LAB & COMMAND TOOLS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Focus, Spaced Revision & Performance",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeroStatMini(
                    label = "Due Revision",
                    value = DateUtils.toBnNum(studyLab.dueRevisions.size),
                    accent = if (studyLab.dueRevisions.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                HeroStatMini(
                    label = "Weak Topics",
                    value = DateUtils.toBnNum(studyLab.unresolvedWeakTopicsCount),
                    accent = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
                HeroStatMini(
                    label = "Model Tests",
                    value = DateUtils.toBnNum(studyLab.examResults.size),
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HeroStatMini(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusTimerCard(
    timerState: FocusTimerState,
    routine: RoutineSummary,
    onSelectPreset: (Int) -> Unit,
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeDay = timerState.sessionDayIndex?.let { Master154Routine.ALL_DAYS.getOrNull(it) }
        ?: routine.activeDaySpec
    val activePresetMin = timerState.presetSeconds / 60
    val activeDayMinutes = (routine.activeDayStudySeconds / 60L).toInt()

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("focus_timer_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "Focus Timer",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Day ${DateUtils.toBnNum(activeDay.dayNumber)}: ${activeDay.chapterTitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "আজ: ${DateUtils.toBnNum(activeDayMinutes)}m",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    25 to "25m Pomodoro",
                    50 to "50m Deep Study",
                    90 to "90m Exam Mode"
                ).forEach { (minutes, label) ->
                    FilterChip(
                        selected = activePresetMin == minutes,
                        onClick = { onSelectPreset(minutes) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("timer_preset_$minutes")
                    )
                }
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = DateUtils.formatTimerClock(timerState.secondsLeft),
                        style = MaterialTheme.typography.displayLarge.copy(fontFamily = FontFamily.Monospace),
                        fontWeight = FontWeight.Bold,
                        color = if (timerState.isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("focus_timer_clock")
                    )
                    SmoothProgressBar(
                        progress = timerState.progressFraction,
                        height = 8.dp
                    )
                    Text(
                        text = timerState.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onToggleTimer,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("timer_toggle_button")
                ) {
                    Icon(
                        imageVector = if (timerState.isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        when {
                            timerState.isRunning -> "Pause"
                            timerState.secondsLeft in 1 until timerState.presetSeconds -> "Resume"
                            else -> "Start Session"
                        }
                    )
                }
                OutlinedButton(
                    onClick = onResetTimer,
                    modifier = Modifier.testTag("timer_reset_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Reset")
                }
            }
        }
    }
}

@Composable
fun WeeklyGoalAndStreakCard(
    studyLab: StudyLabSummary,
    routine: RoutineSummary,
    studyReport: StudyReportSummary = StudyReportSummary(),
    onSetWeeklyTargetHours: (Int) -> Unit,
    onAddManualStudyMinutes: (Int) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var manualMinutesText by remember { mutableStateOf("") }
    var manualError by remember { mutableStateOf<String?>(null) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("weekly_goal_streak_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Weekly Study Goal & Streak",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${DateUtils.formatHoursMinutes(studyLab.weeklyStudySeconds)} / ${studyLab.weeklyTargetHours}h (${studyLab.weeklyProgressPercent}%)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${DateUtils.toBnNum(studyLab.completionStreakDays)} দিনের streak",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }

            SmoothProgressBar(
                progress = studyLab.weeklyProgressPercent / 100f,
                height = 10.dp,
                color = MaterialTheme.colorScheme.secondary
            )

            // Adjust weekly hours (1..80h)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Weekly Target (ঘণ্টা):",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = { onSetWeeklyTargetHours((studyLab.weeklyTargetHours - 1).coerceAtLeast(1)) },
                        enabled = studyLab.weeklyTargetHours > 1,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("weekly_goal_minus_button")
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Decrease weekly target hours")
                    }
                    Text(
                        text = "${studyLab.weeklyTargetHours}h",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = { onSetWeeklyTargetHours((studyLab.weeklyTargetHours + 1).coerceAtMost(80)) },
                        enabled = studyLab.weeklyTargetHours < 80,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("weekly_goal_plus_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Increase weekly target hours")
                    }
                }
            }

            HorizontalDivider()

            // Manual Study Log (1..600 min)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                OutlinedTextField(
                    value = manualMinutesText,
                    onValueChange = {
                        manualMinutesText = it.filter { ch -> ch.isDigit() }
                        manualError = null
                    },
                    label = { Text("Manual Study Log (মিনিট)") },
                    placeholder = { Text("যেমন: 45") },
                    singleLine = true,
                    isError = manualError != null,
                    supportingText = manualError?.let { err -> { Text(err) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("manual_study_minutes_input")
                )
                Button(
                    onClick = {
                        val mins = manualMinutesText.toIntOrNull()
                        if (mins == null || mins !in 1..600) {
                            manualError = "১ থেকে ৬০০ মিনিটের মধ্যে লিখুন"
                        } else {
                            onAddManualStudyMinutes(mins)
                            manualMinutesText = ""
                            manualError = null
                        }
                    },
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .testTag("log_manual_minutes_button")
                ) {
                    Text("+ Log")
                }
            }

            OutlinedButton(
                onClick = {
                    val report = buildString {
                        appendLine("HSC 2027 Weekly Study Report")
                        appendLine("---------------------------")
                        appendLine("Completed Routine Days: ${routine.completedRoutineDays}/${routine.totalRoutineDays}")
                        appendLine("Active Streak: ${studyLab.completionStreakDays} days")
                        appendLine("This Week Total: ${DateUtils.formatHoursMinutes(studyLab.weeklyStudySeconds)} / ${studyLab.weeklyTargetHours}h (${studyLab.weeklyProgressPercent}%)")
                        appendLine("  • Pomodoro Focus: ${DateUtils.formatHoursMinutes(studyReport.weekPomodoroSeconds)}")
                        appendLine("  • Online Video Class: ${DateUtils.formatHoursMinutes(studyReport.weekOnlineSeconds)}")
                        appendLine("Chapters Done (All Time): ${studyReport.allTimeChaptersCompleted} | Weekly Revisions: ${studyReport.weekRevisionsCompleted}")
                        appendLine("Due Revisions: ${studyLab.dueRevisions.size} | Unresolved Weak Topics: ${studyLab.unresolvedWeakTopicsCount}")
                        if (studyLab.examResults.isNotEmpty()) {
                            appendLine("Model Tests: ${studyLab.examResults.size} (Avg ${String.format(Locale.US, "%.1f", studyLab.overallExamAveragePercent)}%)")
                        }
                    }
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    if (clipboard != null) {
                        clipboard.setPrimaryClip(ClipData.newPlainText("HSC Weekly Report", report))
                        onShowMessage("সাপ্তাহিক রিপোর্ট Clipboard-এ কপি হয়েছে।")
                    } else {
                        onShowMessage("Clipboard unavailable on this device.")
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("copy_weekly_report_button")
            ) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Copy Weekly Report")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpacedRevisionCard(
    studyLab: StudyLabSummary,
    activeChapterTitle: String,
    revisionScheduleMode: RevisionScheduleMode = RevisionScheduleMode.AUTO_WEEKLY_7D,
    revisionReminderEnabled: Boolean = false,
    revisionReminderTime: Pair<Int, Int> = 20 to 0,
    onSetRevisionScheduleMode: (RevisionScheduleMode) -> Unit = {},
    onToggleRevisionReminder: (Boolean) -> Unit = {},
    onSetRevisionReminderTime: (Int, Int) -> Unit = { _, _ -> },
    onTestRevisionNotification: () -> Unit = {},
    onAddRevisionForActiveDay: () -> Unit,
    onCompleteRevision: (Long) -> Unit,
    onDeleteRevision: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val today = remember { DateUtils.todayEpochDay() }
    val pending = studyLab.dueRevisions + studyLab.upcomingRevisions
    val isWeeklyAuto = revisionScheduleMode == RevisionScheduleMode.AUTO_WEEKLY_7D

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("spaced_revision_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EventRepeat,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = if (isWeeklyAuto) "Auto Weekly Revision (7 Days)" else "Spaced Revision (1-3-7-15-30d)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isWeeklyAuto) {
                                "অধ্যায় শেষ হলে প্রতি ৭ দিন পর পর অটো রিভিশন রিমাইন্ড করবে"
                            } else {
                                "অধ্যায় শেষ হলে ১-৩-৭-১৫-৩০ দিনের রিভিশন শিডিউল হবে"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = isWeeklyAuto,
                    onClick = { onSetRevisionScheduleMode(RevisionScheduleMode.AUTO_WEEKLY_7D) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("revision_mode_weekly_7d")
                ) {
                    Text("Every 7 Days", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SegmentedButton(
                    selected = !isWeeklyAuto,
                    onClick = { onSetRevisionScheduleMode(RevisionScheduleMode.CLASSIC_SPACED) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("revision_mode_classic")
                ) {
                    Text("1-3-7-15-30d", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            // Daily Reminder Toggle & Time Presets
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Outlined.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Daily Revision Reminder",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "Time: %02d:%02d",
                                        revisionReminderTime.first,
                                        revisionReminderTime.second
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = revisionReminderEnabled,
                            onCheckedChange = onToggleRevisionReminder,
                            modifier = Modifier.testTag("revision_reminder_switch")
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            (8 to 0) to "08:00 AM",
                            (14 to 0) to "02:00 PM",
                            (20 to 0) to "08:00 PM",
                            (22 to 0) to "10:00 PM"
                        ).forEach { (pair, label) ->
                            val selected = revisionReminderTime == pair
                            FilterChip(
                                selected = selected,
                                onClick = { onSetRevisionReminderTime(pair.first, pair.second) },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                        TextButton(
                            onClick = onTestRevisionNotification,
                            modifier = Modifier.testTag("test_revision_notification_button")
                        ) {
                            Text("Test Alert")
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onAddRevisionForActiveDay,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_revision_plan_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text(
                    text = "+ বর্তমান অধ্যায় যোগ ($activeChapterTitle)",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (pending.isEmpty()) {
                Text(
                    text = if (isWeeklyAuto) {
                        "কোনো pending revision নেই। Routine বা Subjects থেকে যেকোনো অধ্যায় শেষ করলেই অটো ৭ দিন পরের রিভিশন সেট হবে।"
                    } else {
                        "কোনো pending revision নেই। একটি অধ্যায় সম্পন্ন করলে বা উপরে চাপলে ১, ৩, ৭, ১৫, ৩০ দিনের রিভিশন তৈরি হবে।"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    pending.take(10).forEach { task ->
                        RevisionTaskRow(
                            task = task,
                            todayEpochDay = today,
                            onComplete = { onCompleteRevision(task.id) },
                            onDelete = { onDeleteRevision(task.id) }
                        )
                    }
                    if (pending.size > 10) {
                        Text(
                            text = "+ আরো ${DateUtils.toBnNum(pending.size - 10)}টি upcoming revision আছে",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (studyLab.recentCompletedRevisions.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = "সম্পন্ন Revision (${DateUtils.toBnNum(studyLab.recentCompletedRevisions.size)})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                studyLab.recentCompletedRevisions.forEach { doneTask ->
                    Text(
                        text = if (doneTask.isAutoRepeat) {
                            "✓ ${doneTask.chapterTitle} • Cycle #${DateUtils.toBnNum(doneTask.cycleNumber)}"
                        } else {
                            "✓ ${doneTask.chapterTitle} • ${DateUtils.toBnNum(doneTask.intervalDays)} দিন পর"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun RevisionTaskRow(
    task: RevisionTaskEntity,
    todayEpochDay: Long,
    onComplete: () -> Unit,
    onDelete: () -> Unit
) {
    val isOverdue = task.dueEpochDay < todayEpochDay
    val isDueToday = task.dueEpochDay == todayEpochDay
    val badgeText = when {
        isOverdue -> "Overdue"
        isDueToday -> "আজকে"
        else -> DateUtils.formatBnDate(task.dueEpochDay)
    }
    val badgeBg = when {
        isOverdue -> MaterialTheme.colorScheme.errorContainer
        isDueToday -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val badgeFg = when {
        isOverdue -> MaterialTheme.colorScheme.onErrorContainer
        isDueToday -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("revision_task_row_${task.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.chapterTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(color = badgeBg, shape = RoundedCornerShape(4.dp)) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = if (task.isAutoRepeat) "Cycle #${DateUtils.toBnNum(task.cycleNumber)} (+7d)"
                            else "+${DateUtils.toBnNum(task.intervalDays)} দিন",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (task.subjectLabel.isNotBlank()) {
                        Text(
                            text = task.subjectLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            TextButton(
                onClick = onComplete,
                modifier = Modifier.testTag("complete_revision_${task.id}")
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(4.dp))
                Text(if (task.isAutoRepeat) "Done +7d" else "Done")
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("delete_revision_${task.id}")
            ) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = "Delete revision",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun RoutineAnalyticsCard(
    routine: RoutineSummary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("routine_analytics_card"),
        shape = MaterialTheme.shapes.large,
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
                    Icons.Outlined.Analytics,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "154-Day Subject Completion",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            routine.groupAnalytics.forEach { group ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = group.label,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "${DateUtils.toBnNum(group.completedDays)}/${DateUtils.toBnNum(group.totalDays)} দিন (${group.percentage}%)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    SmoothProgressBar(
                        progress = group.percentage / 100f,
                        height = 7.dp
                    )
                }
            }
        }
    }
}
