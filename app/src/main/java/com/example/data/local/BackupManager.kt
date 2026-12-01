package com.example.data.local

import com.example.domain.DateUtils
import com.example.domain.Master154Routine
import com.example.domain.YouTubeUrlParser
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

data class BackupChapter(
    val legacyId: Long,
    val paperNumber: Int,
    val title: String,
    val sortOrder: Int,
    val isCompleted: Boolean,
    val completedAtEpochDay: Long?,
    val completedAtTimestamp: Long?
)

data class BackupSubject(
    val name: String,
    val colorKey: String,
    val sortOrder: Int,
    val chapters: List<BackupChapter>
)

data class BackupMission(
    val title: String,
    val startEpochDay: Long,
    val endEpochDay: Long,
    val targetChapterCount: Int,
    val dailyTargetCount: Int,
    val createdAtTimestamp: Long,
    val chapterLegacyIds: List<Long>
)

data class BackupPlaylistEpisode(
    val courseOriginalUrl: String,
    val videoId: String,
    val episodeIndex: Int,
    val title: String,
    val durationText: String,
    val isWatched: Boolean
)

data class BackupMentorConversation(
    val legacyId: Long,
    val title: String,
    val summary: String,
    val messageCountAtSummary: Int,
    val createdAtTimestamp: Long,
    val updatedAtTimestamp: Long
)

data class BackupMentorMessage(
    val conversationLegacyId: Long,
    val isFromUser: Boolean,
    val text: String,
    val hasImage: Boolean,
    val isError: Boolean,
    val createdAtTimestamp: Long
)

data class BackupPayload(
    val schemaVersion: Int,
    val exportedAtTimestamp: Long,
    val examTitle: String,
    val examDateEpochDay: Long?,
    val routineStartEpochDay: Long,
    val shiftDays: Int,
    val selectedRoutineDayIndex: Int,
    val weeklyTargetHours: Int,
    val subjects: List<BackupSubject>,
    val missions: List<BackupMission>,
    val routineDays: List<RoutineDayStateEntity> = emptyList(),
    val extraMissions: List<ExtraMissionEntity> = emptyList(),
    val revisionTasks: List<RevisionTaskEntity> = emptyList(),
    val examResults: List<ExamResultEntity> = emptyList(),
    val weakTopics: List<WeakTopicEntity> = emptyList(),
    val studyVideos: List<StudyVideoEntity> = emptyList(),
    val playlistEpisodes: List<BackupPlaylistEpisode> = emptyList(),
    val dailyStudyLogs: List<DailyStudyLogEntity> = emptyList(),
    val mentorConversations: List<BackupMentorConversation> = emptyList(),
    val mentorMessages: List<BackupMentorMessage> = emptyList(),
    val mentorMemories: List<MentorMemoryEntity> = emptyList()
) {
    val totalChaptersCount: Int get() = subjects.sumOf { it.chapters.size }
}

object BackupManager {
    private const val CURRENT_SCHEMA_VERSION = 5

