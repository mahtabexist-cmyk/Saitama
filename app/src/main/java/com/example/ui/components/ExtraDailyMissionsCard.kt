package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AddTask
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ExtraMissionEntity
import com.example.domain.DateUtils
import com.example.domain.RoutineSummary

private val EXTRA_MISSION_PRESETS = listOf(
    "+ বাংলা" to "বাংলা ১ম/২য় পত্র — ১টি গদ্য/পদ্য ও ব্যাকরণ প্র্যাকটিস",
    "+ English" to "English 1st/2nd Paper — Grammar & Passage Practice",
    "+ ICT" to "ICT অধ্যায় রিভিশন + বোর্ড CQ প্র্যাকটিস",
    "+ বোর্ড CQ" to "আজকের মূল অধ্যায়ের ২টি বোর্ড CQ সলভ"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExtraDailyMissionsCard(
    routine: RoutineSummary,
    onAddExtraMission: (dayIndex: Int, title: String) -> Unit,
    onToggleExtraMission: (id: Long, isDone: Boolean) -> Unit,
    onDeleteExtraMission: (id: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var missionInput by remember { mutableStateOf("") }
    val activeDayIndex = routine.activeDaySpec.dayIndex
    val dayLabel = "Day ${DateUtils.toBnNum(routine.activeDaySpec.dayNumber)} • ${DateUtils.formatBnDate(routine.activeDayDateEpoch)}"
    val list = routine.activeDayExtraMissions
    val doneCount = list.count { it.isDone }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("extra_daily_missions_card"),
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
                        imageVector = Icons.Outlined.AddTask,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Extra Daily Missions",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$dayLabel (${routine.activeDaySpec.chapterTitle})",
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
                        text = "${DateUtils.toBnNum(doneCount)}/${DateUtils.toBnNum(list.size)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                EXTRA_MISSION_PRESETS.forEachIndexed { idx, (chipLabel, presetTitle) ->
                    AssistChip(
                        onClick = { onAddExtraMission(activeDayIndex, presetTitle) },
                        label = { Text(chipLabel, style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.testTag("extra_preset_chip_$idx")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = missionInput,
                    onValueChange = { missionInput = it },
                    placeholder = { Text("বাংলা / English / ICT / বোর্ড CQ...") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("extra_mission_input")
                )
                Button(
                    onClick = {
                        val trimmed = missionInput.trim()
                        if (trimmed.isNotEmpty()) {
                            onAddExtraMission(activeDayIndex, trimmed)
                            missionInput = ""
                        }
                    },
                    enabled = missionInput.isNotBlank(),
                    modifier = Modifier.testTag("add_extra_mission_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("যোগ")
                }
            }

            if (list.isEmpty()) {
                Text(
                    text = "আজকের জন্য কোনো Extra Mission যোগ করা হয়নি — উপরের quick chip বা ফর্ম ব্যবহার করো।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    list.forEach { item ->
                        ExtraMissionItemRow(
                            item = item,
                            onToggle = { checked -> onToggleExtraMission(item.id, checked) },
                            onDelete = { onDeleteExtraMission(item.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtraMissionItemRow(
    item: ExtraMissionEntity,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable { onToggle(!item.isDone) }
            .testTag("extra_mission_row_${item.id}"),
        shape = MaterialTheme.shapes.small,
        color = if (item.isDone) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = item.isDone,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag("extra_mission_check_${item.id}")
            )
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (item.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("extra_mission_delete_${item.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Delete extra mission",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
