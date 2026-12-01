package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.RevisionScheduleMode
import com.example.domain.RoutineSummary
import com.example.domain.StudyLabSummary
import com.example.domain.StudyReportSummary
import com.example.ui.components.ExamMarksTrackerCard
import com.example.ui.components.FocusTimerCard
import com.example.ui.components.ProgressionReportCard
import com.example.ui.components.RoutineAnalyticsCard
import com.example.ui.components.SpacedRevisionCard
import com.example.ui.components.StudyLabHeroCard
import com.example.ui.components.WeakTopicNotebookCard
import com.example.ui.components.WeeklyGoalAndStreakCard
import com.example.ui.state.FocusTimerState

@Composable
fun StudyLabScreen(
    routine: RoutineSummary,
    studyLab: StudyLabSummary,
    studyReport: StudyReportSummary = StudyReportSummary(),
    revisionScheduleMode: RevisionScheduleMode = RevisionScheduleMode.AUTO_WEEKLY_7D,
    revisionReminderEnabled: Boolean = false,
    revisionReminderTime: Pair<Int, Int> = 20 to 0,
    timerState: FocusTimerState,
    onSelectTimerPreset: (Int) -> Unit,
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
    onSetWeeklyTargetHours: (Int) -> Unit,
    onAddManualStudyMinutes: (Int) -> Unit,
    onExportDailyReportCsv: suspend () -> String = { "" },
    onSetRevisionScheduleMode: (RevisionScheduleMode) -> Unit = {},
    onToggleRevisionReminder: (Boolean) -> Unit = {},
    onSetRevisionReminderTime: (Int, Int) -> Unit = { _, _ -> },
    onTestRevisionNotification: () -> Unit = {},
    onAddRevisionForActiveDay: () -> Unit,
    onCompleteRevision: (Long) -> Unit,
    onDeleteRevision: (Long) -> Unit,
    onAddExamResult: (
        examName: String,
        subject: String,
        examDateEpochDay: Long,
        obtainedMarks: Double,
        totalMarks: Double,
        onDone: (String?) -> Unit
    ) -> Unit,
    onDeleteExamResult: (Long) -> Unit,
    onExportExamResultsCsv: suspend () -> String,
    onAddWeakTopic: (subject: String, topicTitle: String, problemNote: String, onDone: (String?) -> Unit) -> Unit,
    onToggleWeakTopic: (id: Long, resolved: Boolean) -> Unit,
    onDeleteWeakTopic: (id: Long) -> Unit,
    onShowMessage: (String) -> Unit,
    onOpenMentor: () -> Unit = {},
    onOpenWatch: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .testTag("study_lab_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "Study Lab",
                    style = MaterialTheme.typography.headlineMedium
                )
            }

            item {
                StudyLabHeroCard(studyLab = studyLab)
            }

            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(onClick = onOpenMentor)
                        .testTag("study_lab_open_mentor"),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocalFireDepartment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Anas Pir Reality Check",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "তোমার Revisions ও Weak Topics নিয়ে কড়া রিভিউ নাও",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = onOpenMentor,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        ) {
                            Text("Open")
                        }
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(onClick = onOpenWatch)
                        .testTag("study_lab_open_watch"),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PlayCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Focus Watch (YouTube Class Hub)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "তোমার নির্বাচিত লেকচার ও প্লেলিস্ট ডিস্ট্র্যাকশন ছাড়া দেখো",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(onClick = onOpenWatch) {
                            Text("Watch")
                        }
                    }
                }
            }

            item {
                ProgressionReportCard(
                    studyReport = studyReport,
                    onExportCsv = onExportDailyReportCsv,
                    onShowMessage = onShowMessage
                )
            }

            item {
                FocusTimerCard(
                    timerState = timerState,
                    routine = routine,
                    onSelectPreset = onSelectTimerPreset,
                    onToggleTimer = onToggleTimer,
                    onResetTimer = onResetTimer
                )
            }

            item {
                WeeklyGoalAndStreakCard(
                    studyLab = studyLab,
                    routine = routine,
                    studyReport = studyReport,
                    onSetWeeklyTargetHours = onSetWeeklyTargetHours,
                    onAddManualStudyMinutes = onAddManualStudyMinutes,
                    onShowMessage = onShowMessage
                )
            }

            item {
                SpacedRevisionCard(
                    studyLab = studyLab,
                    activeChapterTitle = routine.activeDaySpec.chapterTitle,
                    revisionScheduleMode = revisionScheduleMode,
                    revisionReminderEnabled = revisionReminderEnabled,
                    revisionReminderTime = revisionReminderTime,
                    onSetRevisionScheduleMode = onSetRevisionScheduleMode,
                    onToggleRevisionReminder = onToggleRevisionReminder,
                    onSetRevisionReminderTime = onSetRevisionReminderTime,
                    onTestRevisionNotification = onTestRevisionNotification,
                    onAddRevisionForActiveDay = onAddRevisionForActiveDay,
                    onCompleteRevision = onCompleteRevision,
                    onDeleteRevision = onDeleteRevision
                )
            }

            item {
                ExamMarksTrackerCard(
                    studyLab = studyLab,
                    onAddExamResult = onAddExamResult,
                    onDeleteExamResult = onDeleteExamResult,
                    onExportExamResultsCsv = onExportExamResultsCsv,
                    onShowMessage = onShowMessage
                )
            }

            item {
                WeakTopicNotebookCard(
                    studyLab = studyLab,
                    onAddWeakTopic = onAddWeakTopic,
                    onToggleWeakTopic = onToggleWeakTopic,
                    onDeleteWeakTopic = onDeleteWeakTopic
                )
            }

            item {
                RoutineAnalyticsCard(routine = routine)
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}