    fun serializeToJson(
        settings: ExamSettingsEntity?,
        subjectsWithChapters: List<SubjectWithChapters>,
        missionsWithChapters: List<MissionWithChapters>,
        routineDays: List<RoutineDayStateEntity> = emptyList(),
        extraMissions: List<ExtraMissionEntity> = emptyList(),
        revisionTasks: List<RevisionTaskEntity> = emptyList(),
        examResults: List<ExamResultEntity> = emptyList(),
        weakTopics: List<WeakTopicEntity> = emptyList(),
        studyVideos: List<StudyVideoEntity> = emptyList(),
        playlistEpisodes: List<PlaylistEpisodeEntity> = emptyList(),
        dailyStudyLogs: List<DailyStudyLogEntity> = emptyList(),
        mentorConversations: List<MentorConversationEntity> = emptyList(),
        mentorMessages: List<MentorMessageEntity> = emptyList(),
        mentorMemories: List<MentorMemoryEntity> = emptyList()
    ): String {
        val root = JSONObject()
        root.put("schemaVersion", CURRENT_SCHEMA_VERSION)
        root.put("exportedAtTimestamp", System.currentTimeMillis())

        val settingsObj = JSONObject().apply {
            put("examTitle", settings?.examTitle ?: "HSC Science Exam")
            if (settings?.examDateEpochDay != null) {
                put("examDateEpochDay", settings.examDateEpochDay)
            } else {
                put("examDateEpochDay", JSONObject.NULL)
            }
            put("routineStartEpochDay", settings?.routineStartEpochDay ?: Master154Routine.DEFAULT_START_EPOCH_DAY)
            put("shiftDays", settings?.shiftDays ?: 0)
            put("selectedRoutineDayIndex", settings?.selectedRoutineDayIndex ?: 0)
            put("weeklyTargetHours", settings?.weeklyTargetHours ?: 14)
        }
        root.put("examSettings", settingsObj)

        val subjectsArr = JSONArray()
        subjectsWithChapters.sortedBy { it.subject.sortOrder }.forEach { swc ->
            val subObj = JSONObject().apply {
                put("id", swc.subject.id)
                put("name", swc.subject.name)
                put("colorKey", swc.subject.colorKey)
                put("sortOrder", swc.subject.sortOrder)
            }
            val chaptersArr = JSONArray()
            swc.chapters
                .sortedWith(compareBy<ChapterEntity> { it.paperNumber }.thenBy { it.sortOrder }.thenBy { it.id })
                .forEach { ch ->
                    chaptersArr.put(
                        JSONObject().apply {
                            put("id", ch.id)
                            put("paperNumber", ch.paperNumber)
                            put("title", ch.title)
                            put("sortOrder", ch.sortOrder)
                            put("isCompleted", ch.isCompleted)
                            if (ch.completedAtEpochDay != null) {
                                put("completedAtEpochDay", ch.completedAtEpochDay)
                            } else {
                                put("completedAtEpochDay", JSONObject.NULL)
                            }
                            if (ch.completedAtTimestamp != null) {
                                put("completedAtTimestamp", ch.completedAtTimestamp)
                            } else {
                                put("completedAtTimestamp", JSONObject.NULL)
                            }
                        }
                    )
                }
            subObj.put("chapters", chaptersArr)
            subjectsArr.put(subObj)
        }
        root.put("subjects", subjectsArr)

        val missionsArr = JSONArray()
        missionsWithChapters.forEach { mwc ->
            val m = mwc.mission
            val mObj = JSONObject().apply {
                put("id", m.id)
                put("title", m.title)
                put("startEpochDay", m.startEpochDay)
                put("endEpochDay", m.endEpochDay)
                put("targetChapterCount", m.targetChapterCount)
                put("dailyTargetCount", m.dailyTargetCount)
                put("createdAtTimestamp", m.createdAtTimestamp)
            }
            val chIds = JSONArray()
            mwc.chapters.forEach { ch -> chIds.put(ch.id) }
            mObj.put("chapterIds", chIds)
            missionsArr.put(mObj)
        }
        root.put("missions", missionsArr)

        val routineArr = JSONArray()
        routineDays.forEach { rd ->
            routineArr.put(
                JSONObject().apply {
                    put("dayIndex", rd.dayIndex)
                    put("isCompleted", rd.isCompleted)
                    put("check0", rd.check0)
                    put("check1", rd.check1)
                    put("check2", rd.check2)
                    put("check3", rd.check3)
                    put("check4", rd.check4)
                    put("dailyNote", rd.dailyNote)
                    put("studySeconds", rd.studySeconds)
                    if (rd.completedEpochDay != null) {
                        put("completedEpochDay", rd.completedEpochDay)
                    } else {
                        put("completedEpochDay", JSONObject.NULL)
                    }
                }
            )
        }
        root.put("routineDays", routineArr)

        val extraArr = JSONArray()
        extraMissions.forEach { em ->
            extraArr.put(
                JSONObject().apply {
                    put("dayIndex", em.dayIndex)
                    put("title", em.title)
                    put("isDone", em.isDone)
                    put("createdAtTimestamp", em.createdAtTimestamp)
                }
            )
        }
        root.put("extraMissions", extraArr)

        val revArr = JSONArray()
        revisionTasks.forEach { rt ->
            revArr.put(
                JSONObject().apply {
                    put("chapterId", rt.chapterId)
                    put("chapterTitle", rt.chapterTitle)
                    put("subjectLabel", rt.subjectLabel)
                    put("sourceDayIndex", rt.sourceDayIndex)
                    put("intervalDays", rt.intervalDays)
                    put("dueEpochDay", rt.dueEpochDay)
                    put("isDone", rt.isDone)
                    if (rt.completedEpochDay != null) {
                        put("completedEpochDay", rt.completedEpochDay)
                    } else {
                        put("completedEpochDay", JSONObject.NULL)
                    }
                    put("isManual", rt.isManual)
                    put("cycleNumber", rt.cycleNumber)
                    put("isAutoRepeat", rt.isAutoRepeat)
                    put("sourceType", rt.sourceType)
                }
            )
        }
        root.put("revisionTasks", revArr)

        val examArr = JSONArray()
        examResults.forEach { er ->
            examArr.put(
                JSONObject().apply {
                    put("examName", er.examName)
                    put("subject", er.subject)
                    put("examDateEpochDay", er.examDateEpochDay)
                    put("obtainedMarks", er.obtainedMarks)
                    put("totalMarks", er.totalMarks)
                    put("createdAtTimestamp", er.createdAtTimestamp)
                }
            )
        }
        root.put("examResults", examArr)

        val weakArr = JSONArray()
        weakTopics.forEach { wt ->
            weakArr.put(
                JSONObject().apply {
                    put("subject", wt.subject)
                    put("topicTitle", wt.topicTitle)
                    put("problemNote", wt.problemNote)
                    put("isResolved", wt.isResolved)
                    put("createdEpochDay", wt.createdEpochDay)
                }
            )
        }
        root.put("weakTopics", weakArr)

        val videoUrlById = studyVideos.associate { it.id to it.originalUrl }
        val videosArr = JSONArray()
        studyVideos.forEach { sv ->
            videosArr.put(
                JSONObject().apply {
                    put("title", sv.title)
                    put("originalUrl", sv.originalUrl)
                    put("videoId", sv.videoId ?: JSONObject.NULL)
                    put("playlistId", sv.playlistId ?: JSONObject.NULL)
                    put("subjectLabel", sv.subjectLabel)
                    put("isPlaylist", sv.isPlaylist)
                    put("isWatched", sv.isWatched)
                    put("createdAtTimestamp", sv.createdAtTimestamp)
                    put("lastWatchedVideoId", sv.lastWatchedVideoId ?: JSONObject.NULL)
                }
            )
        }
        root.put("studyVideos", videosArr)

        val episodesArr = JSONArray()
        playlistEpisodes.forEach { ep ->
            val parentUrl = videoUrlById[ep.studyVideoId] ?: return@forEach
            episodesArr.put(
                JSONObject().apply {
                    put("courseOriginalUrl", parentUrl)
                    put("videoId", ep.videoId)
                    put("episodeIndex", ep.episodeIndex)
                    put("title", ep.title)
                    put("durationText", ep.durationText)
                    put("isWatched", ep.isWatched)
                }
            )
        }
        root.put("playlistEpisodes", episodesArr)

        val logsArr = JSONArray()
        dailyStudyLogs.forEach { log ->
            logsArr.put(
                JSONObject().apply {
                    put("epochDay", log.epochDay)
                    put("pomodoroSeconds", log.pomodoroSeconds)
                    put("onlineStudySeconds", log.onlineStudySeconds)
                    put("chaptersCompleted", log.chaptersCompleted)
                    put("revisionsCompleted", log.revisionsCompleted)
                    put("routineDaysCompleted", log.routineDaysCompleted)
                }
            )
        }
        root.put("dailyStudyLogs", logsArr)

        val convArr = JSONArray()
        mentorConversations.forEach { conv ->
            convArr.put(
                JSONObject().apply {
                    put("id", conv.id)
                    put("title", conv.title)
                    put("summary", conv.summary)
                    put("messageCountAtSummary", conv.messageCountAtSummary)
                    put("createdAtTimestamp", conv.createdAtTimestamp)
                    put("updatedAtTimestamp", conv.updatedAtTimestamp)
                }
            )
        }
        root.put("mentorConversations", convArr)

        val msgArr = JSONArray()
        mentorMessages.forEach { msg ->
            msgArr.put(
                JSONObject().apply {
                    put("conversationId", msg.conversationId)
                    put("isFromUser", msg.isFromUser)
                    put("text", msg.text)
                    put("hasImage", msg.hasImage)
                    put("isError", msg.isError)
                    put("createdAtTimestamp", msg.createdAtTimestamp)
                }
            )
        }
        root.put("mentorMessages", msgArr)

        val memArr = JSONArray()
        mentorMemories.forEach { mem ->
            memArr.put(
                JSONObject().apply {
                    put("category", mem.category)
                    put("memoryKey", mem.memoryKey)
                    put("content", mem.content)
                    put("importance", mem.importance)
                    put("sourceConversationId", mem.sourceConversationId ?: JSONObject.NULL)
                    put("createdAtTimestamp", mem.createdAtTimestamp)
                    put("updatedAtTimestamp", mem.updatedAtTimestamp)
                }
            )
        }
        root.put("mentorMemories", memArr)

        return root.toString(2)
    }

