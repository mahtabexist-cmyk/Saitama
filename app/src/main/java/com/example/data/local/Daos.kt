package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SubjectDao {
    @Transaction
    @Query("SELECT * FROM subjects ORDER BY sort_order ASC, id ASC")
    fun observeSubjectsWithChapters(): Flow<List<SubjectWithChapters>>

    @Query("SELECT * FROM subjects ORDER BY sort_order ASC, id ASC")
    suspend fun getAllSubjects(): List<SubjectEntity>

    @Query("SELECT COUNT(*) FROM subjects")
    suspend fun getSubjectCount(): Int

    @Query("SELECT COALESCE(MAX(sort_order), 0) FROM subjects")
    suspend fun getMaxSortOrder(): Int

    @Query("SELECT * FROM subjects WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name)) LIMIT 1")
    suspend fun findByNameIgnoreCase(name: String): SubjectEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSubject(subject: SubjectEntity): Long

    @Update
    suspend fun updateSubject(subject: SubjectEntity)

    @Delete
    suspend fun deleteSubject(subject: SubjectEntity)

    @Query("DELETE FROM subjects")
    suspend fun deleteAllSubjects()
}

@Dao
interface ChapterDao {
    @Query("SELECT * FROM chapters ORDER BY subject_id ASC, paper_number ASC, sort_order ASC, id ASC")
    fun observeAllChapters(): Flow<List<ChapterEntity>>

    @Query("SELECT * FROM chapters ORDER BY subject_id ASC, paper_number ASC, sort_order ASC, id ASC")
    suspend fun getAllChapters(): List<ChapterEntity>

    @Query("SELECT * FROM chapters WHERE id = :chapterId LIMIT 1")
    suspend fun getChapterById(chapterId: Long): ChapterEntity?

    @Query(
        "SELECT * FROM chapters WHERE subject_id = :subjectId AND paper_number = :paperNumber " +
            "AND LOWER(TRIM(title)) = LOWER(TRIM(:title)) LIMIT 1"
    )
    suspend fun findDuplicateChapter(
        subjectId: Long,
        paperNumber: Int,
        title: String
    ): ChapterEntity?

    @Query(
        "SELECT COALESCE(MAX(sort_order), 0) FROM chapters " +
            "WHERE subject_id = :subjectId AND paper_number = :paperNumber"
    )
    suspend fun getMaxSortOrder(subjectId: Long, paperNumber: Int): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertChapter(chapter: ChapterEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertChapters(chapters: List<ChapterEntity>)

    @Update
    suspend fun updateChapter(chapter: ChapterEntity)

    @Delete
    suspend fun deleteChapter(chapter: ChapterEntity)

    @Query(
        "UPDATE chapters SET is_completed = :completed, " +
            "completed_at_epoch_day = :completedEpochDay, " +
            "completed_at_timestamp = :completedTimestamp WHERE id = :chapterId"
    )
    suspend fun setChapterCompletion(
        chapterId: Long,
        completed: Boolean,
        completedEpochDay: Long?,
        completedTimestamp: Long?
    )

    @Query(
        "UPDATE chapters SET is_completed = 0, completed_at_epoch_day = NULL, completed_at_timestamp = NULL"
    )
    suspend fun resetAllChapterCompletions()
}

@Dao
interface MissionDao {
    @Transaction
    @Query("SELECT * FROM missions ORDER BY start_epoch_day DESC, id DESC")
    fun observeMissionsWithChapters(): Flow<List<MissionWithChapters>>

    @Transaction
    @Query("SELECT * FROM missions ORDER BY start_epoch_day DESC, id DESC")
    suspend fun getAllMissionsWithChapters(): List<MissionWithChapters>

    @Query("SELECT * FROM mission_chapters")
    suspend fun getAllMissionChapterRefs(): List<MissionChapterCrossRef>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMission(mission: MissionEntity): Long

    @Update
    suspend fun updateMission(mission: MissionEntity)

