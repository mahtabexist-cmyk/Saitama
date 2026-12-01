package com.example.domain

import androidx.compose.runtime.Immutable
import com.example.data.local.ChapterEntity
import com.example.data.local.DailyStudyLogEntity
import com.example.data.local.ExamResultEntity
import com.example.data.local.ExamSettingsEntity
import com.example.data.local.ExtraMissionEntity
import com.example.data.local.MissionEntity
import com.example.data.local.MissionWithChapters
import com.example.data.local.RevisionTaskEntity
import com.example.data.local.RoutineDayStateEntity
import com.example.data.local.SubjectEntity
import com.example.data.local.SubjectWithChapters
import com.example.data.local.WeakTopicEntity
import kotlin.math.ceil
import kotlin.math.roundToInt

enum class MissionStatus {
    UPCOMING,
    ACTIVE,
    COMPLETED,
    OVERDUE
}

enum class ProgressionTimeframe {
    DAILY,
    WEEKLY,
    MONTHLY
}

@Immutable
data class ProgressionBucket(
    val key: String,
    val label: String,
    val rangeLabel: String,
    val pomodoroSeconds: Long,
    val onlineStudySeconds: Long,
    val chaptersCompleted: Int,
    val revisionsCompleted: Int,
    val routineDaysCompleted: Int
) {
    val totalStudySeconds: Long
        get() = pomodoroSeconds.coerceAtLeast(0L) + onlineStudySeconds.coerceAtLeast(0L)
}

@Immutable
data class HeatmapCell(
    val epochDay: Long,
    val totalMinutes: Int,
    val chaptersCompleted: Int,
    val level: Int
)

@Immutable
data class StudyReportSummary(
    val todayPomodoroSeconds: Long = 0L,
    val todayOnlineSeconds: Long = 0L,
    val todayChaptersCompleted: Int = 0,
    val todayRevisionsCompleted: Int = 0,
    val todayRoutineDaysCompleted: Int = 0,
    val weekPomodoroSeconds: Long = 0L,
    val weekOnlineSeconds: Long = 0L,
    val weekChaptersCompleted: Int = 0,
    val weekRevisionsCompleted: Int = 0,
    val monthPomodoroSeconds: Long = 0L,
    val monthOnlineSeconds: Long = 0L,
    val monthChaptersCompleted: Int = 0,
    val monthRevisionsCompleted: Int = 0,
    val allTimePomodoroSeconds: Long = 0L,
    val allTimeOnlineSeconds: Long = 0L,
    val allTimeChaptersCompleted: Int = 0,
    val allTimeRevisionsCompleted: Int = 0,
    val dailyBuckets: List<ProgressionBucket> = emptyList(),
    val weeklyBuckets: List<ProgressionBucket> = emptyList(),
    val monthlyBuckets: List<ProgressionBucket> = emptyList(),
    val heatmap28Days: List<HeatmapCell> = emptyList()
) {
    val todayTotalSeconds: Long get() = todayPomodoroSeconds + todayOnlineSeconds
    val weekTotalSeconds: Long get() = weekPomodoroSeconds + weekOnlineSeconds
    val monthTotalSeconds: Long get() = monthPomodoroSeconds + monthOnlineSeconds
    val allTimeTotalSeconds: Long get() = allTimePomodoroSeconds + allTimeOnlineSeconds
}

@Immutable
data class PaperProgress(
    val paperNumber: Int,
    val label: String,
    val completed: Int,
    val total: Int,
    val percentage: Float,
    val chapters: List<ChapterEntity>
)

@Immutable
data class SubjectProgressSummary(
    val subject: SubjectEntity,
    val paper1: PaperProgress,
    val paper2: PaperProgress,
    val completedChapters: Int,
    val totalChapters: Int,
    val remainingChapters: Int,
    val percentage: Float
)

@Immutable
data class MissionProgressSummary(
    val mission: MissionEntity,
    val chapters: List<ChapterEntity>,
    val completedChapters: Int,
    val totalChapters: Int,
    val remainingChapters: Int,
    val percentage: Float,
    val durationDays: Int,
    val dailyTarget: Int,
    val completedTodayCount: Int,
    val expectedByYesterday: Int,
    val missedTargetChapters: Int,
    val completedTargetDays: Int,
    val missedTargetDays: Int,
    val status: MissionStatus
)