    fun parseAndValidate(jsonString: String): BackupPayload {
        val trimmed = jsonString.trim()
        require(trimmed.isNotEmpty()) { "Backup JSON is empty." }

        val root = try {
            JSONObject(trimmed)
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid JSON format: ${e.message}")
        }

        val schemaVersion = root.optInt("schemaVersion", -1)
        require(schemaVersion in 1..CURRENT_SCHEMA_VERSION) {
            "Unsupported or missing backup schemaVersion ($schemaVersion)."
        }

        require(root.has("subjects") && root.optJSONArray("subjects") != null) {
            "Backup JSON is missing 'subjects' array."
        }

        val settingsObj = root.optJSONObject("examSettings")
        val examTitle = settingsObj?.optString("examTitle", "HSC Science Exam")?.takeIf { it.isNotBlank() }
            ?: "HSC Science Exam"
        val examDateEpochDay = if (settingsObj != null && !settingsObj.isNull("examDateEpochDay")) {
            settingsObj.getLong("examDateEpochDay")
        } else {
            null
        }
        val routineStartEpochDay = settingsObj?.optLong("routineStartEpochDay", Master154Routine.DEFAULT_START_EPOCH_DAY)
            ?: Master154Routine.DEFAULT_START_EPOCH_DAY
        val shiftDays = (settingsObj?.optInt("shiftDays", 0) ?: 0).coerceAtLeast(0)
        val selectedRoutineDayIndex = (settingsObj?.optInt("selectedRoutineDayIndex", 0) ?: 0)
            .coerceIn(0, (Master154Routine.ALL_DAYS.size - 1).coerceAtLeast(0))
        val weeklyTargetHours = (settingsObj?.optInt("weeklyTargetHours", 14) ?: 14).coerceIn(1, 80)

        val subjectsArr = root.getJSONArray("subjects")
        val seenSubjectNames = mutableSetOf<String>()
        val subjects = mutableListOf<BackupSubject>()

        for (i in 0 until subjectsArr.length()) {
            val sObj = subjectsArr.getJSONObject(i)
            val sName = sObj.optString("name").trim()
            require(sName.isNotEmpty()) { "Subject at index $i has an empty name." }
            require(seenSubjectNames.add(sName.lowercase())) {
                "Duplicate subject '$sName' found in backup."
            }

            val colorKey = sObj.optString("colorKey", "teal").ifBlank { "teal" }
            val sortOrder = sObj.optInt("sortOrder", i + 1)

            val chaptersArr = sObj.optJSONArray("chapters") ?: JSONArray()
            val seenChapterKeys = mutableSetOf<String>()
            val chapters = mutableListOf<BackupChapter>()

            for (j in 0 until chaptersArr.length()) {
                val cObj = chaptersArr.getJSONObject(j)
                val title = cObj.optString("title").trim()
                require(title.isNotEmpty()) { "Empty chapter title in subject '$sName'." }
                val paperNumber = cObj.optInt("paperNumber", 1).coerceIn(1, 2)
                val dedupeKey = "$paperNumber::${title.lowercase()}"
                if (seenChapterKeys.add(dedupeKey)) {
                    val legacyId = cObj.optLong("id", ((i + 1) * 10_000L + j + 1))
                    val cSortOrder = cObj.optInt("sortOrder", j + 1)
                    val isCompleted = cObj.optBoolean("isCompleted", false)
                    val completedDay = if (!cObj.isNull("completedAtEpochDay")) {
                        cObj.getLong("completedAtEpochDay")
                    } else {
                        null
                    }
                    val completedTs = if (!cObj.isNull("completedAtTimestamp")) {
                        cObj.getLong("completedAtTimestamp")
                    } else {
                        null
                    }
                    chapters.add(
                        BackupChapter(
                            legacyId = legacyId,
                            paperNumber = paperNumber,
                            title = title,
                            sortOrder = cSortOrder,
                            isCompleted = isCompleted,
                            completedAtEpochDay = if (isCompleted) completedDay else null,
                            completedAtTimestamp = if (isCompleted) completedTs else null
                        )
                    )
                }
            }

            subjects.add(
                BackupSubject(
                    name = sName,
                    colorKey = colorKey,
                    sortOrder = sortOrder,
                    chapters = chapters
                )
            )
        }

        val missionsArr = root.optJSONArray("missions") ?: JSONArray()
        val missions = mutableListOf<BackupMission>()
        for (i in 0 until missionsArr.length()) {
            val mObj = missionsArr.getJSONObject(i)
            val mTitle = mObj.optString("title").trim()
            require(mTitle.isNotEmpty()) { "Mission at index $i has an empty title." }
            val startDay = mObj.getLong("startEpochDay")
            val endDay = mObj.getLong("endEpochDay")
            require(endDay >= startDay) { "Mission '$mTitle' has end date before start date." }
            val targetCount = mObj.optInt("targetChapterCount", 1).coerceAtLeast(1)
            val dailyTarget = mObj.optInt("dailyTargetCount", 1).coerceAtLeast(1)
            val createdTs = mObj.optLong("createdAtTimestamp", System.currentTimeMillis())

            val chIdsArr = mObj.optJSONArray("chapterIds") ?: JSONArray()
            val legacyIds = mutableListOf<Long>()
            for (k in 0 until chIdsArr.length()) {
                legacyIds.add(chIdsArr.getLong(k))
            }
            missions.add(
                BackupMission(
                    title = mTitle,
                    startEpochDay = startDay,
                    endEpochDay = endDay,
                    targetChapterCount = targetCount,
                    dailyTargetCount = dailyTarget,
                    createdAtTimestamp = createdTs,
                    chapterLegacyIds = legacyIds
                )
            )
        }

        val routineArr = root.optJSONArray("routineDays") ?: JSONArray()
        val routineDays = mutableListOf<RoutineDayStateEntity>()
        for (i in 0 until routineArr.length()) {
            val o = routineArr.getJSONObject(i)
            val idx = o.getInt("dayIndex")
            if (idx in 0 until Master154Routine.ALL_DAYS.size) {
                routineDays.add(
                    RoutineDayStateEntity(
                        dayIndex = idx,
                        isCompleted = o.optBoolean("isCompleted", false),
                        check0 = o.optBoolean("check0", false),
                        check1 = o.optBoolean("check1", false),
                        check2 = o.optBoolean("check2", false),
                        check3 = o.optBoolean("check3", false),
                        check4 = o.optBoolean("check4", false),
                        dailyNote = o.optString("dailyNote", ""),
                        studySeconds = o.optLong("studySeconds", 0L).coerceAtLeast(0L),
                        completedEpochDay = if (!o.isNull("completedEpochDay")) o.optLong("completedEpochDay") else null
                    )
                )
            }
        }

        val extraArr = root.optJSONArray("extraMissions") ?: JSONArray()
        val extraMissions = mutableListOf<ExtraMissionEntity>()
        for (i in 0 until extraArr.length()) {
            val o = extraArr.getJSONObject(i)
            val title = o.optString("title").trim()
            if (title.isNotEmpty()) {
                extraMissions.add(
                    ExtraMissionEntity(
                        dayIndex = o.optInt("dayIndex", 0).coerceIn(0, Master154Routine.ALL_DAYS.lastIndex),
                        title = title,
                        isDone = o.optBoolean("isDone", false),
                        createdAtTimestamp = o.optLong("createdAtTimestamp", System.currentTimeMillis())
                    )
                )
            }
        }

        val revArr = root.optJSONArray("revisionTasks") ?: JSONArray()
        val revisionTasks = mutableListOf<RevisionTaskEntity>()
        for (i in 0 until revArr.length()) {
            val o = revArr.getJSONObject(i)
            val chId = o.optString("chapterId").trim()
            val chTitle = o.optString("chapterTitle").trim()
            if (chId.isNotEmpty() && chTitle.isNotEmpty()) {
                revisionTasks.add(
                    RevisionTaskEntity(
                        chapterId = chId,
                        chapterTitle = chTitle,
                        subjectLabel = o.optString("subjectLabel", ""),
                        sourceDayIndex = o.optInt("sourceDayIndex", 0),
                        intervalDays = o.optInt("intervalDays", 7).coerceAtLeast(1),
                        dueEpochDay = o.getLong("dueEpochDay"),
                        isDone = o.optBoolean("isDone", false),
                        completedEpochDay = if (!o.isNull("completedEpochDay")) o.optLong("completedEpochDay") else null,
                        isManual = o.optBoolean("isManual", false),
                        cycleNumber = o.optInt("cycleNumber", 1).coerceAtLeast(1),
                        isAutoRepeat = o.optBoolean("isAutoRepeat", true),
                        sourceType = o.optString("sourceType", "ROUTINE").ifBlank { "ROUTINE" }
                    )
                )
            }
        }

        val examArr = root.optJSONArray("examResults") ?: JSONArray()
        val examResults = mutableListOf<ExamResultEntity>()
        for (i in 0 until examArr.length()) {
            val o = examArr.getJSONObject(i)
            val eName = o.optString("examName").trim()
            val total = o.optDouble("totalMarks", 0.0)
            val obtained = o.optDouble("obtainedMarks", 0.0)
            if (eName.isNotEmpty() && total > 0.0 && obtained >= 0.0 && obtained <= total) {
                examResults.add(
                    ExamResultEntity(
                        examName = eName,
                        subject = o.optString("subject", "Other"),
                        examDateEpochDay = o.optLong("examDateEpochDay", DateUtils.todayEpochDay()),
                        obtainedMarks = obtained,
                        totalMarks = total,
                        createdAtTimestamp = o.optLong("createdAtTimestamp", System.currentTimeMillis())
                    )
                )
            }
        }

        val weakArr = root.optJSONArray("weakTopics") ?: JSONArray()
        val weakTopics = mutableListOf<WeakTopicEntity>()
        for (i in 0 until weakArr.length()) {
            val o = weakArr.getJSONObject(i)
            val tTitle = o.optString("topicTitle").trim()
            if (tTitle.isNotEmpty()) {
                weakTopics.add(
                    WeakTopicEntity(
                        subject = o.optString("subject", "Physics"),
                        topicTitle = tTitle,
                        problemNote = o.optString("problemNote", ""),
                        isResolved = o.optBoolean("isResolved", false),
                        createdEpochDay = o.optLong("createdEpochDay", DateUtils.todayEpochDay())
                    )
                )
            }
        }

        val videosArr = root.optJSONArray("studyVideos") ?: JSONArray()
        val studyVideos = mutableListOf<StudyVideoEntity>()
        for (i in 0 until videosArr.length()) {
            val o = videosArr.getJSONObject(i)
            val vTitle = o.optString("title").trim()
            val rawUrl = o.optString("originalUrl").trim()
            val parsed = YouTubeUrlParser.parse(rawUrl)
            if (vTitle.isNotEmpty() && parsed != null) {
                val lastWatched = if (!o.isNull("lastWatchedVideoId")) o.optString("lastWatchedVideoId").ifBlank { null } else null
                studyVideos.add(
                    StudyVideoEntity(
                        title = vTitle,
                        originalUrl = parsed.normalizedUrl,
                        videoId = parsed.videoId,
                        playlistId = parsed.playlistId,
                        subjectLabel = o.optString("subjectLabel", "Physics").ifBlank { "Physics" },
                        isPlaylist = parsed.isPlaylist,
                        isWatched = o.optBoolean("isWatched", false),
                        preferInAppEmbed = null,
                        createdAtTimestamp = o.optLong("createdAtTimestamp", System.currentTimeMillis()),
                        lastWatchedVideoId = lastWatched
                    )
                )
            }
        }

        val epArr = root.optJSONArray("playlistEpisodes") ?: JSONArray()
        val playlistEpisodes = mutableListOf<BackupPlaylistEpisode>()
        for (i in 0 until epArr.length()) {
            val o = epArr.getJSONObject(i)
            val courseUrl = o.optString("courseOriginalUrl").trim()
            val videoId = o.optString("videoId").trim()
            val epTitle = o.optString("title").trim()
            if (courseUrl.isNotEmpty() && videoId.isNotEmpty() && epTitle.isNotEmpty()) {
                playlistEpisodes.add(
                    BackupPlaylistEpisode(
                        courseOriginalUrl = courseUrl,
                        videoId = videoId,
                        episodeIndex = o.optInt("episodeIndex", i + 1).coerceAtLeast(1),
                        title = epTitle,
                        durationText = o.optString("durationText", ""),
                        isWatched = o.optBoolean("isWatched", false)
                    )
                )
            }
        }

        val logsArr = root.optJSONArray("dailyStudyLogs") ?: JSONArray()
        val dailyStudyLogs = mutableListOf<DailyStudyLogEntity>()
        for (i in 0 until logsArr.length()) {
            val o = logsArr.getJSONObject(i)
            if (o.has("epochDay")) {
                dailyStudyLogs.add(
                    DailyStudyLogEntity(
                        epochDay = o.getLong("epochDay"),
                        pomodoroSeconds = o.optLong("pomodoroSeconds", 0L).coerceAtLeast(0L),
                        onlineStudySeconds = o.optLong("onlineStudySeconds", 0L).coerceAtLeast(0L),
                        chaptersCompleted = o.optInt("chaptersCompleted", 0).coerceAtLeast(0),
                        revisionsCompleted = o.optInt("revisionsCompleted", 0).coerceAtLeast(0),
                        routineDaysCompleted = o.optInt("routineDaysCompleted", 0).coerceAtLeast(0)
                    )
                )
            }
        }

        val convArr = root.optJSONArray("mentorConversations") ?: JSONArray()
        val mentorConversations = mutableListOf<BackupMentorConversation>()
        for (i in 0 until convArr.length()) {
            val o = convArr.getJSONObject(i)
            val legacyId = o.optLong("id", (i + 1).toLong())
            val title = o.optString("title", "Anas Pir Session").trim().ifBlank { "Anas Pir Session" }
            mentorConversations.add(
                BackupMentorConversation(
                    legacyId = legacyId,
                    title = title,
                    summary = o.optString("summary", ""),
                    messageCountAtSummary = o.optInt("messageCountAtSummary", 0).coerceAtLeast(0),
                    createdAtTimestamp = o.optLong("createdAtTimestamp", System.currentTimeMillis()),
                    updatedAtTimestamp = o.optLong("updatedAtTimestamp", System.currentTimeMillis())
                )
            )
        }

        val msgArr = root.optJSONArray("mentorMessages") ?: JSONArray()
        val mentorMessages = mutableListOf<BackupMentorMessage>()
        for (i in 0 until msgArr.length()) {
            val o = msgArr.getJSONObject(i)
            val text = o.optString("text").trim()
            if (text.isNotEmpty()) {
                mentorMessages.add(
                    BackupMentorMessage(
                        conversationLegacyId = o.optLong("conversationId", 1L),
                        isFromUser = o.optBoolean("isFromUser", true),
                        text = text,
                        hasImage = o.optBoolean("hasImage", false),
                        isError = o.optBoolean("isError", false),
                        createdAtTimestamp = o.optLong("createdAtTimestamp", System.currentTimeMillis())
                    )
                )
            }
        }

        val memArr = root.optJSONArray("mentorMemories") ?: JSONArray()
        val mentorMemories = mutableListOf<MentorMemoryEntity>()
        val seenMemKeys = mutableSetOf<String>()
        for (i in 0 until memArr.length()) {
            val o = memArr.getJSONObject(i)
            val key = o.optString("memoryKey").trim()
            val content = o.optString("content").trim()
            if (key.isNotEmpty() && content.isNotEmpty() && seenMemKeys.add(key)) {
                mentorMemories.add(
                    MentorMemoryEntity(
                        category = MemoryCategory.fromRaw(o.optString("category")).name,
                        memoryKey = key,
                        content = content,
                        importance = o.optInt("importance", 3).coerceIn(1, 5),
                        sourceConversationId = if (!o.isNull("sourceConversationId")) o.optLong("sourceConversationId") else null,
                        createdAtTimestamp = o.optLong("createdAtTimestamp", System.currentTimeMillis()),
                        updatedAtTimestamp = o.optLong("updatedAtTimestamp", System.currentTimeMillis())
                    )
                )
            }
        }

        return BackupPayload(
            schemaVersion = schemaVersion,
            exportedAtTimestamp = root.optLong("exportedAtTimestamp", System.currentTimeMillis()),
            examTitle = examTitle,
            examDateEpochDay = examDateEpochDay,
            routineStartEpochDay = routineStartEpochDay,
            shiftDays = shiftDays,
            selectedRoutineDayIndex = selectedRoutineDayIndex,
            weeklyTargetHours = weeklyTargetHours,
            subjects = subjects,
            missions = missions,
            routineDays = routineDays,
            extraMissions = extraMissions,
            revisionTasks = revisionTasks,
            examResults = examResults,
            weakTopics = weakTopics,
            studyVideos = studyVideos,
            playlistEpisodes = playlistEpisodes,
            dailyStudyLogs = dailyStudyLogs,
            mentorConversations = mentorConversations,
            mentorMessages = mentorMessages,
            mentorMemories = mentorMemories
        )
    }

