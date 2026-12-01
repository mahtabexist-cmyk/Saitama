package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.domain.Master154Routine

@Database(
    entities = [
        SubjectEntity::class,
        ChapterEntity::class,
        MissionEntity::class,
        MissionChapterCrossRef::class,
        ExamSettingsEntity::class,
        RoutineDayStateEntity::class,
        ExtraMissionEntity::class,
        RevisionTaskEntity::class,
        ExamResultEntity::class,
        WeakTopicEntity::class,
        MentorConversationEntity::class,
        MentorMessageEntity::class,
        MentorMemoryEntity::class,
        StudyVideoEntity::class,
        PlaylistEpisodeEntity::class,
        DailyStudyLogEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun subjectDao(): SubjectDao
    abstract fun chapterDao(): ChapterDao
    abstract fun missionDao(): MissionDao
    abstract fun settingsDao(): SettingsDao
    abstract fun routineDayDao(): RoutineDayDao
    abstract fun extraMissionDao(): ExtraMissionDao
    abstract fun revisionTaskDao(): RevisionTaskDao
    abstract fun examResultDao(): ExamResultDao
    abstract fun weakTopicDao(): WeakTopicDao
    abstract fun mentorConversationDao(): MentorConversationDao
    abstract fun mentorMessageDao(): MentorMessageDao
    abstract fun mentorMemoryDao(): MentorMemoryDao
    abstract fun studyVideoDao(): StudyVideoDao
    abstract fun playlistEpisodeDao(): PlaylistEpisodeDao
    abstract fun dailyStudyLogDao(): DailyStudyLogDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val defaultStart = Master154Routine.DEFAULT_START_EPOCH_DAY
                db.execSQL(
                    "ALTER TABLE exam_settings ADD COLUMN routine_start_epoch_day INTEGER NOT NULL DEFAULT $defaultStart"
                )
                db.execSQL(
                    "ALTER TABLE exam_settings ADD COLUMN shift_days INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE exam_settings ADD COLUMN selected_routine_day_index INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE exam_settings ADD COLUMN last_opened_epoch_day INTEGER"
                )
                db.execSQL(
                    "ALTER TABLE exam_settings ADD COLUMN weekly_target_hours INTEGER NOT NULL DEFAULT 14"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS routine_days (
                        day_index INTEGER NOT NULL PRIMARY KEY,
                        is_completed INTEGER NOT NULL,
                        check_0 INTEGER NOT NULL,
                        check_1 INTEGER NOT NULL,
                        check_2 INTEGER NOT NULL,
                        check_3 INTEGER NOT NULL,
                        check_4 INTEGER NOT NULL,
                        daily_note TEXT NOT NULL,
                        study_seconds INTEGER NOT NULL,
                        completed_epoch_day INTEGER
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS extra_missions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        day_index INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        is_done INTEGER NOT NULL,
                        created_at_timestamp INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_extra_missions_day_index ON extra_missions(day_index)"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS revision_tasks (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        chapter_id TEXT NOT NULL,
                        chapter_title TEXT NOT NULL,
                        subject_label TEXT NOT NULL,
                        source_day_index INTEGER NOT NULL,
                        interval_days INTEGER NOT NULL,
                        due_epoch_day INTEGER NOT NULL,
                        is_done INTEGER NOT NULL,
                        completed_epoch_day INTEGER,
                        is_manual INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_revision_tasks_chapter_id ON revision_tasks(chapter_id)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_revision_tasks_due_epoch_day ON revision_tasks(due_epoch_day)"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS exam_results (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        exam_name TEXT NOT NULL,
                        subject TEXT NOT NULL,
                        exam_date_epoch_day INTEGER NOT NULL,
                        obtained_marks REAL NOT NULL,
                        total_marks REAL NOT NULL,
                        created_at_timestamp INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS weak_topics (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        subject TEXT NOT NULL,
                        topic_title TEXT NOT NULL,
                        problem_note TEXT NOT NULL,
                        is_resolved INTEGER NOT NULL,
                        created_epoch_day INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS mentor_messages (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        is_from_user INTEGER NOT NULL,
                        text TEXT NOT NULL,
                        has_image INTEGER NOT NULL,
                        is_error INTEGER NOT NULL,
                        created_at_timestamp INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS study_videos (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        original_url TEXT NOT NULL,
                        video_id TEXT,
                        playlist_id TEXT,
                        subject_label TEXT NOT NULL,
                        is_playlist INTEGER NOT NULL,
                        is_watched INTEGER NOT NULL,
                        prefer_in_app_embed INTEGER,
                        created_at_timestamp INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_study_videos_subject_label ON study_videos(subject_label)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_study_videos_is_watched ON study_videos(is_watched)"
                )
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE study_videos ADD COLUMN last_watched_video_id TEXT"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS study_playlist_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        study_video_id INTEGER NOT NULL,
                        video_id TEXT NOT NULL,
                        episode_index INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        duration_text TEXT NOT NULL,
                        is_watched INTEGER NOT NULL,
                        FOREIGN KEY(`study_video_id`) REFERENCES `study_videos`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_study_playlist_items_study_video_id_episode_index ON study_playlist_items(study_video_id, episode_index)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_study_playlist_items_study_video_id ON study_playlist_items(study_video_id)"
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS daily_study_logs (
                        epoch_day INTEGER NOT NULL PRIMARY KEY,
                        pomodoro_seconds INTEGER NOT NULL,
                        online_study_seconds INTEGER NOT NULL,
                        chapters_completed INTEGER NOT NULL,
                        revisions_completed INTEGER NOT NULL,
                        routine_days_completed INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    "ALTER TABLE revision_tasks ADD COLUMN cycle_number INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "ALTER TABLE revision_tasks ADD COLUMN is_auto_repeat INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "ALTER TABLE revision_tasks ADD COLUMN source_type TEXT NOT NULL DEFAULT 'ROUTINE'"
                )
            }
        }

        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mentor_conversations` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `summary` TEXT NOT NULL,
                        `message_count_at_summary` INTEGER NOT NULL,
                        `created_at_timestamp` INTEGER NOT NULL,
                        `updated_at_timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `mentor_memories` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `category` TEXT NOT NULL,
                        `memory_key` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `importance` INTEGER NOT NULL,
                        `source_conversation_id` INTEGER,
                        `created_at_timestamp` INTEGER NOT NULL,
                        `updated_at_timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_mentor_memories_memory_key` ON `mentor_memories`(`memory_key`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_mentor_memories_category` ON `mentor_memories`(`category`)"
                )
                db.execSQL(
                    "ALTER TABLE `mentor_messages` ADD COLUMN `conversation_id` INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_mentor_messages_conversation_id` ON `mentor_messages`(`conversation_id`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_mentor_messages_created_at_timestamp` ON `mentor_messages`(`created_at_timestamp`)"
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `mentor_conversations` (
                        `id`, `title`, `summary`, `message_count_at_summary`, `created_at_timestamp`, `updated_at_timestamp`
                    )
                    SELECT 1, 'Previous Mentor Chat', '', 0,
                        COALESCE(MIN(`created_at_timestamp`), 0),
                        COALESCE(MAX(`created_at_timestamp`), 0)
                    FROM `mentor_messages`
                    WHERE EXISTS (SELECT 1 FROM `mentor_messages`)
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "hsc_mission_tracker.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .fallbackToDestructiveMigrationOnDowngrade(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
