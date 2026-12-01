package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.domain.Master154Routine

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class RevisionScheduleMode {
    AUTO_WEEKLY_7D,
    CLASSIC_SPACED
}

enum class MemoryCategory(val label: String) {
    GOAL("Goal"),
    WEAKNESS("Weakness"),
    PREFERENCE("Preference"),
    STUDY_PLAN("Study Plan"),
    DECISION("Decision"),
    ACADEMIC_NOTE("Academic Note");

    companion object {
        fun fromRaw(raw: String?): MemoryCategory =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ACADEMIC_NOTE
    }
}

@Entity(
    tableName = "subjects",
    indices = [Index(value = ["name"], unique = true)]
)
data class SubjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    @ColumnInfo(name = "color_key") val colorKey: String = "teal",
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0
)

@Entity(
    tableName = "chapters",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["subject_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["subject_id", "paper_number", "title"], unique = true),
        Index(value = ["subject_id"])
    ]
)
data class ChapterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "subject_id") val subjectId: Long,
    @ColumnInfo(name = "paper_number") val paperNumber: Int, // 1 = 1st Paper, 2 = 2nd Paper
    val title: String,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0,
    @ColumnInfo(name = "is_completed") val isCompleted: Boolean = false,
    @ColumnInfo(name = "completed_at_epoch_day") val completedAtEpochDay: Long? = null,
    @ColumnInfo(name = "completed_at_timestamp") val completedAtTimestamp: Long? = null
)

@Entity(tableName = "missions")
data class MissionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    @ColumnInfo(name = "start_epoch_day") val startEpochDay: Long,
    @ColumnInfo(name = "end_epoch_day") val endEpochDay: Long,
    @ColumnInfo(name = "target_chapter_count") val targetChapterCount: Int,
    @ColumnInfo(name = "daily_target_count") val dailyTargetCount: Int,
    @ColumnInfo(name = "created_at_timestamp") val createdAtTimestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "mission_chapters",
    primaryKeys = ["mission_id", "chapter_id"],
    foreignKeys = [
        ForeignKey(
            entity = MissionEntity::class,
            parentColumns = ["id"],
            childColumns = ["mission_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ChapterEntity::class,
            parentColumns = ["id"],
            childColumns = ["chapter_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["mission_id"]),
        Index(value = ["chapter_id"])
    ]
)
data class MissionChapterCrossRef(
    @ColumnInfo(name = "mission_id") val missionId: Long,
    @ColumnInfo(name = "chapter_id") val chapterId: Long
)

@Entity(tableName = "exam_settings")
data class ExamSettingsEntity(
    @PrimaryKey val id: Int = 1,
    @ColumnInfo(name = "exam_title") val examTitle: String = "HSC Science Exam",
    @ColumnInfo(name = "exam_date_epoch_day") val examDateEpochDay: Long? = null,
    @ColumnInfo(name = "has_initialized_defaults") val hasInitializedDefaults: Boolean = false,
    @ColumnInfo(name = "routine_start_epoch_day") val routineStartEpochDay: Long = Master154Routine.DEFAULT_START_EPOCH_DAY,
    @ColumnInfo(name = "shift_days") val shiftDays: Int = 0,
    @ColumnInfo(name = "selected_routine_day_index") val selectedRoutineDayIndex: Int = 0,
    @ColumnInfo(name = "last_opened_epoch_day") val lastOpenedEpochDay: Long? = null,
    @ColumnInfo(name = "weekly_target_hours") val weeklyTargetHours: Int = 14
)

@Entity(tableName = "routine_days")
data class RoutineDayStateEntity(
    @PrimaryKey @ColumnInfo(name = "day_index") val dayIndex: Int,
    @ColumnInfo(name = "is_completed") val isCompleted: Boolean = false,
    @ColumnInfo(name = "check_0") val check0: Boolean = false,
    @ColumnInfo(name = "check_1") val check1: Boolean = false,
    @ColumnInfo(name = "check_2") val check2: Boolean = false,
    @ColumnInfo(name = "check_3") val check3: Boolean = false,
    @ColumnInfo(name = "check_4") val check4: Boolean = false,
    @ColumnInfo(name = "daily_note") val dailyNote: String = "",
    @ColumnInfo(name = "study_seconds") val studySeconds: Long = 0L,
    @ColumnInfo(name = "completed_epoch_day") val completedEpochDay: Long? = null
) {
    fun checklist(): List<Boolean> = listOf(check0, check1, check2, check3, check4)

    fun withChecklistItem(index: Int, value: Boolean): RoutineDayStateEntity = when (index) {
        0 -> copy(check0 = value)
        1 -> copy(check1 = value)
        2 -> copy(check2 = value)
        3 -> copy(check3 = value)
        4 -> copy(check4 = value)
        else -> this
    }
}

@Entity(
    tableName = "extra_missions",
    indices = [Index(value = ["day_index"])]
)
data class ExtraMissionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "day_index") val dayIndex: Int,
    val title: String,
    @ColumnInfo(name = "is_done") val isDone: Boolean = false,
    @ColumnInfo(name = "created_at_timestamp") val createdAtTimestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "revision_tasks",
    indices = [
        Index(value = ["chapter_id"]),
        Index(value = ["due_epoch_day"])
    ]
)
data class RevisionTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "chapter_id") val chapterId: String,
    @ColumnInfo(name = "chapter_title") val chapterTitle: String,
    @ColumnInfo(name = "subject_label") val subjectLabel: String,
    @ColumnInfo(name = "source_day_index") val sourceDayIndex: Int,
    @ColumnInfo(name = "interval_days") val intervalDays: Int,
    @ColumnInfo(name = "due_epoch_day") val dueEpochDay: Long,
    @ColumnInfo(name = "is_done") val isDone: Boolean = false,
    @ColumnInfo(name = "completed_epoch_day") val completedEpochDay: Long? = null,
    @ColumnInfo(name = "is_manual") val isManual: Boolean = false,
    @ColumnInfo(name = "cycle_number") val cycleNumber: Int = 1,
    @ColumnInfo(name = "is_auto_repeat") val isAutoRepeat: Boolean = true,
    @ColumnInfo(name = "source_type") val sourceType: String = "ROUTINE"
)

