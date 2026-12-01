package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.DateUtils
import com.example.domain.HeatmapCell
import com.example.domain.ProgressionBucket
import com.example.domain.ProgressionTimeframe
import com.example.domain.StudyReportSummary
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProgressionReportCard(
    studyReport: StudyReportSummary,
    onExportCsv: suspend () -> String,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var timeframe by remember { mutableStateOf(ProgressionTimeframe.DAILY) }
    val buckets = remember(studyReport, timeframe) {
        when (timeframe) {
            ProgressionTimeframe.DAILY -> studyReport.dailyBuckets
            ProgressionTimeframe.WEEKLY -> studyReport.weeklyBuckets
            ProgressionTimeframe.MONTHLY -> studyReport.monthlyBuckets
        }
    }
    var selectedBarIndex by remember(timeframe, buckets.size) {
        mutableIntStateOf((buckets.size - 1).coerceAtLeast(0))
    }
    val selectedBucket: ProgressionBucket? = buckets.getOrNull(selectedBarIndex)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("progression_report_card"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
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
                        imageVector = Icons.Outlined.BarChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = "Study Progression & Report Center",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Daily, Weekly ও Monthly Pomodoro + Video Class রিপোর্ট",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Summary KPI Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReportKpiBox(
                    title = "Today",
                    mainValue = DateUtils.formatHoursMinutes(studyReport.todayTotalSeconds),
                    subValue = "P ${studyReport.todayPomodoroSeconds / 60}m · Vid ${studyReport.todayOnlineSeconds / 60}m",
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                ReportKpiBox(
                    title = "This Week",
                    mainValue = DateUtils.formatHoursMinutes(studyReport.weekTotalSeconds),
                    subValue = "${DateUtils.toBnNum(studyReport.weekChaptersCompleted)} ch · ${DateUtils.toBnNum(studyReport.weekRevisionsCompleted)} rev",
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                ReportKpiBox(
                    title = "All Time",
                    mainValue = DateUtils.formatHoursMinutes(studyReport.allTimeTotalSeconds),
                    subValue = "${DateUtils.toBnNum(studyReport.allTimeChaptersCompleted)} chapters",
                    accent = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
            }

            // Daily / Weekly / Monthly Selector
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth()
            ) {
                val tabs = listOf(
                    ProgressionTimeframe.DAILY to "Daily (7D)" to "report_tab_daily",
                    ProgressionTimeframe.WEEKLY to "Weekly (8W)" to "report_tab_weekly",
                    ProgressionTimeframe.MONTHLY to "Monthly (6M)" to "report_tab_monthly"
                )
                tabs.forEachIndexed { idx, (pair, tag) ->
                    val (tf, label) = pair
                    SegmentedButton(
                        selected = timeframe == tf,
                        onClick = { timeframe = tf },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
                        modifier = Modifier.testTag(tag)
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Selected Bucket Inspection Strip
            selectedBucket?.let { bucket ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report_selected_bucket_pill")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = bucket.rangeLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Total ${DateUtils.formatHoursMinutes(bucket.totalStudySeconds)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Pomodoro: ${DateUtils.formatHoursMinutes(bucket.pomodoroSeconds)} · Video Class: ${DateUtils.formatHoursMinutes(bucket.onlineStudySeconds)} · Ch: ${DateUtils.toBnNum(bucket.chaptersCompleted)} · Rev: ${DateUtils.toBnNum(bucket.revisionsCompleted)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Stacked Bar Chart Canvas
            if (buckets.isNotEmpty()) {
                StackedStudyBarChart(
                    buckets = buckets,
                    selectedIndex = selectedBarIndex,
                    onSelectBar = { idx -> selectedBarIndex = idx }
                )
            }

            // Legend
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LegendChip(color = MaterialTheme.colorScheme.primary, label = "Pomodoro Focus")
                LegendChip(color = MaterialTheme.colorScheme.secondary, label = "Online Class Video")
                LegendChip(color = MaterialTheme.colorScheme.tertiary, label = "Chapters Done")
            }

            // 28-Day Consistency Heatmap
            if (studyReport.heatmap28Days.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "28-Day Study Consistency",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Less → More",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StudyHeatmapGrid(cells = studyReport.heatmap28Days)
                }
            }

            // CSV Report Export
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val csv = onExportCsv()
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        if (clipboard != null) {
                            clipboard.setPrimaryClip(ClipData.newPlainText("HSC Study Report CSV", csv))
                            onShowMessage("Daily Study Progression CSV Clipboard-এ কপি হয়েছে।")
                        } else {
                            onShowMessage("Clipboard unavailable on this device.")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("export_study_report_csv_button")
            ) {
                Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Export Daily Progression CSV")
            }
        }
    }
}

@Composable
private fun ReportKpiBox(
    title: String,
    mainValue: String,
    subValue: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = mainValue,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subValue,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StackedStudyBarChart(
    buckets: List<ProgressionBucket>,
    selectedIndex: Int,
    onSelectBar: (Int) -> Unit
) {
    val pomoColor = MaterialTheme.colorScheme.primary
    val onlineColor = MaterialTheme.colorScheme.secondary
    val chapterColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    val selectedBorderColor = MaterialTheme.colorScheme.onSurface

    val maxTotalSeconds = remember(buckets) {
        buckets.maxOfOrNull { it.totalStudySeconds }?.coerceAtLeast(1800L) ?: 1800L
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .pointerInput(buckets.size) {
                    detectTapGestures { offset ->
                        if (buckets.isNotEmpty() && size.width > 0) {
                            val idx = ((offset.x / size.width.toFloat()) * buckets.size)
                                .toInt()
                                .coerceIn(0, buckets.lastIndex)
                            onSelectBar(idx)
                        }
                    }
                }
                .testTag("progression_bar_canvas")
        ) {
            val count = buckets.size.coerceAtLeast(1)
            val slotWidth = size.width / count.toFloat()
            val barWidth = (slotWidth * 0.56f).coerceIn(10.dp.toPx(), 34.dp.toPx())
            val topPadding = 12.dp.toPx()
            val bottomPadding = 4.dp.toPx()
            val chartHeight = (size.height - topPadding - bottomPadding).coerceAtLeast(24.dp.toPx())

            // Horizontal reference lines (0%, 50%, 100%)
            listOf(0f, 0.5f, 1f).forEach { frac ->
                val y = topPadding + chartHeight * (1f - frac)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            buckets.forEachIndexed { idx, bucket ->
                val left = idx * slotWidth + (slotWidth - barWidth) / 2f
                val corner = CornerRadius(6.dp.toPx(), 6.dp.toPx())

                // Background subtle track bar
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, topPadding),
                    size = Size(barWidth, chartHeight),
                    cornerRadius = corner
                )

                val totalHeight = (bucket.totalStudySeconds.toFloat() / maxTotalSeconds.toFloat()) * chartHeight
                val pomoHeight = (bucket.pomodoroSeconds.toFloat() / maxTotalSeconds.toFloat()) * chartHeight
                val onlineHeight = (totalHeight - pomoHeight).coerceAtLeast(0f)

                val baseBottom = topPadding + chartHeight

                // Online segment (top half of stack)
                if (onlineHeight > 1f) {
                    val onlineTop = baseBottom - pomoHeight - onlineHeight
                    drawRoundRect(
                        color = onlineColor,
                        topLeft = Offset(left, onlineTop),
                        size = Size(barWidth, onlineHeight),
                        cornerRadius = corner
                    )
                }

                // Pomodoro segment (bottom half of stack)
                if (pomoHeight > 1f) {
                    val pomoTop = baseBottom - pomoHeight
                    drawRoundRect(
                        color = pomoColor,
                        topLeft = Offset(left, pomoTop),
                        size = Size(barWidth, pomoHeight),
                        cornerRadius = corner
                    )
                }

                // Selected bar outline
                if (idx == selectedIndex) {
                    drawRoundRect(
                        color = selectedBorderColor,
                        topLeft = Offset(left - 1.dp.toPx(), topPadding - 1.dp.toPx()),
                        size = Size(barWidth + 2.dp.toPx(), chartHeight + 2.dp.toPx()),
                        cornerRadius = corner,
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }

                // Chapter completed dot at top of column
                if (bucket.chaptersCompleted > 0) {
                    drawCircle(
                        color = chapterColor,
                        radius = 3.5.dp.toPx(),
                        center = Offset(left + barWidth / 2f, topPadding - 6.dp.toPx())
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            buckets.forEachIndexed { idx, bucket ->
                Text(
                    text = bucket.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (idx == selectedIndex) FontWeight.Bold else FontWeight.Normal,
                    color = if (idx == selectedIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun LegendChip(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StudyHeatmapGrid(cells: List<HeatmapCell>) {
    val primary = MaterialTheme.colorScheme.primary
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    val rows = remember(cells) { cells.chunked(7) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        rows.forEach { rowCells ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                rowCells.forEach { cell ->
                    val bg = when (cell.level) {
                        0 -> emptyColor
                        1 -> primary.copy(alpha = 0.25f)
                        2 -> primary.copy(alpha = 0.48f)
                        3 -> primary.copy(alpha = 0.72f)
                        else -> primary
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(2.2f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(bg)
                    )
                }
                if (rowCells.size < 7) {
                    repeat(7 - rowCells.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
