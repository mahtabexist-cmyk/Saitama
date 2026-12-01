package com.example.firebase

import android.content.Context
import com.example.R
import com.example.data.local.ExamSettingsEntity
import com.example.data.repository.LocalStudySnapshot
import com.example.data.repository.StudyRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class CloudSnapshotBundle(
    val settings: CloudSettingsDoc?,
    val subjects: List<CloudSubjectDoc>,
    val chapters: List<CloudChapterDoc>,
    val missions: List<CloudMissionDoc>,
    val routineDays: List<CloudRoutineDayDoc>,
    val extraMissions: List<CloudExtraMissionDoc>,
    val revisionTasks: List<CloudRevisionTaskDoc>,
    val examResults: List<CloudExamResultDoc>,
    val weakTopics: List<CloudWeakTopicDoc>,
    val studyVideos: List<CloudStudyVideoDoc>,
    val playlistEpisodes: List<CloudPlaylistEpisodeDoc>,
    val dailyLogs: List<CloudDailyLogDoc>,
    val mentorConversations: List<CloudMentorConversationDoc>,
    val mentorMessages: List<CloudMentorMessageDoc>,
    val mentorMemories: List<CloudMentorMemoryDoc>
) {
    val hasAnyCloudData: Boolean
        get() = settings != null ||
            subjects.isNotEmpty() ||
            chapters.isNotEmpty() ||
            missions.isNotEmpty() ||
            routineDays.isNotEmpty() ||
            extraMissions.isNotEmpty() ||
            revisionTasks.isNotEmpty() ||
            examResults.isNotEmpty() ||
            weakTopics.isNotEmpty() ||
            studyVideos.isNotEmpty() ||
            playlistEpisodes.isNotEmpty() ||
            dailyLogs.isNotEmpty() ||
            mentorConversations.isNotEmpty() ||
            mentorMessages.isNotEmpty() ||
            mentorMemories.isNotEmpty()
}

data class SyncOutcome(
    val syncedAtMs: Long,
    val pulledFromCloud: Boolean,
    val pushedCount: Int
)

private enum class BatchOpKind { CREATE, UPDATE, DELETE }

private data class PendingBatchOp(
    val ref: DocumentReference,
    val kind: BatchOpKind,
    val data: Map<String, Any?> = emptyMap()
)

class FirestoreSyncRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val syncMutex = Mutex()
    private var lastMergedUid: String? = null

    fun resetSessionCache() {
        lastMergedUid = null
    }

    private fun requireUserId(): String {
        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        return uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before syncing with Firestore.")
    }

    suspend fun syncBidirectional(
        studyRepository: StudyRepository,
        forcePullMerge: Boolean = false
    ): Result<SyncOutcome> = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            var currentPath = "users"
            var currentOp = OperationType.LIST
            try {
                val uid = requireUserId()
                val userDoc = db.collection("users").document(uid)

                currentPath = "users/$uid/settings"
                val cloudBundle = fetchCloudBundle(uid) { op, path ->
                    currentOp = op
                    currentPath = path
                }

                var pulled = false
                if (forcePullMerge || lastMergedUid != uid) {
                    if (cloudBundle.hasAnyCloudData) {
                        studyRepository.mergeCloudSnapshot(cloudBundle)
                        pulled = true
                    }
                    lastMergedUid = uid
                }

                val localSnapshot = studyRepository.collectLocalSnapshot()
                val ops = buildSyncOperations(
                    uid = uid,
                    userDoc = userDoc,
                    local = localSnapshot,
                    cloud = cloudBundle,
                    allowDeleteRemovedDocs = !pulled
                )

                currentOp = OperationType.WRITE
                currentPath = "users/$uid"
                commitInChunks(ops)

                Result.success(
                    SyncOutcome(
                        syncedAtMs = System.currentTimeMillis(),
                        pulledFromCloud = pulled,
                        pushedCount = ops.size
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, currentOp, currentPath)
                Result.failure(e)
            }
        }
    }

    private suspend fun fetchCloudBundle(
        uid: String,
        onStep: (OperationType, String) -> Unit
    ): CloudSnapshotBundle {
        val userDoc = db.collection("users").document(uid)

        onStep(OperationType.GET, "users/$uid/settings/main")
        val settingsSnap = userDoc.collection("settings").document(CloudDocIds.settingsDocId()).get().await()
        val settings = if (settingsSnap.exists()) {
            settingsSnap.toObject(CloudSettingsDoc::class.java, ServerTimestampBehavior.ESTIMATE)
        } else null

        onStep(OperationType.LIST, "users/$uid/subjects")
        val subjects = userDoc.collection("subjects").get().await()
            .toObjects(CloudSubjectDoc::class.java, ServerTimestampBehavior.ESTIMATE)

        onStep(OperationType.LIST, "users/$uid/chapters")
        val chapters = userDoc.collection("chapters").get().await()
            .toObjects(CloudChapterDoc::class.java, ServerTimestampBehavior.ESTIMATE)

        onStep(OperationType.LIST, "users/$uid/missions")
        val missions = userDoc.collection("missions").get().await()
            .toObjects(CloudMissionDoc::class.java, ServerTimestampBehavior.ESTIMATE)

        onStep(OperationType.LIST, "users/$uid/routine_days")
        val routineDays = userDoc.collection("routine_days").get().await()
            .toObjects(CloudRoutineDayDoc::class.java, ServerTimestampBehavior.ESTIMATE)

        onStep(OperationType.LIST, "users/$uid/extra_missions")
        val extraMissions = userDoc.collection("extra_missions").get().await()
            .toObjects(CloudExtraMissionDoc::class.java, ServerTimestampBehavior.ESTIMATE)

        onStep(OperationType.LIST, "users/$uid/revision_tasks")
        val revisionTasks = userDoc.collection("revision_tasks").get().await()
            .toObjects(CloudRevisionTaskDoc::class.java, ServerTimestampBehavior.ESTIMATE)

        onStep(OperationType.LIST, "users/$uid/exam_results")
        val examResults = userDoc.collection("exam_results").get().await()
            .toObjects(CloudExamResultDoc::class.java, ServerTimestampBehavior.ESTIMATE)

        onStep(OperationType.LIST, "users/$uid/weak_topics")
        val weakTopics = userDoc.collection("weak_topics").get().await()
            .toObjects(CloudWeakTopicDoc::class.java, ServerTimestampBehavior.ESTIMATE)

        onStep(OperationType.LIST, "users/$uid/study_videos")
        val studyVideos = userDoc.collection("study_videos").get().await()
            .toObjects(CloudStudyVideoDoc::class.java, ServerTimestampBehavior.ESTIMATE)

        onStep(OperationType.LIST, "users/$uid/playlist_episodes")
        val playlistEpisodes = userDoc.collection("playlist_episodes").get().await()
            .toObjects(CloudPlaylistEpisodeDoc::class.java, ServerTimestampBehavior.ESTIMATE)

        onStep(OperationType.LIST, "users/$uid/daily_logs")
        val dailyLogs = userDoc.collection("daily_logs").get().await()
            .toObjects(CloudDailyLogDoc::class.java, ServerTimestampBehavior.ESTIMATE)

        onStep(OperationType.LIST, "users/$uid/mentor_conversations")
        val conversations = userDoc.collection("mentor_conversations").get().await()
            .toObjects(CloudMentorConversationDoc::class.java, ServerTimestampBehavior.ESTIMATE)

        onStep(OperationType.LIST, "users/$uid/mentor_messages")
        val messages = userDoc.collection("mentor_messages").get().await()
            .toObjects(CloudMentorMessageDoc::class.java, ServerTimestampBehavior.ESTIMATE)

        onStep(OperationType.LIST, "users/$uid/mentor_memories")
        val memories = userDoc.collection("mentor_memories").get().await()
            .toObjects(CloudMentorMemoryDoc::class.java, ServerTimestampBehavior.ESTIMATE)

        return CloudSnapshotBundle(
            settings = settings,
            subjects = subjects,
            chapters = chapters,
            missions = missions,
            routineDays = routineDays,
            extraMissions = extraMissions,
            revisionTasks = revisionTasks,
            examResults = examResults,
            weakTopics = weakTopics,
            studyVideos = studyVideos,
            playlistEpisodes = playlistEpisodes,
            dailyLogs = dailyLogs,
            mentorConversations = conversations,
            mentorMessages = messages,
            mentorMemories = memories
        )
    }

    private fun buildSyncOperations(
        uid: String,
        userDoc: DocumentReference,
        local: LocalStudySnapshot,
        cloud: CloudSnapshotBundle,
        allowDeleteRemovedDocs: Boolean
    ): List<PendingBatchOp> {
        val ops = mutableListOf<PendingBatchOp>()
        val subjectNamesById = local.subjectsWithChapters.associate { it.subject.id to it.subject.name }
        val videoUrlById = local.studyVideos.associate { it.id to it.originalUrl }
        val convKeyById = local.mentorConversations.associate { it.id to CloudDocIds.mentorConversationKey(it) }

        // 1. Settings
        val settings = local.settings ?: ExamSettingsEntity()
        val existingSettings = cloud.settings
        val settingsRef = userDoc.collection("settings").document(CloudDocIds.settingsDocId())
        if (existingSettings == null) {
            ops += PendingBatchOp(settingsRef, BatchOpKind.CREATE, CloudPayloadMappers.settingsCreateMap(uid, settings))
        } else if (
            existingSettings.examTitle != settings.examTitle.trim() ||
            existingSettings.examDateEpochDay != settings.examDateEpochDay ||
            existingSettings.routineStartEpochDay != settings.routineStartEpochDay ||
            existingSettings.shiftDays != settings.shiftDays ||
            existingSettings.selectedRoutineDayIndex != settings.selectedRoutineDayIndex ||
            existingSettings.weeklyTargetHours != settings.weeklyTargetHours
        ) {
            ops += PendingBatchOp(settingsRef, BatchOpKind.UPDATE, CloudPayloadMappers.settingsUpdateMap(settings))
        }

        // 2. Subjects
        val existingSubjects = cloud.subjects.associateBy { it.id }
        val targetSubjectIds = mutableSetOf<String>()
        local.subjectsWithChapters.forEach { swc ->
            val sub = swc.subject
            val docId = CloudDocIds.subjectDocId(sub.name)
            targetSubjectIds += docId
            val ref = userDoc.collection("subjects").document(docId)
            val prev = existingSubjects[docId]
            if (prev == null) {
                ops += PendingBatchOp(ref, BatchOpKind.CREATE, CloudPayloadMappers.subjectCreateMap(uid, sub))
            } else if (prev.name != sub.name.trim() || prev.colorKey != sub.colorKey || prev.sortOrder != sub.sortOrder) {
                ops += PendingBatchOp(ref, BatchOpKind.UPDATE, CloudPayloadMappers.subjectUpdateMap(sub))
            }
        }
        if (allowDeleteRemovedDocs) {
            existingSubjects.keys.filter { it !in targetSubjectIds }.forEach { staleId ->
                ops += PendingBatchOp(userDoc.collection("subjects").document(staleId), BatchOpKind.DELETE)
            }
        }

        // 3. Chapters
        val existingChapters = cloud.chapters.associateBy { it.id }
        val targetChapterIds = mutableSetOf<String>()
        local.subjectsWithChapters.forEach { swc ->
            val subjectName = swc.subject.name
            swc.chapters.forEach { ch ->
                val docId = CloudDocIds.chapterDocId(subjectName, ch.paperNumber, ch.title)
                targetChapterIds += docId
                val ref = userDoc.collection("chapters").document(docId)
                val prev = existingChapters[docId]
                if (prev == null) {
                    ops += PendingBatchOp(ref, BatchOpKind.CREATE, CloudPayloadMappers.chapterCreateMap(uid, subjectName, ch))
                } else if (
                    prev.completed != ch.isCompleted ||
                    prev.sortOrder != ch.sortOrder ||
                    prev.completedAtEpochDay != ch.completedAtEpochDay ||
                    prev.title != ch.title.trim()
                ) {
                    ops += PendingBatchOp(ref, BatchOpKind.UPDATE, CloudPayloadMappers.chapterUpdateMap(subjectName, ch))
                }
            }
        }
        if (allowDeleteRemovedDocs) {
            existingChapters.keys.filter { it !in targetChapterIds }.forEach { staleId ->
                ops += PendingBatchOp(userDoc.collection("chapters").document(staleId), BatchOpKind.DELETE)
            }
        }

        // 4. Missions
        val existingMissions = cloud.missions.associateBy { it.id }
        val targetMissionIds = mutableSetOf<String>()
        local.missionsWithChapters.forEach { mwc ->
            val docId = CloudDocIds.missionDocId(mwc.mission.title, mwc.mission.createdAtTimestamp)
            targetMissionIds += docId
            val ref = userDoc.collection("missions").document(docId)
            val prev = existingMissions[docId]
            val keys = mwc.chapters.mapNotNull { ch ->
                subjectNamesById[ch.subjectId]?.let { CloudDocIds.chapterKey(it, ch.paperNumber, ch.title) }
            }.take(200)
            if (prev == null) {
                ops += PendingBatchOp(ref, BatchOpKind.CREATE, CloudPayloadMappers.missionCreateMap(uid, mwc, subjectNamesById))
            } else if (
                prev.title != mwc.mission.title.trim() ||
                prev.startEpochDay != mwc.mission.startEpochDay ||
                prev.endEpochDay != mwc.mission.endEpochDay ||
                prev.targetChapterCount != mwc.mission.targetChapterCount ||
                prev.dailyTargetCount != mwc.mission.dailyTargetCount ||
                prev.chapterKeys != keys
            ) {
                ops += PendingBatchOp(ref, BatchOpKind.UPDATE, CloudPayloadMappers.missionUpdateMap(mwc, subjectNamesById))
            }
        }
        if (allowDeleteRemovedDocs) {
            existingMissions.keys.filter { it !in targetMissionIds }.forEach { staleId ->
                ops += PendingBatchOp(userDoc.collection("missions").document(staleId), BatchOpKind.DELETE)
            }
        }

        // 5. Routine Days
        val existingRoutine = cloud.routineDays.associateBy { it.id }
        local.routineDays.forEach { r ->
            val docId = CloudDocIds.routineDayDocId(r.dayIndex)
            val ref = userDoc.collection("routine_days").document(docId)
            val prev = existingRoutine[docId]
            if (prev == null) {
                ops += PendingBatchOp(ref, BatchOpKind.CREATE, CloudPayloadMappers.routineDayCreateMap(uid, r))
            } else if (
                prev.completed != r.isCompleted ||
                prev.check0 != r.check0 || prev.check1 != r.check1 || prev.check2 != r.check2 ||
                prev.check3 != r.check3 || prev.check4 != r.check4 ||
                prev.dailyNote != r.dailyNote ||
                prev.studySeconds != r.studySeconds ||
                prev.completedEpochDay != r.completedEpochDay
            ) {
                ops += PendingBatchOp(ref, BatchOpKind.UPDATE, CloudPayloadMappers.routineDayUpdateMap(r))
            }
        }

        // 6. Extra Missions
        val existingExtra = cloud.extraMissions.associateBy { it.id }
        val targetExtraIds = mutableSetOf<String>()
        local.extraMissions.forEach { em ->
            val docId = CloudDocIds.extraMissionDocId(em.dayIndex, em.title, em.createdAtTimestamp)
            targetExtraIds += docId
            val ref = userDoc.collection("extra_missions").document(docId)
            val prev = existingExtra[docId]
            if (prev == null) {
                ops += PendingBatchOp(ref, BatchOpKind.CREATE, CloudPayloadMappers.extraMissionCreateMap(uid, em))
            } else if (prev.done != em.isDone || prev.title != em.title.trim()) {
                ops += PendingBatchOp(ref, BatchOpKind.UPDATE, CloudPayloadMappers.extraMissionUpdateMap(em))
            }
        }
        if (allowDeleteRemovedDocs) {
            existingExtra.keys.filter { it !in targetExtraIds }.forEach { staleId ->
                ops += PendingBatchOp(userDoc.collection("extra_missions").document(staleId), BatchOpKind.DELETE)
            }
        }

        // 7. Revision Tasks
        val existingRevisions = cloud.revisionTasks.associateBy { it.id }
        val targetRevisionIds = mutableSetOf<String>()
        local.revisionTasks.forEach { rt ->
            val docId = CloudDocIds.revisionTaskDocId(rt)
            targetRevisionIds += docId
            val ref = userDoc.collection("revision_tasks").document(docId)
            val prev = existingRevisions[docId]
            if (prev == null) {
                ops += PendingBatchOp(ref, BatchOpKind.CREATE, CloudPayloadMappers.revisionTaskCreateMap(uid, rt))
            } else if (
                prev.done != rt.isDone ||
                prev.completedEpochDay != rt.completedEpochDay ||
                prev.dueEpochDay != rt.dueEpochDay
            ) {
                ops += PendingBatchOp(ref, BatchOpKind.UPDATE, CloudPayloadMappers.revisionTaskUpdateMap(rt))
            }
        }
        if (allowDeleteRemovedDocs) {
            existingRevisions.keys.filter { it !in targetRevisionIds }.forEach { staleId ->
                ops += PendingBatchOp(userDoc.collection("revision_tasks").document(staleId), BatchOpKind.DELETE)
            }
        }

        // 8. Exam Results
        val existingExams = cloud.examResults.associateBy { it.id }
        val targetExamIds = mutableSetOf<String>()
        local.examResults.forEach { er ->
            val docId = CloudDocIds.examResultDocId(er)
            targetExamIds += docId
            val ref = userDoc.collection("exam_results").document(docId)
            if (existingExams[docId] == null) {
                ops += PendingBatchOp(ref, BatchOpKind.CREATE, CloudPayloadMappers.examResultCreateMap(uid, er))
            }
        }
        if (allowDeleteRemovedDocs) {
            existingExams.keys.filter { it !in targetExamIds }.forEach { staleId ->
                ops += PendingBatchOp(userDoc.collection("exam_results").document(staleId), BatchOpKind.DELETE)
            }
        }

        // 9. Weak Topics
        val existingWeak = cloud.weakTopics.associateBy { it.id }
        val targetWeakIds = mutableSetOf<String>()
        local.weakTopics.forEach { wt ->
            val docId = CloudDocIds.weakTopicDocId(wt)
            targetWeakIds += docId
            val ref = userDoc.collection("weak_topics").document(docId)
            val prev = existingWeak[docId]
            if (prev == null) {
                ops += PendingBatchOp(ref, BatchOpKind.CREATE, CloudPayloadMappers.weakTopicCreateMap(uid, wt))
            } else if (prev.resolved != wt.isResolved || prev.problemNote != wt.problemNote) {
                ops += PendingBatchOp(ref, BatchOpKind.UPDATE, CloudPayloadMappers.weakTopicUpdateMap(wt))
            }
        }
        if (allowDeleteRemovedDocs) {
            existingWeak.keys.filter { it !in targetWeakIds }.forEach { staleId ->
                ops += PendingBatchOp(userDoc.collection("weak_topics").document(staleId), BatchOpKind.DELETE)
            }
        }

        // 10. Study Videos
        val existingVideos = cloud.studyVideos.associateBy { it.id }
        val targetVideoIds = mutableSetOf<String>()
        local.studyVideos.forEach { sv ->
            val docId = CloudDocIds.studyVideoDocId(sv.originalUrl)
            targetVideoIds += docId
            val ref = userDoc.collection("study_videos").document(docId)
            val prev = existingVideos[docId]
            if (prev == null) {
                ops += PendingBatchOp(ref, BatchOpKind.CREATE, CloudPayloadMappers.studyVideoCreateMap(uid, sv))
            } else if (
                prev.watched != sv.isWatched ||
                prev.lastWatchedVideoId != sv.lastWatchedVideoId ||
                prev.title != sv.title.trim()
            ) {
                ops += PendingBatchOp(ref, BatchOpKind.UPDATE, CloudPayloadMappers.studyVideoUpdateMap(sv))
            }
        }
        if (allowDeleteRemovedDocs) {
            existingVideos.keys.filter { it !in targetVideoIds }.forEach { staleId ->
                ops += PendingBatchOp(userDoc.collection("study_videos").document(staleId), BatchOpKind.DELETE)
            }
        }

        // 11. Playlist Episodes
        val existingEpisodes = cloud.playlistEpisodes.associateBy { it.id }
        val targetEpisodeIds = mutableSetOf<String>()
        local.playlistEpisodes.forEach { ep ->
            val courseUrl = videoUrlById[ep.studyVideoId] ?: return@forEach
            val docId = CloudDocIds.playlistEpisodeDocId(courseUrl, ep.videoId, ep.episodeIndex)
            targetEpisodeIds += docId
            val ref = userDoc.collection("playlist_episodes").document(docId)
            val prev = existingEpisodes[docId]
            if (prev == null) {
                ops += PendingBatchOp(ref, BatchOpKind.CREATE, CloudPayloadMappers.playlistEpisodeCreateMap(uid, courseUrl, ep))
            } else if (prev.watched != ep.isWatched || prev.title != ep.title.trim()) {
                ops += PendingBatchOp(ref, BatchOpKind.UPDATE, CloudPayloadMappers.playlistEpisodeUpdateMap(ep))
            }
        }
        if (allowDeleteRemovedDocs) {
            existingEpisodes.keys.filter { it !in targetEpisodeIds }.forEach { staleId ->
                ops += PendingBatchOp(userDoc.collection("playlist_episodes").document(staleId), BatchOpKind.DELETE)
            }
        }

        // 12. Daily Logs
        val existingLogs = cloud.dailyLogs.associateBy { it.id }
        local.dailyStudyLogs.forEach { log ->
            val docId = CloudDocIds.dailyLogDocId(log.epochDay)
            val ref = userDoc.collection("daily_logs").document(docId)
            val prev = existingLogs[docId]
            if (prev == null) {
                ops += PendingBatchOp(ref, BatchOpKind.CREATE, CloudPayloadMappers.dailyLogCreateMap(uid, log))
            } else if (
                prev.pomodoroSeconds != log.pomodoroSeconds ||
                prev.onlineStudySeconds != log.onlineStudySeconds ||
                prev.chaptersCompleted != log.chaptersCompleted ||
                prev.revisionsCompleted != log.revisionsCompleted ||
                prev.routineDaysCompleted != log.routineDaysCompleted
            ) {
                ops += PendingBatchOp(ref, BatchOpKind.UPDATE, CloudPayloadMappers.dailyLogUpdateMap(log))
            }
        }

        // 13. Mentor Conversations
        val existingConvs = cloud.mentorConversations.associateBy { it.id }
        val targetConvIds = mutableSetOf<String>()
        local.mentorConversations.forEach { conv ->
            val docId = CloudDocIds.mentorConversationDocId(conv)
            targetConvIds += docId
            val ref = userDoc.collection("mentor_conversations").document(docId)
            val prev = existingConvs[docId]
            if (prev == null) {
                ops += PendingBatchOp(ref, BatchOpKind.CREATE, CloudPayloadMappers.conversationCreateMap(uid, conv))
            } else if (
                prev.title != conv.title.trim() ||
                prev.summary != conv.summary ||
                prev.messageCountAtSummary != conv.messageCountAtSummary ||
                prev.updatedAtTimestamp != conv.updatedAtTimestamp
            ) {
                ops += PendingBatchOp(ref, BatchOpKind.UPDATE, CloudPayloadMappers.conversationUpdateMap(conv))
            }
        }
        if (allowDeleteRemovedDocs) {
            existingConvs.keys.filter { it !in targetConvIds }.forEach { staleId ->
                ops += PendingBatchOp(userDoc.collection("mentor_conversations").document(staleId), BatchOpKind.DELETE)
            }
        }

        // 14. Mentor Messages
        val existingMessages = cloud.mentorMessages.associateBy { it.id }
        val targetMessageIds = mutableSetOf<String>()
        local.mentorMessages.forEach { msg ->
            val convKey = convKeyById[msg.conversationId] ?: "conv_${msg.conversationId}"
            val docId = CloudDocIds.mentorMessageDocId(convKey, msg)
            targetMessageIds += docId
            val ref = userDoc.collection("mentor_messages").document(docId)
            val prev = existingMessages[docId]
            if (prev == null) {
                ops += PendingBatchOp(ref, BatchOpKind.CREATE, CloudPayloadMappers.messageCreateMap(uid, convKey, msg))
            } else if (prev.text != msg.text || prev.error != msg.isError) {
                ops += PendingBatchOp(ref, BatchOpKind.UPDATE, CloudPayloadMappers.messageUpdateMap(msg))
            }
        }
        if (allowDeleteRemovedDocs) {
            existingMessages.keys.filter { it !in targetMessageIds }.forEach { staleId ->
                ops += PendingBatchOp(userDoc.collection("mentor_messages").document(staleId), BatchOpKind.DELETE)
            }
        }

        // 15. Mentor Memories
        val existingMemories = cloud.mentorMemories.associateBy { it.id }
        val targetMemoryIds = mutableSetOf<String>()
        local.mentorMemories.forEach { mem ->
            val docId = CloudDocIds.mentorMemoryDocId(mem.memoryKey)
            targetMemoryIds += docId
            val ref = userDoc.collection("mentor_memories").document(docId)
            val prev = existingMemories[docId]
            if (prev == null) {
                ops += PendingBatchOp(ref, BatchOpKind.CREATE, CloudPayloadMappers.memoryCreateMap(uid, mem))
            } else if (
                prev.content != mem.content.trim() ||
                prev.importance != mem.importance ||
                prev.category != mem.categoryEnum().name
            ) {
                ops += PendingBatchOp(ref, BatchOpKind.UPDATE, CloudPayloadMappers.memoryUpdateMap(mem))
            }
        }
        if (allowDeleteRemovedDocs) {
            existingMemories.keys.filter { it !in targetMemoryIds }.forEach { staleId ->
                ops += PendingBatchOp(userDoc.collection("mentor_memories").document(staleId), BatchOpKind.DELETE)
            }
        }

        return ops
    }

    private suspend fun commitInChunks(ops: List<PendingBatchOp>) {
        if (ops.isEmpty()) return
        for (chunk in ops.chunked(400)) {
            val batch = db.batch()
            chunk.forEach { op ->
                when (op.kind) {
                    BatchOpKind.CREATE -> batch.set(op.ref, op.data)
                    BatchOpKind.UPDATE -> batch.update(op.ref, op.data)
                    BatchOpKind.DELETE -> batch.delete(op.ref)
                }
            }
            batch.commit().await()
        }
    }
}