@Immutable
data class ExamCountdownSummary(
    val examTitle: String,
    val examDateEpochDay: Long?,
    val daysRemaining: Long?,
    val requiredDailyChapters: Float,
    val isExamToday: Boolean,
    val isExamPassed: Boolean
)

@Immutable
data class DashboardSummary(
    val totalChapters: Int,
    val completedChapters: Int,
    val remainingChapters: Int,
    val overallPercentage: Float,
    val todayCompletedChapters: Int,
    val todayTargetChapters: Int,
    val todayProgressFraction: Float,
    val examCountdown: ExamCountdownSummary,
    val activeMissions: List<MissionProgressSummary>,
    val subjectSummaries: List<SubjectProgressSummary>
)

@Immutable
data class RoutineGroupAnalytics(
    val groupId: String,
    val label: String,
    val completedDays: Int,
    val totalDays: Int,
    val percentage: Int
)

@Immutable
data class RoutineSummary(
    val activeDaySpec: RoutineDaySpec,
    val activeDayState: RoutineDayStateEntity,
    val activeDayDateEpoch: Long,
    val finalTargetDateEpoch: Long,
    val routineStartEpochDay: Long,
    val shiftDays: Int,
    val completedRoutineDays: Int,
    val totalRoutineDays: Int,
    val totalStudySeconds: Long,
    val activeDayStudySeconds: Long,
    val activeDayExtraMissions: List<ExtraMissionEntity>,
    val extraMissionsByDay: Map<Int, List<ExtraMissionEntity>>,
    val dayStatesMap: Map<Int, RoutineDayStateEntity>,
    val groupAnalytics: List<RoutineGroupAnalytics>
)

@Immutable
data class SubjectExamAverage(
    val subject: String,
    val averagePercent: Float,
    val testCount: Int
)

@Immutable
data class StudyLabSummary(
    val weeklyTargetHours: Int,
    val weeklyStudySeconds: Long,
    val weeklyProgressPercent: Int,
    val remainingWeeklyHoursToGoal: Int,
    val completionStreakDays: Int,
    val dueRevisions: List<RevisionTaskEntity>,
    val upcomingRevisions: List<RevisionTaskEntity>,
    val recentCompletedRevisions: List<RevisionTaskEntity>,
    val examResults: List<ExamResultEntity>,
    val overallExamAveragePercent: Float,
    val subjectExamAverages: List<SubjectExamAverage>,
    val weakTopics: List<WeakTopicEntity>,
    val unresolvedWeakTopicsCount: Int
)

object StudyCalculations {
    fun percentage(completed: Int, total: Int): Float {
        if (total <= 0) return 0f
        return ((completed.toFloat() / total.toFloat()) * 100f).coerceIn(0f, 100f)
    }

    fun summarizeSubject(swc: SubjectWithChapters): SubjectProgressSummary {
        val sortedChapters = swc.chapters.sortedWith(
            compareBy<ChapterEntity> { it.paperNumber }.thenBy { it.sortOrder }.thenBy { it.id }
        )
        val p1 = sortedChapters.filter { it.paperNumber == 1 }
        val p2 = sortedChapters.filter { it.paperNumber == 2 }
        val p1Done = p1.count { it.isCompleted }
        val p2Done = p2.count { it.isCompleted }
        val total = sortedChapters.size
        val done = p1Done + p2Done
        return SubjectProgressSummary(
            subject = swc.subject,
            paper1 = PaperProgress(
                paperNumber = 1,
                label = "1st Paper",
                completed = p1Done,
                total = p1.size,
                percentage = percentage(p1Done, p1.size),
                chapters = p1
            ),
            paper2 = PaperProgress(
                paperNumber = 2,
                label = "2nd Paper",
                completed = p2Done,
                total = p2.size,
                percentage = percentage(p2Done, p2.size),
                chapters = p2
            ),
            completedChapters = done,
            totalChapters = total,
            remainingChapters = (total - done).coerceAtLeast(0),
            percentage = percentage(done, total)
        )
    }