@Entity(tableName = "exam_results")
data class ExamResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "exam_name") val examName: String,
    val subject: String,
    @ColumnInfo(name = "exam_date_epoch_day") val examDateEpochDay: Long,
    @ColumnInfo(name = "obtained_marks") val obtainedMarks: Double,
    @ColumnInfo(name = "total_marks") val totalMarks: Double,
    @ColumnInfo(name = "created_at_timestamp") val createdAtTimestamp: Long = System.currentTimeMillis()
) {
    val percentage: Double
        get() = if (totalMarks <= 0.0) 0.0 else (obtainedMarks / totalMarks) * 100.0
}

@Entity(tableName = "weak_topics")
data class WeakTopicEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val subject: String,
    @ColumnInfo(name = "topic_title") val topicTitle: String,
    @ColumnInfo(name = "problem_note") val problemNote: String = "",
    @ColumnInfo(name = "is_resolved") val isResolved: Boolean = false,
    @ColumnInfo(name = "created_epoch_day") val createdEpochDay: Long
)

@Entity(tableName = "mentor_conversations")
data class MentorConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String = "Anas Pir Session",
    val summary: String = "",
    @ColumnInfo(name = "message_count_at_summary") val messageCountAtSummary: Int = 0,
    @ColumnInfo(name = "created_at_timestamp") val createdAtTimestamp: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at_timestamp") val updatedAtTimestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "mentor_messages",
    indices = [
        Index(value = ["conversation_id"]),
        Index(value = ["created_at_timestamp"])
    ]
)
data class MentorMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "conversation_id") val conversationId: Long = 1L,
    @ColumnInfo(name = "is_from_user") val isFromUser: Boolean,
    val text: String,
    @ColumnInfo(name = "has_image") val hasImage: Boolean = false,
    @ColumnInfo(name = "is_error") val isError: Boolean = false,
    @ColumnInfo(name = "created_at_timestamp") val createdAtTimestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "mentor_memories",
    indices = [
        Index(value = ["memory_key"], unique = true),
        Index(value = ["category"])
    ]
)
data class MentorMemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val category: String = MemoryCategory.ACADEMIC_NOTE.name,
    @ColumnInfo(name = "memory_key") val memoryKey: String,
    val content: String,
    val importance: Int = 3,
    @ColumnInfo(name = "source_conversation_id") val sourceConversationId: Long? = null,
    @ColumnInfo(name = "created_at_timestamp") val createdAtTimestamp: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at_timestamp") val updatedAtTimestamp: Long = System.currentTimeMillis()
) {
    fun categoryEnum(): MemoryCategory = MemoryCategory.fromRaw(category)
}

