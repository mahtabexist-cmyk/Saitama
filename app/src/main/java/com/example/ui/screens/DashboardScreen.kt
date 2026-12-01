package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.outlined.AddTask
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventRepeat
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.PendingActions
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ChapterEntity
import com.example.data.local.RevisionTaskEntity
import com.example.domain.DashboardSummary
import com.example.domain.DateUtils
import com.example.domain.Master154Routine
import com.example.domain.MissionProgressSummary
import com.example.domain.RoutineSummary
import com.example.domain.StudyReportSummary
import com.example.ui.components.ChapterItemRow
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.RoutineExplorerSection
import com.example.ui.components.SmoothProgressBar
import com.example.ui.components.StatTile
import com.example.ui.components.StudyDatePickerDialog
import com.example.ui.components.SubjectProgressCard
import com.example.ui.components.formatPercent
import java.util.Locale

@Composable
fun DashboardScreen(
    dashboard: DashboardSummary,
    routine: RoutineSummary,
    onToggleChapter: (ChapterEntity, Boolean) -> Unit,
    onSetExamDeadline: (Long) -> Unit,
    onOpenSubject: (Long) -> Unit,
    onOpenMissions: () -> Unit,
    onCreateMissionClick: () -> Unit,
    onNavigateRoutineDay: (Int) -> Unit,
    onSelectRoutineDay: (Int) -> Unit,
    onJumpToChapter: (String) -> Unit,
    onJumpToDayNumber: (Int) -> Unit,
    onToggleRoutineDayComplete: (Int) -> Unit,
    onToggleChecklistItem: (Int, Int) -> Unit,
    onSaveDailyNote: (Int, String) -> Unit,
    onShiftRoutinePlusOne: () -> Unit,
    onOpenTimerTab: () -> Unit,
    onOpenMentor: () -> Unit = {},
    studyVideosCount: Int = 0,
    unwatchedVideosCount: Int = 0,
    onOpenWatch: () -> Unit = {},
    studyReport: StudyReportSummary = StudyReportSummary(),
    dueRevisions: List<RevisionTaskEntity> = emptyList(),
    onOpenStudyLab: () -> Unit = {},
    onCompleteDueRevision: (Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedSubTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Today, 1 = 154-Day Routine
    var showExamDatePicker by remember { mutableStateOf(false) }
    var showMissDayDialog by remember { mutableStateOf(false) }

    if (showExamDatePicker) {
        StudyDatePickerDialog(
            initialEpochDay = dashboard.examCountdown.examDateEpochDay,
            title = "Set HSC Exam Date",
            onDateSelected = onSetExamDeadline,
            onDismiss = { showExamDatePicker = false }
        )
    }

    if (showMissDayDialog) {
        val currentDateStr = DateUtils.formatBnDate(routine.activeDayDateEpoch)
        val nextDateStr = DateUtils.formatBnDate(routine.activeDayDateEpoch + 1L)
        ConfirmActionDialog(
            title = "আজকে পড়া মিস গেছে?",
            message = "তুমি যদি $currentDateStr-এর পড়া (${routine.activeDaySpec.chapterTitle}) মিস করে থাকো, তাহলে নিশ্চিত করলে পুরো ১৫৪ দিনের রুটিন ১ দিন পিছিয়ে যাবে এবং এই অধ্যায়টি কালকে ($nextDateStr) থেকে শুরু হবে।",
            confirmLabel = "হ্যাঁ, ১ দিন শিফট করো",
            isDestructive = false,
            onConfirm = {
                onShiftRoutinePlusOne()
                showMissDayDialog = false
            },
            onDismiss = { showMissDayDialog = false }
        )
    }

    val switcherHeader: @Composable () -> Unit = {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("today_routine_mode_switch")
        ) {
            listOf(0 to "📌 আজকের পড়া", 1 to "📅 ১৫৪ দিনের রুটিন").forEachIndexed { idx, (tab, label) ->
                SegmentedButton(
                    selected = selectedSubTab == tab,
                    onClick = { selectedSubTab = tab },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
                    modifier = Modifier.testTag(if (tab == 0) "subtab_today" else "subtab_routine_154")
                ) {
                    Text(
                        text = label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }

    if (selectedSubTab == 1) {
        RoutineExplorerSection(
            routine = routine,
            onSelectDayAndOpenToday = { idx ->
                onSelectRoutineDay(idx)
                selectedSubTab = 0
            },
            onToggleDayComplete = onToggleRoutineDayComplete,
            onJumpToChapter = { chapterId ->
                onJumpToChapter(chapterId)
                selectedSubTab = 0
            },
            onJumpToDayNumber = { dayNum ->
                onJumpToDayNumber(dayNum)
                if (dayNum in 1..Master154Routine.ALL_DAYS.size) {
                    selectedSubTab = 0
                }
            },
            headerContent = switcherHeader,
            modifier = modifier
        )
        return
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { switcherHeader() }

            // Command Header Strip (Target Date, Completed Routine Days, Total Focus Time, Today Study Mix)
            item {
                CommandStatusStrip(
                    routine = routine,
                    studyReport = studyReport,
                    onOpenTimerTab = onOpenTimerTab
                )
            }

            // Quick Action Hub: Anas Pir AI Mentor & Distraction-Free Focus Watch
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AnasPirBannerCard(
                        dashboard = dashboard,
                        routine = routine,
                        onOpenMentor = onOpenMentor,
                        modifier = Modifier.weight(1f)
                    )
                    FocusWatchBannerCard(
                        totalSaved = studyVideosCount,
                        unwatchedCount = unwatchedVideosCount,
                        onOpenWatch = onOpenWatch,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Active Study Day Hero Card (from HTML Command Center)
            item {
                ActiveRoutineDayCard(
                    routine = routine,
                    onNavigateDay = onNavigateRoutineDay,
                    onToggleDayComplete = { onToggleRoutineDayComplete(routine.activeDaySpec.dayIndex) },
                    onMissDayClick = { showMissDayDialog = true },
                    onToggleChecklistItem = { itemIdx ->
                        onToggleChecklistItem(routine.activeDaySpec.dayIndex, itemIdx)
                    },
                    onSaveNote = { note ->
                        onSaveDailyNote(routine.activeDaySpec.dayIndex, note)
                    }
                )
            }

            // Extra Daily Missions Quick Bridge
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(onClick = onOpenMissions)
                        .testTag("today_extra_missions_bridge"),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Outlined.AddTask,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Column {
                                Text(
                                    text = "Extra Daily Missions (বাংলা / English / ICT)",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "${DateUtils.toBnNum(routine.activeDayExtraMissions.size)} tasks for Day ${DateUtils.toBnNum(routine.activeDaySpec.dayNumber)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TextButton(onClick = onOpenMissions) {
                            Text("Manage")
                        }
                    }
                }
            }

            if (dueRevisions.isNotEmpty()) {
                item {
                    DashboardDueRevisionsCard(
                        dueRevisions = dueRevisions,
                        onCompleteRevision = onCompleteDueRevision,
                        onOpenStudyLab = onOpenStudyLab
                    )
                }
            }

            // Overall Preparation Hero Card
            item {
                OverallPrepCard(dashboard = dashboard)
            }

            // Total Completed & Remaining Chapters
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatTile(
                        label = "Completed",
                        value = "${dashboard.completedChapters}",
                        subLabel = "of ${dashboard.totalChapters} chapters",
                        accentColor = MaterialTheme.colorScheme.primary,
                        icon = Icons.Outlined.CheckCircle,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_completed_tile")
                    )
                    StatTile(
                        label = "Remaining",
                        value = "${dashboard.remainingChapters}",
                        subLabel = if (dashboard.remainingChapters == 0) "Syllabus finished" else "chapters left",
                        accentColor = MaterialTheme.colorScheme.secondary,
                        icon = Icons.Outlined.PendingActions,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_remaining_tile")
                    )
                }
            }

            // Exam Countdown Card
            item {
                ExamCountdownCard(
                    dashboard = dashboard,
                    onEditDeadline = { showExamDatePicker = true }
                )
            }

            // Today's Target & Daily Progress
            item {
                DailyProgressCard(dashboard = dashboard)
            }

            // Today's Custom Missions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Active Target Missions",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(onClick = onOpenMissions) {
                        Text("All Missions")
                    }
                }
            }

            if (dashboard.activeMissions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Flag,
                        title = "No Active Target Mission",
                        subtitle = "Create a custom mission like 'Physics Comeback: 10 chapters in 7 days' to track daily chapter pace.",
                        actionLabel = "Create Mission",
                        onAction = onCreateMissionClick
                    )
                }
            } else {
                items(
                    items = dashboard.activeMissions,
                    key = { "dash_mission_${it.mission.id}" }
                ) { summary ->
                    DashboardMissionCard(
                        summary = summary,
                        onToggleChapter = onToggleChapter,
                        onOpenMissions = onOpenMissions
                    )
                }
            }

            // Overall Subject Progress
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Overall Subject Progress",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            items(
                items = dashboard.subjectSummaries,
                key = { "dash_subject_${it.subject.id}" }
            ) { subjectSummary ->
                SubjectProgressCard(
                    summary = subjectSummary,
                    onClick = { onOpenSubject(subjectSummary.subject.id) }
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun AnasPirBannerCard(
    dashboard: DashboardSummary,
    routine: RoutineSummary,
    onOpenMentor: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.testTag("open_anas_pir_card")) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClick = onOpenMentor)
                .testTag("open_anas_pir_button"),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.errorContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocalFireDepartment,
                        contentDescription = "Anas Pir AI",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Anas Pir AI",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${dashboard.completedChapters}/${dashboard.totalChapters} ch · +${DateUtils.toBnNum(routine.shiftDays)}d",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun FocusWatchBannerCard(
    totalSaved: Int,
    unwatchedCount: Int,
    onOpenWatch: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.testTag("open_focus_watch_card")) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClick = onOpenWatch)
                .testTag("open_focus_watch_button"),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PlayCircle,
                        contentDescription = "Focus Watch",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Focus Watch",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = if (totalSaved == 0) {
                        "YouTube ক্লাস হাব"
                    } else {
                        "${DateUtils.toBnNum(unwatchedCount)}/${DateUtils.toBnNum(totalSaved)} বাকি"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CommandStatusStrip(
    routine: RoutineSummary,
    studyReport: StudyReportSummary,
    onOpenTimerTab: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "HSC 2027",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    if (routine.shiftDays > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "+${DateUtils.toBnNum(routine.shiftDays)} দিন শিফট",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                TextButton(
                    onClick = onOpenTimerTab,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Focus Timer", maxLines = 1)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "টার্গেট",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = DateUtils.formatBnDate(routine.finalTargetDateEpoch, includeYear = true),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "সম্পন্ন",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${DateUtils.toBnNum(routine.completedRoutineDays)} / ${DateUtils.toBnNum(routine.totalRoutineDays)} দিন",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "ফোকাস টাইম",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = DateUtils.formatHoursMinutes(routine.totalStudySeconds),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenTimerTab)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Today: Pomodoro ${DateUtils.toBnNum((studyReport.todayPomodoroSeconds / 60L).toInt())}m · Video Class ${DateUtils.toBnNum((studyReport.todayOnlineSeconds / 60L).toInt())}m",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Report →",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardDueRevisionsCard(
    dueRevisions: List<RevisionTaskEntity>,
    onCompleteRevision: (Long) -> Unit,
    onOpenStudyLab: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_due_revisions_card"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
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
                        imageVector = Icons.Outlined.EventRepeat,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Column {
                        Text(
                            text = "Weekly Revisions Due (${DateUtils.toBnNum(dueRevisions.size)})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Done চাপলে অটো +৭ দিন পরের রিভিশন সেট হবে",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(onClick = onOpenStudyLab) {
                    Text("All")
                }
            }

            dueRevisions.take(2).forEach { task ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.chapterTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (task.isAutoRepeat) "Cycle #${DateUtils.toBnNum(task.cycleNumber)} (+7d)" else "+${DateUtils.toBnNum(task.intervalDays)}d",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        FilledTonalButton(
                            onClick = { onCompleteRevision(task.id) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Done")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveRoutineDayCard(
    routine: RoutineSummary,
    onNavigateDay: (Int) -> Unit,
    onToggleDayComplete: () -> Unit,
    onMissDayClick: () -> Unit,
    onToggleChecklistItem: (Int) -> Unit,
    onSaveNote: (String) -> Unit
) {
    val daySpec = routine.activeDaySpec
    val dayState = routine.activeDayState
    val checks = dayState.checklist()
    val checkedCount = checks.count { it }
    var noteDraft by remember(daySpec.dayIndex, dayState.dailyNote) {
        mutableStateOf(dayState.dailyNote)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_routine_day_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column {
            // Card top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondary)
                    )
                    Text(
                        text = "ACTIVE STUDY DAY",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onNavigateDay(-1) },
                        enabled = daySpec.dayIndex > 0,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("routine_prev_day_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Previous day"
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Day ${DateUtils.toBnNum(daySpec.dayNumber)} of ${DateUtils.toBnNum(routine.totalRoutineDays)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(
                        onClick = { onNavigateDay(1) },
                        enabled = daySpec.dayIndex < routine.totalRoutineDays - 1,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("routine_next_day_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Next day"
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Badges
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = DateUtils.formatBnDate(
                                routine.activeDayDateEpoch,
                                includeYear = true,
                                includeWeekday = true
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        val prefix = if (daySpec.part != "Revision") "#${DateUtils.toBnNum(daySpec.chapterNum)} • " else ""
                        Text(
                            text = "$prefix${daySpec.subject}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "অধ্যায়ের ${DateUtils.toBnNum(daySpec.chapterDayNum)}ম দিন / ${DateUtils.toBnNum(daySpec.chapterTotalDays)} দিন",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = "আজ ফোকাস: ${DateUtils.toBnNum((routine.activeDayStudySeconds / 60L).toInt())} মিনিট",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = daySpec.chapterTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("active_routine_chapter_title")
                    )
                    Text(
                        text = Master154Routine.getStudyRuleHint(daySpec.chapterTotalDays, daySpec.part),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Primary Actions
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onToggleDayComplete,
                        colors = if (dayState.isCompleted) {
                            ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        } else {
                            ButtonDefaults.buttonColors()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mark_routine_day_done_button")
                    ) {
                        Icon(
                            imageVector = if (dayState.isCompleted) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(
                            if (dayState.isCompleted) "সম্পন্ন হয়েছে (আনটিক করতে চাপো)"
                            else "আজকের পড়া সম্পন্ন (টিক দাও)"
                        )
                    }

                    OutlinedButton(
                        onClick = onMissDayClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("miss_routine_day_button")
                    ) {
                        Icon(
                            Icons.Outlined.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.size(8.dp))
                        Text("আজকে মিস গেছে (কাল থেকে শুরু)")
                    }
                }

                HorizontalDivider()

                // 5-Step Checklist
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "আজকের অধ্যায়ের চেকলিস্ট",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "${DateUtils.toBnNum(checkedCount)} / ৫",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Master154Routine.DAILY_CHECKLIST_ITEMS.forEachIndexed { idx, label ->
                        val checked = checks.getOrElse(idx) { false }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .clickable { onToggleChecklistItem(idx) }
                                .testTag("routine_checklist_item_$idx"),
                            shape = MaterialTheme.shapes.small,
                            color = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = BorderStroke(
                                1.dp,
                                if (checked) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(
                                            if (checked) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surface
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (checked) {
                                        Icon(
                                            Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (checked) MaterialTheme.colorScheme.onSurfaceVariant
                                    else MaterialTheme.colorScheme.onSurface,
                                    textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                // Auto-saved Daily Note
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = {
                        noteDraft = it
                        onSaveNote(it)
                    },
                    label = { Text("আজকের নোট / বাকি থাকা টপিক (অটো সেভ)") },
                    placeholder = { Text("যেমন: আজকের কোন সূত্র বা অঙ্কটা কালকে রিভিশন দিতে হবে...") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("routine_daily_note_input")
                )
            }
        }
    }
}

@Composable
private fun OverallPrepCard(dashboard: DashboardSummary) {
    val gradient = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            MaterialTheme.colorScheme.surface
        )
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_overall_prep_card"),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .background(gradient)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "HSC SCIENCE PREPARATION",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Overall Syllabus Progress",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = formatPercent(dashboard.overallPercentage),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("dashboard_overall_percent")
                )
            }

            SmoothProgressBar(
                progress = dashboard.overallPercentage / 100f,
                height = 10.dp,
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Text(
                text = "${dashboard.completedChapters} of ${dashboard.totalChapters} chapters completed",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ExamCountdownCard(
    dashboard: DashboardSummary,
    onEditDeadline: () -> Unit
) {
    val countdown = dashboard.examCountdown
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_exam_countdown_card"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = countdown.examTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (countdown.examDateEpochDay != null) {
                    IconButton(
                        onClick = onEditDeadline,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("edit_exam_deadline_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit HSC exam date",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (countdown.examDateEpochDay == null || countdown.daysRemaining == null) {
                Text(
                    text = "Set your HSC exam date to calculate your live countdown and required daily chapter pace.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onEditDeadline,
                    modifier = Modifier.testTag("set_exam_deadline_button")
                ) {
                    Text("Set HSC Exam Date")
                }
            } else {
                val days = countdown.daysRemaining
                val formattedDate = DateUtils.formatEpochDay(countdown.examDateEpochDay)
                val paceFormatted = String.format(Locale.US, "%.1f", countdown.requiredDailyChapters)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        val headline = when {
                            countdown.isExamToday -> "Exam Day Today"
                            countdown.isExamPassed -> "${-days} days past"
                            else -> "$days days left"
                        }
                        Text(
                            text = headline,
                            style = MaterialTheme.typography.headlineLarge,
                            color = if (countdown.isExamPassed) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.tertiary
                            },
                            modifier = Modifier.testTag("exam_days_remaining_text")
                        )
                        Text(
                            text = "Exam Date: $formattedDate",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "Needed Pace",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = if (dashboard.remainingChapters == 0) "0.0 ch/day" else "$paceFormatted ch/day",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.testTag("required_daily_pace_text")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyProgressCard(dashboard: DashboardSummary) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_daily_progress_card"),
        shape = MaterialTheme.shapes.medium,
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TrackChanges,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Daily Progress & Target",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (dashboard.activeMissions.isNotEmpty()) {
                                "Based on active mission daily targets"
                            } else {
                                "Based on your remaining syllabus pace"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = "${dashboard.todayCompletedChapters}/${dashboard.todayTargetChapters} ch",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            SmoothProgressBar(
                progress = dashboard.todayProgressFraction,
                color = MaterialTheme.colorScheme.secondary
            )

            Text(
                text = "Today's Target: ${dashboard.todayTargetChapters} ${if (dashboard.todayTargetChapters == 1) "chapter" else "chapters"} · Completed today: ${dashboard.todayCompletedChapters}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DashboardMissionCard(
    summary: MissionProgressSummary,
    onToggleChapter: (ChapterEntity, Boolean) -> Unit,
    onOpenMissions: () -> Unit
) {
    var expanded by remember { mutableStateOf(true) }
    val pendingChapters = remember(summary.chapters) {
        summary.chapters.filter { !it.isCompleted }.take(3)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_mission_card_${summary.mission.id}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary.mission.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Today: ${summary.completedTodayCount}/${summary.dailyTarget} ch · ${summary.remainingChapters} remaining",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = formatPercent(summary.percentage),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            SmoothProgressBar(
                progress = summary.percentage / 100f,
                color = MaterialTheme.colorScheme.primary
            )

            if (summary.missedTargetChapters > 0) {
                Text(
                    text = "Behind schedule by ${summary.missedTargetChapters} chapter(s)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (expanded && pendingChapters.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    pendingChapters.forEach { chapter ->
                        ChapterItemRow(
                            chapter = chapter,
                            accentColor = MaterialTheme.colorScheme.primary,
                            subtitle = "${if (chapter.paperNumber == 1) "1st" else "2nd"} Paper",
                            showEditActions = false,
                            onToggle = { checked -> onToggleChapter(chapter, checked) }
                        )
                    }
                    if (summary.remainingChapters > pendingChapters.size) {
                        FilledTonalButton(
                            onClick = onOpenMissions,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("View all ${summary.chapters.size} mission chapters")
                        }
                    }
                }
            }
        }
    }
}
