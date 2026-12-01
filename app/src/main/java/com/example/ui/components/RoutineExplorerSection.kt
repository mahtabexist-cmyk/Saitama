package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.DateUtils
import com.example.domain.Master154Routine
import com.example.domain.RoutineBlockSpec
import com.example.domain.RoutineDaySpec
import com.example.domain.RoutineSummary
import com.example.domain.StudyCalculations

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoutineExplorerSection(
    routine: RoutineSummary,
    onSelectDayAndOpenToday: (Int) -> Unit,
    onToggleDayComplete: (Int) -> Unit,
    onJumpToChapter: (String) -> Unit,
    onJumpToDayNumber: (Int) -> Unit,
    headerContent: @Composable () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf("ALL") }
    var dayJumpText by remember { mutableStateOf("") }
    var showChapterDropdown by remember { mutableStateOf(false) }

    val filteredBlocks = remember(searchQuery, activeFilter) {
        val q = searchQuery.trim()
        Master154Routine.MASTER_CHAPTERS.filter { block ->
            val matchesFilter = activeFilter == "ALL" ||
                block.subject == activeFilter ||
                block.part == activeFilter
            val matchesQuery = q.isEmpty() ||
                block.title.contains(q, ignoreCase = true) ||
                block.subject.contains(q, ignoreCase = true) ||
                block.num.toString().contains(q)
            matchesFilter && matchesQuery
        }
    }

    if (showChapterDropdown) {
        AlertDialog(
            onDismissRequest = { showChapterDropdown = false },
            modifier = Modifier.testTag("routine_chapter_jump_dialog"),
            title = { Text("অধ্যায় নির্বাচন করুন (১–৫৪)") },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                ) {
                    items(
                        items = Master154Routine.MASTER_CHAPTERS,
                        key = { "jump_ch_${it.id}" }
                    ) { block ->
                        val prefix = if (block.part != "Revision") "#${DateUtils.toBnNum(block.num)} " else ""
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showChapterDropdown = false
                                    onJumpToChapter(block.id)
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "$prefix${block.title}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = block.subject,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showChapterDropdown = false }) {
                    Text("Close")
                }
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .testTag("routine_explorer_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { headerContent() }

            // Quick Search, Chapter Jump, Day Jump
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
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("অধ্যায় খুঁজুন (যেমন: জৈব, ভেক্টর)...") },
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
                                .testTag("routine_search_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { showChapterDropdown = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("routine_chapter_jump_button")
                            ) {
                                Text(
                                    text = "সরাসরি অধ্যায় (১–৫৪)",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                            }

                            OutlinedTextField(
                                value = dayJumpText,
                                onValueChange = { input -> dayJumpText = input.filter { it.isDigit() } },
                                placeholder = { Text("Day 1-154") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .width(116.dp)
                                    .testTag("routine_day_jump_input")
                            )
                            Button(
                                onClick = {
                                    val num = dayJumpText.toIntOrNull() ?: 0
                                    onJumpToDayNumber(num)
                                    dayJumpText = ""
                                },
                                modifier = Modifier.testTag("routine_day_jump_go")
                            ) {
                                Text("যান")
                            }
                        }
                    }
                }
            }

            // Filter Pills
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Master154Routine.SUBJECT_FILTERS.forEach { filter ->
                        FilterChip(
                            selected = activeFilter == filter.id,
                            onClick = { activeFilter = filter.id },
                            label = { Text(filter.label, maxLines = 1) }
                        )
                    }
                }
            }

            if (filteredBlocks.isEmpty()) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "কোনো অধ্যায় খুঁজে পাওয়া যায়নি। অন্য নাম দিয়ে সার্চ করুন বা ফিল্টার পরিবর্তন করুন।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(
                    items = filteredBlocks,
                    key = { "routine_block_${it.id}" }
                ) { block ->
                    val blockDays = Master154Routine.DAYS_BY_CHAPTER_ID[block.id].orEmpty()
                    RoutineChapterBlockCard(
                        block = block,
                        days = blockDays,
                        routine = routine,
                        onSelectDay = onSelectDayAndOpenToday,
                        onToggleDayComplete = onToggleDayComplete
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineChapterBlockCard(
    block: RoutineBlockSpec,
    days: List<RoutineDaySpec>,
    routine: RoutineSummary,
    onSelectDay: (Int) -> Unit,
    onToggleDayComplete: (Int) -> Unit
) {
    if (days.isEmpty()) return
    val startEpoch = StudyCalculations.shiftedEpochDay(
        days.first().dayIndex, routine.routineStartEpochDay, routine.shiftDays
    )
    val endEpoch = StudyCalculations.shiftedEpochDay(
        days.last().dayIndex, routine.routineStartEpochDay, routine.shiftDays
    )
    val dateRange = if (block.days == 1) {
        DateUtils.formatBnDate(startEpoch)
    } else {
        "${DateUtils.formatBnDate(startEpoch)} – ${DateUtils.formatBnDate(endEpoch)}"
    }
    val completedCount = days.count { routine.dayStatesMap[it.dayIndex]?.isCompleted == true }
    val allDone = completedCount == days.size

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (allDone) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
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
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = block.subject,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = "$dateRange (${DateUtils.toBnNum(block.days)} দিন)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    val prefix = if (block.part != "Revision") "#${DateUtils.toBnNum(block.num)} " else ""
                    Text(
                        text = "$prefix${block.title}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Surface(
                    color = if (allDone) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${DateUtils.toBnNum(completedCount)}/${DateUtils.toBnNum(block.days)} দিন",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (allDone) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                days.forEach { d ->
                    val isDone = routine.dayStatesMap[d.dayIndex]?.isCompleted == true
                    val isSelected = d.dayIndex == routine.activeDaySpec.dayIndex
                    val hasExtra = routine.extraMissionsByDay[d.dayIndex]?.isNotEmpty() == true
                    val dateText = DateUtils.formatBnDate(
                        StudyCalculations.shiftedEpochDay(
                            d.dayIndex, routine.routineStartEpochDay, routine.shiftDays
                        )
                    )

                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectDay(d.dayIndex) }
                            .testTag("routine_day_pill_${d.dayNumber}"),
                        shape = RoundedCornerShape(10.dp),
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            isDone -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Day ${DateUtils.toBnNum(d.dayNumber)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (hasExtra) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.tertiary)
                                        )
                                    }
                                }
                                Text(
                                    text = "$dateText · ${DateUtils.toBnNum(d.chapterDayNum)}ম দিন",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(
                                        if (isDone) MaterialTheme.colorScheme.primary
                                        else Color.Transparent
                                    )
                                    .clickable { onToggleDayComplete(d.dayIndex) }
                                    .testTag("routine_day_check_${d.dayNumber}"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isDone) {
                                    Icon(
                                        Icons.Filled.Check,
                                        contentDescription = "Day ${d.dayNumber} completed",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Surface(
                                        modifier = Modifier.size(22.dp),
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline)
                                    ) {}
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