    fun exportExamResultsCsv(results: List<ExamResultEntity>): String {
        fun esc(value: String): String = "\"${value.replace("\"", "\"\"")}\""
        val sb = StringBuilder("\uFEFF")
        sb.appendLine("Date,Test,Subject,Obtained,Total,Percentage")
        results.forEach { item ->
            val dateStr = DateUtils.formatEpochDay(item.examDateEpochDay, "yyyy-MM-dd")
            val pctStr = String.format(Locale.US, "%.1f", item.percentage)
            sb.appendLine(
                listOf(
                    esc(dateStr),
                    esc(item.examName),
                    esc(item.subject),
                    esc(item.obtainedMarks.toString()),
                    esc(item.totalMarks.toString()),
                    esc(pctStr)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun exportDailyStudyReportCsv(logs: List<DailyStudyLogEntity>): String {
        fun esc(value: String): String = "\"${value.replace("\"", "\"\"")}\""
        val sb = StringBuilder("\uFEFF")
        sb.appendLine("Date,PomodoroMinutes,OnlineStudyMinutes,TotalStudyMinutes,ChaptersFinished,RevisionsDone,RoutineDaysDone")
        logs.sortedByDescending { it.epochDay }.forEach { log ->
            val dateStr = DateUtils.formatEpochDay(log.epochDay, "yyyy-MM-dd")
            val pomoMins = (log.pomodoroSeconds / 60L).coerceAtLeast(0L)
            val onlineMins = (log.onlineStudySeconds / 60L).coerceAtLeast(0L)
            val totalMins = pomoMins + onlineMins
            sb.appendLine(
                listOf(
                    esc(dateStr),
                    pomoMins.toString(),
                    onlineMins.toString(),
                    totalMins.toString(),
                    log.chaptersCompleted.toString(),
                    log.revisionsCompleted.toString(),
                    log.routineDaysCompleted.toString()
                ).joinToString(",")
            )
        }
        return sb.toString()
    }
}
