package com.example.firebase

import androidx.annotation.Keep
import com.example.data.local.ChapterEntity
import com.example.data.local.DailyStudyLogEntity
import com.example.data.local.ExamResultEntity
import com.example.data.local.ExamSettingsEntity
import com.example.data.local.ExtraMissionEntity
import com.example.data.local.MemoryCategory
import com.example.data.local.MentorConversationEntity
import com.example.data.local.MentorMemoryEntity
import com.example.data.local.MentorMessageEntity
import com.example.data.local.MissionWithChapters
import com.example.data.local.PlaylistEpisodeEntity
import com.example.data.local.RevisionTaskEntity
import com.example.data.local.RoutineDayStateEntity
import com.example.data.local.StudyVideoEntity
import com.example.data.local.SubjectEntity
import com.example.data.local.WeakTopicEntity
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.security.MessageDigest

object CloudDocIds {
    fun stableDocId(prefix: String, naturalKey: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(naturalKey.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }.take(32)
        val cleanPrefix = prefix.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24).ifBlank { "doc" }
        return "${cleanPrefix}_$hex"
    }

    fun settingsDocId(): String = "main"
    fun subjectDocId(name: String): String = stableDocId("sub", name.trim().lowercase())
    fun chapterKey(subjectName: String, paperNumber: Int, title: String): String =
        "${subjectName.trim().lowercase()}::$paperNumber::${title.trim().lowercase()}"

    fun chapterDocId(subjectName: String, paperNumber: Int, title: String): String =
        stableDocId("ch", chapterKey(subjectName, paperNumber, title))

    fun missionDocId(title: String, createdAtTimestamp: Long): String =
        stableDocId("ms", "${title.trim().lowercase()}::$createdAtTimestamp")

    fun routineDayDocId(dayIndex: Int): String = "day_$dayIndex"
    fun extraMissionDocId(dayIndex: Int, title: String, createdAtTimestamp: Long): String =
        stableDocId("em", "$dayIndex::${title.trim().lowercase()}::$createdAtTimestamp")

    fun revisionTaskDocId(task: RevisionTaskEntity): String =
        stableDocId("rev", "${task.chapterId}::${task.intervalDays}::${task.cycleNumber}::${task.sourceType}")

    fun examResultDocId(result: ExamResultEntity): String =
        stableDocId("ex", "${result.examName.trim().lowercase()}::${result.subject.trim().lowercase()}::${result.createdAtTimestamp}")

    fun weakTopicDocId(topic: WeakTopicEntity): String =
        stableDocId("wt", "${topic.subject.trim().lowercase()}::${topic.topicTitle.trim().lowercase()}::${topic.createdEpochDay}")

    fun studyVideoDocId(originalUrl: String): String =
        stableDocId("sv", originalUrl.trim())

    fun playlistEpisodeDocId(courseOriginalUrl: String, videoId: String, episodeIndex: Int): String =
        stableDocId("ep", "${courseOriginalUrl.trim()}::$videoId::$episodeIndex")

    fun dailyLogDocId(epochDay: Long): String = "log_$epochDay"
    fun mentorConversationKey(conv: MentorConversationEntity): String =
        "conv_${conv.createdAtTimestamp}_${conv.id}"

    fun mentorConversationDocId(conv: MentorConversationEntity): String =
        stableDocId("conv", "${conv.createdAtTimestamp}::${conv.id}")

    fun mentorMessageDocId(convKey: String, msg: MentorMessageEntity): String =
        stableDocId("msg", "$convKey::${msg.createdAtTimestamp}::${msg.isFromUser}::${msg.text.hashCode()}")

    fun mentorMemoryDocId(memoryKey: String): String =
        stableDocId("mem", memoryKey.trim().lowercase())
}

