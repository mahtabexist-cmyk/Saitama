package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BackupPayload
import com.example.data.local.ChapterEntity
import com.example.data.local.MissionWithChapters
import com.example.data.local.SubjectEntity
import com.example.data.local.SubjectWithChapters
import com.example.domain.DateUtils
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.SubjectAccents
import kotlin.math.ceil

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubjectEditorDialog(
    initialSubject: SubjectEntity? = null,
    onSave: (name: String, colorKey: String, onError: (String?) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialSubject?.name ?: "") }
    var colorKey by remember { mutableStateOf(initialSubject?.colorKey ?: "teal") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val isDark = LocalIsDarkTheme.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialSubject == null) "Add Subject" else "Edit Subject",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMessage = null
                    },
                    label = { Text("Subject Name") },
                    placeholder = { Text("e.g., ICT or English") },
                    singleLine = true,
                    isError = errorMessage != null,
                    supportingText = errorMessage?.let { msg -> { Text(msg) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subject_name_input")
                )

                Text(
                    text = "Accent Color",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SubjectAccents.options.forEach { option ->
                        val color = if (isDark) option.darkColor else option.lightColor
                        val selected = option.key == colorKey
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(color)
                                .then(
                                    if (selected) {
                                        Modifier.border(
                                            width = 3.dp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            shape = CircleShape
                                        )
                                    } else Modifier
                                )
                                .clickable { colorKey = option.key },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "${option.label} selected",
                                    tint = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(name, colorKey) { err ->
                        if (err != null) {
                            errorMessage = err
                        } else {
                            onDismiss()
                        }
                    }
                },
                modifier = Modifier.testTag("save_subject_button")
            ) {
                Text(if (initialSubject == null) "Add" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ChapterEditorDialog(
    subjectName: String,
    defaultPaper: Int,
    initialChapter: ChapterEntity? = null,
    onSave: (title: String, paperNumber: Int, onError: (String?) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(initialChapter?.title ?: "") }
    var paperNumber by remember { mutableIntStateOf(initialChapter?.paperNumber ?: defaultPaper) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialChapter == null) "Add Chapter ($subjectName)" else "Edit Chapter",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf(1 to "1st Paper", 2 to "2nd Paper").forEachIndexed { idx, (paper, label) ->
                        SegmentedButton(
                            selected = paperNumber == paper,
                            onClick = {
                                paperNumber = paper
                                errorMessage = null
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2)
                        ) {
                            Text(label)
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorMessage = null
                    },
                    label = { Text("Chapter Title (Bengali or English)") },
                    placeholder = { Text("e.g., তাপগতিবিদ্যা") },
                    singleLine = true,
                    isError = errorMessage != null,
                    supportingText = errorMessage?.let { msg -> { Text(msg) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chapter_title_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(title, paperNumber) { err ->
                        if (err != null) {
                            errorMessage = err
                        } else {
                            onDismiss()
                        }
                    }
                },
                modifier = Modifier.testTag("save_chapter_button")
            ) {
                Text(if (initialChapter == null) "Add Chapter" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MissionEditorDialog(
    subjectsWithChapters: List<SubjectWithChapters>,
    initialMission: MissionWithChapters? = null,
    onSave: (
        missionId: Long?,
        title: String,
        startEpochDay: Long,
        endEpochDay: Long,
        targetCount: Int,
        dailyTarget: Int,
        chapterIds: List<Long>,
        onError: (String?) -> Unit
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val today = remember { DateUtils.todayEpochDay() }
    var title by remember { mutableStateOf(initialMission?.mission?.title ?: "") }
    var startEpochDay by remember { mutableStateOf(initialMission?.mission?.startEpochDay ?: today) }
    var endEpochDay by remember { mutableStateOf(initialMission?.mission?.endEpochDay ?: (today + 6L)) }
    val selectedChapterIds = remember {
        mutableStateListOf<Long>().apply {
            initialMission?.chapters?.forEach { add(it.id) }
        }
    }
    var dailyTargetText by remember {
        mutableStateOf((initialMission?.mission?.dailyTargetCount ?: 2).toString())
    }
    var filterSubjectId by remember { mutableStateOf<Long?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }

    val durationDays = (endEpochDay - startEpochDay + 1).coerceAtLeast(1).toInt()
    val suggestedDaily = if (selectedChapterIds.isNotEmpty()) {
        ceil(selectedChapterIds.size.toDouble() / durationDays.toDouble()).toInt().coerceAtLeast(1)
    } else {
        1
    }

    if (showStartPicker) {
        StudyDatePickerDialog(
            initialEpochDay = startEpochDay,
            title = "Mission Start Date",
            onDateSelected = { newStart ->
                startEpochDay = newStart
                if (endEpochDay < newStart) endEpochDay = newStart
            },
            onDismiss = { showStartPicker = false }
        )
    }

    if (showEndPicker) {
        StudyDatePickerDialog(
            initialEpochDay = endEpochDay,
            title = "Mission Deadline",
            onDateSelected = { newEnd ->
                endEpochDay = newEnd
            },
            onDismiss = { showEndPicker = false }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialMission == null) "Create Study Mission" else "Edit Mission",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorMessage = null
                    },
                    label = { Text("Mission Title") },
                    placeholder = { Text("e.g., Physics Comeback") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mission_title_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showStartPicker = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Outlined.CalendarToday,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(DateUtils.formatShortDate(startEpochDay), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { showEndPicker = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Outlined.CalendarToday,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(DateUtils.formatShortDate(endEpochDay), maxLines = 1)
                    }
                }

                Text(
                    text = "Duration: $durationDays ${if (durationDays == 1) "day" else "days"} · Selected: ${selectedChapterIds.size} chapters",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = dailyTargetText,
                        onValueChange = { input ->
                            dailyTargetText = input.filter { it.isDigit() }
                            errorMessage = null
                        },
                        label = { Text("Daily Target (ch/day)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("mission_daily_target_input")
                    )
                    TextButton(
                        onClick = { dailyTargetText = suggestedDaily.toString() }
                    ) {
                        Text("Auto ($suggestedDaily/d)")
                    }
                }

                HorizontalDivider()

                Text(
                    text = "Select Subjects & Chapters",
                    style = MaterialTheme.typography.labelLarge
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = filterSubjectId == null,
                        onClick = { filterSubjectId = null },
                        label = { Text("All") }
                    )
                    subjectsWithChapters.forEach { swc ->
                        FilterChip(
                            selected = filterSubjectId == swc.subject.id,
                            onClick = { filterSubjectId = swc.subject.id },
                            label = { Text(swc.subject.name, maxLines = 1) }
                        )
                    }
                }

                val filteredSubjects = if (filterSubjectId == null) {
                    subjectsWithChapters
                } else {
                    subjectsWithChapters.filter { it.subject.id == filterSubjectId }
                }

                filteredSubjects.forEach { swc ->
                    val subjectChapterIds = swc.chapters.map { it.id }
                    val allSelected = subjectChapterIds.isNotEmpty() &&
                        subjectChapterIds.all { it in selectedChapterIds }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = swc.subject.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (subjectChapterIds.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    if (allSelected) {
                                        selectedChapterIds.removeAll(subjectChapterIds.toSet())
                                    } else {
                                        subjectChapterIds.forEach { id ->
                                            if (id !in selectedChapterIds) selectedChapterIds.add(id)
                                        }
                                    }
                                    errorMessage = null
                                }
                            ) {
                                Text(if (allSelected) "Clear" else "Select All")
                            }
                        }
                    }

                    swc.chapters.forEach { ch ->
                        val checked = ch.id in selectedChapterIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .clickable {
                                    if (checked) selectedChapterIds.remove(ch.id)
                                    else selectedChapterIds.add(ch.id)
                                    errorMessage = null
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    if (isChecked) {
                                        if (ch.id !in selectedChapterIds) selectedChapterIds.add(ch.id)
                                    } else {
                                        selectedChapterIds.remove(ch.id)
                                    }
                                    errorMessage = null
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ch.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${if (ch.paperNumber == 1) "1st" else "2nd"} Paper" +
                                        if (ch.isCompleted) " · Already Done" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (errorMessage != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage!!,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val daily = dailyTargetText.toIntOrNull()?.coerceAtLeast(1) ?: suggestedDaily
                    val targetCount = selectedChapterIds.size.coerceAtLeast(1)
                    onSave(
                        initialMission?.mission?.id,
                        title,
                        startEpochDay,
                        endEpochDay,
                        targetCount,
                        daily,
                        selectedChapterIds.toList()
                    ) { err ->
                        if (err != null) {
                            errorMessage = err
                        } else {
                            onDismiss()
                        }
                    }
                },
                modifier = Modifier.testTag("save_mission_button")
            ) {
                Text(if (initialMission == null) "Create Mission" else "Save Mission")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun JsonPasteImportDialog(
    onValidate: (String) -> BackupPayload?,
    validationErrorProvider: (String) -> String?,
    onConfirmRestore: (BackupPayload) -> Unit,
    onDismiss: () -> Unit
) {
    var jsonInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var validatedPayload by remember { mutableStateOf<BackupPayload?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Paste JSON Backup", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = jsonInput,
                    onValueChange = {
                        jsonInput = it
                        errorMsg = null
                        validatedPayload = null
                    },
                    label = { Text("Backup JSON") },
                    placeholder = { Text("Paste exported JSON content here...") },
                    minLines = 5,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("paste_json_input")
                )

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                validatedPayload?.let { payload ->
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "Valid Backup Ready to Restore",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${payload.subjects.size} subjects · ${payload.totalChaptersCount} chapters · ${payload.missions.size} missions",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (validatedPayload == null) {
                Button(
                    onClick = {
                        val payload = onValidate(jsonInput)
                        if (payload != null) {
                            validatedPayload = payload
                            errorMsg = null
                        } else {
                            errorMsg = validationErrorProvider(jsonInput) ?: "Invalid backup JSON."
                        }
                    },
                    modifier = Modifier.testTag("validate_json_button")
                ) {
                    Text("Validate")
                }
            } else {
                Button(
                    onClick = {
                        onConfirmRestore(validatedPayload!!)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("restore_json_button")
                ) {
                    Text("Restore Now")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