    fun summarizeMission(
        mwc: MissionWithChapters,
        todayEpochDay: Long = DateUtils.todayEpochDay()
    ): MissionProgressSummary {
        val m = mwc.mission
        val chapters = mwc.chapters
        val total = if (chapters.isNotEmpty()) chapters.size else m.targetChapterCount.coerceAtLeast(1)
        val completed = chapters.count { it.isCompleted }
        val remaining = (total - completed).coerceAtLeast(0)
        val pct = percentage(completed, total)
        val durationDays = (m.endEpochDay - m.startEpochDay + 1).coerceAtLeast(1).toInt()
        val dailyTarget = m.dailyTargetCount.coerceAtLeast(1)
        val completedToday = chapters.count { it.isCompleted && it.completedAtEpochDay == todayEpochDay }

        val status = when {
            remaining == 0 && total > 0 -> MissionStatus.COMPLETED
            todayEpochDay < m.startEpochDay -> MissionStatus.UPCOMING
            todayEpochDay > m.endEpochDay -> MissionStatus.OVERDUE
            else -> MissionStatus.ACTIVE
        }

        val pastDaysBeforeToday = if (todayEpochDay <= m.startEpochDay) {
            0
        } else {
            (minOf(todayEpochDay - 1, m.endEpochDay) - m.startEpochDay + 1).coerceAtLeast(0).toInt()
        }

        val expectedByYesterday = minOf(total, pastDaysBeforeToday * dailyTarget)
        val missedChapters = when (status) {
            MissionStatus.COMPLETED -> 0
            MissionStatus.UPCOMING -> 0
            MissionStatus.OVERDUE -> remaining
            MissionStatus.ACTIVE -> (expectedByYesterday - completed).coerceAtLeast(0)
        }

        var completedDays = 0
        var missedDays = 0
        for (dayOffset in 0 until pastDaysBeforeToday) {
            val day = m.startEpochDay + dayOffset
            val cumulativeExpected = minOf(total, (dayOffset + 1) * dailyTarget)
            val completedUpToDay = chapters.count { ch ->
                ch.isCompleted && (ch.completedAtEpochDay ?: m.startEpochDay) <= day
            }
            if (completedUpToDay >= cumulativeExpected) {
                completedDays++
            } else {
                missedDays++
            }
        }
        if (status == MissionStatus.ACTIVE && (completedToday >= dailyTarget || remaining == 0)) {
            completedDays++
        }

        return MissionProgressSummary(
            mission = m,
            chapters = chapters,
            completedChapters = completed,
            totalChapters = total,
            remainingChapters = remaining,
            percentage = pct,
            durationDays = durationDays,
            dailyTarget = dailyTarget,
            completedTodayCount = completedToday,
            expectedByYesterday = expectedByYesterday,
            missedTargetChapters = missedChapters,
            completedTargetDays = completedDays,
            missedTargetDays = missedDays,
            status = status
        )
    }