    @Delete
    suspend fun deleteMission(mission: MissionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissionChapters(refs: List<MissionChapterCrossRef>)

    @Query("DELETE FROM mission_chapters WHERE mission_id = :missionId")
    suspend fun clearMissionChapters(missionId: Long)

    @Query("DELETE FROM missions")
    suspend fun deleteAllMissions()
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM exam_settings WHERE id = 1")
    fun observeSettings(): Flow<ExamSettingsEntity?>

    @Query("SELECT * FROM exam_settings WHERE id = 1")
    suspend fun getSettings(): ExamSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: ExamSettingsEntity)
}

@Dao
interface RoutineDayDao {
    @Query("SELECT * FROM routine_days ORDER BY day_index ASC")
    fun observeAllRoutineDays(): Flow<List<RoutineDayStateEntity>>

    @Query("SELECT * FROM routine_days ORDER BY day_index ASC")
    suspend fun getAllRoutineDays(): List<RoutineDayStateEntity>

    @Query("SELECT * FROM routine_days WHERE day_index = :dayIndex LIMIT 1")
    suspend fun getRoutineDay(dayIndex: Int): RoutineDayStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoutineDay(state: RoutineDayStateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoutineDays(states: List<RoutineDayStateEntity>)

    @Query("UPDATE routine_days SET study_seconds = study_seconds + :delta WHERE day_index = :dayIndex")
    suspend fun incrementStudySeconds(dayIndex: Int, delta: Long): Int

    @Query("DELETE FROM routine_days")
    suspend fun deleteAllRoutineDays()
}

@Dao
interface ExtraMissionDao {
    @Query("SELECT * FROM extra_missions ORDER BY day_index ASC, id ASC")
    fun observeAllExtraMissions(): Flow<List<ExtraMissionEntity>>

    @Query("SELECT * FROM extra_missions ORDER BY day_index ASC, id ASC")
    suspend fun getAllExtraMissions(): List<ExtraMissionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExtraMission(item: ExtraMissionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExtraMissions(items: List<ExtraMissionEntity>)

    @Query("UPDATE extra_missions SET is_done = :isDone WHERE id = :id")
    suspend fun setDone(id: Long, isDone: Boolean)

    @Query("DELETE FROM extra_missions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM extra_missions")
    suspend fun deleteAllExtraMissions()
}

@Dao
interface RevisionTaskDao {
    @Query("SELECT * FROM revision_tasks ORDER BY due_epoch_day ASC, id ASC")
    fun observeAllRevisionTasks(): Flow<List<RevisionTaskEntity>>

    @Query("SELECT * FROM revision_tasks ORDER BY due_epoch_day ASC, id ASC")
    suspend fun getAllRevisionTasks(): List<RevisionTaskEntity>