@Keep
@IgnoreExtraProperties
data class CloudSettingsDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val examTitle: String = "HSC Science Exam",
    val examDateEpochDay: Long? = null,
    val routineStartEpochDay: Long = 0L,
    val shiftDays: Int = 0,
    val selectedRoutineDayIndex: Int = 0,
    val weeklyTargetHours: Int = 14,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSubjectDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val colorKey: String = "teal",
    val sortOrder: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudChapterDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subjectName: String = "",
    val paperNumber: Int = 1,
    val title: String = "",
    val sortOrder: Int = 0,
    val completed: Boolean = false,
    val completedAtEpochDay: Long? = null,
    val completedAtTimestamp: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudMissionDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val startEpochDay: Long = 0L,
    val endEpochDay: Long = 0L,
    val targetChapterCount: Int = 1,
    val dailyTargetCount: Int = 1,
    val createdAtTimestamp: Long = 0L,
    val chapterKeys: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudRoutineDayDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dayIndex: Int = 0,
    val completed: Boolean = false,
    val check0: Boolean = false,
    val check1: Boolean = false,
    val check2: Boolean = false,
    val check3: Boolean = false,
    val check4: Boolean = false,
    val dailyNote: String = "",
    val studySeconds: Long = 0L,
    val completedEpochDay: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudExtraMissionDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dayIndex: Int = 0,
    val title: String = "",
    val done: Boolean = false,
    val createdAtTimestamp: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudRevisionTaskDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val chapterId: String = "",
    val chapterTitle: String = "",
    val subjectLabel: String = "",
    val sourceDayIndex: Int = 0,
    val intervalDays: Int = 7,
    val dueEpochDay: Long = 0L,
    val done: Boolean = false,
    val completedEpochDay: Long? = null,
    val manual: Boolean = false,
    val cycleNumber: Int = 1,
    val autoRepeat: Boolean = true,
    val sourceType: String = "ROUTINE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudExamResultDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val examName: String = "",
    val subject: String = "",
    val examDateEpochDay: Long = 0L,
    val obtainedMarks: Double = 0.0,
    val totalMarks: Double = 100.0,
    val createdAtTimestamp: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudWeakTopicDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "",
    val topicTitle: String = "",
    val problemNote: String = "",
    val resolved: Boolean = false,
    val createdEpochDay: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudStudyVideoDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val originalUrl: String = "",
    val videoId: String? = null,
    val playlistId: String? = null,
    val subjectLabel: String = "Physics",
    val playlist: Boolean = false,
    val watched: Boolean = false,
    val createdAtTimestamp: Long = 0L,
    val lastWatchedVideoId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudPlaylistEpisodeDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val courseOriginalUrl: String = "",
    val videoId: String = "",
    val episodeIndex: Int = 1,
    val title: String = "",
    val durationText: String = "",
    val watched: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudDailyLogDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val epochDay: Long = 0L,
    val pomodoroSeconds: Long = 0L,
    val onlineStudySeconds: Long = 0L,
    val chaptersCompleted: Int = 0,
    val revisionsCompleted: Int = 0,
    val routineDaysCompleted: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudMentorConversationDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localConversationId: Long = 1L,
    val title: String = "Anas Pir Session",
    val summary: String = "",
    val messageCountAtSummary: Int = 0,
    val createdAtTimestamp: Long = 0L,
    val updatedAtTimestamp: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudMentorMessageDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val conversationKey: String = "",
    val fromUser: Boolean = true,
    val text: String = "",
    val hasImage: Boolean = false,
    val error: Boolean = false,
    val createdAtTimestamp: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudMentorMemoryDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = MemoryCategory.ACADEMIC_NOTE.name,
    val memoryKey: String = "",
    val content: String = "",
    val importance: Int = 3,
    val createdAtTimestamp: Long = 0L,
    val updatedAtTimestamp: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object CloudPayloadMappers {
    fun settingsCreateMap(uid: String, s: ExamSettingsEntity): Map<String, Any> = buildMap<String, Any?> {
        put("userId", uid)
        put("examTitle", s.examTitle.trim().ifBlank { "HSC Science Exam" }.take(160))
        put("examDateEpochDay", s.examDateEpochDay)
        put("routineStartEpochDay", s.routineStartEpochDay)
        put("shiftDays", s.shiftDays.coerceIn(0, 5000))
        put("selectedRoutineDayIndex", s.selectedRoutineDayIndex.coerceIn(0, 500))
        put("weeklyTargetHours", s.weeklyTargetHours.coerceIn(1, 80))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }.filterValues { it != null }.mapValues { it.value!! }

    fun settingsUpdateMap(s: ExamSettingsEntity): Map<String, Any?> = mapOf(
        "examTitle" to s.examTitle.trim().ifBlank { "HSC Science Exam" }.take(160),
        "examDateEpochDay" to s.examDateEpochDay,
        "routineStartEpochDay" to s.routineStartEpochDay,
        "shiftDays" to s.shiftDays.coerceIn(0, 5000),
        "selectedRoutineDayIndex" to s.selectedRoutineDayIndex.coerceIn(0, 500),
        "weeklyTargetHours" to s.weeklyTargetHours.coerceIn(1, 80),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun subjectCreateMap(uid: String, s: SubjectEntity): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to s.name.trim().take(120),
        "colorKey" to s.colorKey.trim().ifBlank { "teal" }.take(40),
        "sortOrder" to s.sortOrder.coerceIn(0, 10000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun subjectUpdateMap(s: SubjectEntity): Map<String, Any> = mapOf(
        "name" to s.name.trim().take(120),
        "colorKey" to s.colorKey.trim().ifBlank { "teal" }.take(40),
        "sortOrder" to s.sortOrder.coerceIn(0, 10000),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun chapterCreateMap(uid: String, subjectName: String, c: ChapterEntity): Map<String, Any> = buildMap<String, Any?> {
        put("userId", uid)
        put("subjectName", subjectName.trim().take(120))
        put("paperNumber", c.paperNumber.coerceIn(1, 2))
        put("title", c.title.trim().take(240))
        put("sortOrder", c.sortOrder.coerceIn(0, 10000))
        put("completed", c.isCompleted)
        put("completedAtEpochDay", c.completedAtEpochDay)
        put("completedAtTimestamp", c.completedAtTimestamp)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }.filterValues { it != null }.mapValues { it.value!! }

    fun chapterUpdateMap(subjectName: String, c: ChapterEntity): Map<String, Any?> = mapOf(
        "subjectName" to subjectName.trim().take(120),
        "paperNumber" to c.paperNumber.coerceIn(1, 2),
        "title" to c.title.trim().take(240),
        "sortOrder" to c.sortOrder.coerceIn(0, 10000),
        "completed" to c.isCompleted,
        "completedAtEpochDay" to c.completedAtEpochDay,
        "completedAtTimestamp" to c.completedAtTimestamp,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun missionCreateMap(uid: String, mwc: MissionWithChapters, subjectNamesById: Map<Long, String>): Map<String, Any> {
        val m = mwc.mission
        val keys = mwc.chapters.mapNotNull { ch ->
            val sub = subjectNamesById[ch.subjectId] ?: return@mapNotNull null
            CloudDocIds.chapterKey(sub, ch.paperNumber, ch.title)
        }.take(200)
        return mapOf(
            "userId" to uid,
            "title" to m.title.trim().take(200),
            "startEpochDay" to m.startEpochDay,
            "endEpochDay" to maxOf(m.startEpochDay, m.endEpochDay),
            "targetChapterCount" to m.targetChapterCount.coerceIn(1, 1000),
            "dailyTargetCount" to m.dailyTargetCount.coerceIn(1, 100),
            "createdAtTimestamp" to m.createdAtTimestamp,
            "chapterKeys" to keys,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun missionUpdateMap(mwc: MissionWithChapters, subjectNamesById: Map<Long, String>): Map<String, Any> {
        val m = mwc.mission
        val keys = mwc.chapters.mapNotNull { ch ->
            val sub = subjectNamesById[ch.subjectId] ?: return@mapNotNull null
            CloudDocIds.chapterKey(sub, ch.paperNumber, ch.title)
        }.take(200)
        return mapOf(
            "title" to m.title.trim().take(200),
            "startEpochDay" to m.startEpochDay,
            "endEpochDay" to maxOf(m.startEpochDay, m.endEpochDay),
            "targetChapterCount" to m.targetChapterCount.coerceIn(1, 1000),
            "dailyTargetCount" to m.dailyTargetCount.coerceIn(1, 100),
            "chapterKeys" to keys,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun routineDayCreateMap(uid: String, r: RoutineDayStateEntity): Map<String, Any> = buildMap<String, Any?> {
        put("userId", uid)
        put("dayIndex", r.dayIndex.coerceIn(0, 500))
        put("completed", r.isCompleted)
        put("check0", r.check0)
        put("check1", r.check1)
        put("check2", r.check2)
        put("check3", r.check3)
        put("check4", r.check4)
        put("dailyNote", r.dailyNote.take(4000))
        put("studySeconds", r.studySeconds.coerceIn(0L, 8_640_000L))
        put("completedEpochDay", r.completedEpochDay)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }.filterValues { it != null }.mapValues { it.value!! }

    fun routineDayUpdateMap(r: RoutineDayStateEntity): Map<String, Any?> = mapOf(
        "completed" to r.isCompleted,
        "check0" to r.check0,
        "check1" to r.check1,
        "check2" to r.check2,
        "check3" to r.check3,
        "check4" to r.check4,
        "dailyNote" to r.dailyNote.take(4000),
        "studySeconds" to r.studySeconds.coerceIn(0L, 8_640_000L),
        "completedEpochDay" to r.completedEpochDay,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun extraMissionCreateMap(uid: String, e: ExtraMissionEntity): Map<String, Any> = mapOf(
        "userId" to uid,
        "dayIndex" to e.dayIndex.coerceIn(0, 500),
        "title" to e.title.trim().take(300),
        "done" to e.isDone,
        "createdAtTimestamp" to e.createdAtTimestamp,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun extraMissionUpdateMap(e: ExtraMissionEntity): Map<String, Any> = mapOf(
        "dayIndex" to e.dayIndex.coerceIn(0, 500),
        "title" to e.title.trim().take(300),
        "done" to e.isDone,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun revisionTaskCreateMap(uid: String, t: RevisionTaskEntity): Map<String, Any> = buildMap<String, Any?> {
        put("userId", uid)
        put("chapterId", t.chapterId.take(160).ifBlank { "unknown" })
        put("chapterTitle", t.chapterTitle.trim().take(240).ifBlank { "Chapter" })
        put("subjectLabel", t.subjectLabel.trim().take(120))
        put("sourceDayIndex", t.sourceDayIndex.coerceIn(0, 500))
        put("intervalDays", t.intervalDays.coerceIn(1, 365))
        put("dueEpochDay", t.dueEpochDay)
        put("done", t.isDone)
        put("completedEpochDay", t.completedEpochDay)
        put("manual", t.isManual)
        put("cycleNumber", t.cycleNumber.coerceIn(1, 1000))
        put("autoRepeat", t.isAutoRepeat)
        put("sourceType", t.sourceType.trim().take(40).ifBlank { "ROUTINE" })
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }.filterValues { it != null }.mapValues { it.value!! }

    fun revisionTaskUpdateMap(t: RevisionTaskEntity): Map<String, Any?> = mapOf(
        "done" to t.isDone,
        "completedEpochDay" to t.completedEpochDay,
        "dueEpochDay" to t.dueEpochDay,
        "cycleNumber" to t.cycleNumber.coerceIn(1, 1000),
        "autoRepeat" to t.isAutoRepeat,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun examResultCreateMap(uid: String, e: ExamResultEntity): Map<String, Any> {
        val safeTotal = if (e.totalMarks > 0.0) e.totalMarks else 1.0
        val safeObtained = e.obtainedMarks.coerceIn(0.0, safeTotal)
        return mapOf(
            "userId" to uid,
            "examName" to e.examName.trim().take(200),
            "subject" to e.subject.trim().take(80),
            "examDateEpochDay" to e.examDateEpochDay,
            "obtainedMarks" to safeObtained,
            "totalMarks" to safeTotal,
            "createdAtTimestamp" to e.createdAtTimestamp,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun examResultUpdateMap(e: ExamResultEntity): Map<String, Any> {
        val safeTotal = if (e.totalMarks > 0.0) e.totalMarks else 1.0
        val safeObtained = e.obtainedMarks.coerceIn(0.0, safeTotal)
        return mapOf(
            "examName" to e.examName.trim().take(200),
            "subject" to e.subject.trim().take(80),
            "examDateEpochDay" to e.examDateEpochDay,
            "obtainedMarks" to safeObtained,
            "totalMarks" to safeTotal,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun weakTopicCreateMap(uid: String, w: WeakTopicEntity): Map<String, Any> = mapOf(
        "userId" to uid,
        "subject" to w.subject.trim().take(80),
        "topicTitle" to w.topicTitle.trim().take(240),
        "problemNote" to w.problemNote.take(2000),
        "resolved" to w.isResolved,
        "createdEpochDay" to w.createdEpochDay,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun weakTopicUpdateMap(w: WeakTopicEntity): Map<String, Any> = mapOf(
        "subject" to w.subject.trim().take(80),
        "topicTitle" to w.topicTitle.trim().take(240),
        "problemNote" to w.problemNote.take(2000),
        "resolved" to w.isResolved,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun studyVideoCreateMap(uid: String, v: StudyVideoEntity): Map<String, Any> = buildMap<String, Any?> {
        put("userId", uid)
        put("title", v.title.trim().take(240))
        put("originalUrl", v.originalUrl.trim().take(500))
        put("videoId", v.videoId?.take(40))
        put("playlistId", v.playlistId?.take(120))
        put("subjectLabel", v.subjectLabel.trim().take(80).ifBlank { "Physics" })
        put("playlist", v.isPlaylist)
        put("watched", v.isWatched)
        put("createdAtTimestamp", v.createdAtTimestamp)
        put("lastWatchedVideoId", v.lastWatchedVideoId?.take(40))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }.filterValues { it != null }.mapValues { it.value!! }

    fun studyVideoUpdateMap(v: StudyVideoEntity): Map<String, Any?> = mapOf(
        "title" to v.title.trim().take(240),
        "subjectLabel" to v.subjectLabel.trim().take(80).ifBlank { "Physics" },
        "watched" to v.isWatched,
        "lastWatchedVideoId" to v.lastWatchedVideoId?.take(40),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun playlistEpisodeCreateMap(uid: String, courseUrl: String, ep: PlaylistEpisodeEntity): Map<String, Any> = mapOf(
        "userId" to uid,
        "courseOriginalUrl" to courseUrl.trim().take(500),
        "videoId" to ep.videoId.trim().take(40),
        "episodeIndex" to ep.episodeIndex.coerceIn(1, 5000),
        "title" to ep.title.trim().take(300).ifBlank { "Lecture ${ep.episodeIndex}" },
        "durationText" to ep.durationText.take(40),
        "watched" to ep.isWatched,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun playlistEpisodeUpdateMap(ep: PlaylistEpisodeEntity): Map<String, Any> = mapOf(
        "episodeIndex" to ep.episodeIndex.coerceIn(1, 5000),
        "title" to ep.title.trim().take(300).ifBlank { "Lecture ${ep.episodeIndex}" },
        "durationText" to ep.durationText.take(40),
        "watched" to ep.isWatched,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun dailyLogCreateMap(uid: String, log: DailyStudyLogEntity): Map<String, Any> = mapOf(
        "userId" to uid,
        "epochDay" to log.epochDay,
        "pomodoroSeconds" to log.pomodoroSeconds.coerceIn(0L, 864_000L),
        "onlineStudySeconds" to log.onlineStudySeconds.coerceIn(0L, 864_000L),
        "chaptersCompleted" to log.chaptersCompleted.coerceIn(0, 1000),
        "revisionsCompleted" to log.revisionsCompleted.coerceIn(0, 1000),
        "routineDaysCompleted" to log.routineDaysCompleted.coerceIn(0, 1000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun dailyLogUpdateMap(log: DailyStudyLogEntity): Map<String, Any> = mapOf(
        "pomodoroSeconds" to log.pomodoroSeconds.coerceIn(0L, 864_000L),
        "onlineStudySeconds" to log.onlineStudySeconds.coerceIn(0L, 864_000L),
        "chaptersCompleted" to log.chaptersCompleted.coerceIn(0, 1000),
        "revisionsCompleted" to log.revisionsCompleted.coerceIn(0, 1000),
        "routineDaysCompleted" to log.routineDaysCompleted.coerceIn(0, 1000),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun conversationCreateMap(uid: String, c: MentorConversationEntity): Map<String, Any> = mapOf(
        "userId" to uid,
        "localConversationId" to c.id.coerceAtLeast(1L),
        "title" to c.title.trim().take(160).ifBlank { "Anas Pir Session" },
        "summary" to c.summary.take(3000),
        "messageCountAtSummary" to c.messageCountAtSummary.coerceIn(0, 100000),
        "createdAtTimestamp" to c.createdAtTimestamp,
        "updatedAtTimestamp" to c.updatedAtTimestamp,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun conversationUpdateMap(c: MentorConversationEntity): Map<String, Any> = mapOf(
        "title" to c.title.trim().take(160).ifBlank { "Anas Pir Session" },
        "summary" to c.summary.take(3000),
        "messageCountAtSummary" to c.messageCountAtSummary.coerceIn(0, 100000),
        "updatedAtTimestamp" to c.updatedAtTimestamp,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun messageCreateMap(uid: String, convKey: String, m: MentorMessageEntity): Map<String, Any> = mapOf(
        "userId" to uid,
        "conversationKey" to convKey.take(128).ifBlank { "conv_default" },
        "fromUser" to m.isFromUser,
        "text" to m.text.take(20000).ifBlank { " " },
        "hasImage" to m.hasImage,
        "error" to m.isError,
        "createdAtTimestamp" to m.createdAtTimestamp,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun messageUpdateMap(m: MentorMessageEntity): Map<String, Any> = mapOf(
        "text" to m.text.take(20000).ifBlank { " " },
        "error" to m.isError,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun memoryCreateMap(uid: String, mem: MentorMemoryEntity): Map<String, Any> = mapOf(
        "userId" to uid,
        "category" to mem.categoryEnum().name,
        "memoryKey" to mem.memoryKey.trim().take(128).ifBlank { "note" },
        "content" to mem.content.trim().take(500),
        "importance" to mem.importance.coerceIn(1, 5),
        "createdAtTimestamp" to mem.createdAtTimestamp,
        "updatedAtTimestamp" to mem.updatedAtTimestamp,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun memoryUpdateMap(mem: MentorMemoryEntity): Map<String, Any> = mapOf(
        "category" to mem.categoryEnum().name,
        "content" to mem.content.trim().take(500),
        "importance" to mem.importance.coerceIn(1, 5),
        "updatedAtTimestamp" to mem.updatedAtTimestamp,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