    fun summarizeDashboard(
        subjectsWithChapters: List<SubjectWithChapters>,
        missionsWithChapters: List<MissionWithChapters>,
        settings: ExamSettingsEntity,
        todayEpochDay: Long = DateUtils.todayEpochDay()
    ): DashboardSummary {
        val subjectSummaries = subjectsWithChapters.map { summarizeSubject(it) }
        val allChapters = subjectsWithChapters.flatMap { it.chapters }
        val totalChapters = allChapters.size
        val completedChapters = allChapters.count { it.isCompleted }
        val remainingChapters = (totalChapters - completedChapters).coerceAtLeast(0)
        val overallPct = percentage(completedChapters, totalChapters)
        val todayCompleted = allChapters.count { it.isCompleted && it.completedAtEpochDay == todayEpochDay }

        val missionSummaries = missionsWithChapters.map { summarizeMission(it, todayEpochDay) }
        val activeMissions = missionSummaries.filter { it.status == MissionStatus.ACTIVE }

        val examDate = settings.examDateEpochDay
        val daysRemaining = examDate?.let { it - todayEpochDay }
        val isExamToday = daysRemaining == 0L
        val isExamPassed = daysRemaining != null && daysRemaining < 0L
        val requiredDailyRate = when {
            daysRemaining == null -> 0f
            remainingChapters == 0 -> 0f
            daysRemaining <= 0L -> remainingChapters.toFloat()
            else -> remainingChapters.toFloat() / daysRemaining.toFloat()
        }

        val missionDailyTargetSum = activeMissions.sumOf { it.dailyTarget }
        val todayTarget = when {
            missionDailyTargetSum > 0 -> missionDailyTargetSum
            daysRemaining != null && daysRemaining > 0L && remainingChapters > 0 ->
                ceil(requiredDailyRate.toDouble()).toInt().coerceAtLeast(1)
            remainingChapters > 0 -> 1
            else -> 0
        }

        val todayProgressFraction = if (todayTarget <= 0) {
            if (completedChapters > 0) 1f else 0f
        } else {
            (todayCompleted.toFloat() / todayTarget.toFloat()).coerceIn(0f, 1f)
        }

        return DashboardSummary(
            totalChapters = totalChapters,
            completedChapters = completedChapters,
            remainingChapters = remainingChapters,
            overallPercentage = overallPct,
            todayCompletedChapters = todayCompleted,
            todayTargetChapters = todayTarget,
            todayProgressFraction = todayProgressFraction,
            examCountdown = ExamCountdownSummary(
                examTitle = settings.examTitle,
                examDateEpochDay = examDate,
                daysRemaining = daysRemaining,
                requiredDailyChapters = requiredDailyRate,
                isExamToday = isExamToday,
                isExamPassed = isExamPassed
            ),
            activeMissions = activeMissions,
            subjectSummaries = subjectSummaries
        )
    }

    fun shiftedEpochDay(
        dayIndex: Int,
        routineStartEpochDay: Long,
        shiftDays: Int
    ): Long = routineStartEpochDay + dayIndex.toLong() + shiftDays.coerceAtLeast(0).toLong()

    fun summarizeRoutine(
        settings: ExamSettingsEntity,
        dayStatesMap: Map<Int, RoutineDayStateEntity>,
        extraMissions: List<ExtraMissionEntity>
    ): RoutineSummary {
        val totalDays = Master154Routine.ALL_DAYS.size
        val selectedIndex = settings.selectedRoutineDayIndex.coerceIn(0, totalDays - 1)
        val activeDaySpec = Master154Routine.ALL_DAYS[selectedIndex]
        val activeDayState = dayStatesMap[selectedIndex] ?: RoutineDayStateEntity(dayIndex = selectedIndex)
        val shift = settings.shiftDays.coerceAtLeast(0)

        val activeDate = shiftedEpochDay(selectedIndex, settings.routineStartEpochDay, shift)
        val finalDate = shiftedEpochDay(totalDays - 1, settings.routineStartEpochDay, shift)
        val completedDays = dayStatesMap.values.count { it.isCompleted }
        val totalStudySeconds = dayStatesMap.values.sumOf { it.studySeconds.coerceAtLeast(0L) }
        val extraByDay = extraMissions.groupBy { it.dayIndex }

        val groupSpecs = listOf(
            "Physics" to "Physics (1st & 2nd)",
            "Chemistry" to "Chemistry (1st & 2nd)",
            "Math" to "Mathematics (1st & 2nd)",
            "Biology" to "Biology (1st & 2nd)",
            "Revision" to "Final Revision (8 Days)"
        )
        val groupAnalytics = groupSpecs.map { (groupId, label) ->
            val groupDays = Master154Routine.DAYS_BY_GROUP[groupId].orEmpty()
            val done = groupDays.count { d -> dayStatesMap[d.dayIndex]?.isCompleted == true }
            val pct = if (groupDays.isEmpty()) 0 else ((done.toFloat() / groupDays.size) * 100f).roundToInt()
            RoutineGroupAnalytics(
                groupId = groupId,
                label = label,
                completedDays = done,
                totalDays = groupDays.size,
                percentage = pct
            )
        }

        return RoutineSummary(
            activeDaySpec = activeDaySpec,
            activeDayState = activeDayState,
            activeDayDateEpoch = activeDate,
            finalTargetDateEpoch = finalDate,
            routineStartEpochDay = settings.routineStartEpochDay,
            shiftDays = shift,
            completedRoutineDays = completedDays,
            totalRoutineDays = totalDays,
            totalStudySeconds = totalStudySeconds,
            activeDayStudySeconds = activeDayState.studySeconds,
            activeDayExtraMissions = extraByDay[selectedIndex].orEmpty(),
            extraMissionsByDay = extraByDay,
            dayStatesMap = dayStatesMap,
            groupAnalytics = groupAnalytics
        )
    }