    @Query("SELECT * FROM revision_tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): RevisionTaskEntity?

    @Query("SELECT COUNT(*) FROM revision_tasks WHERE chapter_id = :chapterId")
    suspend fun countForChapter(chapterId: String): Int

    @Query("SELECT COUNT(*) FROM revision_tasks WHERE chapter_id = :chapterId AND is_done = 0")
    suspend fun countPendingForChapter(chapterId: String): Int

    @Query("SELECT COALESCE(MAX(cycle_number), 0) FROM revision_tasks WHERE chapter_id = :chapterId")
    suspend fun maxCycleForChapter(chapterId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRevisionTasks(tasks: List<RevisionTaskEntity>)

    @Query("UPDATE revision_tasks SET is_done = 1, completed_epoch_day = :completedEpochDay WHERE id = :id")
    suspend fun markDone(id: Long, completedEpochDay: Long)

    @Query("DELETE FROM revision_tasks WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM revision_tasks")
    suspend fun deleteAllRevisionTasks()
}

@Dao
interface ExamResultDao {
    @Query("SELECT * FROM exam_results ORDER BY exam_date_epoch_day DESC, id DESC")
    fun observeAllExamResults(): Flow<List<ExamResultEntity>>

    @Query("SELECT * FROM exam_results ORDER BY exam_date_epoch_day DESC, id DESC")
    suspend fun getAllExamResults(): List<ExamResultEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExamResult(result: ExamResultEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExamResults(results: List<ExamResultEntity>)

    @Query("DELETE FROM exam_results WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM exam_results")
    suspend fun deleteAllExamResults()
}

@Dao
interface WeakTopicDao {
    @Query("SELECT * FROM weak_topics ORDER BY is_resolved ASC, created_epoch_day DESC, id DESC")
    fun observeAllWeakTopics(): Flow<List<WeakTopicEntity>>

    @Query("SELECT * FROM weak_topics ORDER BY created_epoch_day DESC, id DESC")
    suspend fun getAllWeakTopics(): List<WeakTopicEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWeakTopic(topic: WeakTopicEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWeakTopics(topics: List<WeakTopicEntity>)

    @Query("UPDATE weak_topics SET is_resolved = :resolved WHERE id = :id")
    suspend fun setResolved(id: Long, resolved: Boolean)

    @Query("DELETE FROM weak_topics WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM weak_topics")
    suspend fun deleteAllWeakTopics()
}

@Dao
interface MentorConversationDao {
    @Query("SELECT * FROM mentor_conversations ORDER BY updated_at_timestamp DESC, id DESC")
    fun observeConversations(): Flow<List<MentorConversationEntity>>

    @Query("SELECT * FROM mentor_conversations ORDER BY updated_at_timestamp DESC, id DESC")
    suspend fun getAllConversations(): List<MentorConversationEntity>

    @Query("SELECT * FROM mentor_conversations WHERE id = :id LIMIT 1")
    suspend fun getConversationById(id: Long): MentorConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversation(conversation: MentorConversationEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversations(conversations: List<MentorConversationEntity>)

    @Update
    suspend fun updateConversation(conversation: MentorConversationEntity)

    @Query("UPDATE mentor_conversations SET title = :title, updated_at_timestamp = :updatedAt WHERE id = :id")
    suspend fun updateTitle(id: Long, title: String, updatedAt: Long)

    @Query("UPDATE mentor_conversations SET summary = :summary, message_count_at_summary = :messageCount, updated_at_timestamp = :updatedAt WHERE id = :id")
    suspend fun updateSummary(id: Long, summary: String, messageCount: Int, updatedAt: Long)

    @Query("DELETE FROM mentor_conversations WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM mentor_conversations")
    suspend fun deleteAllConversations()
}

@Dao
interface MentorMessageDao {
    @Query("SELECT * FROM mentor_messages ORDER BY created_at_timestamp ASC, id ASC")
    fun observeMessages(): Flow<List<MentorMessageEntity>>

    @Query("SELECT * FROM mentor_messages WHERE conversation_id = :conversationId ORDER BY created_at_timestamp ASC, id ASC")
    fun observeMessagesForConversation(conversationId: Long): Flow<List<MentorMessageEntity>>

    @Query("SELECT * FROM mentor_messages WHERE conversation_id = :conversationId ORDER BY created_at_timestamp ASC, id ASC")
    suspend fun getMessagesForConversation(conversationId: Long): List<MentorMessageEntity>

    @Query("SELECT * FROM mentor_messages ORDER BY created_at_timestamp ASC, id ASC")
    suspend fun getAllMessages(): List<MentorMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MentorMessageEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<MentorMessageEntity>)

    @Query("DELETE FROM mentor_messages WHERE conversation_id = :conversationId")
    suspend fun clearConversationMessages(conversationId: Long)

    @Query("DELETE FROM mentor_messages")
    suspend fun clearAllMessages()
}

@Dao
interface MentorMemoryDao {
    @Query("SELECT * FROM mentor_memories ORDER BY importance DESC, updated_at_timestamp DESC, id DESC")
    fun observeAllMemories(): Flow<List<MentorMemoryEntity>>

    @Query("SELECT * FROM mentor_memories ORDER BY importance DESC, updated_at_timestamp DESC, id DESC")
    suspend fun getAllMemories(): List<MentorMemoryEntity>

    @Query("SELECT * FROM mentor_memories WHERE memory_key = :memoryKey LIMIT 1")
    suspend fun findByKey(memoryKey: String): MentorMemoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemory(memory: MentorMemoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemories(memories: List<MentorMemoryEntity>)

    @Query("DELETE FROM mentor_memories WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM mentor_memories")
    suspend fun deleteAllMemories()
}

@Dao
interface StudyVideoDao {
    @Query("SELECT * FROM study_videos ORDER BY is_watched ASC, created_at_timestamp DESC, id DESC")
    fun observeAllStudyVideos(): Flow<List<StudyVideoEntity>>

    @Query("SELECT * FROM study_videos ORDER BY created_at_timestamp DESC, id DESC")
    suspend fun getAllStudyVideos(): List<StudyVideoEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyVideo(video: StudyVideoEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudyVideos(videos: List<StudyVideoEntity>)

    @Query("UPDATE study_videos SET is_watched = :watched WHERE id = :id")
    suspend fun setWatched(id: Long, watched: Boolean)

    @Query("UPDATE study_videos SET prefer_in_app_embed = :preferInAppEmbed WHERE id = :id")
    suspend fun setPreferredMode(id: Long, preferInAppEmbed: Boolean?)

    @Query("UPDATE study_videos SET last_watched_video_id = :videoId WHERE id = :id")
    suspend fun setLastWatchedVideoId(id: Long, videoId: String?)

    @Query("DELETE FROM study_videos WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM study_videos")
    suspend fun deleteAllStudyVideos()
}

@Dao
interface PlaylistEpisodeDao {
    @Query("SELECT * FROM study_playlist_items ORDER BY study_video_id ASC, episode_index ASC")
    fun observeAllPlaylistEpisodes(): Flow<List<PlaylistEpisodeEntity>>

    @Query("SELECT * FROM study_playlist_items WHERE study_video_id = :studyVideoId ORDER BY episode_index ASC")
    fun observeEpisodesForCourse(studyVideoId: Long): Flow<List<PlaylistEpisodeEntity>>

    @Query("SELECT * FROM study_playlist_items WHERE study_video_id = :studyVideoId ORDER BY episode_index ASC")
    suspend fun getEpisodesForCourse(studyVideoId: Long): List<PlaylistEpisodeEntity>

    @Query("SELECT * FROM study_playlist_items ORDER BY study_video_id ASC, episode_index ASC")
    suspend fun getAllEpisodes(): List<PlaylistEpisodeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpisodes(episodes: List<PlaylistEpisodeEntity>)

    @Query("DELETE FROM study_playlist_items WHERE study_video_id = :studyVideoId")
    suspend fun deleteEpisodesForCourse(studyVideoId: Long)

    @Query("UPDATE study_playlist_items SET is_watched = :watched WHERE id = :id")
    suspend fun setEpisodeWatched(id: Long, watched: Boolean)

    @Query("UPDATE study_playlist_items SET is_watched = :watched WHERE study_video_id = :studyVideoId AND video_id = :videoId")
    suspend fun setEpisodeWatchedByVideoId(studyVideoId: Long, videoId: String, watched: Boolean)

    @Query("DELETE FROM study_playlist_items")
    suspend fun deleteAllPlaylistEpisodes()
}

@Dao
interface DailyStudyLogDao {
    @Query("SELECT * FROM daily_study_logs ORDER BY epoch_day ASC")
    fun observeAllLogs(): Flow<List<DailyStudyLogEntity>>

    @Query("SELECT * FROM daily_study_logs ORDER BY epoch_day ASC")
    suspend fun getAllLogs(): List<DailyStudyLogEntity>

    @Query("SELECT * FROM daily_study_logs WHERE epoch_day = :epochDay LIMIT 1")
    suspend fun getLog(epochDay: Long): DailyStudyLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLog(log: DailyStudyLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLogs(logs: List<DailyStudyLogEntity>)

    @Query("UPDATE daily_study_logs SET pomodoro_seconds = pomodoro_seconds + :delta WHERE epoch_day = :epochDay")
    suspend fun incrementPomodoroSeconds(epochDay: Long, delta: Long): Int

    @Query("UPDATE daily_study_logs SET online_study_seconds = online_study_seconds + :delta WHERE epoch_day = :epochDay")
    suspend fun incrementOnlineStudySeconds(epochDay: Long, delta: Long): Int

    @Query("DELETE FROM daily_study_logs")
    suspend fun deleteAllLogs()
}

