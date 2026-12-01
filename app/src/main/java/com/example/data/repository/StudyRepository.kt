package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.BackupManager
import com.example.data.local.BackupPayload
import com.example.data.local.ChapterEntity
import com.example.data.local.DailyStudyLogEntity
import com.example.data.local.ExamResultEntity
import com.example.data.local.ExamSettingsEntity
import com.example.data.local.ExtraMissionEntity
import com.example.data.local.MemoryCategory
import com.example.data.local.MentorConversationEntity
import com.example.data.local.MentorMemoryEntity
import com.example.data.local.MentorMessageEntity
import com.example.data.local.MissionChapterCrossRef
import com.example.data.local.MissionEntity
import com.example.data.local.MissionWithChapters
import com.example.data.local.PlaylistEpisodeEntity
import com.example.data.local.PreloadedSyllabus
import com.example.data.local.RevisionScheduleMode
import com.example.data.local.RevisionTaskEntity
import com.example.data.local.RoutineDayStateEntity
import com.example.data.local.StudyVideoEntity
import com.example.data.local.SubjectEntity
import com.example.data.local.SubjectWithChapters
import com.example.data.local.WeakTopicEntity
import com.example.domain.DateUtils
import com.example.domain.Master154Routine
import com.example.domain.YouTubeUrlParser
import com.example.firebase.CloudDocIds
import com.example.firebase.CloudSnapshotBundle
import com.example.watch.FetchedPlaylistEpisode
import com.example.watch.PlaylistFetchResult
import com.example.watch.YouTubePlaylistFetcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed class OperationResult<out T> {
    data class Success<T>(val data: T) : OperationResult<T>()
    data class Error(val message: String) : OperationResult<Nothing>()
}

data class RoutineDayToggleOutcome(
    val dayNumber: Int,
    val isNowCompleted: Boolean,
    val revisionScheduledForTitle: String? = null
)

data class RevisionCompletionOutcome(
    val chapterTitle: String,
    val completedCycle: Int,
    val nextCycleNumber: Int? = null,
    val nextDueEpochDay: Long? = null
)

data class LocalStudySnapshot(
    val settings: ExamSettingsEntity?,
    val subjectsWithChapters: List<SubjectWithChapters>,
    val missionsWithChapters: List<MissionWithChapters>,
    val routineDays: List<RoutineDayStateEntity>,
    val extraMissions: List<ExtraMissionEntity>,
    val revisionTasks: List<RevisionTaskEntity>,
    val examResults: List<ExamResultEntity>,
    val weakTopics: List<WeakTopicEntity>,
    val studyVideos: List<StudyVideoEntity>,
    val playlistEpisodes: List<PlaylistEpisodeEntity>,
    val dailyStudyLogs: List<DailyStudyLogEntity>,
    val mentorConversations: List<MentorConversationEntity>,
    val mentorMessages: List<MentorMessageEntity>,
    val mentorMemories: List<MentorMemoryEntity>
)

class StudyRepository(private val db: AppDatabase) {
    private val subjectDao = db.subjectDao()
    private val chapterDao = db.chapterDao()
    private val missionDao = db.missionDao()
    private val settingsDao = db.settingsDao()
    private val routineDayDao = db.routineDayDao()
    private val extraMissionDao = db.extraMissionDao()
    private val revisionTaskDao = db.revisionTaskDao()
    private val examResultDao = db.examResultDao()
    private val weakTopicDao = db.weakTopicDao()
    private val mentorConversationDao = db.mentorConversationDao()
    private val mentorMessageDao = db.mentorMessageDao()
    private val mentorMemoryDao = db.mentorMemoryDao()
    private val studyVideoDao = db.studyVideoDao()
    private val playlistEpisodeDao = db.playlistEpisodeDao()
    private val dailyStudyLogDao = db.dailyStudyLogDao()
    private val seedMutex = Mutex()
    private val conversationMutex = Mutex()

    val subjectsWithChapters: Flow<List<SubjectWithChapters>> =
        subjectDao.observeSubjectsWithChapters().map { list ->
            list.map { swc ->
                swc.copy(
                    chapters = swc.chapters.sortedWith(
                        compareBy<ChapterEntity> { it.paperNumber }
                            .thenBy { it.sortOrder }
                            .thenBy { it.id }
                    )
                )
            }
        }

    val missionsWithChapters: Flow<List<MissionWithChapters>> =
        missionDao.observeMissionsWithChapters().map { list ->
            list.map { mwc ->
                mwc.copy(
                    chapters = mwc.chapters.sortedWith(
                        compareBy<ChapterEntity> { it.subjectId }
                            .thenBy { it.paperNumber }
                            .thenBy { it.sortOrder }
                            .thenBy { it.id }
                    )
                )
            }
        }

    val examSettings: Flow<ExamSettingsEntity> =
        settingsDao.observeSettings().map { it ?: ExamSettingsEntity() }

    val routineDaysMap: Flow<Map<Int, RoutineDayStateEntity>> =
        routineDayDao.observeAllRoutineDays().map { list ->
            list.associateBy { it.dayIndex }
        }

    val extraMissions: Flow<List<ExtraMissionEntity>> =
        extraMissionDao.observeAllExtraMissions()

    val revisionTasks: Flow<List<RevisionTaskEntity>> =
        revisionTaskDao.observeAllRevisionTasks()

    val examResults: Flow<List<ExamResultEntity>> =
        examResultDao.observeAllExamResults()

    val weakTopics: Flow<List<WeakTopicEntity>> =
        weakTopicDao.observeAllWeakTopics()

    val mentorConversations: Flow<List<MentorConversationEntity>> =
        mentorConversationDao.observeConversations()

    val mentorMessages: Flow<List<MentorMessageEntity>> =
        mentorMessageDao.observeMessages()

    val mentorMemories: Flow<List<MentorMemoryEntity>> =
        mentorMemoryDao.observeAllMemories()

    val studyVideos: Flow<List<StudyVideoEntity>> =
        studyVideoDao.observeAllStudyVideos()

    val playlistEpisodes: Flow<List<PlaylistEpisodeEntity>> =
        playlistEpisodeDao.observeAllPlaylistEpisodes()

    val dailyStudyLogs: Flow<List<DailyStudyLogEntity>> =
        dailyStudyLogDao.observeAllLogs()

    fun observeMessagesForConversation(conversationId: Long): Flow<List<MentorMessageEntity>> =
        mentorMessageDao.observeMessagesForConversation(conversationId)