    fun computeCompletionStreak(
        settings: ExamSettingsEntity,
        dayStatesMap: Map<Int, RoutineDayStateEntity>,
        todayEpochDay: Long = DateUtils.todayEpochDay()
    ): Int {
        val rawIndex = (todayEpochDay - settings.routineStartEpochDay).toInt() - settings.shiftDays.coerceAtLeast(0)
        if (rawIndex < 0) return 0
        val todayIndex = rawIndex.coerceAtMost(Master154Routine.ALL_DAYS.lastIndex)
        var cursor = if (dayStatesMap[todayIndex]?.isCompleted == true) todayIndex else todayIndex - 1
        var streak = 0
        while (cursor >= 0 && dayStatesMap[cursor]?.isCompleted == true) {
            streak++
            cursor--
        }
        return streak
    }

    fun summarizeStudyLab(
        settings: ExamSettingsEntity,
        dayStatesMap: Map<Int, RoutineDayStateEntity>,
        revisionTasks: List<RevisionTaskEntity>,
        examResults: List<ExamResultEntity>,
        weakTopics: List<WeakTopicEntity>,
        dailyLogs: List<DailyStudyLogEntity> = emptyList(),
        todayEpochDay: Long = DateUtils.todayEpochDay()
    ): StudyLabSummary {
        val (mondayEpoch, sundayEpoch) = DateUtils.weekBoundsEpochDays(todayEpochDay)
        val mergedLogs = mergeLogsWithLegacyHistory(
            dailyLogs = dailyLogs,
            settings = settings,
            dayStatesMap = dayStatesMap,
            subjectsWithChapters = emptyList(),
            revisionTasks = emptyList()
        )
        var weeklySeconds = 0L
        for (d in mondayEpoch..sundayEpoch) {
            mergedLogs[d]?.let { weeklySeconds += it.totalStudySeconds }
        }
        val targetHours = settings.weeklyTargetHours.coerceIn(1, 80)
        val weeklyPct = ((weeklySeconds.toDouble() / (targetHours * 3600.0)) * 100.0)
            .roundToInt()
            .coerceIn(0, 100)
        val remainingHours = ceil((targetHours - weeklySeconds / 3600.0).coerceAtLeast(0.0)).toInt()

        val due = revisionTasks
            .filter { !it.isDone && it.dueEpochDay <= todayEpochDay }
            .sortedBy { it.dueEpochDay }
        val upcoming = revisionTasks
            .filter { !it.isDone && it.dueEpochDay > todayEpochDay }
            .sortedBy { it.dueEpochDay }
        val recentCompleted = revisionTasks
            .filter { it.isDone }
            .sortedByDescending { it.completedEpochDay ?: 0L }
            .take(5)

        val overallAvg = if (examResults.isEmpty()) 0f else {
            (examResults.sumOf { it.percentage } / examResults.size.toDouble()).toFloat()
        }
        val subjectAverages = examResults
            .groupBy { it.subject }
            .map { (sub, list) ->
                SubjectExamAverage(
                    subject = sub,
                    averagePercent = (list.sumOf { it.percentage } / list.size.toDouble()).toFloat(),
                    testCount = list.size
                )
            }

        return StudyLabSummary(
            weeklyTargetHours = targetHours,
            weeklyStudySeconds = weeklySeconds,
            weeklyProgressPercent = weeklyPct,
            remainingWeeklyHoursToGoal = remainingHours,
            completionStreakDays = computeCompletionStreak(settings, dayStatesMap, todayEpochDay),
            dueRevisions = due,
            upcomingRevisions = upcoming,
            recentCompletedRevisions = recentCompleted,
            examResults = examResults,
            overallExamAveragePercent = overallAvg,
            subjectExamAverages = subjectAverages,
            weakTopics = weakTopics,
            unresolvedWeakTopicsCount = weakTopics.count { !it.isResolved }
        )
    }