@Entity(
    tableName = "study_videos",
    indices = [
        Index(value = ["subject_label"]),
        Index(value = ["is_watched"])
    ]
)
data class StudyVideoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    @ColumnInfo(name = "original_url") val originalUrl: String,
    @ColumnInfo(name = "video_id") val videoId: String? = null,
    @ColumnInfo(name = "playlist_id") val playlistId: String? = null,
    @ColumnInfo(name = "subject_label") val subjectLabel: String = "Physics",
    @ColumnInfo(name = "is_playlist") val isPlaylist: Boolean = false,
    @ColumnInfo(name = "is_watched") val isWatched: Boolean = false,
    @ColumnInfo(name = "prefer_in_app_embed") val preferInAppEmbed: Boolean? = null,
    @ColumnInfo(name = "created_at_timestamp") val createdAtTimestamp: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "last_watched_video_id") val lastWatchedVideoId: String? = null
)

@Entity(
    tableName = "study_playlist_items",
    foreignKeys = [
        ForeignKey(
            entity = StudyVideoEntity::class,
            parentColumns = ["id"],
            childColumns = ["study_video_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["study_video_id", "episode_index"], unique = true),
        Index(value = ["study_video_id"])
    ]
)
data class PlaylistEpisodeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "study_video_id") val studyVideoId: Long,
    @ColumnInfo(name = "video_id") val videoId: String,
    @ColumnInfo(name = "episode_index") val episodeIndex: Int,
    val title: String,
    @ColumnInfo(name = "duration_text") val durationText: String = "",
    @ColumnInfo(name = "is_watched") val isWatched: Boolean = false
)

@Entity(tableName = "daily_study_logs")
data class DailyStudyLogEntity(
    @PrimaryKey @ColumnInfo(name = "epoch_day") val epochDay: Long,
    @ColumnInfo(name = "pomodoro_seconds") val pomodoroSeconds: Long = 0L,
    @ColumnInfo(name = "online_study_seconds") val onlineStudySeconds: Long = 0L,
    @ColumnInfo(name = "chapters_completed") val chaptersCompleted: Int = 0,
    @ColumnInfo(name = "revisions_completed") val revisionsCompleted: Int = 0,
    @ColumnInfo(name = "routine_days_completed") val routineDaysCompleted: Int = 0
) {
    val totalStudySeconds: Long
        get() = pomodoroSeconds.coerceAtLeast(0L) + onlineStudySeconds.coerceAtLeast(0L)
}

data class SubjectWithChapters(
    @Embedded val subject: SubjectEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "subject_id"
    )
    val chapters: List<ChapterEntity>
)

data class MissionWithChapters(
    @Embedded val mission: MissionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = MissionChapterCrossRef::class,
            parentColumn = "mission_id",
            entityColumn = "chapter_id"
        )
    )
    val chapters: List<ChapterEntity>
)