    suspend fun addStudyVideo(
        title: String,
        rawUrl: String,
        subjectLabel: String
    ): OperationResult<Long> {
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty()) {
            return OperationResult.Error("Please enter a class or playlist title.")
        }
        val parsed = YouTubeUrlParser.parse(rawUrl)
            ?: return OperationResult.Error("Enter a valid YouTube video or playlist link.")
        val cleanSubject = subjectLabel.trim().ifEmpty { "Physics" }
        val id = studyVideoDao.insertStudyVideo(
            StudyVideoEntity(
                title = trimmedTitle,
                originalUrl = parsed.normalizedUrl,
                videoId = parsed.videoId,
                playlistId = parsed.playlistId,
                subjectLabel = cleanSubject,
                isPlaylist = parsed.isPlaylist,
                preferInAppEmbed = null,
                lastWatchedVideoId = parsed.videoId
            )
        )
        return OperationResult.Success(id)
    }

    suspend fun refreshPlaylistEpisodes(courseId: Long): OperationResult<Int> {
        val course = studyVideoDao.getAllStudyVideos().firstOrNull { it.id == courseId }
            ?: return OperationResult.Error("Course not found.")
        val playlistId = course.playlistId?.takeIf { it.isNotBlank() }
        val existingByVideoId = playlistEpisodeDao.getEpisodesForCourse(courseId).associateBy { it.videoId }

        val fetched: List<FetchedPlaylistEpisode> = if (playlistId != null) {
            when (
                val res = YouTubePlaylistFetcher.fetchPlaylistResult(
                    playlistId = playlistId,
                    fallbackFirstVideoId = course.videoId
                )
            ) {
                is PlaylistFetchResult.Success -> res.episodes
                is PlaylistFetchResult.Failure -> {
                    return if (existingByVideoId.isNotEmpty()) {
                        OperationResult.Success(existingByVideoId.size)
                    } else {
                        OperationResult.Error(res.message)
                    }
                }
            }
        } else if (!course.videoId.isNullOrBlank()) {
            listOf(
                FetchedPlaylistEpisode(
                    videoId = course.videoId,
                    episodeIndex = 1,
                    title = course.title,
                    durationText = ""
                )
            )
        } else {
            emptyList()
        }

        if (fetched.isEmpty()) {
            return if (existingByVideoId.isNotEmpty()) {
                OperationResult.Success(existingByVideoId.size)
            } else {
                OperationResult.Error("Could not find any lectures in this playlist.")
            }
        }

        val entities = fetched.map { ep ->
            val old = existingByVideoId[ep.videoId]
            PlaylistEpisodeEntity(
                studyVideoId = courseId,
                videoId = ep.videoId,
                episodeIndex = ep.episodeIndex,
                title = ep.title,
                durationText = ep.durationText,
                isWatched = old?.isWatched ?: false
            )
        }

        db.withTransaction {
            playlistEpisodeDao.deleteEpisodesForCourse(courseId)
            playlistEpisodeDao.insertEpisodes(entities)
            if (course.lastWatchedVideoId.isNullOrBlank() && entities.isNotEmpty()) {
                studyVideoDao.setLastWatchedVideoId(courseId, entities.first().videoId)
            }
        }
        return OperationResult.Success(entities.size)
    }

    suspend fun togglePlaylistEpisodeWatched(episodeId: Long, watched: Boolean) {
        playlistEpisodeDao.setEpisodeWatched(episodeId, watched)
    }

    suspend fun markPlaylistEpisodePlayed(courseId: Long, videoId: String) {
        if (videoId.isNotBlank()) {
            studyVideoDao.setLastWatchedVideoId(courseId, videoId)
        }
    }

    suspend fun toggleStudyVideoWatched(id: Long, watched: Boolean) {
        studyVideoDao.setWatched(id, watched)
    }

    suspend fun deleteStudyVideo(id: Long) {
        studyVideoDao.deleteById(id)
    }

    // ---------------------------------------------------------
    // Multi-Turn Mentor Conversations & Structured Memories
    // ---------------------------------------------------------
    suspend fun getOrCreateActiveConversation(preferredId: Long? = null): MentorConversationEntity {
        return conversationMutex.withLock {
            if (preferredId != null && preferredId > 0L) {
                mentorConversationDao.getConversationById(preferredId)?.let { return@withLock it }
            }
            val existing = mentorConversationDao.getAllConversations().firstOrNull()
            if (existing != null) return@withLock existing

            val now = System.currentTimeMillis()
            val newId = mentorConversationDao.insertConversation(
                MentorConversationEntity(
                    title = "Anas Pir Session",
                    summary = "",
                    messageCountAtSummary = 0,
                    createdAtTimestamp = now,
                    updatedAtTimestamp = now
                )
            )
            mentorConversationDao.getConversationById(newId)
                ?: MentorConversationEntity(
                    id = newId,
                    title = "Anas Pir Session",
                    createdAtTimestamp = now,
                    updatedAtTimestamp = now
                )
        }
    }

    suspend fun createMentorConversation(title: String = "New Chat"): Long {
        val now = System.currentTimeMillis()
        val cleanTitle = title.trim().ifBlank { "New Chat" }.take(60)
        return mentorConversationDao.insertConversation(
            MentorConversationEntity(
                title = cleanTitle,
                summary = "",
                messageCountAtSummary = 0,
                createdAtTimestamp = now,
                updatedAtTimestamp = now
            )
        )
    }

    suspend fun getMentorConversation(id: Long): MentorConversationEntity? =
        mentorConversationDao.getConversationById(id)

    suspend fun updateConversationTitleIfDefault(conversationId: Long, firstUserMessage: String) {
        val conv = mentorConversationDao.getConversationById(conversationId) ?: return
        val now = System.currentTimeMillis()
        if (conv.title == "New Chat" || conv.title == "Anas Pir Session") {
            val cleaned = firstUserMessage
                .replace("\n", " ")
                .trim()
                .take(42)
                .ifBlank { conv.title }
            mentorConversationDao.updateTitle(conversationId, cleaned, now)
        } else {
            mentorConversationDao.updateTitle(conversationId, conv.title, now)
        }
    }

    suspend fun updateConversationSummary(
        conversationId: Long,
        summary: String,
        messageCountAtSummary: Int
    ) {
        mentorConversationDao.updateSummary(
            id = conversationId,
            summary = summary.trim(),
            messageCount = messageCountAtSummary.coerceAtLeast(0),
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun deleteMentorConversation(conversationId: Long) {
        db.withTransaction {
            mentorMessageDao.clearConversationMessages(conversationId)
            mentorConversationDao.deleteById(conversationId)
        }
    }

    suspend fun addMentorMessage(
        conversationId: Long = 1L,
        isFromUser: Boolean,
        text: String,
        hasImage: Boolean = false,
        isError: Boolean = false
    ): Long {
        return db.withTransaction {
            if (mentorConversationDao.getConversationById(conversationId) == null) {
                val now = System.currentTimeMillis()
                mentorConversationDao.insertConversation(
                    MentorConversationEntity(
                        id = conversationId,
                        title = "Anas Pir Session",
                        createdAtTimestamp = now,
                        updatedAtTimestamp = now
                    )
                )
            } else {
                val conv = mentorConversationDao.getConversationById(conversationId)
                if (conv != null) {
                    mentorConversationDao.updateTitle(
                        id = conversationId,
                        title = conv.title,
                        updatedAt = System.currentTimeMillis()
                    )
                }
            }
            mentorMessageDao.insertMessage(
                MentorMessageEntity(
                    conversationId = conversationId,
                    isFromUser = isFromUser,
                    text = text,
                    hasImage = hasImage,
                    isError = isError
                )
            )
        }
    }

    suspend fun getMessagesForConversation(conversationId: Long): List<MentorMessageEntity> =
        mentorMessageDao.getMessagesForConversation(conversationId)

    suspend fun getAllMentorMessages(): List<MentorMessageEntity> =
        mentorMessageDao.getAllMessages()

    suspend fun clearConversationMessages(conversationId: Long) {
        db.withTransaction {
            mentorMessageDao.clearConversationMessages(conversationId)
            mentorConversationDao.updateSummary(conversationId, "", 0, System.currentTimeMillis())
        }
    }

    suspend fun clearMentorMessages() {
        db.withTransaction {
            mentorMessageDao.clearAllMessages()
            mentorConversationDao.deleteAllConversations()
        }
    }

    suspend fun getAllMentorMemories(): List<MentorMemoryEntity> =
        mentorMemoryDao.getAllMemories()

    suspend fun upsertMentorMemory(
        category: MemoryCategory,
        memoryKey: String,
        content: String,
        importance: Int = 3,
        sourceConversationId: Long? = null
    ): Long {
        val normalizedKey = memoryKey.trim().lowercase()
            .replace(Regex("[^a-z0-9_\\-]"), "_")
            .trim('_')
            .take(80)
            .ifBlank { "note_${System.currentTimeMillis()}" }
        val cleanContent = content.trim().take(240)
        if (cleanContent.isEmpty()) return -1L
        val cleanImportance = importance.coerceIn(1, 5)
        val now = System.currentTimeMillis()
        val existing = mentorMemoryDao.findByKey(normalizedKey)
        val entity = if (existing != null) {
            existing.copy(
                category = category.name,
                content = cleanContent,
                importance = maxOf(existing.importance, cleanImportance),
                sourceConversationId = sourceConversationId ?: existing.sourceConversationId,
                updatedAtTimestamp = now
            )
        } else {
            MentorMemoryEntity(
                category = category.name,
                memoryKey = normalizedKey,
                content = cleanContent,
                importance = cleanImportance,
                sourceConversationId = sourceConversationId,
                createdAtTimestamp = now,
                updatedAtTimestamp = now
            )
        }
        return mentorMemoryDao.upsertMemory(entity)
    }

    suspend fun deleteMentorMemory(id: Long) {
        mentorMemoryDao.deleteById(id)
    }

    suspend fun ensureInitialized(todayEpochDay: Long = DateUtils.todayEpochDay()) {
        seedMutex.withLock {
            val currentSettings = settingsDao.getSettings()
            val subjectCount = subjectDao.getSubjectCount()
            if (currentSettings == null || (!currentSettings.hasInitializedDefaults && subjectCount == 0)) {
                seedDefaultSyllabusInternal(preserveDeadline = currentSettings?.examDateEpochDay)
            }
            syncSelectedDayToCalendarInternal(todayEpochDay)
        }
    }

    private suspend fun syncSelectedDayToCalendarInternal(todayEpochDay: Long) {
        val current = settingsDao.getSettings() ?: return
        if (current.lastOpenedEpochDay == todayEpochDay) return
        val calendarOffset = (todayEpochDay - current.routineStartEpochDay).toInt()
        val planIndex = calendarOffset - current.shiftDays.coerceAtLeast(0)
        val clamped = if (calendarOffset >= 0) {
            planIndex.coerceIn(0, Master154Routine.ALL_DAYS.lastIndex)
        } else {
            0
        }
        settingsDao.upsertSettings(
            current.copy(
                selectedRoutineDayIndex = clamped,
                lastOpenedEpochDay = todayEpochDay
            )
        )
    }

    suspend fun resetToDefaultSyllabus(preserveDeadline: Boolean = true) {
        seedMutex.withLock {
            val currentDeadline = if (preserveDeadline) settingsDao.getSettings()?.examDateEpochDay else null
            seedDefaultSyllabusInternal(preserveDeadline = currentDeadline)
        }
    }

    private suspend fun seedDefaultSyllabusInternal(preserveDeadline: Long?) {
        db.withTransaction {
            missionDao.deleteAllMissions()
            subjectDao.deleteAllSubjects()

            PreloadedSyllabus.subjects.forEach { spec ->
                val subjectId = subjectDao.insertSubject(
                    SubjectEntity(
                        name = spec.name,
                        colorKey = spec.colorKey,
                        sortOrder = spec.sortOrder
                    )
                )
                val chapters = buildList {
                    spec.paper1Chapters.forEachIndexed { idx, title ->
                        add(
                            ChapterEntity(
                                subjectId = subjectId,
                                paperNumber = 1,
                                title = title,
                                sortOrder = idx + 1
                            )
                        )
                    }
                    spec.paper2Chapters.forEachIndexed { idx, title ->
                        add(
                            ChapterEntity(
                                subjectId = subjectId,
                                paperNumber = 2,
                                title = title,
                                sortOrder = idx + 1
                            )
                        )
                    }
                }
                chapterDao.insertChapters(chapters)
            }

            val existing = settingsDao.getSettings()
            settingsDao.upsertSettings(
                (existing ?: ExamSettingsEntity()).copy(
                    id = 1,
                    examTitle = existing?.examTitle ?: "HSC Science Exam",
                    examDateEpochDay = preserveDeadline,
                    hasInitializedDefaults = true
                )
            )
        }
    }

    suspend fun addSubject(name: String, colorKey: String): OperationResult<Long> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return OperationResult.Error("Subject name cannot be empty.")
        if (subjectDao.findByNameIgnoreCase(trimmed) != null) {
            return OperationResult.Error("Subject \"$trimmed\" already exists.")
        }
        val nextOrder = subjectDao.getMaxSortOrder() + 1
        val id = subjectDao.insertSubject(
            SubjectEntity(name = trimmed, colorKey = colorKey, sortOrder = nextOrder)
        )
        return OperationResult.Success(id)
    }

    suspend fun updateSubject(subject: SubjectEntity, newName: String, newColorKey: String): OperationResult<Unit> {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return OperationResult.Error("Subject name cannot be empty.")
        val existing = subjectDao.findByNameIgnoreCase(trimmed)
        if (existing != null && existing.id != subject.id) {
            return OperationResult.Error("Another subject named \"$trimmed\" already exists.")
        }
        subjectDao.updateSubject(subject.copy(name = trimmed, colorKey = newColorKey))
        return OperationResult.Success(Unit)
    }

    suspend fun deleteSubject(subject: SubjectEntity) {
        subjectDao.deleteSubject(subject)
    }

    suspend fun addChapter(subjectId: Long, paperNumber: Int, title: String): OperationResult<Long> {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return OperationResult.Error("Chapter name cannot be empty.")
        val normalizedPaper = paperNumber.coerceIn(1, 2)
        if (chapterDao.findDuplicateChapter(subjectId, normalizedPaper, trimmed) != null) {
            return OperationResult.Error("Chapter \"$trimmed\" already exists in this paper.")
        }
        val nextOrder = chapterDao.getMaxSortOrder(subjectId, normalizedPaper) + 1
        val id = chapterDao.insertChapter(
            ChapterEntity(
                subjectId = subjectId,
                paperNumber = normalizedPaper,
                title = trimmed,
                sortOrder = nextOrder
            )
        )
        return OperationResult.Success(id)
    }

    suspend fun updateChapter(
        chapter: ChapterEntity,
        newTitle: String,
        newPaperNumber: Int
    ): OperationResult<Unit> {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return OperationResult.Error("Chapter name cannot be empty.")
        val normalizedPaper = newPaperNumber.coerceIn(1, 2)
        val duplicate = chapterDao.findDuplicateChapter(chapter.subjectId, normalizedPaper, trimmed)
        if (duplicate != null && duplicate.id != chapter.id) {
            return OperationResult.Error("Chapter \"$trimmed\" already exists in this paper.")
        }
        chapterDao.updateChapter(
            chapter.copy(title = trimmed, paperNumber = normalizedPaper)
        )
        return OperationResult.Success(Unit)
    }

    suspend fun deleteChapter(chapter: ChapterEntity) {
        chapterDao.deleteChapter(chapter)
    }

    suspend fun setChapterCompletion(
        chapterId: Long,
        completed: Boolean,
        todayEpochDay: Long = DateUtils.todayEpochDay(),
        scheduleMode: RevisionScheduleMode = RevisionScheduleMode.AUTO_WEEKLY_7D
    ) {
        db.withTransaction {
            val chapter = chapterDao.getChapterById(chapterId) ?: return@withTransaction
            val wasCompleted = chapter.isCompleted
            chapterDao.setChapterCompletion(
                chapterId = chapterId,
                completed = completed,
                completedEpochDay = if (completed) todayEpochDay else null,
                completedTimestamp = if (completed) System.currentTimeMillis() else null
            )

            if (!wasCompleted && completed) {
                adjustDailyLogCounts(epochDay = todayEpochDay, chaptersDelta = 1)
            } else if (wasCompleted && !completed) {
                val targetDay = chapter.completedAtEpochDay ?: todayEpochDay
                adjustDailyLogCounts(epochDay = targetDay, chaptersDelta = -1)
            }

            val subjectsById = subjectDao.getAllSubjects().associateBy { it.id }
            val subjectName = subjectsById[chapter.subjectId]?.name ?: return@withTransaction
            val matchingBlock = Master154Routine.MASTER_CHAPTERS.firstOrNull { block ->
                Master154Routine.matchesSyllabusChapter(
                    block = block,
                    subjectName = subjectName,
                    paperNumber = chapter.paperNumber,
                    chapterTitle = chapter.title
                )
            }

            if (matchingBlock != null) {
                val blockDays = Master154Routine.DAYS_BY_CHAPTER_ID[matchingBlock.id].orEmpty()
                val existingDays = routineDayDao.getAllRoutineDays().associateBy { it.dayIndex }
                val updatedDays = blockDays.map { d ->
                    val cur = existingDays[d.dayIndex] ?: RoutineDayStateEntity(dayIndex = d.dayIndex)
                    cur.copy(
                        isCompleted = completed,
                        check0 = completed,
                        check1 = completed,
                        check2 = completed,
                        check3 = completed,
                        check4 = completed,
                        completedEpochDay = if (completed) todayEpochDay else null
                    )
                }
                if (updatedDays.isNotEmpty()) {
                    routineDayDao.upsertRoutineDays(updatedDays)
                }
                if (completed && blockDays.isNotEmpty()) {
                    maybeScheduleRevisionInternal(
                        chapterKey = matchingBlock.id,
                        chapterTitle = matchingBlock.title,
                        subjectLabel = matchingBlock.subject,
                        sourceDayIndex = blockDays.last().dayIndex,
                        baseEpochDay = todayEpochDay,
                        isManual = false,
                        scheduleMode = scheduleMode,
                        sourceType = "ROUTINE"
                    )
                }
            } else if (completed) {
                maybeScheduleRevisionInternal(
                    chapterKey = "syllabus_${chapter.id}",
                    chapterTitle = chapter.title,
                    subjectLabel = subjectName,
                    sourceDayIndex = 0,
                    baseEpochDay = todayEpochDay,
                    isManual = false,
                    scheduleMode = scheduleMode,
                    sourceType = "SYLLABUS"
                )
            }
        }
    }

    suspend fun selectRoutineDay(dayIndex: Int) {
        val clamped = dayIndex.coerceIn(0, Master154Routine.ALL_DAYS.lastIndex)
        val current = settingsDao.getSettings() ?: ExamSettingsEntity(hasInitializedDefaults = true)
        settingsDao.upsertSettings(current.copy(selectedRoutineDayIndex = clamped))
    }

    suspend fun toggleRoutineDayComplete(
        dayIndex: Int,
        todayEpochDay: Long = DateUtils.todayEpochDay(),
        scheduleMode: RevisionScheduleMode = RevisionScheduleMode.AUTO_WEEKLY_7D
    ): RoutineDayToggleOutcome {
        val clamped = dayIndex.coerceIn(0, Master154Routine.ALL_DAYS.lastIndex)
        return db.withTransaction {
            val current = routineDayDao.getRoutineDay(clamped) ?: RoutineDayStateEntity(dayIndex = clamped)
            val newCompleted = !current.isCompleted
            val updated = current.copy(
                isCompleted = newCompleted,
                check0 = newCompleted,
                check1 = newCompleted,
                check2 = newCompleted,
                check3 = newCompleted,
                check4 = newCompleted,
                completedEpochDay = if (newCompleted) todayEpochDay else null
            )
            routineDayDao.upsertRoutineDay(updated)

            if (newCompleted && !current.isCompleted) {
                adjustDailyLogCounts(epochDay = todayEpochDay, routineDaysDelta = 1)
            } else if (!newCompleted && current.isCompleted) {
                adjustDailyLogCounts(epochDay = current.completedEpochDay ?: todayEpochDay, routineDaysDelta = -1)
            }

            if (newCompleted) {
                val allMap = routineDayDao.getAllRoutineDays().associateBy { it.dayIndex }
                val settings = settingsDao.getSettings() ?: ExamSettingsEntity(hasInitializedDefaults = true)
                if (settings.selectedRoutineDayIndex == clamped) {
                    val nextUndone = Master154Routine.ALL_DAYS.firstOrNull { d ->
                        d.dayIndex > clamped && !(allMap[d.dayIndex]?.isCompleted ?: false)
                    }?.dayIndex
                    if (nextUndone != null) {
                        settingsDao.upsertSettings(settings.copy(selectedRoutineDayIndex = nextUndone))
                    }
                }
            }

            val scheduledTitle = syncRoutineBlockToSyllabusAndRevision(clamped, todayEpochDay, scheduleMode)
            RoutineDayToggleOutcome(
                dayNumber = clamped + 1,
                isNowCompleted = newCompleted,
                revisionScheduledForTitle = scheduledTitle
            )
        }
    }

    suspend fun toggleRoutineChecklistItem(
        dayIndex: Int,
        itemIndex: Int,
        todayEpochDay: Long = DateUtils.todayEpochDay(),
        scheduleMode: RevisionScheduleMode = RevisionScheduleMode.AUTO_WEEKLY_7D
    ): RoutineDayToggleOutcome {
        val clamped = dayIndex.coerceIn(0, Master154Routine.ALL_DAYS.lastIndex)
        return db.withTransaction {
            val current = routineDayDao.getRoutineDay(clamped) ?: RoutineDayStateEntity(dayIndex = clamped)
            val currentVal = current.checklist().getOrNull(itemIndex) ?: false
            val toggled = current.withChecklistItem(itemIndex, !currentVal)
            val allChecked = toggled.checklist().all { it }
            val updated = toggled.copy(
                isCompleted = allChecked,
                completedEpochDay = if (allChecked) todayEpochDay else null
            )
            routineDayDao.upsertRoutineDay(updated)

            if (allChecked && !current.isCompleted) {
                adjustDailyLogCounts(epochDay = todayEpochDay, routineDaysDelta = 1)
            } else if (!allChecked && current.isCompleted) {
                adjustDailyLogCounts(epochDay = current.completedEpochDay ?: todayEpochDay, routineDaysDelta = -1)
            }

            val scheduledTitle = syncRoutineBlockToSyllabusAndRevision(clamped, todayEpochDay, scheduleMode)
            RoutineDayToggleOutcome(
                dayNumber = clamped + 1,
                isNowCompleted = allChecked,
                revisionScheduledForTitle = scheduledTitle
            )
        }
    }

    private suspend fun syncRoutineBlockToSyllabusAndRevision(
        dayIndex: Int,
        todayEpochDay: Long,
        scheduleMode: RevisionScheduleMode
    ): String? {
        val daySpec = Master154Routine.ALL_DAYS.getOrNull(dayIndex) ?: return null
        val block = Master154Routine.MASTER_CHAPTERS.firstOrNull { it.id == daySpec.chapterId } ?: return null
        val blockDays = Master154Routine.DAYS_BY_CHAPTER_ID[block.id].orEmpty()
        val states = routineDayDao.getAllRoutineDays().associateBy { it.dayIndex }
        val blockComplete = blockDays.isNotEmpty() && blockDays.all { d -> states[d.dayIndex]?.isCompleted == true }

        val subjectsById = subjectDao.getAllSubjects().associateBy { it.id }
        val matchingChapter = chapterDao.getAllChapters().firstOrNull { ch ->
            val subName = subjectsById[ch.subjectId]?.name ?: return@firstOrNull false
            Master154Routine.matchesSyllabusChapter(block, subName, ch.paperNumber, ch.title)
        }
        if (matchingChapter != null && matchingChapter.isCompleted != blockComplete) {
            chapterDao.setChapterCompletion(
                chapterId = matchingChapter.id,
                completed = blockComplete,
                completedEpochDay = if (blockComplete) todayEpochDay else null,
                completedTimestamp = if (blockComplete) System.currentTimeMillis() else null
            )
            if (blockComplete) {
                adjustDailyLogCounts(epochDay = todayEpochDay, chaptersDelta = 1)
            } else {
                adjustDailyLogCounts(epochDay = matchingChapter.completedAtEpochDay ?: todayEpochDay, chaptersDelta = -1)
            }
        }

        if (blockComplete) {
            val created = maybeScheduleRevisionInternal(
                chapterKey = block.id,
                chapterTitle = block.title,
                subjectLabel = block.subject,
                sourceDayIndex = dayIndex,
                baseEpochDay = todayEpochDay,
                isManual = false,
                scheduleMode = scheduleMode,
                sourceType = "ROUTINE"
            )
            if (created) return block.title
        }
        return null
    }

    private suspend fun maybeScheduleRevisionInternal(
        chapterKey: String,
        chapterTitle: String,
        subjectLabel: String,
        sourceDayIndex: Int,
        baseEpochDay: Long,
        isManual: Boolean,
        scheduleMode: RevisionScheduleMode,
        sourceType: String
    ): Boolean {
        return when (scheduleMode) {
            RevisionScheduleMode.AUTO_WEEKLY_7D -> {
                if (revisionTaskDao.countPendingForChapter(chapterKey) > 0) return false
                val nextCycle = revisionTaskDao.maxCycleForChapter(chapterKey) + 1
                revisionTaskDao.insertRevisionTasks(
                    listOf(
                        RevisionTaskEntity(
                            chapterId = chapterKey,
                            chapterTitle = chapterTitle,
                            subjectLabel = subjectLabel,
                            sourceDayIndex = sourceDayIndex,
                            intervalDays = 7,
                            dueEpochDay = baseEpochDay + 7L,
                            isDone = false,
                            completedEpochDay = null,
                            isManual = isManual,
                            cycleNumber = nextCycle,
                            isAutoRepeat = true,
                            sourceType = sourceType
                        )
                    )
                )
                true
            }
            RevisionScheduleMode.CLASSIC_SPACED -> {
                if (revisionTaskDao.countForChapter(chapterKey) > 0) return false
                val intervals = listOf(1, 3, 7, 15, 30)
                val tasks = intervals.map { interval ->
                    RevisionTaskEntity(
                        chapterId = chapterKey,
                        chapterTitle = chapterTitle,
                        subjectLabel = subjectLabel,
                        sourceDayIndex = sourceDayIndex,
                        intervalDays = interval,
                        dueEpochDay = baseEpochDay + interval.toLong(),
                        isDone = false,
                        completedEpochDay = null,
                        isManual = isManual,
                        cycleNumber = 1,
                        isAutoRepeat = false,
                        sourceType = sourceType
                    )
                }
                revisionTaskDao.insertRevisionTasks(tasks)
                true
            }
        }
    }

    suspend fun updateDailyNote(dayIndex: Int, note: String) {
        val clamped = dayIndex.coerceIn(0, Master154Routine.ALL_DAYS.lastIndex)
        db.withTransaction {
            val current = routineDayDao.getRoutineDay(clamped) ?: RoutineDayStateEntity(dayIndex = clamped)
            routineDayDao.upsertRoutineDay(current.copy(dailyNote = note))
        }
    }

    suspend fun addStudySeconds(
        dayIndex: Int,
        secondsToAdd: Long,
        todayEpochDay: Long = DateUtils.todayEpochDay()
    ) {
        if (secondsToAdd <= 0L) return
        val clamped = dayIndex.coerceIn(0, Master154Routine.ALL_DAYS.lastIndex)
        db.withTransaction {
            val updatedRows = routineDayDao.incrementStudySeconds(clamped, secondsToAdd)
            if (updatedRows == 0) {
                routineDayDao.upsertRoutineDay(
                    RoutineDayStateEntity(dayIndex = clamped, studySeconds = secondsToAdd)
                )
            }
            val updatedLogRows = dailyStudyLogDao.incrementPomodoroSeconds(todayEpochDay, secondsToAdd)
            if (updatedLogRows == 0) {
                dailyStudyLogDao.upsertLog(
                    DailyStudyLogEntity(
                        epochDay = todayEpochDay,
                        pomodoroSeconds = secondsToAdd
                    )
                )
            }
        }
    }

    suspend fun addOnlineStudySeconds(
        secondsToAdd: Long,
        todayEpochDay: Long = DateUtils.todayEpochDay()
    ) {
        if (secondsToAdd <= 0L) return
        db.withTransaction {
            val updatedLogRows = dailyStudyLogDao.incrementOnlineStudySeconds(todayEpochDay, secondsToAdd)
            if (updatedLogRows == 0) {
                dailyStudyLogDao.upsertLog(
                    DailyStudyLogEntity(
                        epochDay = todayEpochDay,
                        onlineStudySeconds = secondsToAdd
                    )
                )
            }
        }
    }

    private suspend fun adjustDailyLogCounts(
        epochDay: Long,
        chaptersDelta: Int = 0,
        revisionsDelta: Int = 0,
        routineDaysDelta: Int = 0
    ) {
        val current = dailyStudyLogDao.getLog(epochDay) ?: DailyStudyLogEntity(epochDay = epochDay)
        dailyStudyLogDao.upsertLog(
            current.copy(
                chaptersCompleted = (current.chaptersCompleted + chaptersDelta).coerceAtLeast(0),
                revisionsCompleted = (current.revisionsCompleted + revisionsDelta).coerceAtLeast(0),
                routineDaysCompleted = (current.routineDaysCompleted + routineDaysDelta).coerceAtLeast(0)
            )
        )
    }

    suspend fun shiftRoutineByDays(delta: Int) {
        val current = settingsDao.getSettings() ?: ExamSettingsEntity(hasInitializedDefaults = true)
        val updatedShift = (current.shiftDays + delta).coerceAtLeast(0)
        settingsDao.upsertSettings(current.copy(shiftDays = updatedShift))
    }

    suspend fun setRoutineStartDate(epochDay: Long) {
        val current = settingsDao.getSettings() ?: ExamSettingsEntity(hasInitializedDefaults = true)
        settingsDao.upsertSettings(current.copy(routineStartEpochDay = epochDay))
    }

    suspend fun setWeeklyTargetHours(hours: Int) {
        val current = settingsDao.getSettings() ?: ExamSettingsEntity(hasInitializedDefaults = true)
        settingsDao.upsertSettings(current.copy(weeklyTargetHours = hours.coerceIn(1, 80)))
    }

    suspend fun resetRoutineAndLab(todayEpochDay: Long = DateUtils.todayEpochDay()) {
        db.withTransaction {
            routineDayDao.deleteAllRoutineDays()
            extraMissionDao.deleteAllExtraMissions()
            revisionTaskDao.deleteAllRevisionTasks()
            examResultDao.deleteAllExamResults()
            weakTopicDao.deleteAllWeakTopics()
            dailyStudyLogDao.deleteAllLogs()
            chapterDao.resetAllChapterCompletions()
            val current = settingsDao.getSettings() ?: ExamSettingsEntity(hasInitializedDefaults = true)
            settingsDao.upsertSettings(
                current.copy(
                    routineStartEpochDay = todayEpochDay,
                    shiftDays = 0,
                    selectedRoutineDayIndex = 0,
                    lastOpenedEpochDay = todayEpochDay,
                    weeklyTargetHours = 14
                )
            )
        }
    }

    suspend fun addExtraMission(dayIndex: Int, title: String): OperationResult<Long> {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return OperationResult.Error("Mission text cannot be empty.")
        val clamped = dayIndex.coerceIn(0, Master154Routine.ALL_DAYS.lastIndex)
        val id = extraMissionDao.insertExtraMission(
            ExtraMissionEntity(dayIndex = clamped, title = trimmed)
        )
        return OperationResult.Success(id)
    }

    suspend fun toggleExtraMission(id: Long, isDone: Boolean) {
        extraMissionDao.setDone(id, isDone)
    }

    suspend fun deleteExtraMission(id: Long) {
        extraMissionDao.deleteById(id)
    }

    suspend fun addRevisionPlanForDay(
        dayIndex: Int,
        todayEpochDay: Long = DateUtils.todayEpochDay(),
        scheduleMode: RevisionScheduleMode = RevisionScheduleMode.AUTO_WEEKLY_7D
    ): OperationResult<String> {
        val daySpec = Master154Routine.ALL_DAYS.getOrNull(dayIndex)
            ?: return OperationResult.Error("Invalid routine day.")
        val block = Master154Routine.MASTER_CHAPTERS.firstOrNull { it.id == daySpec.chapterId }
            ?: return OperationResult.Error("Chapter not found.")
        val created = db.withTransaction {
            maybeScheduleRevisionInternal(
                chapterKey = block.id,
                chapterTitle = block.title,
                subjectLabel = block.subject,
                sourceDayIndex = dayIndex,
                baseEpochDay = todayEpochDay,
                isManual = true,
                scheduleMode = scheduleMode,
                sourceType = "ROUTINE"
            )
        }
        return if (created) {
            OperationResult.Success(block.title)
        } else {
            OperationResult.Error("Revision schedule already exists for \"${block.title}\".")
        }
    }

    suspend fun completeRevisionTask(
        id: Long,
        todayEpochDay: Long = DateUtils.todayEpochDay(),
        scheduleMode: RevisionScheduleMode = RevisionScheduleMode.AUTO_WEEKLY_7D
    ): RevisionCompletionOutcome? {
        return db.withTransaction {
            val task = revisionTaskDao.getById(id) ?: return@withTransaction null
            if (!task.isDone) {
                revisionTaskDao.markDone(id, todayEpochDay)
                adjustDailyLogCounts(epochDay = todayEpochDay, revisionsDelta = 1)
            }
            var nextCycle: Int? = null
            var nextDue: Long? = null
            if (task.isAutoRepeat && scheduleMode == RevisionScheduleMode.AUTO_WEEKLY_7D) {
                val pendingOthers = revisionTaskDao.countPendingForChapter(task.chapterId)
                if (pendingOthers == 0) {
                    val cycle = task.cycleNumber + 1
                    val due = todayEpochDay + 7L
                    revisionTaskDao.insertRevisionTasks(
                        listOf(
                            RevisionTaskEntity(
                                chapterId = task.chapterId,
                                chapterTitle = task.chapterTitle,
                                subjectLabel = task.subjectLabel,
                                sourceDayIndex = task.sourceDayIndex,
                                intervalDays = 7,
                                dueEpochDay = due,
                                isDone = false,
                                completedEpochDay = null,
                                isManual = task.isManual,
                                cycleNumber = cycle,
                                isAutoRepeat = true,
                                sourceType = task.sourceType
                            )
                        )
                    )
                    nextCycle = cycle
                    nextDue = due
                }
            }
            RevisionCompletionOutcome(
                chapterTitle = task.chapterTitle,
                completedCycle = task.cycleNumber,
                nextCycleNumber = nextCycle,
                nextDueEpochDay = nextDue
            )
        }
    }

    suspend fun deleteRevisionTask(id: Long) {
        revisionTaskDao.deleteById(id)
    }

    suspend fun addExamResult(
        examName: String,
        subject: String,
        examDateEpochDay: Long,
        obtainedMarks: Double,
        totalMarks: Double
    ): OperationResult<Long> {
        val trimmed = examName.trim()
        if (trimmed.isEmpty()) return OperationResult.Error("Exam name cannot be empty.")
        if (!obtainedMarks.isFinite() || !totalMarks.isFinite() || totalMarks <= 0.0 || obtainedMarks < 0.0 || obtainedMarks > totalMarks) {
            return OperationResult.Error("Obtained marks must be between 0 and total marks.")
        }
        val id = examResultDao.insertExamResult(
            ExamResultEntity(
                examName = trimmed,
                subject = subject,
                examDateEpochDay = examDateEpochDay,
                obtainedMarks = obtainedMarks,
                totalMarks = totalMarks
            )
        )
        return OperationResult.Success(id)
    }

    suspend fun deleteExamResult(id: Long) {
        examResultDao.deleteById(id)
    }

    suspend fun exportExamResultsCsv(): String =
        BackupManager.exportExamResultsCsv(examResultDao.getAllExamResults())

    suspend fun exportDailyStudyReportCsv(): String =
        BackupManager.exportDailyStudyReportCsv(dailyStudyLogDao.getAllLogs())

    suspend fun addWeakTopic(
        subject: String,
        topicTitle: String,
        problemNote: String,
        todayEpochDay: Long = DateUtils.todayEpochDay()
    ): OperationResult<Long> {
        val trimmed = topicTitle.trim()
        if (trimmed.isEmpty()) return OperationResult.Error("Topic title cannot be empty.")
        val id = weakTopicDao.insertWeakTopic(
            WeakTopicEntity(
                subject = subject,
                topicTitle = trimmed,
                problemNote = problemNote.trim(),
                isResolved = false,
                createdEpochDay = todayEpochDay
            )
        )
        return OperationResult.Success(id)
    }

    suspend fun toggleWeakTopic(id: Long, resolved: Boolean) {
        weakTopicDao.setResolved(id, resolved)
    }

    suspend fun deleteWeakTopic(id: Long) {
        weakTopicDao.deleteById(id)
    }

    suspend fun setExamDeadline(epochDay: Long?, examTitle: String? = null) {
        val current = settingsDao.getSettings() ?: ExamSettingsEntity(hasInitializedDefaults = true)
        settingsDao.upsertSettings(
            current.copy(
                examTitle = examTitle?.trim()?.takeIf { it.isNotEmpty() } ?: current.examTitle,
                examDateEpochDay = epochDay,
                hasInitializedDefaults = true
            )
        )
    }

    suspend fun saveMission(
        missionId: Long? = null,
        title: String,
        startEpochDay: Long,
        endEpochDay: Long,
        targetChapterCount: Int,
        dailyTargetCount: Int,
        chapterIds: List<Long>
    ): OperationResult<Long> {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return OperationResult.Error("Mission title cannot be empty.")
        if (endEpochDay < startEpochDay) {
            return OperationResult.Error("Deadline must be on or after the start date.")
        }
        if (chapterIds.isEmpty()) {
            return OperationResult.Error("Select at least one chapter for this mission.")
        }
        val cleanTarget = targetChapterCount.coerceAtLeast(1)
        val cleanDaily = dailyTargetCount.coerceAtLeast(1)

        val savedId = db.withTransaction {
            val id = if (missionId == null || missionId == 0L) {
                missionDao.insertMission(
                    MissionEntity(
                        title = trimmed,
                        startEpochDay = startEpochDay,
                        endEpochDay = endEpochDay,
                        targetChapterCount = cleanTarget,
                        dailyTargetCount = cleanDaily
                    )
                )
            } else {
                missionDao.updateMission(
                    MissionEntity(
                        id = missionId,
                        title = trimmed,
                        startEpochDay = startEpochDay,
                        endEpochDay = endEpochDay,
                        targetChapterCount = cleanTarget,
                        dailyTargetCount = cleanDaily
                    )
                )
                missionDao.clearMissionChapters(missionId)
                missionId
            }
            missionDao.insertMissionChapters(
                chapterIds.distinct().map { chId ->
                    MissionChapterCrossRef(missionId = id, chapterId = chId)
                }
            )
            id
        }
        return OperationResult.Success(savedId)
    }

    suspend fun deleteMission(mission: MissionEntity) {
        missionDao.deleteMission(mission)
    }

    suspend fun collectLocalSnapshot(): LocalStudySnapshot {
        val settings = settingsDao.getSettings()
        val subjects = subjectDao.getAllSubjects()
        val allChapters = chapterDao.getAllChapters().groupBy { it.subjectId }
        val subjectsWithChapters = subjects.map { subject ->
            SubjectWithChapters(subject = subject, chapters = allChapters[subject.id].orEmpty())
        }
        val missions = missionDao.getAllMissionsWithChapters()
        val routineDays = routineDayDao.getAllRoutineDays()
        val extraMissions = extraMissionDao.getAllExtraMissions()
        val revisionTasks = revisionTaskDao.getAllRevisionTasks()
        val examResults = examResultDao.getAllExamResults()
        val weakTopics = weakTopicDao.getAllWeakTopics()
        val videos = studyVideoDao.getAllStudyVideos()
        val episodes = playlistEpisodeDao.getAllEpisodes()
        val logs = dailyStudyLogDao.getAllLogs()
        val conversations = mentorConversationDao.getAllConversations()
        val messages = mentorMessageDao.getAllMessages()
        val memories = mentorMemoryDao.getAllMemories()

        return LocalStudySnapshot(
            settings = settings,
            subjectsWithChapters = subjectsWithChapters,
            missionsWithChapters = missions,
            routineDays = routineDays,
            extraMissions = extraMissions,
            revisionTasks = revisionTasks,
            examResults = examResults,
            weakTopics = weakTopics,
            studyVideos = videos,
            playlistEpisodes = episodes,
            dailyStudyLogs = logs,
            mentorConversations = conversations,
            mentorMessages = messages,
            mentorMemories = memories
        )
    }

    suspend fun exportBackupJson(): String {
        val snapshot = collectLocalSnapshot()
        return BackupManager.serializeToJson(
            settings = snapshot.settings,
            subjectsWithChapters = snapshot.subjectsWithChapters,
            missionsWithChapters = snapshot.missionsWithChapters,
            routineDays = snapshot.routineDays,
            extraMissions = snapshot.extraMissions,
            revisionTasks = snapshot.revisionTasks,
            examResults = snapshot.examResults,
            weakTopics = snapshot.weakTopics,
            studyVideos = snapshot.studyVideos,
            playlistEpisodes = snapshot.playlistEpisodes,
            dailyStudyLogs = snapshot.dailyStudyLogs,
            mentorConversations = snapshot.mentorConversations,
            mentorMessages = snapshot.mentorMessages,
            mentorMemories = snapshot.mentorMemories
        )
    }

    fun validateBackupJson(json: String): OperationResult<BackupPayload> {
        return try {
            OperationResult.Success(BackupManager.parseAndValidate(json))
        } catch (e: Exception) {
            OperationResult.Error(e.message ?: "Invalid backup JSON.")
        }
    }

    suspend fun restoreFromBackup(payload: BackupPayload): OperationResult<Unit> {
        return try {
            db.withTransaction {
                missionDao.deleteAllMissions()
                subjectDao.deleteAllSubjects()
                routineDayDao.deleteAllRoutineDays()
                extraMissionDao.deleteAllExtraMissions()
                revisionTaskDao.deleteAllRevisionTasks()
                examResultDao.deleteAllExamResults()
                weakTopicDao.deleteAllWeakTopics()
                playlistEpisodeDao.deleteAllPlaylistEpisodes()
                studyVideoDao.deleteAllStudyVideos()
                dailyStudyLogDao.deleteAllLogs()
                if (payload.mentorConversations.isNotEmpty() || payload.mentorMessages.isNotEmpty()) {
                    mentorMessageDao.clearAllMessages()
                    mentorConversationDao.deleteAllConversations()
                }
                if (payload.mentorMemories.isNotEmpty()) {
                    mentorMemoryDao.deleteAllMemories()
                }

                val legacyToNewChapterId = mutableMapOf<Long, Long>()

                payload.subjects.forEach { bSubject ->
                    val newSubjectId = subjectDao.insertSubject(
                        SubjectEntity(
                            name = bSubject.name,
                            colorKey = bSubject.colorKey,
                            sortOrder = bSubject.sortOrder
                        )
                    )
                    bSubject.chapters.forEach { bChapter ->
                        val newChapterId = chapterDao.insertChapter(
                            ChapterEntity(
                                subjectId = newSubjectId,
                                paperNumber = bChapter.paperNumber,
                                title = bChapter.title,
                                sortOrder = bChapter.sortOrder,
                                isCompleted = bChapter.isCompleted,
                                completedAtEpochDay = bChapter.completedAtEpochDay,
                                completedAtTimestamp = bChapter.completedAtTimestamp
                            )
                        )
                        legacyToNewChapterId[bChapter.legacyId] = newChapterId
                    }
                }

                payload.missions.forEach { bMission ->
                    val newMissionId = missionDao.insertMission(
                        MissionEntity(
                            title = bMission.title,
                            startEpochDay = bMission.startEpochDay,
                            endEpochDay = bMission.endEpochDay,
                            targetChapterCount = bMission.targetChapterCount,
                            dailyTargetCount = bMission.dailyTargetCount,
                            createdAtTimestamp = bMission.createdAtTimestamp
                        )
                    )
                    val refs = bMission.chapterLegacyIds
                        .mapNotNull { legacyId -> legacyToNewChapterId[legacyId] }
                        .distinct()
                        .map { newChId ->
                            MissionChapterCrossRef(missionId = newMissionId, chapterId = newChId)
                        }
                    if (refs.isNotEmpty()) {
                        missionDao.insertMissionChapters(refs)
                    }
                }

                if (payload.routineDays.isNotEmpty()) {
                    routineDayDao.upsertRoutineDays(payload.routineDays)
                }
                if (payload.extraMissions.isNotEmpty()) {
                    extraMissionDao.insertExtraMissions(payload.extraMissions)
                }
                if (payload.revisionTasks.isNotEmpty()) {
                    revisionTaskDao.insertRevisionTasks(payload.revisionTasks)
                }
                if (payload.examResults.isNotEmpty()) {
                    examResultDao.insertExamResults(payload.examResults)
                }
                if (payload.weakTopics.isNotEmpty()) {
                    weakTopicDao.insertWeakTopics(payload.weakTopics)
                }

                val urlToNewCourseId = mutableMapOf<String, Long>()
                payload.studyVideos.forEach { sv ->
                    val newVideoId = studyVideoDao.insertStudyVideo(sv.copy(id = 0L))
                    urlToNewCourseId[sv.originalUrl] = newVideoId
                }

                val episodesToInsert = payload.playlistEpisodes.mapNotNull { ep ->
                    val newParentId = urlToNewCourseId[ep.courseOriginalUrl] ?: return@mapNotNull null
                    PlaylistEpisodeEntity(
                        studyVideoId = newParentId,
                        videoId = ep.videoId,
                        episodeIndex = ep.episodeIndex,
                        title = ep.title,
                        durationText = ep.durationText,
                        isWatched = ep.isWatched
                    )
                }
                if (episodesToInsert.isNotEmpty()) {
                    playlistEpisodeDao.insertEpisodes(episodesToInsert)
                }

                if (payload.dailyStudyLogs.isNotEmpty()) {
                    dailyStudyLogDao.upsertLogs(payload.dailyStudyLogs)
                }

                val convLegacyToNew = mutableMapOf<Long, Long>()
                payload.mentorConversations.forEach { bc ->
                    val newConvId = mentorConversationDao.insertConversation(
                        MentorConversationEntity(
                            title = bc.title,
                            summary = bc.summary,
                            messageCountAtSummary = bc.messageCountAtSummary,
                            createdAtTimestamp = bc.createdAtTimestamp,
                            updatedAtTimestamp = bc.updatedAtTimestamp
                        )
                    )
                    convLegacyToNew[bc.legacyId] = newConvId
                }

                if (payload.mentorMessages.isNotEmpty()) {
                    val defaultConvId = convLegacyToNew.values.firstOrNull()
                        ?: mentorConversationDao.insertConversation(
                            MentorConversationEntity(title = "Anas Pir Session")
                        )
                    val restoredMessages = payload.mentorMessages.map { bm ->
                        MentorMessageEntity(
                            conversationId = convLegacyToNew[bm.conversationLegacyId] ?: defaultConvId,
                            isFromUser = bm.isFromUser,
                            text = bm.text,
                            hasImage = bm.hasImage,
                            isError = bm.isError,
                            createdAtTimestamp = bm.createdAtTimestamp
                        )
                    }
                    mentorMessageDao.insertMessages(restoredMessages)
                }

                if (payload.mentorMemories.isNotEmpty()) {
                    mentorMemoryDao.upsertMemories(payload.mentorMemories.map { it.copy(id = 0L) })
                }

                settingsDao.upsertSettings(
                    ExamSettingsEntity(
                        id = 1,
                        examTitle = payload.examTitle,
                        examDateEpochDay = payload.examDateEpochDay,
                        hasInitializedDefaults = true,
                        routineStartEpochDay = payload.routineStartEpochDay,
                        shiftDays = payload.shiftDays,
                        selectedRoutineDayIndex = payload.selectedRoutineDayIndex,
                        lastOpenedEpochDay = DateUtils.todayEpochDay(),
                        weeklyTargetHours = payload.weeklyTargetHours
                    )
                )
            }
            OperationResult.Success(Unit)
        } catch (e: Exception) {
            OperationResult.Error("Restore failed: ${e.message ?: "Unexpected database error"}")
        }
    }

    suspend fun mergeCloudSnapshot(cloud: CloudSnapshotBundle) {
        if (!cloud.hasAnyCloudData) return
        db.withTransaction {
            // 1. Settings: apply cloud settings if local hasn't customized exam date or cloud has progress
            val localSettings = settingsDao.getSettings()
            cloud.settings?.let { cs ->
                val merged = (localSettings ?: ExamSettingsEntity(hasInitializedDefaults = true)).copy(
                    examTitle = cs.examTitle.ifBlank { localSettings?.examTitle ?: "HSC Science Exam" },
                    examDateEpochDay = cs.examDateEpochDay ?: localSettings?.examDateEpochDay,
                    routineStartEpochDay = if (cs.routineStartEpochDay > 0L) cs.routineStartEpochDay else (localSettings?.routineStartEpochDay ?: Master154Routine.DEFAULT_START_EPOCH_DAY),
                    shiftDays = maxOf(cs.shiftDays, localSettings?.shiftDays ?: 0),
                    selectedRoutineDayIndex = maxOf(cs.selectedRoutineDayIndex, localSettings?.selectedRoutineDayIndex ?: 0),
                    weeklyTargetHours = cs.weeklyTargetHours.coerceIn(1, 80),
                    hasInitializedDefaults = true
                )
                settingsDao.upsertSettings(merged)
            }

            // 2. Subjects & Chapters
            val subjectByNameLower = subjectDao.getAllSubjects()
                .associateBy { it.name.trim().lowercase() }
                .toMutableMap()
            cloud.subjects.forEach { cs ->
                val key = cs.name.trim().lowercase()
                if (key.isNotEmpty() && !subjectByNameLower.containsKey(key)) {
                    val newId = subjectDao.insertSubject(
                        SubjectEntity(name = cs.name.trim(), colorKey = cs.colorKey, sortOrder = cs.sortOrder)
                    )
                    subjectByNameLower[key] = SubjectEntity(id = newId, name = cs.name.trim(), colorKey = cs.colorKey, sortOrder = cs.sortOrder)
                }
            }

            val allChapters = chapterDao.getAllChapters()
            val subjectNameById = subjectByNameLower.values.associate { it.id to it.name }
            val chapterByKey = allChapters.mapNotNull { ch ->
                val sName = subjectNameById[ch.subjectId] ?: return@mapNotNull null
                CloudDocIds.chapterKey(sName, ch.paperNumber, ch.title) to ch
            }.toMap().toMutableMap()

            cloud.chapters.forEach { cc ->
                val parentSubject = subjectByNameLower[cc.subjectName.trim().lowercase()] ?: return@forEach
                val key = CloudDocIds.chapterKey(cc.subjectName, cc.paperNumber, cc.title)
                val existing = chapterByKey[key]
                if (existing == null) {
                    val newChId = chapterDao.insertChapter(
                        ChapterEntity(
                            subjectId = parentSubject.id,
                            paperNumber = cc.paperNumber,
                            title = cc.title.trim(),
                            sortOrder = cc.sortOrder,
                            isCompleted = cc.completed,
                            completedAtEpochDay = cc.completedAtEpochDay,
                            completedAtTimestamp = cc.completedAtTimestamp
                        )
                    )
                    chapterByKey[key] = ChapterEntity(
                        id = newChId,
                        subjectId = parentSubject.id,
                        paperNumber = cc.paperNumber,
                        title = cc.title.trim(),
                        sortOrder = cc.sortOrder,
                        isCompleted = cc.completed,
                        completedAtEpochDay = cc.completedAtEpochDay,
                        completedAtTimestamp = cc.completedAtTimestamp
                    )
                } else if (cc.completed && !existing.isCompleted) {
                    chapterDao.setChapterCompletion(
                        chapterId = existing.id,
                        completed = true,
                        completedEpochDay = cc.completedAtEpochDay,
                        completedTimestamp = cc.completedAtTimestamp
                    )
                }
            }

            // 3. Missions
            val existingMissionKeys = missionDao.getAllMissionsWithChapters()
                .map { "${it.mission.title.trim().lowercase()}::${it.mission.createdAtTimestamp}" }
                .toSet()
            cloud.missions.forEach { cm ->
                val mKey = "${cm.title.trim().lowercase()}::${cm.createdAtTimestamp}"
                if (mKey !in existingMissionKeys) {
                    val newMissionId = missionDao.insertMission(
                        MissionEntity(
                            title = cm.title.trim(),
                            startEpochDay = cm.startEpochDay,
                            endEpochDay = cm.endEpochDay,
                            targetChapterCount = cm.targetChapterCount,
                            dailyTargetCount = cm.dailyTargetCount,
                            createdAtTimestamp = cm.createdAtTimestamp
                        )
                    )
                    val refs = cm.chapterKeys.mapNotNull { chKey ->
                        chapterByKey[chKey]?.id?.let { chId ->
                            MissionChapterCrossRef(missionId = newMissionId, chapterId = chId)
                        }
                    }.distinct()
                    if (refs.isNotEmpty()) {
                        missionDao.insertMissionChapters(refs)
                    }
                }
            }

            // 4. Routine Days (monotonic progress merge)
            val existingDays = routineDayDao.getAllRoutineDays().associateBy { it.dayIndex }
            val daysToUpsert = cloud.routineDays.mapNotNull { cr ->
                val local = existingDays[cr.dayIndex]
                if (local == null) {
                    RoutineDayStateEntity(
                        dayIndex = cr.dayIndex,
                        isCompleted = cr.completed,
                        check0 = cr.check0,
                        check1 = cr.check1,
                        check2 = cr.check2,
                        check3 = cr.check3,
                        check4 = cr.check4,
                        dailyNote = cr.dailyNote,
                        studySeconds = cr.studySeconds,
                        completedEpochDay = cr.completedEpochDay
                    )
                } else {
                    local.copy(
                        isCompleted = local.isCompleted || cr.completed,
                        check0 = local.check0 || cr.check0,
                        check1 = local.check1 || cr.check1,
                        check2 = local.check2 || cr.check2,
                        check3 = local.check3 || cr.check3,
                        check4 = local.check4 || cr.check4,
                        dailyNote = local.dailyNote.ifBlank { cr.dailyNote },
                        studySeconds = maxOf(local.studySeconds, cr.studySeconds),
                        completedEpochDay = local.completedEpochDay ?: cr.completedEpochDay
                    )
                }
            }
            if (daysToUpsert.isNotEmpty()) {
                routineDayDao.upsertRoutineDays(daysToUpsert)
            }

            // 5. Extra Missions
            val existingExtraKeys = extraMissionDao.getAllExtraMissions()
                .map { "${it.dayIndex}::${it.title.trim().lowercase()}::${it.createdAtTimestamp}" }
                .toSet()
            val extraToAdd = cloud.extraMissions.filter {
                "${it.dayIndex}::${it.title.trim().lowercase()}::${it.createdAtTimestamp}" !in existingExtraKeys
            }.map {
                ExtraMissionEntity(
                    dayIndex = it.dayIndex,
                    title = it.title,
                    isDone = it.done,
                    createdAtTimestamp = it.createdAtTimestamp
                )
            }
            if (extraToAdd.isNotEmpty()) {
                extraMissionDao.insertExtraMissions(extraToAdd)
            }

            // 6. Revision Tasks
            val existingRevKeys = revisionTaskDao.getAllRevisionTasks()
                .map { "${it.chapterId}::${it.intervalDays}::${it.cycleNumber}::${it.sourceType}" }
                .toSet()
            val revToAdd = cloud.revisionTasks.filter {
                "${it.chapterId}::${it.intervalDays}::${it.cycleNumber}::${it.sourceType}" !in existingRevKeys
            }.map {
                RevisionTaskEntity(
                    chapterId = it.chapterId,
                    chapterTitle = it.chapterTitle,
                    subjectLabel = it.subjectLabel,
                    sourceDayIndex = it.sourceDayIndex,
                    intervalDays = it.intervalDays,
                    dueEpochDay = it.dueEpochDay,
                    isDone = it.done,
                    completedEpochDay = it.completedEpochDay,
                    isManual = it.manual,
                    cycleNumber = it.cycleNumber,
                    isAutoRepeat = it.autoRepeat,
                    sourceType = it.sourceType
                )
            }
            if (revToAdd.isNotEmpty()) {
                revisionTaskDao.insertRevisionTasks(revToAdd)
            }

            // 7. Exam Results
            val existingExamKeys = examResultDao.getAllExamResults()
                .map { "${it.examName.trim().lowercase()}::${it.subject.trim().lowercase()}::${it.createdAtTimestamp}" }
                .toSet()
            val examsToAdd = cloud.examResults.filter {
                "${it.examName.trim().lowercase()}::${it.subject.trim().lowercase()}::${it.createdAtTimestamp}" !in existingExamKeys
            }.map {
                ExamResultEntity(
                    examName = it.examName,
                    subject = it.subject,
                    examDateEpochDay = it.examDateEpochDay,
                    obtainedMarks = it.obtainedMarks,
                    totalMarks = it.totalMarks,
                    createdAtTimestamp = it.createdAtTimestamp
                )
            }
            if (examsToAdd.isNotEmpty()) {
                examResultDao.insertExamResults(examsToAdd)
            }

            // 8. Weak Topics
            val existingWeakKeys = weakTopicDao.getAllWeakTopics()
                .map { "${it.subject.trim().lowercase()}::${it.topicTitle.trim().lowercase()}::${it.createdEpochDay}" }
                .toSet()
            val weakToAdd = cloud.weakTopics.filter {
                "${it.subject.trim().lowercase()}::${it.topicTitle.trim().lowercase()}::${it.createdEpochDay}" !in existingWeakKeys
            }.map {
                WeakTopicEntity(
                    subject = it.subject,
                    topicTitle = it.topicTitle,
                    problemNote = it.problemNote,
                    isResolved = it.resolved,
                    createdEpochDay = it.createdEpochDay
                )
            }
            if (weakToAdd.isNotEmpty()) {
                weakTopicDao.insertWeakTopics(weakToAdd)
            }

            // 9. Study Videos & Playlist Episodes
            val videosByUrl = studyVideoDao.getAllStudyVideos()
                .associateBy { it.originalUrl.trim() }
                .toMutableMap()
            cloud.studyVideos.forEach { cv ->
                val url = cv.originalUrl.trim()
                if (url.isNotEmpty() && !videosByUrl.containsKey(url)) {
                    val newId = studyVideoDao.insertStudyVideo(
                        StudyVideoEntity(
                            title = cv.title,
                            originalUrl = url,
                            videoId = cv.videoId,
                            playlistId = cv.playlistId,
                            subjectLabel = cv.subjectLabel,
                            isPlaylist = cv.playlist,
                            isWatched = cv.watched,
                            preferInAppEmbed = null,
                            createdAtTimestamp = cv.createdAtTimestamp,
                            lastWatchedVideoId = cv.lastWatchedVideoId
                        )
                    )
                    videosByUrl[url] = StudyVideoEntity(
                        id = newId,
                        title = cv.title,
                        originalUrl = url,
                        videoId = cv.videoId,
                        playlistId = cv.playlistId,
                        subjectLabel = cv.subjectLabel,
                        isPlaylist = cv.playlist,
                        isWatched = cv.watched,
                        createdAtTimestamp = cv.createdAtTimestamp,
                        lastWatchedVideoId = cv.lastWatchedVideoId
                    )
                }
            }

            val existingEpisodeKeys = playlistEpisodeDao.getAllEpisodes()
                .map { "${it.studyVideoId}::${it.episodeIndex}" }
                .toSet()
            val epsToAdd = cloud.playlistEpisodes.mapNotNull { ce ->
                val parent = videosByUrl[ce.courseOriginalUrl.trim()] ?: return@mapNotNull null
                val key = "${parent.id}::${ce.episodeIndex}"
                if (key in existingEpisodeKeys) return@mapNotNull null
                PlaylistEpisodeEntity(
                    studyVideoId = parent.id,
                    videoId = ce.videoId,
                    episodeIndex = ce.episodeIndex,
                    title = ce.title,
                    durationText = ce.durationText,
                    isWatched = ce.watched
                )
            }
            if (epsToAdd.isNotEmpty()) {
                playlistEpisodeDao.insertEpisodes(epsToAdd)
            }

            // 10. Daily Study Logs (max per day)
            val existingLogs = dailyStudyLogDao.getAllLogs().associateBy { it.epochDay }
            val logsToUpsert = cloud.dailyLogs.map { cl ->
                val local = existingLogs[cl.epochDay]
                if (local == null) {
                    DailyStudyLogEntity(
                        epochDay = cl.epochDay,
                        pomodoroSeconds = cl.pomodoroSeconds,
                        onlineStudySeconds = cl.onlineStudySeconds,
                        chaptersCompleted = cl.chaptersCompleted,
                        revisionsCompleted = cl.revisionsCompleted,
                        routineDaysCompleted = cl.routineDaysCompleted
                    )
                } else {
                    local.copy(
                        pomodoroSeconds = maxOf(local.pomodoroSeconds, cl.pomodoroSeconds),
                        onlineStudySeconds = maxOf(local.onlineStudySeconds, cl.onlineStudySeconds),
                        chaptersCompleted = maxOf(local.chaptersCompleted, cl.chaptersCompleted),
                        revisionsCompleted = maxOf(local.revisionsCompleted, cl.revisionsCompleted),
                        routineDaysCompleted = maxOf(local.routineDaysCompleted, cl.routineDaysCompleted)
                    )
                }
            }
            if (logsToUpsert.isNotEmpty()) {
                dailyStudyLogDao.upsertLogs(logsToUpsert)
            }

            // 11. Mentor Conversations & Messages
            val localConvs = mentorConversationDao.getAllConversations()
            val convKeyToLocalId = localConvs
                .associate { CloudDocIds.mentorConversationKey(it) to it.id }
                .toMutableMap()
            cloud.mentorConversations.forEach { cc ->
                val cloudKey = "conv_${cc.createdAtTimestamp}_${cc.localConversationId}"
                if (!convKeyToLocalId.containsKey(cloudKey)) {
                    val insertedId = mentorConversationDao.insertConversation(
                        MentorConversationEntity(
                            title = cc.title,
                            summary = cc.summary,
                            messageCountAtSummary = cc.messageCountAtSummary,
                            createdAtTimestamp = cc.createdAtTimestamp,
                            updatedAtTimestamp = cc.updatedAtTimestamp
                        )
                    )
                    convKeyToLocalId[cloudKey] = insertedId
                }
            }

            val existingMsgs = mentorMessageDao.getAllMessages()
                .map { "${it.conversationId}::${it.createdAtTimestamp}::${it.isFromUser}::${it.text.hashCode()}" }
                .toSet()
            val fallbackConvId = convKeyToLocalId.values.firstOrNull()
            val msgsToAdd = cloud.mentorMessages.mapNotNull { cm ->
                val targetConvId = convKeyToLocalId[cm.conversationKey] ?: fallbackConvId ?: return@mapNotNull null
                val mKey = "$targetConvId::${cm.createdAtTimestamp}::${cm.fromUser}::${cm.text.hashCode()}"
                if (mKey in existingMsgs) return@mapNotNull null
                MentorMessageEntity(
                    conversationId = targetConvId,
                    isFromUser = cm.fromUser,
                    text = cm.text,
                    hasImage = cm.hasImage,
                    isError = cm.error,
                    createdAtTimestamp = cm.createdAtTimestamp
                )
            }
            if (msgsToAdd.isNotEmpty()) {
                mentorMessageDao.insertMessages(msgsToAdd)
            }

            // 12. Mentor Memories (last-write-wins per memoryKey)
            val existingMems = mentorMemoryDao.getAllMemories().associateBy { it.memoryKey }
            cloud.mentorMemories.forEach { cm ->
                val localMem = existingMems[cm.memoryKey]
                if (localMem == null || cm.updatedAtTimestamp > localMem.updatedAtTimestamp) {
                    mentorMemoryDao.upsertMemory(
                        MentorMemoryEntity(
                            id = localMem?.id ?: 0L,
                            category = MemoryCategory.fromRaw(cm.category).name,
                            memoryKey = cm.memoryKey,
                            content = cm.content,
                            importance = cm.importance.coerceIn(1, 5),
                            sourceConversationId = localMem?.sourceConversationId,
                            createdAtTimestamp = cm.createdAtTimestamp,
                            updatedAtTimestamp = cm.updatedAtTimestamp
                        )
                    )
                }
            }
        }
    }
}