    private fun mergeLogsWithLegacyHistory(
        dailyLogs: List<DailyStudyLogEntity>,
        settings: ExamSettingsEntity,
        dayStatesMap: Map<Int, RoutineDayStateEntity>,
        subjectsWithChapters: List<SubjectWithChapters>,
        revisionTasks: List<RevisionTaskEntity>
    ): Map<Long, DailyStudyLogEntity> {
        val byDay = linkedMapOf<Long, DailyStudyLogEntity>()
        dailyLogs.forEach { log ->
            byDay[log.epochDay] = log
        }

        // Fold legacy routine day study seconds only if daily_study_logs has not started tracking Pomodoro yet
        val hasLoggedPomodoro = dailyLogs.any { it.pomodoroSeconds > 0L }
        val shift = settings.shiftDays.coerceAtLeast(0)
        val routineSecsByEpoch = linkedMapOf<Long, Long>()
        val routineDoneByEpoch = linkedMapOf<Long, Int>()
        Master154Routine.ALL_DAYS.forEach { day ->
            val state = dayStatesMap[day.dayIndex] ?: return@forEach
            if (!hasLoggedPomodoro && state.studySeconds > 0L) {
                val date = shiftedEpochDay(day.dayIndex, settings.routineStartEpochDay, shift)
                routineSecsByEpoch[date] = (routineSecsByEpoch[date] ?: 0L) + state.studySeconds
            }
            val compDay = state.completedEpochDay
            if (state.isCompleted && compDay != null) {
                routineDoneByEpoch[compDay] = (routineDoneByEpoch[compDay] ?: 0) + 1
            }
        }
        if (!hasLoggedPomodoro) {
            routineSecsByEpoch.forEach { (epoch, legacySecs) ->
                val existing = byDay[epoch]
                if (existing == null) {
                    byDay[epoch] = DailyStudyLogEntity(
                        epochDay = epoch,
                        pomodoroSeconds = legacySecs,
                        routineDaysCompleted = routineDoneByEpoch[epoch] ?: 0
                    )
                } else if (existing.pomodoroSeconds < legacySecs) {
                    byDay[epoch] = existing.copy(
                        pomodoroSeconds = legacySecs,
                        routineDaysCompleted = maxOf(existing.routineDaysCompleted, routineDoneByEpoch[epoch] ?: 0)
                    )
                }
            }
        }
        routineDoneByEpoch.forEach { (epoch, count) ->
            val existing = byDay[epoch]
            if (existing == null) {
                byDay[epoch] = DailyStudyLogEntity(epochDay = epoch, routineDaysCompleted = count)
            } else if (existing.routineDaysCompleted < count) {
                byDay[epoch] = existing.copy(routineDaysCompleted = count)
            }
        }

        // Fold legacy chapter completion counts
        val chaptersByEpoch = linkedMapOf<Long, Int>()
        subjectsWithChapters.forEach { swc ->
            swc.chapters.forEach { ch ->
                val doneDay = ch.completedAtEpochDay
                if (ch.isCompleted && doneDay != null) {
                    chaptersByEpoch[doneDay] = (chaptersByEpoch[doneDay] ?: 0) + 1
                }
            }
        }
        chaptersByEpoch.forEach { (epoch, count) ->
            val existing = byDay[epoch]
            if (existing == null) {
                byDay[epoch] = DailyStudyLogEntity(epochDay = epoch, chaptersCompleted = count)
            } else if (existing.chaptersCompleted < count) {
                byDay[epoch] = existing.copy(chaptersCompleted = count)
            }
        }

        // Fold legacy revision completions
        val revByEpoch = linkedMapOf<Long, Int>()
        revisionTasks.forEach { task ->
            val doneDay = task.completedEpochDay
            if (task.isDone && doneDay != null) {
                revByEpoch[doneDay] = (revByEpoch[doneDay] ?: 0) + 1
            }
        }
        revByEpoch.forEach { (epoch, count) ->
            val existing = byDay[epoch]
            if (existing == null) {
                byDay[epoch] = DailyStudyLogEntity(epochDay = epoch, revisionsCompleted = count)
            } else if (existing.revisionsCompleted < count) {
                byDay[epoch] = existing.copy(revisionsCompleted = count)
            }
        }

        return byDay
    }

