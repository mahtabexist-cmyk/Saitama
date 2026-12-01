package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.DateUtils
import com.example.domain.StudyLabSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val EXAM_SUBJECT_OPTIONS = listOf(
    "Physics 1st",
    "Physics 2nd",
    "Chemistry 1st",
    "Chemistry 2nd",
    "Math 1st",
    "Math 2nd",
    "Biology 1st",
    "Biology 2nd",
    "Bangla / English",
    "ICT",
    "Other"
)

private val WEAK_TOPIC_SUBJECT_OPTIONS = listOf(
    "Physics",
    "Chemistry",
    "Mathematics",
    "Biology",
    "Bangla / English",
    "ICT"
)

@Composable
fun ExamMarksTrackerCard(
    studyLab: StudyLabSummary,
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
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var examName by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf(EXAM_SUBJECT_OPTIONS.first()) }
    var subjectMenuExpanded by remember { mutableStateOf(false) }
    var examDateEpochDay by remember { mutableLongStateOf(DateUtils.todayEpochDay()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var obtainedText by remember { mutableStateOf("") }
    var totalText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val csv = onExportExamResultsCsv()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(csv.toByteArray(Charsets.UTF_8))
                        } ?: throw IllegalStateException("Unable to open CSV file.")
                    }
                    onShowMessage("CSV এক্সপোর্ট সম্পন্ন হয়েছে।")
                } catch (e: Exception) {
                    onShowMessage("CSV export failed: ${e.message}")
                }
            }
        }
    }

    if (showDatePicker) {
        StudyDatePickerDialog(
            initialEpochDay = examDateEpochDay,
            title = "Select Exam Date",
            onDateSelected = { examDateEpochDay = it },
            onDismiss = { showDatePicker = false }
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("exam_marks_tracker_card"),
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
                        imageVector = Icons.Outlined.Assessment,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "Exam & Marks Tracker",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (studyLab.examResults.isEmpty()) "মডেল টেস্ট ও কলেজ পরীক্ষার নম্বর"
                            else "Overall Avg: ${String.format(Locale.US, "%.1f%%", studyLab.overallExamAveragePercent)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            OutlinedTextField(
                value = examName,
                onValueChange = {
                    examName = it
                    errorMsg = null
                },
                label = { Text("Exam / Test Name") },
                placeholder = { Text("যেমন: Physics Chapter 2 CQ Test") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("exam_name_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { subjectMenuExpanded = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("exam_subject_dropdown_button")
                    ) {
                        Text(
                            text = selectedSubject,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = "Choose subject")
                    }
                    DropdownMenu(
                        expanded = subjectMenuExpanded,
                        onDismissRequest = { subjectMenuExpanded = false }
                    ) {
                        EXAM_SUBJECT_OPTIONS.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    selectedSubject = option
                                    subjectMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(DateUtils.formatShortDate(examDateEpochDay), maxLines = 1)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = obtainedText,
                    onValueChange = {
                        obtainedText = it
                        errorMsg = null
                    },
                    label = { Text("Obtained") },
                    placeholder = { Text("42") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("exam_obtained_input")
                )
                OutlinedTextField(
                    value = totalText,
                    onValueChange = {
                        totalText = it
                        errorMsg = null
                    },
                    label = { Text("Total") },
                    placeholder = { Text("50") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("exam_total_input")
                )
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val obtained = obtainedText.trim().replace(',', '.').toDoubleOrNull()
                    val total = totalText.trim().replace(',', '.').toDoubleOrNull()
                    when {
                        examName.isBlank() -> errorMsg = "পরীক্ষার নাম লিখো"
                        obtained == null || total == null || !obtained.isFinite() || !total.isFinite() || total <= 0.0 ->
                            errorMsg = "সঠিক প্রাপ্ত নম্বর ও মোট নম্বর দাও"
                        obtained < 0.0 || obtained > total ->
                            errorMsg = "প্রাপ্ত নম্বর ০ থেকে মোট নম্বরের মধ্যে হতে হবে"
                        else -> onAddExamResult(
                            examName.trim(),
                            selectedSubject,
                            examDateEpochDay,
                            obtained,
                            total
                        ) { err ->
                            if (err != null) {
                                errorMsg = err
                            } else {
                                examName = ""
                                obtainedText = ""
                                totalText = ""
                                errorMsg = null
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_exam_result_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Save Exam Result")
            }

            if (studyLab.subjectExamAverages.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = "Subject-wise Average",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                studyLab.subjectExamAverages.forEach { avg ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${avg.subject} (${avg.testCount})",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                text = String.format(Locale.US, "%.1f%%", avg.averagePercent),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        SmoothProgressBar(
                            progress = (avg.averagePercent / 100f).coerceIn(0f, 1f),
                            height = 6.dp
                        )
                    }
                }
            }

            if (studyLab.examResults.isNotEmpty()) {
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val dateStr = DateUtils.formatEpochDay(DateUtils.todayEpochDay(), "yyyy-MM-dd")
                            csvExportLauncher.launch("hsc_exam_results_$dateStr.csv")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_exam_csv_button")
                    ) {
                        Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Export CSV")
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val csv = onExportExamResultsCsv()
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                if (clipboard != null) {
                                    clipboard.setPrimaryClip(ClipData.newPlainText("Exam Marks CSV", csv))
                                    onShowMessage("CSV ডেটা Clipboard-এ কপি হয়েছে।")
                                } else {
                                    onShowMessage("Clipboard unavailable on this device.")
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Copy CSV")
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    studyLab.examResults.forEach { result ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("exam_result_row_${result.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = result.examName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${result.subject} • ${DateUtils.formatShortDate(result.examDateEpochDay)} • ${result.obtainedMarks}/${result.totalMarks}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "%.1f%%", result.percentage),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteExamResult(result.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        Icons.Outlined.Delete,
                                        contentDescription = "Delete exam result",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WeakTopicNotebookCard(
    studyLab: StudyLabSummary,
    onAddWeakTopic: (subject: String, topicTitle: String, problemNote: String, onDone: (String?) -> Unit) -> Unit,
    onToggleWeakTopic: (id: Long, resolved: Boolean) -> Unit,
    onDeleteWeakTopic: (id: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSubject by remember { mutableStateOf(WEAK_TOPIC_SUBJECT_OPTIONS.first()) }
    var subjectMenuExpanded by remember { mutableStateOf(false) }
    var topicTitle by remember { mutableStateOf("") }
    var problemNote by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("weak_topic_notebook_card"),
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
                    imageVector = Icons.Outlined.EditNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary
                )
                Column {
                    Text(
                        text = "Weak Topic & Mistake Notebook",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "যে টপিক বা অঙ্কে ভুল হচ্ছে তা এখানে নোট রাখো",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Box {
                OutlinedButton(
                    onClick = { subjectMenuExpanded = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(selectedSubject, modifier = Modifier.weight(1f))
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = "Choose subject")
                }
                DropdownMenu(
                    expanded = subjectMenuExpanded,
                    onDismissRequest = { subjectMenuExpanded = false }
                ) {
                    WEAK_TOPIC_SUBJECT_OPTIONS.forEach { sub ->
                        DropdownMenuItem(
                            text = { Text(sub) },
                            onClick = {
                                selectedSubject = sub
                                subjectMenuExpanded = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = topicTitle,
                onValueChange = {
                    topicTitle = it
                    errorMsg = null
                },
                label = { Text("Weak Topic / Mistake") },
                placeholder = { Text("যেমন: জৈব রসায়নের বিক্রিয়া মেকানিজম") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("weak_topic_title_input")
            )

            OutlinedTextField(
                value = problemNote,
                onValueChange = { problemNote = it },
                label = { Text("Problem Note (Optional)") },
                placeholder = { Text("কোন সূত্র বা ধারণাটা বারবার ভুল হচ্ছে...") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    if (topicTitle.isBlank()) {
                        errorMsg = "টপিকের নাম লিখো"
                    } else {
                        onAddWeakTopic(selectedSubject, topicTitle.trim(), problemNote.trim()) { err ->
                            if (err != null) {
                                errorMsg = err
                            } else {
                                topicTitle = ""
                                problemNote = ""
                                errorMsg = null
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_weak_topic_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Add to Notebook")
            }

            if (studyLab.weakTopics.isNotEmpty()) {
                HorizontalDivider()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    studyLab.weakTopics.forEach { topic ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (topic.isResolved) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .clickable { onToggleWeakTopic(topic.id, !topic.isResolved) }
                                .testTag("weak_topic_row_${topic.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = topic.isResolved,
                                    onCheckedChange = { onToggleWeakTopic(topic.id, it) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = topic.topicTitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        textDecoration = if (topic.isResolved) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                    Text(
                                        text = buildString {
                                            append(topic.subject)
                                            if (topic.problemNote.isNotBlank()) {
                                                append(" • ")
                                                append(topic.problemNote)
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteWeakTopic(topic.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        Icons.Outlined.Delete,
                                        contentDescription = "Delete weak topic",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
