package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ChapterEntity
import com.example.data.local.SubjectEntity
import com.example.domain.SubjectProgressSummary
import com.example.ui.components.ChapterEditorDialog
import com.example.ui.components.ChapterItemRow
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SmoothProgressBar
import com.example.ui.components.SubjectEditorDialog
import com.example.ui.components.SubjectProgressCard
import com.example.ui.components.formatPercent
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.SubjectAccents

private enum class ChapterStatusFilter { ALL, PENDING, COMPLETED }

@Composable
fun SubjectsScreen(
    subjectSummaries: List<SubjectProgressSummary>,
    selectedSubjectId: Long?,
    onSelectSubject: (Long?) -> Unit,
    onAddSubject: (String, String, (String?) -> Unit) -> Unit,
    onUpdateSubject: (SubjectEntity, String, String, (String?) -> Unit) -> Unit,
    onDeleteSubject: (SubjectEntity) -> Unit,
    onAddChapter: (Long, Int, String, (String?) -> Unit) -> Unit,
    onUpdateChapter: (ChapterEntity, String, Int, (String?) -> Unit) -> Unit,
    onDeleteChapter: (ChapterEntity) -> Unit,
    onToggleChapter: (ChapterEntity, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddSubjectDialog by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<SubjectEntity?>(null) }
    var deletingSubject by remember { mutableStateOf<SubjectEntity?>(null) }

    val selectedSummary = remember(subjectSummaries, selectedSubjectId) {
        subjectSummaries.firstOrNull { it.subject.id == selectedSubjectId }
    }

    if (selectedSummary != null) {
        BackHandler { onSelectSubject(null) }
    }

    if (showAddSubjectDialog) {
        SubjectEditorDialog(
            onSave = onAddSubject,
            onDismiss = { showAddSubjectDialog = false }
        )
    }

    editingSubject?.let { subject ->
        SubjectEditorDialog(
            initialSubject = subject,
            onSave = { name, colorKey, onErr ->
                onUpdateSubject(subject, name, colorKey, onErr)
            },
            onDismiss = { editingSubject = null }
        )
    }

    deletingSubject?.let { subject ->
        ConfirmActionDialog(
            title = "Delete Subject",
            message = "Delete \"${subject.name}\" and all of its chapters? This action cannot be undone.",
            onConfirm = {
                onDeleteSubject(subject)
                if (selectedSubjectId == subject.id) onSelectSubject(null)
                deletingSubject = null
            },
            onDismiss = { deletingSubject = null }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        if (selectedSummary == null) {
            SubjectListView(
                subjectSummaries = subjectSummaries,
                onSelectSubject = { onSelectSubject(it) },
                onAddSubjectClick = { showAddSubjectDialog = true },
                onEditSubject = { editingSubject = it },
                onDeleteSubject = { deletingSubject = it }
            )
        } else {
            SubjectDetailView(
                summary = selectedSummary,
                onBack = { onSelectSubject(null) },
                onEditSubject = { editingSubject = selectedSummary.subject },
                onDeleteSubject = { deletingSubject = selectedSummary.subject },
                onAddChapter = onAddChapter,
                onUpdateChapter = onUpdateChapter,
                onDeleteChapter = onDeleteChapter,
                onToggleChapter = onToggleChapter
            )
        }
    }
}

@Composable
private fun SubjectListView(
    subjectSummaries: List<SubjectProgressSummary>,
    onSelectSubject: (Long) -> Unit,
    onAddSubjectClick: () -> Unit,
    onEditSubject: (SubjectEntity) -> Unit,
    onDeleteSubject: (SubjectEntity) -> Unit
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
                        text = "Subjects & Syllabus",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Tap a subject to manage 1st & 2nd Paper chapters",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onAddSubjectClick,
                    modifier = Modifier.testTag("add_subject_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Subject")
                }
            }
        }

        if (subjectSummaries.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.Book,
                    title = "No Subjects Yet",
                    subtitle = "Add your HSC Science subjects and chapters to track your progress.",
                    actionLabel = "Add Subject",
                    onAction = onAddSubjectClick
                )
            }
        } else {
            items(
                items = subjectSummaries,
                key = { "sub_list_${it.subject.id}" }
            ) { summary ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SubjectProgressCard(
                        summary = summary,
                        onClick = { onSelectSubject(summary.subject.id) }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(
                            onClick = { onEditSubject(summary.subject) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("edit_subject_${summary.subject.id}")
                        ) {
                            Icon(
                                Icons.Outlined.Edit,
                                contentDescription = "Edit ${summary.subject.name}",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { onDeleteSubject(summary.subject) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("delete_subject_${summary.subject.id}")
                        ) {
                            Icon(
                                Icons.Outlined.Delete,
                                contentDescription = "Delete ${summary.subject.name}",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectDetailView(
    summary: SubjectProgressSummary,
    onBack: () -> Unit,
    onEditSubject: () -> Unit,
    onDeleteSubject: () -> Unit,
    onAddChapter: (Long, Int, String, (String?) -> Unit) -> Unit,
    onUpdateChapter: (ChapterEntity, String, Int, (String?) -> Unit) -> Unit,
    onDeleteChapter: (ChapterEntity) -> Unit,
    onToggleChapter: (ChapterEntity, Boolean) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val accent = SubjectAccents.colorFor(summary.subject.colorKey, isDark)

    var selectedPaperTab by remember(summary.subject.id) { mutableIntStateOf(0) } // 0 = All, 1 = 1st Paper, 2 = 2nd Paper
    var statusFilter by remember(summary.subject.id) { mutableStateOf(ChapterStatusFilter.ALL) }
    var searchQuery by remember(summary.subject.id) { mutableStateOf("") }

    var showAddChapterDialog by remember { mutableStateOf(false) }
    var editingChapter by remember { mutableStateOf<ChapterEntity?>(null) }
    var deletingChapter by remember { mutableStateOf<ChapterEntity?>(null) }

    if (showAddChapterDialog) {
        ChapterEditorDialog(
            subjectName = summary.subject.name,
            defaultPaper = if (selectedPaperTab == 2) 2 else 1,
            onSave = { title, paperNum, onErr ->
                onAddChapter(summary.subject.id, paperNum, title, onErr)
            },
            onDismiss = { showAddChapterDialog = false }
        )
    }

    editingChapter?.let { ch ->
        ChapterEditorDialog(
            subjectName = summary.subject.name,
            defaultPaper = ch.paperNumber,
            initialChapter = ch,
            onSave = { title, paperNum, onErr ->
                onUpdateChapter(ch, title, paperNum, onErr)
            },
            onDismiss = { editingChapter = null }
        )
    }

    deletingChapter?.let { ch ->
        ConfirmActionDialog(
            title = "Delete Chapter",
            message = "Delete chapter \"${ch.title}\"? It will also be removed from any linked missions.",
            onConfirm = {
                onDeleteChapter(ch)
                deletingChapter = null
            },
            onDismiss = { deletingChapter = null }
        )
    }

    val filterChapters: (List<ChapterEntity>) -> List<ChapterEntity> = { list ->
        list.filter { ch ->
            val matchesQuery = searchQuery.isBlank() ||
                ch.title.contains(searchQuery.trim(), ignoreCase = true)
            val matchesStatus = when (statusFilter) {
                ChapterStatusFilter.ALL -> true
                ChapterStatusFilter.PENDING -> !ch.isCompleted
                ChapterStatusFilter.COMPLETED -> ch.isCompleted
            }
            matchesQuery && matchesStatus
        }
    }

    val p1Filtered = remember(summary.paper1.chapters, searchQuery, statusFilter) {
        filterChapters(summary.paper1.chapters)
    }
    val p2Filtered = remember(summary.paper2.chapters, searchQuery, statusFilter) {
        filterChapters(summary.paper2.chapters)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .testTag("subject_detail_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("subject_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to subjects"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary.subject.name,
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${summary.completedChapters}/${summary.totalChapters} chapters · ${formatPercent(summary.percentage)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onEditSubject) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit subject")
                }
                IconButton(onClick = onDeleteSubject) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = "Delete subject",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
                Button(
                    onClick = { showAddChapterDialog = true },
                    modifier = Modifier.testTag("add_chapter_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Chapter")
                }
            }
        }

        // Paper Progress Overview Card
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "1st Paper · ${summary.paper1.completed}/${summary.paper1.total}",
                                style = MaterialTheme.typography.labelMedium
                            )
                            SmoothProgressBar(
                                progress = summary.paper1.percentage / 100f,
                                color = accent,
                                height = 7.dp
                            )
                            Text(
                                text = formatPercent(summary.paper1.percentage),
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "2nd Paper · ${summary.paper2.completed}/${summary.paper2.total}",
                                style = MaterialTheme.typography.labelMedium
                            )
                            SmoothProgressBar(
                                progress = summary.paper2.percentage / 100f,
                                color = accent,
                                height = 7.dp
                            )
                            Text(
                                text = formatPercent(summary.paper2.percentage),
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                        }
                    }
                }
            }
        }

        // Search & Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search chapters (বাংলা / English)...") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chapter_search_input")
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf(0 to "All Papers", 1 to "1st Paper", 2 to "2nd Paper").forEachIndexed { idx, (tab, label) ->
                        SegmentedButton(
                            selected = selectedPaperTab == tab,
                            onClick = { selectedPaperTab = tab },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3)
                        ) {
                            Text(label, maxLines = 1)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = statusFilter == ChapterStatusFilter.ALL,
                        onClick = { statusFilter = ChapterStatusFilter.ALL },
                        label = { Text("All") }
                    )
                    FilterChip(
                        selected = statusFilter == ChapterStatusFilter.PENDING,
                        onClick = { statusFilter = ChapterStatusFilter.PENDING },
                        label = { Text("Remaining") }
                    )
                    FilterChip(
                        selected = statusFilter == ChapterStatusFilter.COMPLETED,
                        onClick = { statusFilter = ChapterStatusFilter.COMPLETED },
                        label = { Text("Completed") }
                    )
                }
            }
        }

        // Paper 1 Section
        if (selectedPaperTab == 0 || selectedPaperTab == 1) {
            item {
                PaperSectionHeader(
                    title = "1st Paper",
                    completed = summary.paper1.completed,
                    total = summary.paper1.total,
                    percentage = summary.paper1.percentage,
                    accentColor = accent
                )
            }
            if (p1Filtered.isEmpty()) {
                item {
                    Text(
                        text = "No matching chapters in 1st Paper.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            } else {
                items(
                    items = p1Filtered,
                    key = { "ch_${it.id}" }
                ) { chapter ->
                    ChapterItemRow(
                        chapter = chapter,
                        accentColor = accent,
                        onToggle = { checked -> onToggleChapter(chapter, checked) },
                        onEdit = { editingChapter = chapter },
                        onDelete = { deletingChapter = chapter }
                    )
                }
            }
        }

        // Paper 2 Section
        if (selectedPaperTab == 0 || selectedPaperTab == 2) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                PaperSectionHeader(
                    title = "2nd Paper",
                    completed = summary.paper2.completed,
                    total = summary.paper2.total,
                    percentage = summary.paper2.percentage,
                    accentColor = accent
                )
            }
            if (p2Filtered.isEmpty()) {
                item {
                    Text(
                        text = "No matching chapters in 2nd Paper.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            } else {
                items(
                    items = p2Filtered,
                    key = { "ch_${it.id}" }
                ) { chapter ->
                    ChapterItemRow(
                        chapter = chapter,
                        accentColor = accent,
                        onToggle = { checked -> onToggleChapter(chapter, checked) },
                        onEdit = { editingChapter = chapter },
                        onDelete = { deletingChapter = chapter }
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun PaperSectionHeader(
    title: String,
    completed: Int,
    total: Int,
    percentage: Float,
    accentColor: androidx.compose.ui.graphics.Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Surface(
            color = accentColor.copy(alpha = 0.14f),
            shape = RoundedCornerShape(6.dp)
        ) {
            Text(
                text = "$completed/$total · ${formatPercent(percentage)}",
                style = MaterialTheme.typography.labelMedium,
                color = accentColor,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}