    fun summarizeStudyReport(
        dailyLogs: List<DailyStudyLogEntity>,
        settings: ExamSettingsEntity,
        dayStatesMap: Map<Int, RoutineDayStateEntity>,
        subjectsWithChapters: List<SubjectWithChapters>,
        revisionTasks: List<RevisionTaskEntity>,
        todayEpochDay: Long = DateUtils.todayEpochDay()
    ): StudyReportSummary {
        val merged = mergeLogsWithLegacyHistory(
            dailyLogs = dailyLogs,
            settings = settings,
            dayStatesMap = dayStatesMap,
            subjectsWithChapters = subjectsWithChapters,
            revisionTasks = revisionTasks
        )

        val todayLog = merged[todayEpochDay]
        val (weekStart, weekEnd) = DateUtils.weekBoundsEpochDays(todayEpochDay)
        val (curYear, curMonth) = DateUtils.yearMonthKey(todayEpochDay)
        val (monthStart, monthEnd) = DateUtils.monthBoundsEpochDays(curYear, curMonth)

        var weekPomo = 0L
        var weekOnline = 0L
        var weekChapters = 0
        var weekRevisions = 0

        var monthPomo = 0L
        var monthOnline = 0L
        var monthChapters = 0
        var monthRevisions = 0

        var allPomo = 0L
        var allOnline = 0L
        var allChapters = 0
        var allRevisions = 0

        merged.values.forEach { log ->
            allPomo += log.pomodoroSeconds.coerceAtLeast(0L)
            allOnline += log.onlineStudySeconds.coerceAtLeast(0L)
            allChapters += log.chaptersCompleted.coerceAtLeast(0)
            allRevisions += log.revisionsCompleted.coerceAtLeast(0)

            if (log.epochDay in weekStart..weekEnd) {
                weekPomo += log.pomodoroSeconds.coerceAtLeast(0L)
                weekOnline += log.onlineStudySeconds.coerceAtLeast(0L)
                weekChapters += log.chaptersCompleted.coerceAtLeast(0)
                weekRevisions += log.revisionsCompleted.coerceAtLeast(0)
            }
            if (log.epochDay in monthStart..monthEnd) {
                monthPomo += log.pomodoroSeconds.coerceAtLeast(0L)
                monthOnline += log.onlineStudySeconds.coerceAtLeast(0L)
                monthChapters += log.chaptersCompleted.coerceAtLeast(0)
                monthRevisions += log.revisionsCompleted.coerceAtLeast(0)
            }
        }

        // Daily (last 7 days)
        val dailyBuckets = (6 downTo 0).map { offset ->
            val day = todayEpochDay - offset.toLong()
            val log = merged[day]
            ProgressionBucket(
                key = "day_$day",
                label = DateUtils.formatEpochDay(day, "EEE"),
                rangeLabel = DateUtils.formatEpochDay(day, "dd MMM yyyy"),
                pomodoroSeconds = log?.pomodoroSeconds ?: 0L,
                onlineStudySeconds = log?.onlineStudySeconds ?: 0L,
                chaptersCompleted = log?.chaptersCompleted ?: 0,
                revisionsCompleted = log?.revisionsCompleted ?: 0,
                routineDaysCompleted = log?.routineDaysCompleted ?: 0
            )
        }

        // Weekly (last 8 weeks)
        val weeklyBuckets = (7 downTo 0).map { weeksAgo ->
            val start = weekStart - (weeksAgo * 7L)
            val end = start + 6L
            var pomo = 0L
            var online = 0L
            var ch = 0
            var rev = 0
            var rDays = 0
            for (d in start..end) {
                merged[d]?.let { log ->
                    pomo += log.pomodoroSeconds
                    online += log.onlineStudySeconds
                    ch += log.chaptersCompleted
                    rev += log.revisionsCompleted
                    rDays += log.routineDaysCompleted
                }
            }
            val startLabel = DateUtils.formatEpochDay(start, "dd/MM")
            val endLabel = DateUtils.formatEpochDay(end, "dd MMM")
            ProgressionBucket(
                key = "week_$start",
                label = if (weeksAgo == 0) "This Wk" else startLabel,
                rangeLabel = "${DateUtils.formatEpochDay(start, "dd MMM")} - $endLabel",
                pomodoroSeconds = pomo,
                onlineStudySeconds = online,
                chaptersCompleted = ch,
                revisionsCompleted = rev,
                routineDaysCompleted = rDays
            )
        }

        // Monthly (last 6 months)
        val monthlyBuckets = (5 downTo 0).map { monthsAgo ->
            val (y, m) = DateUtils.subtractMonths(curYear, curMonth, monthsAgo)
            val (mStart, mEnd) = DateUtils.monthBoundsEpochDays(y, m)
            var pomo = 0L
            var online = 0L
            var ch = 0
            var rev = 0
            var rDays = 0
            merged.values.forEach { log ->
                if (log.epochDay in mStart..mEnd) {
                    pomo += log.pomodoroSeconds
                    online += log.onlineStudySeconds
                    ch += log.chaptersCompleted
                    rev += log.revisionsCompleted
                    rDays += log.routineDaysCompleted
                }
            }
            val shortName = DateUtils.monthShortName(m)
            ProgressionBucket(
                key = "month_${y}_$m",
                label = shortName,
                rangeLabel = "$shortName $y",
                pomodoroSeconds = pomo,
                onlineStudySeconds = online,
                chaptersCompleted = ch,
                revisionsCompleted = rev,
                routineDaysCompleted = rDays
            )
        }

        // 28-Day Heatmap
        val heatmap = (27 downTo 0).map { offset ->
            val day = todayEpochDay - offset.toLong()
            val log = merged[day]
            val mins = ((log?.totalStudySeconds ?: 0L) / 60L).toInt()
            val ch = log?.chaptersCompleted ?: 0
            val level = when {
                mins <= 0 && ch <= 0 -> 0
                mins < 30 -> 1
                mins < 90 -> 2
                mins < 180 -> 3
                else -> 4
            }
            HeatmapCell(
                epochDay = day,
                totalMinutes = mins,
                chaptersCompleted = ch,
                level = level
            )
        }

        return StudyReportSummary(
            todayPomodoroSeconds = todayLog?.pomodoroSeconds ?: 0L,
            todayOnlineSeconds = todayLog?.onlineStudySeconds ?: 0L,
            todayChaptersCompleted = todayLog?.chaptersCompleted ?: 0,
            todayRevisionsCompleted = todayLog?.revisionsCompleted ?: 0,
            todayRoutineDaysCompleted = todayLog?.routineDaysCompleted ?: 0,
            weekPomodoroSeconds = weekPomo,
            weekOnlineSeconds = weekOnline,
            weekChaptersCompleted = weekChapters,
            weekRevisionsCompleted = weekRevisions,
            monthPomodoroSeconds = monthPomo,
            monthOnlineSeconds = monthOnline,
            monthChaptersCompleted = monthChapters,
            monthRevisionsCompleted = monthRevisions,
            allTimePomodoroSeconds = allPomo,
            allTimeOnlineSeconds = allOnline,
            allTimeChaptersCompleted = allChapters,
            allTimeRevisionsCompleted = allRevisions,
            dailyBuckets = dailyBuckets,
            weeklyBuckets = weeklyBuckets,
            monthlyBuckets = monthlyBuckets,
            heatmap28Days = heatmap
        )
    }
}
