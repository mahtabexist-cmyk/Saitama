package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ChapterEntity
import com.example.data.local.MissionEntity
import com.example.data.local.MissionWithChapters
import com.example.data.local.SubjectWithChapters
import com.example.domain.DateUtils
import com.example.domain.MissionProgressSummary
import com.example.domain.MissionStatus
import com.example.domain.RoutineSummary
import com.example.ui.components.ChapterItemRow
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ExtraDailyMissionsCard
import com.example.ui.components.MissionEditorDialog
import com.example.ui.components.SmoothProgressBar
import com.example.ui.components.formatPercent

private enum class MissionFilterTab(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    COMPLETED("Completed"),
    UPCOMING("Upcoming"),
    OVERDUE("Overdue")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MissionsScreen(
    missions: List<MissionProgressSummary>,
    subjectsWithChapters: List<SubjectWithChapters>,
    routine: RoutineSummary,
    openCreateDialogImmediately: Boolean,
    onConsumeCreateDialogFlag: () -> Unit,
    onSaveMission: (
        missionId: Long?,
        title: String,
        startEpochDay: Long,
        endEpochDay: Long,
        targetCount: Int,
        dailyTarget: Int,
        chapterIds: List<Long>,
        onDone: (String?) -> Unit
    ) -> Unit,
    onDeleteMission: (MissionEntity) -> Unit,
    onToggleChapter: (ChapterEntity, Boolean) -> Unit,
    onAddExtraMission: (dayIndex: Int, title: String) -> Unit,
    onToggleExtraMission: (id: Long, isDone: Boolean) -> Unit,
    onDeleteExtraMission: (id: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf(MissionFilterTab.ALL) }
    var showCreateDialog by remember { mutableStateOf(openCreateDialogImmediately) }
    var editingMission by remember { mutableStateOf<MissionWithChapters?>(null) }
    var deletingMission by remember { mutableStateOf<MissionEntity?>(null) }
    val expandedMissionIds = remember { mutableStateMapOf<Long, Boolean>() }

    if (openCreateDialogImmediately && !showCreateDialog) {
        showCreateDialog = true
        onConsumeCreateDialogFlag()
    } else if (openCreateDialogImmediately) {
        onConsumeCreateDialogFlag()
    }

    val subjectNameById = remember(subjectsWithChapters) {
        subjectsWithChapters.associate { it.subject.id to it.subject.name }
    }

    if (showCreateDialog) {
        MissionEditorDialog(
            subjectsWithChapters = subjectsWithChapters,
            onSave = onSaveMission,
            onDismiss = { showCreateDialog = false }
        )
    }

    editingMission?.let { mwc ->
        MissionEditorDialog(
            subjectsWithChapters = subjectsWithChapters,
            initialMission = mwc,
            onSave = onSaveMission,
            onDismiss = { editingMission = null }
        )
    }

    deletingMission?.let { mission ->
        ConfirmActionDialog(
            title = "Delete Mission",
            message = "Delete mission \"${mission.title}\"? Your chapter completion progress will remain intact.",
            onConfirm = {
                onDeleteMission(mission)
                deletingMission = null
            },
            onDismiss = { deletingMission = null }
        )
    }

    val filteredMissions = remember(missions, selectedFilter) {
        when (selectedFilter) {
            MissionFilterTab.ALL -> missions
            MissionFilterTab.ACTIVE -> missions.filter { it.status == MissionStatus.ACTIVE }
            MissionFilterTab.COMPLETED -> missions.filter { it.status == MissionStatus.COMPLETED }
            MissionFilterTab.UPCOMING -> missions.filter { it.status == MissionStatus.UPCOMING }
            MissionFilterTab.OVERDUE -> missions.filter { it.status == MissionStatus.OVERDUE }
        }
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Study Missions",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = "Daily extras + syllabus-synced target missions",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier.testTag("create_mission_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Mission")
                    }
                }
            }

            item {
                ExtraDailyMissionsCard(
                    routine = routine,
                    onAddExtraMission = onAddExtraMission,
                    onToggleExtraMission = onToggleExtraMission,
                    onDeleteExtraMission = onDeleteExtraMission
                )
            }

            item {
                Text(
                    text = "Custom Target Missions",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MissionFilterTab.entries.forEach { tab ->
                        FilterChip(
                            selected = selectedFilter == tab,
                            onClick = { selectedFilter = tab },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }

            if (filteredMissions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.Flag,
                        title = if (missions.isEmpty()) "No Missions Created" else "No ${selectedFilter.label} Missions",
                        subtitle = "Create a custom mission with selected subjects, chapters, duration, and daily targets.",
                        actionLabel = "New Mission",
                        onAction = { showCreateDialog = true }
                    )
                }
            } else {
                items(
                    items = filteredMissions,
                    key = { "mission_item_${it.mission.id}" }
                ) { summary ->
                    val isExpanded = expandedMissionIds[summary.mission.id] ?: (summary.status == MissionStatus.ACTIVE)
                    MissionDetailCard(
                        summary = summary,
                        subjectNameById = subjectNameById,
                        isExpanded = isExpanded,
                        onToggleExpand = {
                            expandedMissionIds[summary.mission.id] = !isExpanded
                        },
                        onEdit = {
                            editingMission = MissionWithChapters(
                                mission = summary.mission,
                                chapters = summary.chapters
                            )
                        },
                        onDelete = { deletingMission = summary.mission },
                        onToggleChapter = onToggleChapter
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun MissionDetailCard(
    summary: MissionProgressSummary,
    subjectNameById: Map<Long, String>,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleChapter: (ChapterEntity, Boolean) -> Unit
) {
    val (statusLabel, statusBg, statusFg) = when (summary.status) {
        MissionStatus.ACTIVE -> Triple(
            "Active",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        MissionStatus.COMPLETED -> Triple(
            "Completed",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer
        )
        MissionStatus.UPCOMING -> Triple(
            "Upcoming",
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
        MissionStatus.OVERDUE -> Triple(
            "Overdue",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
    }

    val progressColor = when (summary.status) {
        MissionStatus.OVERDUE -> MaterialTheme.colorScheme.error
        MissionStatus.COMPLETED -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mission_card_${summary.mission.id}"),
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
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = summary.mission.title,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            color = statusBg,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusFg,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${DateUtils.formatShortDate(summary.mission.startEpochDay)} – ${DateUtils.formatShortDate(summary.mission.endEpochDay)} · ${summary.durationDays} days · Daily Target: ${summary.dailyTarget} ch/day",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("edit_mission_${summary.mission.id}")
                    ) {
                        Icon(
                            Icons.Outlined.Edit,
                            contentDescription = "Edit mission",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("delete_mission_${summary.mission.id}")
                    ) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = "Delete mission",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${summary.completedChapters}/${summary.totalChapters} completed · ${summary.remainingChapters} remaining",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = formatPercent(summary.percentage),
                    style = MaterialTheme.typography.titleMedium,
                    color = progressColor
                )
            }

            SmoothProgressBar(
                progress = summary.percentage / 100f,
                color = progressColor
            )

            // Target Tracking Summary (Completed vs Missed Targets)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Completed Targets",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${summary.completedTargetDays} day(s) on target · Today ${summary.completedTodayCount}/${summary.dailyTarget}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Missed Targets",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (summary.missedTargetChapters == 0 && summary.missedTargetDays == 0) {
                                "0 missed"
                            } else {
                                "${summary.missedTargetChapters} ch · ${summary.missedTargetDays} day(s)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (summary.missedTargetChapters > 0 || summary.missedTargetDays > 0) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Mission Tasks (${summary.chapters.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = onToggleExpand) {
                    Text(if (isExpanded) "Hide" else "Show")
                    Spacer(Modifier.size(4.dp))
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (isExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    summary.chapters.forEach { chapter ->
                        val subjectLabel = subjectNameById[chapter.subjectId] ?: "Subject"
                        val paperLabel = if (chapter.paperNumber == 1) "1st Paper" else "2nd Paper"
                        ChapterItemRow(
                            chapter = chapter,
                            accentColor = progressColor,
                            subtitle = "$subjectLabel · $paperLabel",
                            showEditActions = false,
                            onToggle = { checked -> onToggleChapter(chapter, checked) }
                        )
                    }
                }
            }
        }
    }
}
