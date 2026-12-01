package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AnasPirMentorService
import com.example.ai.DirectGeminiErrorKind
import com.example.ai.GeminiModelConfig
import com.example.ai.MentorMemoryManager
import com.example.data.local.AppDatabase
import com.example.data.local.BackupManager
import com.example.data.local.DailyStudyLogEntity
import com.example.data.local.ExamSettingsEntity
import com.example.data.local.MemoryCategory
import com.example.data.local.MentorMessageEntity
import com.example.data.local.RevisionScheduleMode
import com.example.data.local.UserPreferences
import com.example.data.repository.OperationResult
import com.example.data.repository.StudyRepository
import com.example.domain.DateUtils
import com.example.domain.Master154Routine
import com.example.domain.MissionStatus
import com.example.domain.StudyCalculations
import com.example.domain.YouTubeUrlParser
import com.example.ui.state.StudyUiState
import com.example.watch.YouTubePlaylistFetcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private val dbName = "test_hsc_mission.db"
    private lateinit var db: AppDatabase
    private lateinit var repository: StudyRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
        db = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        repository = StudyRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `app name matches HSC Mission`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("HSC Mission", appName)
    }

    @Test
    fun `preloads 4 subjects and all 46 Bengali chapters on first initialization`() = runTest {
        repository.ensureInitialized()

        val subjects = repository.subjectsWithChapters.first()
        assertEquals(4, subjects.size)
        assertEquals(listOf("Physics", "Chemistry", "Mathematics", "Biology"), subjects.map { it.subject.name })

        val totalChapters = subjects.sumOf { it.chapters.size }
        assertEquals(46, totalChapters)

        val physics = subjects.first { it.subject.name == "Physics" }
        assertEquals(7, physics.chapters.count { it.paperNumber == 1 })
        assertEquals(7, physics.chapters.count { it.paperNumber == 2 })
        assertTrue(physics.chapters.any { it.title == "ভেক্টর" && it.paperNumber == 1 })
        assertTrue(physics.chapters.any { it.title == "নিউক্লীয় পদার্থবিজ্ঞান" && it.paperNumber == 2 })

        val math = subjects.first { it.subject.name == "Mathematics" }
        assertTrue(math.chapters.any { it.title == "ভেক্টর" && it.paperNumber == 1 })
        assertTrue(math.chapters.any { it.title == "সম্ভাবনা" && it.paperNumber == 2 })
    }

    @Test
    fun `adding subject and chapter works and prevents duplicates`() = runTest {
        repository.ensureInitialized()

        val addSubRes = repository.addSubject("ICT", "rose")
        assertTrue(addSubRes is OperationResult.Success)
        val ictId = (addSubRes as OperationResult.Success).data

        val dupSubRes = repository.addSubject("  ict ", "blue")
        assertTrue(dupSubRes is OperationResult.Error)

        val addChRes = repository.addChapter(ictId, 1, "সংখ্যা পদ্ধতি ও ডিজিটাল ডিভাইস")
        assertTrue(addChRes is OperationResult.Success)

        val dupChRes = repository.addChapter(ictId, 1, "সংখ্যা পদ্ধতি ও ডিজিটাল ডিভাইস")
        assertTrue(dupChRes is OperationResult.Error)

        // Same title in 2nd paper is allowed
        val paper2Res = repository.addChapter(ictId, 2, "সংখ্যা পদ্ধতি ও ডিজিটাল ডিভাইস")
        assertTrue(paper2Res is OperationResult.Success)
    }

    @Test
    fun `completing and uncompleting chapters updates percentages accurately`() = runTest {
        repository.ensureInitialized()
        val today = DateUtils.toEpochDay(2026, 11, 23)

        val initialSubjects = repository.subjectsWithChapters.first()
        val chemistry = initialSubjects.first { it.subject.name == "Chemistry" } // 6 chapters total (3 + 3)
        val chemP1First = chemistry.chapters.first { it.paperNumber == 1 }
        val chemP2First = chemistry.chapters.first { it.paperNumber == 2 }

        repository.setChapterCompletion(chemP1First.id, true, today)
        repository.setChapterCompletion(chemP2First.id, true, today)

        val updatedSubjects = repository.subjectsWithChapters.first()
        val summary = StudyCalculations.summarizeDashboard(
            subjectsWithChapters = updatedSubjects,
            missionsWithChapters = emptyList(),
            settings = repository.examSettings.first(),
            todayEpochDay = today
        )

        assertEquals(2, summary.completedChapters)
        assertEquals(44, summary.remainingChapters)
        assertEquals((2f / 46f) * 100f, summary.overallPercentage, 0.01f)

        val chemSummary = summary.subjectSummaries.first { it.subject.name == "Chemistry" }
        assertEquals((1f / 3f) * 100f, chemSummary.paper1.percentage, 0.01f)
        assertEquals((1f / 3f) * 100f, chemSummary.paper2.percentage, 0.01f)
        assertEquals((2f / 6f) * 100f, chemSummary.percentage, 0.01f)

        // Undo completion
        repository.setChapterCompletion(chemP1First.id, false, today)
        val afterUndo = StudyCalculations.summarizeDashboard(
            subjectsWithChapters = repository.subjectsWithChapters.first(),
            missionsWithChapters = emptyList(),
            settings = repository.examSettings.first(),
            todayEpochDay = today
        )
        assertEquals(1, afterUndo.completedChapters)
        assertEquals(45, afterUndo.remainingChapters)
    }

    @Test
    fun `exam deadline countdown and daily pace calculation`() = runTest {
        repository.ensureInitialized()
        val today = DateUtils.toEpochDay(2026, 11, 23)
        val examDate = today + 23L // 46 chapters / 23 days = 2.0 ch/day

        repository.setExamDeadline(examDate, "HSC 2027")
        val dashboard = StudyCalculations.summarizeDashboard(
            subjectsWithChapters = repository.subjectsWithChapters.first(),
            missionsWithChapters = emptyList(),
            settings = repository.examSettings.first(),
            todayEpochDay = today
        )

        assertEquals(23L, dashboard.examCountdown.daysRemaining)
        assertEquals(2.0f, dashboard.examCountdown.requiredDailyChapters, 0.01f)
    }

    @Test
    fun `mission creation syncs with chapter completion and tracks missed vs completed targets`() = runTest {
        repository.ensureInitialized()
        val startDay = DateUtils.toEpochDay(2026, 11, 20)
        val endDay = startDay + 6L // 7 days
        val today = startDay + 3L // 3 past days elapsed before today

        val physics = repository.subjectsWithChapters.first().first { it.subject.name == "Physics" }
        val selected = physics.chapters.take(10)

        val createRes = repository.saveMission(
            title = "Physics Comeback",
            startEpochDay = startDay,
            endEpochDay = endDay,
            targetChapterCount = 10,
            dailyTargetCount = 2,
            chapterIds = selected.map { it.id }
        )
        assertTrue(createRes is OperationResult.Success)

        // Complete 2 chapters on day 0 (on target), 0 chapters on day 1 & day 2 (behind by 4 chapters!)
        repository.setChapterCompletion(selected[0].id, true, startDay)
        repository.setChapterCompletion(selected[1].id, true, startDay)

        val mwcBeforeCatchup = repository.missionsWithChapters.first().first()
        val behindSummary = StudyCalculations.summarizeMission(mwcBeforeCatchup, todayEpochDay = today)
        assertEquals(MissionStatus.ACTIVE, behindSummary.status)
        assertEquals(2, behindSummary.completedChapters)
        assertEquals(8, behindSummary.remainingChapters)
        assertEquals(20f, behindSummary.percentage, 0.01f)
        assertEquals(4, behindSummary.missedTargetChapters) // expected 3*2=6, completed=2 -> 4 missed
        assertEquals(1, behindSummary.completedTargetDays)
        assertEquals(2, behindSummary.missedTargetDays)

        // Complete all remaining chapters to finish mission
        selected.drop(2).forEach { repository.setChapterCompletion(it.id, true, today) }
        val mwcCompleted = repository.missionsWithChapters.first().first()
        val doneSummary = StudyCalculations.summarizeMission(mwcCompleted, todayEpochDay = today)
        assertEquals(MissionStatus.COMPLETED, doneSummary.status)
        assertEquals(100f, doneSummary.percentage, 0.01f)
        assertEquals(0, doneSummary.remainingChapters)
        assertEquals(0, doneSummary.missedTargetChapters)
    }

    @Test
    fun `closing and reopening database persists all data and JSON backup restores accurately`() = runTest {
        repository.ensureInitialized()
        val today = DateUtils.toEpochDay(2026, 11, 23)
        repository.setExamDeadline(today + 30L, "HSC Final")

        val bio = repository.subjectsWithChapters.first().first { it.subject.name == "Biology" }
        val hydra = bio.chapters.first { it.title == "প্রাণীর পরিচিতি (হাইড্রা)" }
        repository.setChapterCompletion(hydra.id, true, today)

        repository.saveMission(
            title = "Bio Sprint",
            startEpochDay = today,
            endEpochDay = today + 4L,
            targetChapterCount = 2,
            dailyTargetCount = 1,
            chapterIds = listOf(hydra.id, bio.chapters.first().id)
        )

        val exportedJson = repository.exportBackupJson()

        // Close and reopen database simulating app restart
        db.close()
        db = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        repository = StudyRepository(db)
        repository.ensureInitialized()

        val reopenedSettings = repository.examSettings.first()
        assertEquals(today + 30L, reopenedSettings.examDateEpochDay)
        val reopenedBio = repository.subjectsWithChapters.first().first { it.subject.name == "Biology" }
        assertTrue(reopenedBio.chapters.first { it.title == "প্রাণীর পরিচিতি (হাইড্রা)" }.isCompleted)
        assertEquals(1, repository.missionsWithChapters.first().size)

        // Reset syllabus (wiping completion & missions), then restore from JSON backup
        repository.resetToDefaultSyllabus(preserveDeadline = false)
        assertEquals(0, repository.missionsWithChapters.first().size)
        assertFalse(
            repository.subjectsWithChapters.first()
                .first { it.subject.name == "Biology" }
                .chapters.first { it.title == "প্রাণীর পরিচিতি (হাইড্রা)" }
                .isCompleted
        )

        val payload = BackupManager.parseAndValidate(exportedJson)
        val restoreRes = repository.restoreFromBackup(payload)
        assertTrue(restoreRes is OperationResult.Success)

        val restoredBio = repository.subjectsWithChapters.first().first { it.subject.name == "Biology" }
        assertTrue(restoredBio.chapters.first { it.title == "প্রাণীর পরিচিতি (হাইড্রা)" }.isCompleted)
        val restoredMissions = repository.missionsWithChapters.first()
        assertEquals(1, restoredMissions.size)
        assertEquals("Bio Sprint", restoredMissions.first().mission.title)
        assertEquals(2, restoredMissions.first().chapters.size)
        assertNotNull(repository.examSettings.first().examDateEpochDay)
    }

    @Test
    fun `master 154 routine spans exactly 54 blocks and 154 days`() {
        assertEquals(54, Master154Routine.MASTER_CHAPTERS.size)
        assertEquals(154, Master154Routine.MASTER_CHAPTERS.sumOf { it.days })
        assertEquals(154, Master154Routine.ALL_DAYS.size)
        assertEquals(1, Master154Routine.ALL_DAYS.first().dayNumber)
        assertEquals(154, Master154Routine.ALL_DAYS.last().dayNumber)
    }

    @Test
    fun `completing routine chapter auto-schedules 7-day weekly revision and auto-repeats next cycle`() = runTest {
        val today = DateUtils.toEpochDay(2026, 4, 15)
        repository.ensureInitialized(today)

        // Block "phy_1_1" = ভেক্টর (2 days: dayIndex 0 and 1)
        val firstOutcome = repository.toggleRoutineDayComplete(0, today)
        assertTrue(firstOutcome.isNowCompleted)
        assertEquals(null, firstOutcome.revisionScheduledForTitle)

        // Syllabus chapter not complete yet because day 2 of ভেক্টর is still pending
        val physicsBefore = repository.subjectsWithChapters.first().first { it.subject.name == "Physics" }
        assertFalse(physicsBefore.chapters.first { it.title == "ভেক্টর" }.isCompleted)

        // Complete day 2 (index 1) -> syncs syllabus chapter + schedules Auto Weekly 7-Day Revision Cycle #1
        val secondOutcome = repository.toggleRoutineDayComplete(1, today)
        assertTrue(secondOutcome.isNowCompleted)
        assertEquals("ভেক্টর", secondOutcome.revisionScheduledForTitle)

        val physicsAfter = repository.subjectsWithChapters.first().first { it.subject.name == "Physics" }
        assertTrue(physicsAfter.chapters.first { it.title == "ভেক্টর" }.isCompleted)

        val revisions = repository.revisionTasks.first()
        assertEquals(1, revisions.size)
        val cycle1 = revisions.first()
        assertEquals(7, cycle1.intervalDays)
        assertEquals(today + 7L, cycle1.dueEpochDay)
        assertEquals(1, cycle1.cycleNumber)
        assertTrue(cycle1.isAutoRepeat)

        // Completing Cycle #1 on day+7 auto-schedules Cycle #2 for day+14
        val cycleOutcome = repository.completeRevisionTask(
            id = cycle1.id,
            todayEpochDay = today + 7L,
            scheduleMode = RevisionScheduleMode.AUTO_WEEKLY_7D
        )
        assertNotNull(cycleOutcome)
        assertEquals(2, cycleOutcome!!.nextCycleNumber)
        assertEquals(today + 14L, cycleOutcome.nextDueEpochDay)

        val afterCycle1 = repository.revisionTasks.first()
        assertEquals(2, afterCycle1.size)
        val cycle2 = afterCycle1.first { !it.isDone }
        assertEquals(2, cycle2.cycleNumber)
        assertEquals(today + 14L, cycle2.dueEpochDay)

        // Also test alternate title mapping: নগ্নবীজী <-> নগ্ন বিজি
        val bioGymnoDays = Master154Routine.DAYS_BY_CHAPTER_ID["ch_21"].orEmpty()
        assertEquals(2, bioGymnoDays.size)
        bioGymnoDays.forEach { d -> repository.toggleRoutineDayComplete(d.dayIndex, today) }
        val bio = repository.subjectsWithChapters.first().first { it.subject.name == "Biology" }
        assertTrue(bio.chapters.first { it.title == "নগ্ন বিজি" }.isCompleted)
    }

    @Test
    fun `classic spaced mode schedules 1-3-7-15-30 revisions and non-routine syllabus chapter schedules 7-day revision`() = runTest {
        val today = DateUtils.toEpochDay(2026, 4, 15)
        repository.ensureInitialized(today)

        // Explicit CLASSIC_SPACED mode on routine chapter
        val gymnoDays = Master154Routine.DAYS_BY_CHAPTER_ID["ch_21"].orEmpty()
        gymnoDays.forEach { d ->
            repository.toggleRoutineDayComplete(
                dayIndex = d.dayIndex,
                todayEpochDay = today,
                scheduleMode = RevisionScheduleMode.CLASSIC_SPACED
            )
        }
        val classicTasks = repository.revisionTasks.first().filter { it.chapterId == "ch_21" }
        assertEquals(5, classicTasks.size)
        assertEquals(listOf(1, 3, 7, 15, 30), classicTasks.map { it.intervalDays }.sorted())

        // Non-routine custom subject chapter (e.g., Bangla) completed in Subjects -> auto 7-day revision
        val subRes = repository.addSubject("Bangla", "gold")
        val banglaId = (subRes as OperationResult.Success).data
        val chRes = repository.addChapter(banglaId, 1, "অপরিচিতা")
        val chId = (chRes as OperationResult.Success).data
        repository.setChapterCompletion(
            chapterId = chId,
            completed = true,
            todayEpochDay = today,
            scheduleMode = RevisionScheduleMode.AUTO_WEEKLY_7D
        )
        val banglaTask = repository.revisionTasks.first().firstOrNull { it.chapterId == "syllabus_$chId" }
        assertNotNull(banglaTask)
        assertEquals("অপরিচিতা", banglaTask!!.chapterTitle)
        assertEquals(today + 7L, banglaTask.dueEpochDay)
        assertEquals("SYLLABUS", banglaTask.sourceType)
    }

    @Test
    fun `checklist auto-completes day and shift +1 and -1 updates schedule`() = runTest {
        val today = DateUtils.toEpochDay(2026, 4, 15)
        repository.ensureInitialized(today)

        // Toggle items 0..3 -> still not complete
        for (i in 0..3) {
            val res = repository.toggleRoutineChecklistItem(0, i, today)
            assertFalse(res.isNowCompleted)
        }
        // Toggle item 4 -> auto completes Day 1!
        val fifth = repository.toggleRoutineChecklistItem(0, 4, today)
        assertTrue(fifth.isNowCompleted)
        assertTrue(repository.routineDaysMap.first()[0]?.isCompleted == true)

        // Shift +1 and undo -1
        val initialShift = repository.examSettings.first().shiftDays
        assertEquals(0, initialShift)
        repository.shiftRoutineByDays(1)
        assertEquals(1, repository.examSettings.first().shiftDays)
        repository.shiftRoutineByDays(-1)
        assertEquals(0, repository.examSettings.first().shiftDays)
        // Never goes below 0
        repository.shiftRoutineByDays(-1)
        assertEquals(0, repository.examSettings.first().shiftDays)
    }

    @Test
    fun `extra missions, exam results CSV export, weak topics, and weekly goal work accurately`() = runTest {
        val today = DateUtils.toEpochDay(2026, 4, 15)
        repository.ensureInitialized(today)

        // Extra daily missions
        val addExtra = repository.addExtraMission(0, "বাংলা ২য় পত্র প্র্যাকটিস")
        assertTrue(addExtra is OperationResult.Success)
        val extraId = (addExtra as OperationResult.Success).data
        repository.toggleExtraMission(extraId, true)
        assertTrue(repository.extraMissions.first().first { it.id == extraId }.isDone)

        // Exam results & validation + CSV export
        val badExam = repository.addExamResult("Test", "Physics 1st", today, 60.0, 50.0)
        assertTrue(badExam is OperationResult.Error)
        val goodExam = repository.addExamResult("Model Test 1", "Physics 1st", today, 45.0, 50.0)
        assertTrue(goodExam is OperationResult.Success)
        val csv = repository.exportExamResultsCsv()
        assertTrue(csv.contains("Model Test 1"))
        assertTrue(csv.contains("90.0"))

        // Weak topic notebook
        val weakRes = repository.addWeakTopic("Chemistry", "জৈব রসায়ন বিক্রিয়া", "SN1 vs SN2")
        assertTrue(weakRes is OperationResult.Success)
        val weakId = (weakRes as OperationResult.Success).data
        repository.toggleWeakTopic(weakId, true)
        assertTrue(repository.weakTopics.first().first { it.id == weakId }.isResolved)

        // Weekly goal & manual study minutes + streak
        repository.setWeeklyTargetHours(20)
        repository.setRoutineStartDate(today)
        repository.addStudySeconds(0, 3600L)
        repository.toggleRoutineDayComplete(0, today)
        val lab = StudyCalculations.summarizeStudyLab(
            settings = repository.examSettings.first(),
            dayStatesMap = repository.routineDaysMap.first(),
            revisionTasks = repository.revisionTasks.first(),
            examResults = repository.examResults.first(),
            weakTopics = repository.weakTopics.first(),
            todayEpochDay = today
        )
        assertEquals(20, lab.weeklyTargetHours)
        assertEquals(3600L, lab.weeklyStudySeconds)
        assertEquals(1, lab.completionStreakDays)
        assertEquals(90f, lab.overallExamAveragePercent, 0.01f)
    }

    @Test
    fun `v5 JSON backup restores routine, daily logs, extra missions, revisions, exam marks, weak topics, study videos, and memories`() = runTest {
        val today = DateUtils.toEpochDay(2026, 4, 15)
        repository.ensureInitialized(today)

        repository.setRoutineStartDate(today)
        repository.shiftRoutineByDays(2)
        repository.setWeeklyTargetHours(18)
        repository.toggleRoutineDayComplete(0, today)
        repository.updateDailyNote(0, "Revise vector cross product")
        repository.addStudySeconds(0, 1800L, todayEpochDay = today)
        repository.addOnlineStudySeconds(900L, todayEpochDay = today)
        repository.addExtraMission(0, "ICT Chapter 3 CQ")
        repository.addRevisionPlanForDay(0, today, scheduleMode = RevisionScheduleMode.CLASSIC_SPACED)
        repository.addExamResult("Weekly Quiz", "Math 1st", today, 38.0, 40.0)
        repository.addWeakTopic("Physics", "মহাকর্ষ", "Escape velocity derivation")
        repository.addStudyVideo(
            title = "Vector Lecture 1",
            rawUrl = "https://youtu.be/dQw4w9WgXcQ",
            subjectLabel = "Physics"
        )
        repository.upsertMentorMemory(
            category = MemoryCategory.GOAL,
            memoryKey = "goal_buet",
            content = "Target BUET CSE",
            importance = 5
        )

        val jsonV5 = repository.exportBackupJson()
        repository.resetRoutineAndLab(today)
        assertEquals(0, repository.extraMissions.first().size)
        assertEquals(0, repository.examResults.first().size)
        assertEquals(0, repository.dailyStudyLogs.first().size)

        val payload = BackupManager.parseAndValidate(jsonV5)
        assertEquals(5, payload.schemaVersion)
        val res = repository.restoreFromBackup(payload)
        assertTrue(res is OperationResult.Success)

        val restoredSettings = repository.examSettings.first()
        assertEquals(2, restoredSettings.shiftDays)
        assertEquals(18, restoredSettings.weeklyTargetHours)
        assertEquals("Revise vector cross product", repository.routineDaysMap.first()[0]?.dailyNote)
        assertEquals(1800L, repository.routineDaysMap.first()[0]?.studySeconds)
        assertEquals(1, repository.extraMissions.first().size)
        assertEquals(5, repository.revisionTasks.first().size)
        assertEquals(1, repository.examResults.first().size)
        assertEquals(1, repository.weakTopics.first().size)
        assertEquals(1, repository.studyVideos.first().size)
        assertEquals("Vector Lecture 1", repository.studyVideos.first().first().title)
        assertTrue(repository.getAllMentorMemories().any { it.memoryKey == "goal_buet" })
        val restoredLog = repository.dailyStudyLogs.first().first { it.epochDay == today }
        assertEquals(1800L, restoredLog.pomodoroSeconds)
        assertEquals(900L, restoredLog.onlineStudySeconds)

        // Ensure v4, v3 & v2 backup JSON still validate cleanly
        val jsonV4Compat = jsonV5.replace(Regex("\"schemaVersion\"\\s*:\\s*5"), "\"schemaVersion\": 4")
        assertEquals(4, BackupManager.parseAndValidate(jsonV4Compat).schemaVersion)
        val jsonV3Compat = jsonV5.replace(Regex("\"schemaVersion\"\\s*:\\s*5"), "\"schemaVersion\": 3")
        assertEquals(3, BackupManager.parseAndValidate(jsonV3Compat).schemaVersion)
        val jsonV2Compat = jsonV5.replace(Regex("\"schemaVersion\"\\s*:\\s*5"), "\"schemaVersion\": 2")
        assertEquals(2, BackupManager.parseAndValidate(jsonV2Compat).schemaVersion)
    }

    @Test
    fun `compose UI launches dashboard and navigates across subjects, routine 154, and study lab`() {
        composeTestRule.setContent {
            HscMissionApp()
        }
        composeTestRule.waitForIdle()

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            try {
                composeTestRule.onNodeWithTag("active_routine_day_card").assertIsDisplayed()
                true
            } catch (_: AssertionError) {
                false
            }
        }

        // Switch Today -> 154-Day Routine sub-tab
        composeTestRule.onNodeWithTag("subtab_routine_154").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("routine_explorer_list").assertIsDisplayed()

        // Switch back to Today and navigate to Study Lab tab
        composeTestRule.onNodeWithTag("nav_study_lab").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("study_lab_open_mentor").assertIsDisplayed()
        composeTestRule.onNodeWithTag("study_lab_list")
            .performScrollToNode(hasTestTag("focus_timer_card"))
        composeTestRule.onNodeWithTag("focus_timer_card").assertIsDisplayed()

        // Navigate to Subjects and verify Bengali chapters
        composeTestRule.onNodeWithTag("nav_subjects").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            try {
                composeTestRule.onNodeWithTag("subject_card_Physics").assertIsDisplayed()
                true
            } catch (_: AssertionError) {
                false
            }
        }

        composeTestRule.onNodeWithTag("subject_card_Physics").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("subject_detail_list")
            .performScrollToNode(hasText("ভেক্টর"))
        composeTestRule.onNodeWithText("ভেক্টর").assertIsDisplayed()

        composeTestRule.onNodeWithTag("subject_detail_list")
            .performScrollToNode(hasText("তাপগতিবিদ্যা"))
        composeTestRule.onNodeWithText("তাপগতিবিদ্যা").assertIsDisplayed()
    }

    @Test
    fun `room migrates cleanly from v1 through v6 preserving existing data`() = runTest {
        val migratedDbName = "migrated_v1_to_v6.db"
        context.deleteDatabase(migratedDbName)

        // Create an authentic v1 schema database directly using SQLite
        val factory = FrameworkSQLiteOpenHelperFactory()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(migratedDbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS `subjects` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `color_key` TEXT NOT NULL, `sort_order` INTEGER NOT NULL)")
                    db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_subjects_name` ON `subjects` (`name`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `chapters` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `subject_id` INTEGER NOT NULL, `paper_number` INTEGER NOT NULL, `title` TEXT NOT NULL, `sort_order` INTEGER NOT NULL, `is_completed` INTEGER NOT NULL, `completed_at_epoch_day` INTEGER, `completed_at_timestamp` INTEGER, FOREIGN KEY(`subject_id`) REFERENCES `subjects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                    db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_chapters_subject_id_paper_number_title` ON `chapters` (`subject_id`, `paper_number`, `title`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_chapters_subject_id` ON `chapters` (`subject_id`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `missions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `start_epoch_day` INTEGER NOT NULL, `end_epoch_day` INTEGER NOT NULL, `target_chapter_count` INTEGER NOT NULL, `daily_target_count` INTEGER NOT NULL, `created_at_timestamp` INTEGER NOT NULL)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `mission_chapters` (`mission_id` INTEGER NOT NULL, `chapter_id` INTEGER NOT NULL, PRIMARY KEY(`mission_id`, `chapter_id`), FOREIGN KEY(`mission_id`) REFERENCES `missions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(`chapter_id`) REFERENCES `chapters`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_mission_chapters_mission_id` ON `mission_chapters` (`mission_id`)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS `index_mission_chapters_chapter_id` ON `mission_chapters` (`chapter_id`)")
                    db.execSQL("CREATE TABLE IF NOT EXISTS `exam_settings` (`id` INTEGER NOT NULL, `exam_title` TEXT NOT NULL, `exam_date_epoch_day` INTEGER, `has_initialized_defaults` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                    db.execSQL("INSERT INTO `exam_settings` (`id`, `exam_title`, `exam_date_epoch_day`, `has_initialized_defaults`) VALUES (1, 'HSC 2027', 21000, 1)")
                    db.execSQL("INSERT INTO `subjects` (`id`, `name`, `color_key`, `sort_order`) VALUES (1, 'Physics', 'teal', 1)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()
        factory.create(config).writableDatabase.close()

        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, migratedDbName)
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
                AppDatabase.MIGRATION_4_5,
                AppDatabase.MIGRATION_5_6
            )
            .allowMainThreadQueries()
            .build()
        val migratedRepo = StudyRepository(migratedDb)
        val settings = migratedRepo.examSettings.first()
        assertEquals("HSC 2027", settings.examTitle)
        assertEquals(21000L, settings.examDateEpochDay)
        assertEquals(14, settings.weeklyTargetHours)

        val conv = migratedRepo.getOrCreateActiveConversation(null)
        migratedRepo.addMentorMessage(conversationId = conv.id, isFromUser = true, text = "Test prompt")
        assertEquals(1, migratedRepo.getMessagesForConversation(conv.id).size)

        migratedRepo.upsertMentorMemory(
            category = MemoryCategory.WEAKNESS,
            memoryKey = "weakness_physics",
            content = "Struggles with Rotational Mechanics",
            importance = 4,
            sourceConversationId = conv.id
        )
        assertEquals(1, migratedRepo.getAllMentorMemories().size)

        val videoRes = migratedRepo.addStudyVideo(
            title = "Optics Class",
            rawUrl = "https://www.youtube.com/watch?v=abc123XYZ",
            subjectLabel = "Physics"
        )
        assertTrue(videoRes is OperationResult.Success)
        assertEquals(1, migratedRepo.studyVideos.first().size)

        migratedRepo.addOnlineStudySeconds(300L, todayEpochDay = 20500L)
        assertEquals(300L, migratedRepo.dailyStudyLogs.first().first { it.epochDay == 20500L }.onlineStudySeconds)

        migratedDb.close()
        context.deleteDatabase(migratedDbName)
    }

    @Test
    fun `anas pir user progress snapshot embeds live syllabus, shift, revisions, and weak topics`() = runTest {
        val today = DateUtils.toEpochDay(2026, 4, 15)
        repository.ensureInitialized(today)
        repository.setExamDeadline(today + 100L, "HSC 2027")
        repository.shiftRoutineByDays(3)
        repository.addWeakTopic("Chemistry", "জৈব রসায়ন", "Reaction mechanism")
        repository.addRevisionPlanForDay(0, today - 2L) // overdue

        val state = StudyUiState(
            isLoading = false,
            dashboard = StudyCalculations.summarizeDashboard(
                subjectsWithChapters = repository.subjectsWithChapters.first(),
                missionsWithChapters = repository.missionsWithChapters.first(),
                settings = repository.examSettings.first(),
                todayEpochDay = today
            ),
            routine = StudyCalculations.summarizeRoutine(
                settings = repository.examSettings.first(),
                dayStatesMap = repository.routineDaysMap.first(),
                extraMissions = repository.extraMissions.first()
            ),
            studyLab = StudyCalculations.summarizeStudyLab(
                settings = repository.examSettings.first(),
                dayStatesMap = repository.routineDaysMap.first(),
                revisionTasks = repository.revisionTasks.first(),
                examResults = repository.examResults.first(),
                weakTopics = repository.weakTopics.first(),
                todayEpochDay = today
            ),
            examSettings = repository.examSettings.first()
        )

        val snapshot = AnasPirMentorService.buildUserProgressSnapshot(state)
        assertTrue(snapshot.contains("0/46 chapters"))
        assertTrue(snapshot.contains("Days Remaining Until HSC: 100 days"))
        assertTrue(snapshot.contains("Routine Shifted/Delayed: +3 days"))
        assertTrue(snapshot.contains("জৈব রসায়ন"))
        assertTrue(snapshot.contains("ভেক্টর"))
    }

    @Test
    fun `mentor messages persist and clear cleanly in room`() = runTest {
        repository.ensureInitialized()
        repository.addMentorMessage(isFromUser = true, text = "আজকে পড়া হয়নি")
        repository.addMentorMessage(isFromUser = false, text = "লজ্জা করে না?!")

        val saved = repository.getAllMentorMessages()
        assertEquals(2, saved.size)
        assertTrue(saved[0].isFromUser)
        assertFalse(saved[1].isFromUser)

        repository.clearMentorMessages()
        assertTrue(repository.getAllMentorMessages().isEmpty())
    }

    @Test
    fun `compose UI opens Anas Pir mentor screen from dashboard and returns cleanly`() {
        composeTestRule.setContent {
            HscMissionApp()
        }
        composeTestRule.waitForIdle()

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            try {
                composeTestRule.onNodeWithTag("open_anas_pir_button").assertIsDisplayed()
                true
            } catch (_: AssertionError) {
                false
            }
        }

        composeTestRule.onNodeWithTag("open_anas_pir_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("mentor_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mentor_live_stats_strip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mentor_reality_check_cta").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mentor_chat_input").assertIsDisplayed()

        composeTestRule.onNodeWithTag("mentor_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("active_routine_day_card").assertIsDisplayed()
    }

    @Test
    fun `youtube url parser normalizes videos, playlists, live streams, builds unified theater player, and rejects unsafe links`() {
        val watch = YouTubeUrlParser.parse("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
        assertNotNull(watch)
        assertFalse(watch!!.isPlaylist)
        assertEquals("dQw4w9WgXcQ", watch.videoId)
        assertTrue(watch.buildEmbedUrl().contains("youtube-nocookie.com/embed/dQw4w9WgXcQ"))

        val shortUrl = YouTubeUrlParser.parse("youtu.be/abc123XYZ")
        assertNotNull(shortUrl)
        assertEquals("abc123XYZ", shortUrl!!.videoId)

        val playlist = YouTubeUrlParser.parse("https://youtube.com/playlist?list=PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf")
        assertNotNull(playlist)
        assertTrue(playlist!!.isPlaylist)
        assertEquals("PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf", playlist.playlistId)
        assertTrue(playlist.buildEmbedUrl().contains("youtube.com/embed/videoseries?list=PLrAXtmErZgOeiKm4sgNOknGvNjby9efdf"))
        assertTrue(playlist.buildTheaterPlayerHtml().contains("listType: 'playlist'"))

        // Share sheet text containing extra words + tracking params
        val sharedText = YouTubeUrlParser.parse("Watch HSC Physics Vector Class https://youtu.be/dQw4w9WgXcQ?si=share123 now!")
        assertNotNull(sharedText)
        assertEquals("dQw4w9WgXcQ", sharedText!!.videoId)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", sharedText.normalizedUrl)

        val liveWithPlaylist = YouTubeUrlParser.parse("https://m.youtube.com/live/live987654?list=PL1234567890")
        assertNotNull(liveWithPlaylist)
        assertTrue(liveWithPlaylist!!.isPlaylist)
        assertEquals("live987654", liveWithPlaylist.videoId)
        assertEquals("PL1234567890", liveWithPlaylist.playlistId)

        // Verify unified YT.Player supports seamless episode switching without origin mismatch or listType conflicts
        val theaterHtml = liveWithPlaylist.buildTheaterPlayerHtml(episodeVideoId = "live987654", initialSpeed = 1.5f)
        assertTrue(theaterHtml.contains("window.hscLoadVideo"))
        assertTrue(theaterHtml.contains("window.hscPlay"))
        assertTrue(theaterHtml.contains("window.hscSeekDelta"))
        assertTrue(theaterHtml.contains("window.HscPlayerBridge.onPlayerReady"))
        assertFalse(theaterHtml.contains("origin:"))
        assertFalse(theaterHtml.contains("listType:"))

        assertNull(YouTubeUrlParser.parse("javascript:alert(1)"))
        assertNull(YouTubeUrlParser.parse("https://evil.example.com/watch?v=dQw4w9WgXcQ"))
        assertNull(YouTubeUrlParser.parse("file:///etc/passwd"))
        assertNull(YouTubeUrlParser.parse("   "))
    }

    @Test
    fun `user preferences persists personal gemini api key and mentor service builds valid REST payload`() = runTest {
        val prefs = com.example.data.local.UserPreferences(context)
        assertEquals("", prefs.geminiApiKey.first())

        prefs.setGeminiApiKey("  AIzaTestKey123456  ")
        assertEquals("AIzaTestKey123456", prefs.geminiApiKey.first())

        val prior = listOf(
            com.example.data.local.MentorMessageEntity(id = 1, isFromUser = true, text = "Hello"),
            com.example.data.local.MentorMessageEntity(id = 2, isFromUser = false, text = "Start reading")
        )
        val json = AnasPirMentorService.buildDirectGeminiRequestJson(
            priorMessages = prior,
            userPrompt = "Roast me",
            progressData = "Syllabus 0/46",
            imageBase64Jpeg = "AQID"
        )
        val parsedPayload = org.json.JSONObject(json)
        assertTrue(parsedPayload.has("system_instruction"))
        val contentsArr = parsedPayload.getJSONArray("contents")
        val lastTurnText = contentsArr.getJSONObject(contentsArr.length() - 1)
            .getJSONArray("parts")
            .getJSONObject(1)
            .getString("text")
        assertTrue(lastTurnText.contains("Syllabus 0/46"))
        assertTrue(lastTurnText.contains("Roast me"))
        assertTrue(json.contains("inline_data"))

        val fakeResponse = """{"candidates":[{"content":{"parts":[{"text":"The Slap: পড়া শুরু কর।"}]}}]}"""
        assertEquals(
            "The Slap: পড়া শুরু কর।",
            AnasPirMentorService.parseDirectGeminiResponseText(fakeResponse)
        )

        prefs.setGeminiApiKey("")
        assertEquals("", prefs.geminiApiKey.first())
    }

    @Test
    fun `study video CRUD and atomic addStudySeconds work accurately`() = runTest {
        val today = DateUtils.toEpochDay(2026, 4, 15)
        repository.ensureInitialized(today)

        val res = repository.addStudyVideo(
            title = "HSC Chemistry Organic Playlist",
            rawUrl = "https://www.youtube.com/playlist?list=PLOrganicChem2027",
            subjectLabel = "Chemistry"
        )
        assertTrue(res is OperationResult.Success)
        val id = (res as OperationResult.Success).data

        val listAfterAdd = repository.studyVideos.first()
        assertEquals(1, listAfterAdd.size)
        assertTrue(listAfterAdd.first().isPlaylist)
        assertEquals("Chemistry", listAfterAdd.first().subjectLabel)

        repository.toggleStudyVideoWatched(id, true)
        assertTrue(repository.studyVideos.first().first().isWatched)

        repository.deleteStudyVideo(id)
        assertTrue(repository.studyVideos.first().isEmpty())

        // Atomic timer increment creates row if absent and accumulates accurately
        repository.addStudySeconds(5, 12L)
        repository.addStudySeconds(5, 8L)
        assertEquals(20L, repository.routineDaysMap.first()[5]?.studySeconds)
    }

    @Test
    fun `compose UI opens Focus Watch from dashboard, adds playlist, and returns cleanly`() {
        composeTestRule.setContent {
            HscMissionApp()
        }
        composeTestRule.waitForIdle()

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            try {
                composeTestRule.onNodeWithTag("open_focus_watch_button").assertIsDisplayed()
                true
            } catch (_: AssertionError) {
                false
            }
        }

        composeTestRule.onNodeWithTag("open_focus_watch_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("focus_watch_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("watch_summary_card").assertIsDisplayed()

        // Open Add Class dialog and save a playlist
        composeTestRule.onNodeWithTag("watch_add_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("watch_add_title_input").performTextInput("Vector One Shot")
        composeTestRule.onNodeWithTag("watch_add_url_input")
            .performTextInput("https://youtube.com/playlist?list=PLPhysicsVector123")
        composeTestRule.onNodeWithTag("watch_add_save_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            try {
                composeTestRule.onNodeWithText("Vector One Shot").assertIsDisplayed()
                true
            } catch (_: AssertionError) {
                false
            }
        }

        // Return to Dashboard
        composeTestRule.onNodeWithTag("watch_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("active_routine_day_card").assertIsDisplayed()
    }

    @Test
    fun `compose UI opens Mentor API key dialog and Routine chapter jump dialog smoothly`() {
        composeTestRule.setContent {
            HscMissionApp()
        }
        composeTestRule.waitForIdle()

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            try {
                composeTestRule.onNodeWithTag("open_anas_pir_button").assertIsDisplayed()
                true
            } catch (_: AssertionError) {
                false
            }
        }

        // Verify Mentor API key dialog
        composeTestRule.onNodeWithTag("open_anas_pir_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mentor_api_key_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mentor_api_key_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mentor_back_button").performClick()
        composeTestRule.waitForIdle()

        // Verify Routine 154 chapter jump LazyColumn dialog
        composeTestRule.onNodeWithTag("subtab_routine_154").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("routine_chapter_jump_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("routine_chapter_jump_dialog").assertIsDisplayed()
    }

    @Test
    fun `youtube playlist fetcher parses ytInitialData JSON and Atom XML accurately`() {
        val sampleJson = """
            {
              "contents": {
                "twoColumnBrowseResultsRenderer": {
                  "tabs": [{
                    "tabRenderer": {
                      "content": {
                        "sectionListRenderer": {
                          "contents": [{
                            "itemSectionRenderer": {
                              "contents": [{
                                "playlistVideoListRenderer": {
                                  "contents": [
                                    {
                                      "playlistVideoRenderer": {
                                        "videoId": "vidAlpha111",
                                        "title": { "runs": [{ "text": "Lecture 1 - Vector Basics" }] },
                                        "lengthText": { "simpleText": "42:10" }
                                      }
                                    },
                                    {
                                      "playlistVideoRenderer": {
                                        "videoId": "vidBeta222",
                                        "title": { "simpleText": "Lecture 2 - Dot & Cross Product" },
                                        "lengthText": { "simpleText": "55:04" }
                                      }
                                    },
                                    {
                                      "playlistVideoRenderer": {
                                        "videoId": "vidAlpha111",
                                        "title": { "simpleText": "Duplicate skipped" }
                                      }
                                    }
                                  ]
                                }
                              }]
                            }
                          }]
                        }
                      }
                    }
                  }]
                }
              }
            }
        """.trimIndent()

        val parsedJsonEpisodes = YouTubePlaylistFetcher.parseYtInitialDataJson(sampleJson)
        assertEquals(2, parsedJsonEpisodes.size)
        assertEquals("vidAlpha111", parsedJsonEpisodes[0].videoId)
        assertEquals(1, parsedJsonEpisodes[0].episodeIndex)
        assertEquals("Lecture 1 - Vector Basics", parsedJsonEpisodes[0].title)
        assertEquals("42:10", parsedJsonEpisodes[0].durationText)
        assertEquals("vidBeta222", parsedJsonEpisodes[1].videoId)
        assertEquals(2, parsedJsonEpisodes[1].episodeIndex)

        val sampleXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns:yt="http://www.youtube.com/xml/schemas/2015">
              <title>Vector Playlist</title>
              <entry>
                <yt:videoId>xmlVid001</yt:videoId>
                <title>One Shot Part 1</title>
              </entry>
              <entry>
                <yt:videoId>xmlVid002</yt:videoId>
                <title>One Shot Part 2</title>
              </entry>
            </feed>
        """.trimIndent()

        val parsedXmlEpisodes = YouTubePlaylistFetcher.parseAtomFeedXml(sampleXml)
        assertEquals(2, parsedXmlEpisodes.size)
        assertEquals("xmlVid001", parsedXmlEpisodes[0].videoId)
        assertEquals("One Shot Part 1", parsedXmlEpisodes[0].title)
        assertEquals("xmlVid002", parsedXmlEpisodes[1].videoId)
    }

    @Test
    fun `progression summary aggregates daily weekly monthly study buckets and CSV export`() = runTest {
        val today = DateUtils.toEpochDay(2026, 4, 15)
        repository.ensureInitialized(today)

        repository.addStudySeconds(0, 2700L, todayEpochDay = today)
        repository.addOnlineStudySeconds(1800L, todayEpochDay = today)
        repository.addOnlineStudySeconds(3600L, todayEpochDay = today - 8L)

        val report = StudyCalculations.summarizeStudyReport(
            dailyLogs = repository.dailyStudyLogs.first(),
            settings = repository.examSettings.first(),
            dayStatesMap = repository.routineDaysMap.first(),
            subjectsWithChapters = repository.subjectsWithChapters.first(),
            revisionTasks = repository.revisionTasks.first(),
            todayEpochDay = today
        )

        assertEquals(2700L, report.todayPomodoroSeconds)
        assertEquals(1800L, report.todayOnlineSeconds)
        assertEquals(7, report.dailyBuckets.size)
        assertEquals(8, report.weeklyBuckets.size)
        assertEquals(6, report.monthlyBuckets.size)
        assertEquals(28, report.heatmap28Days.size)
        assertEquals(8100L, report.allTimeTotalSeconds)

        val csv = repository.exportDailyStudyReportCsv()
        assertTrue(csv.contains("Date,PomodoroMinutes,OnlineStudyMinutes,TotalStudyMinutes,ChaptersFinished,RevisionsDone,RoutineDaysDone"))
        assertTrue(csv.contains("\"2026-04-15\",45,30,75"))
    }

    @Test
    fun `anas pir model config, error classification, model list parsing, and SSE parser work accurately`() = runTest {
        assertEquals("gemini-3.8-flash", GeminiModelConfig.PRIMARY_TEXT_MODEL)
        assertEquals("gemini-3.5-flash-lite", GeminiModelConfig.FALLBACK_TEXT_MODEL)
        assertFalse(GeminiModelConfig.PRIMARY_TEXT_MODEL.contains("2.5"))
        assertFalse(GeminiModelConfig.FALLBACK_TEXT_MODEL.contains("2.5"))

        val sseLine = """data: {"candidates":[{"content":{"parts":[{"text":"আরে ভাই, "}]}}]}"""
        assertEquals("আরে ভাই, ", AnasPirMentorService.extractSseDeltaText(sseLine))
        assertEquals("", AnasPirMentorService.extractSseDeltaText("data: [DONE]"))

        val modelsJson = """
            {
              "models": [
                {"name":"models/gemini-3.8-flash","supportedGenerationMethods":["generateContent","countTokens"]},
                {"name":"models/gemini-3.5-flash-lite","supportedGenerationMethods":["generateContent"]},
                {"name":"models/embedding-001","supportedGenerationMethods":["embedContent"]}
              ]
            }
        """.trimIndent()
        val parsedModels = AnasPirMentorService.parseAvailableModelNames(modelsJson)
        assertEquals(listOf("gemini-3.8-flash", "gemini-3.5-flash-lite"), parsedModels)

        val err401 = AnasPirMentorService.classifyHttpError(401, """{"error":{"message":"Unauthorized"}}""", "gemini-3.8-flash")
        assertTrue(err401.kind is DirectGeminiErrorKind.InvalidKey)
        val err403 = AnasPirMentorService.classifyHttpError(403, """{"error":{"message":"Referer restriction","status":"PERMISSION_DENIED"}}""", "gemini-3.8-flash")
        assertTrue(err403.kind is DirectGeminiErrorKind.ProjectRestricted)
        val err404 = AnasPirMentorService.classifyHttpError(404, """{"error":{"message":"Model not found","status":"NOT_FOUND"}}""", "gemini-3.8-flash")
        assertTrue(err404.kind is DirectGeminiErrorKind.ModelUnavailable)
        val err429 = AnasPirMentorService.classifyHttpError(429, """{"error":{"message":"Quota exceeded","status":"RESOURCE_EXHAUSTED"}}""", "gemini-3.8-flash")
        assertTrue(err429.kind is DirectGeminiErrorKind.QuotaExceeded)

        val payloadJson = AnasPirMentorService.buildDirectGeminiRequestJson(
            priorMessages = emptyList(),
            userPrompt = "Help me",
            progressData = "Today 0m",
            memoryContext = "### LONG-TERM STUDENT MEMORY:\n- [Goal] BUET CSE"
        )
        val root = org.json.JSONObject(payloadJson)
        val genConfig = root.getJSONObject("generationConfig")
        assertEquals(1400, genConfig.getInt("maxOutputTokens"))
        assertTrue(payloadJson.contains("BUET CSE"))

        val prefs = UserPreferences(context)
        assertEquals(RevisionScheduleMode.AUTO_WEEKLY_7D, prefs.revisionScheduleMode.first())
        assertEquals(100, prefs.soundBoostPercent.first())
        prefs.setSoundBoostPercent(175)
        assertEquals(175, prefs.soundBoostPercent.first())
        prefs.setSoundBoostPercent(100)
    }

    @Test
    fun `playlist continuation token parser and mentor memory extraction with rolling summary work accurately`() = runTest {
        val page1Json = """
            {
              "metadata": {"playlistMetadataRenderer": {"title": "Physics 1st Paper Full"}},
              "contents": {
                "twoColumnBrowseResultsRenderer": {
                  "tabs": [{
                    "tabRenderer": {
                      "content": {
                        "sectionListRenderer": {
                          "contents": [{
                            "itemSectionRenderer": {
                              "contents": [{
                                "playlistVideoListRenderer": {
                                  "contents": [
                                    {"playlistVideoRenderer": {"videoId": "vid101", "title": {"simpleText": "Lecture 101"}}},
                                    {"continuationItemRenderer": {"continuationEndpoint": {"continuationCommand": {"token": "CONT_TOKEN_PAGE_2"}}}}
                                  ]
                                }
                              }]
                            }
                          }]
                        }
                      }
                    }
                  }]
                }
              }
            }
        """.trimIndent()

        val seen = HashSet<String>()
        val page1 = YouTubePlaylistFetcher.parsePlaylistJsonPage(page1Json, seen, startIndex = 1)
        assertEquals("Physics 1st Paper Full", page1.playlistTitle)
        assertEquals(1, page1.episodes.size)
        assertEquals("CONT_TOKEN_PAGE_2", page1.continuationToken)

        val page2Json = """
            {
              "onResponseReceivedActions": [{
                "appendContinuationItemsAction": {
                  "continuationItems": [
                    {"playlistVideoRenderer": {"videoId": "vid102", "title": {"simpleText": "Lecture 102"}}},
                    {"playlistVideoRenderer": {"videoId": "vid101", "title": {"simpleText": "Dup skipped"}}}
                  ]
                }
              }]
            }
        """.trimIndent()
        val page2 = YouTubePlaylistFetcher.parsePlaylistJsonPage(page2Json, seen, startIndex = 2)
        assertEquals(1, page2.episodes.size)
        assertEquals("vid102", page2.episodes[0].videoId)
        assertEquals(2, page2.episodes[0].episodeIndex)
        assertNull(page2.continuationToken)

        // Memory extraction + rolling summary + dedup
        val extracted = MentorMemoryManager.extractCandidateMemories(
            userPrompt = "My goal is BUET CSE, I am weak in Physics ভেক্টর, please explain in Bangla",
            assistantReply = "ঠিক আছে, চল ধাপে ধাপে শুরু করি।"
        )
        assertTrue(extracted.any { it.category == MemoryCategory.GOAL })
        assertTrue(extracted.any { it.category == MemoryCategory.WEAKNESS && it.memoryKey == "weakness_physics" })
        assertTrue(extracted.any { it.category == MemoryCategory.PREFERENCE })

        repository.ensureInitialized()
        val convId = repository.createMentorConversation("Physics Help")
        extracted.forEach {
            repository.upsertMentorMemory(it.category, it.memoryKey, it.content, it.importance, convId)
        }
        // Upserting same key updates rather than duplicating
        repository.upsertMentorMemory(MemoryCategory.WEAKNESS, "weakness_physics", "Updated weakness", 5, convId)
        val physicsMemories = repository.getAllMentorMemories().filter { it.memoryKey == "weakness_physics" }
        assertEquals(1, physicsMemories.size)
        assertEquals("Updated weakness", physicsMemories[0].content)

        val longMessages = (1..18).map { idx ->
            MentorMessageEntity(
                id = idx.toLong(),
                conversationId = convId,
                isFromUser = idx % 2 == 1,
                text = "Turn message number $idx about Rotational Mechanics"
            )
        }
        val summaryPair = MentorMemoryManager.buildRollingSummaryIfNeeded("", longMessages, lastSummarizedCount = 0)
        assertNotNull(summaryPair)
        assertEquals(6, summaryPair!!.second)
        assertTrue(summaryPair.first.contains("Turn message number"))
    }

    @Test
    fun `compose UI switches progression report tabs and opens course curriculum in Focus Watch`() {
        composeTestRule.setContent {
            HscMissionApp()
        }
        composeTestRule.waitForIdle()

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            try {
                composeTestRule.onNodeWithTag("open_focus_watch_button").assertIsDisplayed()
                true
            } catch (_: AssertionError) {
                false
            }
        }

        // Verify Progression Report Card in Study Lab
        composeTestRule.onNodeWithTag("nav_study_lab").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("study_lab_list")
            .performScrollToNode(hasTestTag("progression_report_card"))
        composeTestRule.onNodeWithTag("report_tab_weekly").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("report_tab_monthly").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("report_tab_daily").performClick()
        composeTestRule.waitForIdle()

        // Navigate back to Watch and verify Udemy-style course curriculum view
        composeTestRule.onNodeWithTag("nav_dashboard").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("open_focus_watch_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("watch_add_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("watch_add_title_input").performTextInput("Physics Thermodynamics Course")
        composeTestRule.onNodeWithTag("watch_add_url_input")
            .performTextInput("https://youtube.com/playlist?list=PLThermoCourse99")
        composeTestRule.onNodeWithTag("watch_add_save_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            try {
                composeTestRule.onNodeWithText("Physics Thermodynamics Course").assertIsDisplayed()
                true
            } catch (_: AssertionError) {
                false
            }
        }

        // Open Course Detail -> shows Pinned Player, Rotate, Sound Boost, Curriculum
        composeTestRule.onNodeWithText("Physics Thermodynamics Course").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("watch_inline_player").assertIsDisplayed()
        composeTestRule.onNodeWithTag("watch_rotate_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("watch_curriculum_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("watch_sound_boost_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("watch_sound_boost_slider").assertIsDisplayed()

        // Back once -> returns to Course Library, back twice -> Dashboard
        composeTestRule.onNodeWithTag("watch_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("watch_back_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("active_routine_day_card").assertIsDisplayed()

        // Verify Mentor Conversations & Memories dialogs
        composeTestRule.onNodeWithTag("open_anas_pir_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mentor_new_chat_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mentor_conversations_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mentor_conversations_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Close").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("mentor_memories_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mentor_memories_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("mentor_memory_input").performTextInput("Finish Vector today")
        composeTestRule.onNodeWithTag("mentor_memory_add_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Close").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("mentor_back_button").performClick()
        composeTestRule.waitForIdle()

        // Verify Settings Cloud Sync Card
        composeTestRule.onNodeWithTag("nav_settings").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_cloud_sync_card").assertIsDisplayed()
    }
}
