package com.example.ui.state

import android.app.Application
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AnasPirMentorService
import android.content.Context
import android.content.Intent
import com.example.ai.GeminiKeyVerificationResult
import com.example.ai.MentorMemoryManager
import com.example.data.local.AppDatabase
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
import com.example.data.local.MissionEntity
import com.example.data.local.PlaylistEpisodeEntity
import com.example.data.local.RevisionScheduleMode
import com.example.data.local.RevisionTaskEntity
import com.example.data.local.RoutineDayStateEntity
import com.example.data.local.StudyVideoEntity
import com.example.data.local.SubjectEntity
import com.example.data.local.SubjectWithChapters
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.example.data.local.WeakTopicEntity
import com.example.data.repository.OperationResult
import com.example.data.repository.StudyRepository
import com.example.domain.DashboardSummary
import com.example.domain.DateUtils
import com.example.domain.ExamCountdownSummary
import com.example.domain.Master154Routine
import com.example.domain.MissionProgressSummary
import com.example.domain.RoutineSummary
import com.example.domain.StudyCalculations
import com.example.domain.StudyLabSummary
import com.example.domain.StudyReportSummary
import com.example.domain.YouTubeUrlParser
import com.example.firebase.AuthManager
import com.example.firebase.FirestoreSyncRepository
import com.example.notifications.RevisionReminderReceiver
import com.example.notifications.RevisionReminderScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.ceil

private const val TAG = "StudyViewModel"

sealed interface MentorUiState {
    data object Idle : MentorUiState
    data object Loading : MentorUiState
    data class Streaming(val text: String) : MentorUiState
    data class Error(val message: String) : MentorUiState
}

sealed interface GeminiKeyVerificationState {
    data object Idle : GeminiKeyVerificationState
    data object Verifying : GeminiKeyVerificationState
    data class Valid(
        val activeModel: String,
        val availableModels: List<String>
    ) : GeminiKeyVerificationState
    data class Error(val message: String) : GeminiKeyVerificationState
}

data class CloudSyncUiState(
    val userUid: String? = null,
    val userEmail: String? = null,
    val userDisplayName: String? = null,
    val isSigningIn: Boolean = false,
    val isSyncing: Boolean = false,
    val lastSyncAtMs: Long = 0L,
    val syncError: String? = null
) {
    val isSignedIn: Boolean get() = !userUid.isNullOrBlank()
}

data class FocusTimerState(
    val presetSeconds: Int = 25 * 60,
    val secondsLeft: Int = 25 * 60,
    val isRunning: Boolean = false,
    val sessionDayIndex: Int? = null,
    val statusMessage: String = "সেশন শুরু করলে সময় এখানে হিসাব হবে"
) {
    val progressFraction: Float
        get() = if (presetSeconds <= 0) 0f else ((presetSeconds - secondsLeft).toFloat() / presetSeconds.toFloat()).coerceIn(0f, 1f)
}

data class StudyUiState(
    val isLoading: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dashboard: DashboardSummary = DashboardSummary(
        totalChapters = 0,
        completedChapters = 0,
        remainingChapters = 0,
        overallPercentage = 0f,
        todayCompletedChapters = 0,
        todayTargetChapters = 0,
        todayProgressFraction = 0f,
        examCountdown = ExamCountdownSummary(
            examTitle = "HSC Science Exam",
            examDateEpochDay = null,
            daysRemaining = null,
            requiredDailyChapters = 0f,
            isExamToday = false,
            isExamPassed = false
        ),
        activeMissions = emptyList(),
        subjectSummaries = emptyList()
    ),
    val routine: RoutineSummary = StudyCalculations.summarizeRoutine(
        settings = ExamSettingsEntity(),
        dayStatesMap = emptyMap(),
        extraMissions = emptyList()
    ),
    val studyLab: StudyLabSummary = StudyCalculations.summarizeStudyLab(
        settings = ExamSettingsEntity(),
        dayStatesMap = emptyMap(),
        revisionTasks = emptyList(),
        examResults = emptyList(),
        weakTopics = emptyList()
    ),
    val studyReport: StudyReportSummary = StudyReportSummary(),
    val allMissions: List<MissionProgressSummary> = emptyList(),
    val subjectsWithChapters: List<SubjectWithChapters> = emptyList(),
    val examSettings: ExamSettingsEntity = ExamSettingsEntity(),
    val studyVideos: List<StudyVideoEntity> = emptyList(),
    val playlistEpisodesByCourse: Map<Long, List<PlaylistEpisodeEntity>> = emptyMap(),
    val soundBoostPercent: Int = 100,
    val revisionScheduleMode: RevisionScheduleMode = RevisionScheduleMode.AUTO_WEEKLY_7D,
    val revisionReminderEnabled: Boolean = false,
    val revisionReminderTime: Pair<Int, Int> = 20 to 0,
    val userGeminiApiKey: String = ""
)

sealed class UiEvent {
    data class ShowMessage(val message: String) : UiEvent()
    data class ShowUndoChapterToggle(
        val chapterId: Long,
        val chapterTitle: String,
        val wasCompleted: Boolean
    ) : UiEvent()
}

private data class CoreStudyBundle(
    val subjects: List<SubjectWithChapters>,
    val missions: List<com.example.data.local.MissionWithChapters>,
    val settings: ExamSettingsEntity,
    val themeMode: ThemeMode,
    val routineDays: Map<Int, RoutineDayStateEntity>
)

private data class LabStudyBundle(
    val extraMissions: List<ExtraMissionEntity>,
    val revisionTasks: List<RevisionTaskEntity>,
    val examResults: List<ExamResultEntity>,
    val weakTopics: List<WeakTopicEntity>,
    val dailyLogs: List<DailyStudyLogEntity>
)

private data class WatchAndPrefBundle(
    val studyVideos: List<StudyVideoEntity>,
    val playlistEpisodes: List<PlaylistEpisodeEntity>,
    val soundBoostPercent: Int,
    val revisionScheduleMode: RevisionScheduleMode,
    val revisionReminderEnabled: Boolean,
    val revisionReminderTime: Pair<Int, Int>,
    val userGeminiApiKey: String
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class StudyViewModel(
    application: Application,
    private val repository: StudyRepository,
    private val preferences: UserPreferences
) : AndroidViewModel(application) {

    constructor(application: Application) : this(
        application = application,
        repository = StudyRepository(AppDatabase.getInstance(application)),
        preferences = UserPreferences(application)
    )

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val _timerState = MutableStateFlow(FocusTimerState())
    val timerState: StateFlow<FocusTimerState> = _timerState.asStateFlow()

    private val _refreshingCourseId = MutableStateFlow<Long?>(null)
    val refreshingCourseId: StateFlow<Long?> = _refreshingCourseId.asStateFlow()

    private val mentorService by lazy { AnasPirMentorService() }
    private val authManager by lazy { AuthManager() }
    private val firestoreSyncRepository by lazy { FirestoreSyncRepository(getApplication()) }

    private val _mentorUiState = MutableStateFlow<MentorUiState>(MentorUiState.Idle)
    val mentorUiState: StateFlow<MentorUiState> = _mentorUiState.asStateFlow()

    private val _geminiKeyVerification = MutableStateFlow<GeminiKeyVerificationState>(GeminiKeyVerificationState.Idle)
    val geminiKeyVerification: StateFlow<GeminiKeyVerificationState> = _geminiKeyVerification.asStateFlow()

    private val _cloudSyncState = MutableStateFlow(CloudSyncUiState())
    val cloudSyncState: StateFlow<CloudSyncUiState> = _cloudSyncState.asStateFlow()

    private var attemptedAutoSignIn = false
    private var syncJob: Job? = null

    val mentorConversations: StateFlow<List<MentorConversationEntity>> =
        repository.mentorConversations.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val activeConversationId: StateFlow<Long> = combine(
        preferences.activeMentorConversationId,
        mentorConversations
    ) { savedId, conversations ->
        when {
            savedId > 0L && conversations.any { it.id == savedId } -> savedId
            conversations.isNotEmpty() -> conversations.first().id
            else -> 0L
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0L
    )

    val activeConversation: StateFlow<MentorConversationEntity?> = combine(
        activeConversationId,
        mentorConversations
    ) { activeId, conversations ->
        conversations.firstOrNull { it.id == activeId } ?: conversations.firstOrNull()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    val mentorMessages: StateFlow<List<MentorMessageEntity>> = activeConversationId
        .flatMapLatest { convId ->
            if (convId > 0L) {
                repository.observeMessagesForConversation(convId)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val mentorMemories: StateFlow<List<MentorMemoryEntity>> =
        repository.mentorMemories.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private var mentorJob: Job? = null
    private var timerJob: Job? = null
    private var timerDeadlineMs: Long = 0L
    private var timerLastTickMs: Long = 0L
    private var pendingTimerSeconds: Long = 0L
    private var pendingTimerDayIndex: Int? = null

    private val coreBundleFlow = combine(
        repository.subjectsWithChapters,
        repository.missionsWithChapters,
        repository.examSettings,
        preferences.themeMode,
        repository.routineDaysMap
    ) { subjects, missions, settings, themeMode, routineDays ->
        CoreStudyBundle(subjects, missions, settings, themeMode, routineDays)
    }

    private val labBundleFlow = combine(
        repository.extraMissions,
        repository.revisionTasks,
        repository.examResults,
        repository.weakTopics,
        repository.dailyStudyLogs
    ) { extra, revisions, exams, weak, logs ->
        LabStudyBundle(extra, revisions, exams, weak, logs)
    }

    private val watchPrefFlow = combine(
        combine(
            repository.studyVideos,
            repository.playlistEpisodes,
            preferences.soundBoostPercent
        ) { videos, episodes, soundBoost ->
            Triple(videos, episodes, soundBoost)
        },
        combine(
            preferences.revisionScheduleMode,
            preferences.revisionReminderEnabled,
            preferences.revisionReminderTime,
            preferences.geminiApiKey
        ) { revMode, revReminderEnabled, revTime, apiKey ->
            Quad(revMode, revReminderEnabled, revTime, apiKey)
        }
    ) { wTriple, rQuad ->
        WatchAndPrefBundle(
            studyVideos = wTriple.first,
            playlistEpisodes = wTriple.second,
            soundBoostPercent = wTriple.third,
            revisionScheduleMode = rQuad.first,
            revisionReminderEnabled = rQuad.second,
            revisionReminderTime = rQuad.third,
            userGeminiApiKey = rQuad.fourth
        )
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    val uiState: StateFlow<StudyUiState> = combine(coreBundleFlow, labBundleFlow, watchPrefFlow) { core, lab, wp ->
        val today = DateUtils.todayEpochDay()
        val dashboard = StudyCalculations.summarizeDashboard(
            subjectsWithChapters = core.subjects,
            missionsWithChapters = core.missions,
            settings = core.settings,
            todayEpochDay = today
        )
        val routine = StudyCalculations.summarizeRoutine(
            settings = core.settings,
            dayStatesMap = core.routineDays,
            extraMissions = lab.extraMissions
        )
        val studyLab = StudyCalculations.summarizeStudyLab(
            settings = core.settings,
            dayStatesMap = core.routineDays,
            revisionTasks = lab.revisionTasks,
            examResults = lab.examResults,
            weakTopics = lab.weakTopics,
            dailyLogs = lab.dailyLogs,
            todayEpochDay = today
        )
        val studyReport = StudyCalculations.summarizeStudyReport(
            dailyLogs = lab.dailyLogs,
            settings = core.settings,
            dayStatesMap = core.routineDays,
            subjectsWithChapters = core.subjects,
            revisionTasks = lab.revisionTasks,
            todayEpochDay = today
        )
        val allMissionSummaries = core.missions.map { StudyCalculations.summarizeMission(it, today) }
        val episodesByCourse = wp.playlistEpisodes.groupBy { it.studyVideoId }
        StudyUiState(
            isLoading = false,
            themeMode = core.themeMode,
            dashboard = dashboard,
            routine = routine,
            studyLab = studyLab,
            studyReport = studyReport,
            allMissions = allMissionSummaries,
            subjectsWithChapters = core.subjects,
            examSettings = core.settings,
            studyVideos = wp.studyVideos,
            playlistEpisodesByCourse = episodesByCourse,
            soundBoostPercent = wp.soundBoostPercent,
            revisionScheduleMode = wp.revisionScheduleMode,
            revisionReminderEnabled = wp.revisionReminderEnabled,
            revisionReminderTime = wp.revisionReminderTime,
            userGeminiApiKey = wp.userGeminiApiKey
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = StudyUiState()
        )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureInitialized()
        }
        viewModelScope.launch {
            preferences.lastCloudSyncAt.collect { syncedAt ->
                _cloudSyncState.value = _cloudSyncState.value.copy(lastSyncAtMs = syncedAt)
            }
        }
        viewModelScope.launch {
            runCatching { authManager.observeAccount() }
                .getOrElse { flowOf(null) }
                .catch { emit(null) }
                .collect { account ->
                    _cloudSyncState.value = _cloudSyncState.value.copy(
                        userUid = account?.uid,
                        userEmail = account?.email,
                        userDisplayName = account?.displayName,
                        isSigningIn = false
                    )
                }
        }
        viewModelScope.launch {
            combine(
                coreBundleFlow,
                labBundleFlow,
                repository.studyVideos,
                repository.mentorConversations,
                repository.mentorMemories
            ) { core, lab, videos, convs, memories ->
                Triple(core.hashCode(), lab.hashCode(), Triple(videos.hashCode(), convs.hashCode(), memories.hashCode()))
            }
                .drop(1)
                .debounce(4000L)
                .collect {
                    if (_cloudSyncState.value.isSignedIn && !_cloudSyncState.value.isSyncing) {
                        syncWithCloudNow(forcePullMerge = false, showToast = false)
                    }
                }
        }
    }

    // ---------------------------------------------------------
    // Syllabus & Chapter Actions
    // ---------------------------------------------------------
    fun toggleChapterCompletion(chapter: ChapterEntity, completed: Boolean) {
        viewModelScope.launch {
            repository.setChapterCompletion(
                chapterId = chapter.id,
                completed = completed,
                scheduleMode = uiState.value.revisionScheduleMode
            )
            _events.emit(
                UiEvent.ShowUndoChapterToggle(
                    chapterId = chapter.id,
                    chapterTitle = chapter.title,
                    wasCompleted = !completed
                )
            )
        }
    }

    fun undoChapterToggle(chapterId: Long, restoreCompletedState: Boolean) {
        viewModelScope.launch {
            repository.setChapterCompletion(
                chapterId = chapterId,
                completed = restoreCompletedState,
                scheduleMode = uiState.value.revisionScheduleMode
            )
        }
    }

    fun addSubject(name: String, colorKey: String, onDone: (String?) -> Unit) {
        viewModelScope.launch {
            when (val res = repository.addSubject(name, colorKey)) {
                is OperationResult.Success -> {
                    onDone(null)
                    _events.emit(UiEvent.ShowMessage("Subject \"${name.trim()}\" added."))
                }
                is OperationResult.Error -> onDone(res.message)
            }
        }
    }

    fun updateSubject(subject: SubjectEntity, newName: String, newColorKey: String, onDone: (String?) -> Unit) {
        viewModelScope.launch {
            when (val res = repository.updateSubject(subject, newName, newColorKey)) {
                is OperationResult.Success -> {
                    onDone(null)
                    _events.emit(UiEvent.ShowMessage("Subject updated."))
                }
                is OperationResult.Error -> onDone(res.message)
            }
        }
    }

    fun deleteSubject(subject: SubjectEntity) {
        viewModelScope.launch {
            repository.deleteSubject(subject)
            _events.emit(UiEvent.ShowMessage("Subject \"${subject.name}\" deleted."))
        }
    }

    fun addChapter(subjectId: Long, paperNumber: Int, title: String, onDone: (String?) -> Unit) {
        viewModelScope.launch {
            when (val res = repository.addChapter(subjectId, paperNumber, title)) {
                is OperationResult.Success -> {
                    onDone(null)
                    _events.emit(UiEvent.ShowMessage("Chapter added."))
                }
                is OperationResult.Error -> onDone(res.message)
            }
        }
    }

    fun updateChapter(chapter: ChapterEntity, newTitle: String, newPaperNumber: Int, onDone: (String?) -> Unit) {
        viewModelScope.launch {
            when (val res = repository.updateChapter(chapter, newTitle, newPaperNumber)) {
                is OperationResult.Success -> {
                    onDone(null)
                    _events.emit(UiEvent.ShowMessage("Chapter updated."))
                }
                is OperationResult.Error -> onDone(res.message)
            }
        }
    }

    fun deleteChapter(chapter: ChapterEntity) {
        viewModelScope.launch {
            repository.deleteChapter(chapter)
            _events.emit(UiEvent.ShowMessage("Chapter deleted."))
        }
    }

    fun setExamDeadline(epochDay: Long?, examTitle: String? = null) {
        viewModelScope.launch {
            repository.setExamDeadline(epochDay, examTitle)
            _events.emit(
                UiEvent.ShowMessage(
                    if (epochDay != null) "Exam deadline updated." else "Exam deadline cleared."
                )
            )
        }
    }

    fun saveMission(
        missionId: Long?,
        title: String,
        startEpochDay: Long,
        endEpochDay: Long,
        targetChapterCount: Int,
        dailyTargetCount: Int,
        chapterIds: List<Long>,
        onDone: (String?) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.saveMission(
                missionId = missionId,
                title = title,
                startEpochDay = startEpochDay,
                endEpochDay = endEpochDay,
                targetChapterCount = targetChapterCount,
                dailyTargetCount = dailyTargetCount,
                chapterIds = chapterIds
            )
            when (res) {
                is OperationResult.Success -> {
                    onDone(null)
                    _events.emit(
                        UiEvent.ShowMessage(
                            if (missionId == null) "Mission created." else "Mission updated."
                        )
                    )
                }
                is OperationResult.Error -> onDone(res.message)
            }
        }
    }

    fun deleteMission(mission: MissionEntity) {
        viewModelScope.launch {
            repository.deleteMission(mission)
            _events.emit(UiEvent.ShowMessage("Mission \"${mission.title}\" deleted."))
        }
    }

    // ---------------------------------------------------------
    // 154-Day Routine & Extra Daily Missions
    // ---------------------------------------------------------
    fun selectRoutineDay(dayIndex: Int, toastMessage: String? = null) {
        viewModelScope.launch {
            repository.selectRoutineDay(dayIndex)
            if (toastMessage != null) {
                _events.emit(UiEvent.ShowMessage(toastMessage))
            }
        }
    }

    fun navigateRoutineDay(delta: Int) {
        val current = uiState.value.routine.activeDaySpec.dayIndex
        val next = current + delta
        if (next in 0..Master154Routine.ALL_DAYS.lastIndex) {
            selectRoutineDay(next)
        }
    }

    fun jumpToChapter(chapterId: String) {
        val firstDay = Master154Routine.ALL_DAYS.firstOrNull { it.chapterId == chapterId } ?: return
        selectRoutineDay(
            firstDay.dayIndex,
            "\"${firstDay.chapterTitle}\" সিলেক্ট করা হয়েছে (Day ${DateUtils.toBnNum(firstDay.dayNumber)})"
        )
    }

    fun jumpToDayNumber(dayNumber: Int) {
        if (dayNumber !in 1..Master154Routine.ALL_DAYS.size) {
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("১ থেকে ১৫৪-এর মধ্যে সঠিক দিন লিখুন!"))
            }
            return
        }
        selectRoutineDay(dayNumber - 1, "Day ${DateUtils.toBnNum(dayNumber)}-এ চলে এসেছেন!")
    }

    fun toggleRoutineDayComplete(dayIndex: Int) {
        viewModelScope.launch {
            val mode = uiState.value.revisionScheduleMode
            val outcome = repository.toggleRoutineDayComplete(dayIndex, scheduleMode = mode)
            val bnDay = DateUtils.toBnNum(outcome.dayNumber)
            val msg = if (outcome.isNowCompleted) {
                "অভিনন্দন! Day $bnDay সম্পন্ন সেভ হয়েছে।"
            } else {
                "Day $bnDay অসম্পূর্ণ করা হয়েছে।"
            }
            _events.emit(UiEvent.ShowMessage(msg))
            if (outcome.revisionScheduledForTitle != null) {
                val revMsg = if (mode == RevisionScheduleMode.AUTO_WEEKLY_7D) {
                    "${outcome.revisionScheduledForTitle} অধ্যায়ের ৭-দিনের Auto Revision শিডিউল হয়েছে।"
                } else {
                    "${outcome.revisionScheduledForTitle} অধ্যায়ের জন্য ১-৩-৭-১৫-৩০ দিনের Revision তৈরি হয়েছে।"
                }
                _events.emit(UiEvent.ShowMessage(revMsg))
            }
        }
    }

    fun toggleRoutineChecklistItem(dayIndex: Int, itemIndex: Int) {
        viewModelScope.launch {
            val mode = uiState.value.revisionScheduleMode
            val outcome = repository.toggleRoutineChecklistItem(dayIndex, itemIndex, scheduleMode = mode)
            if (outcome.isNowCompleted) {
                val bnDay = DateUtils.toBnNum(outcome.dayNumber)
                _events.emit(UiEvent.ShowMessage("সব ৫টি টাস্ক শেষ! Day $bnDay সম্পন্ন হয়েছে।"))
            }
            if (outcome.revisionScheduledForTitle != null) {
                val revMsg = if (mode == RevisionScheduleMode.AUTO_WEEKLY_7D) {
                    "${outcome.revisionScheduledForTitle} অধ্যায়ের ৭-দিনের Auto Revision শিডিউল হয়েছে।"
                } else {
                    "${outcome.revisionScheduledForTitle} অধ্যায়ের জন্য ১-৩-৭-১৫-৩০ দিনের Revision তৈরি হয়েছে।"
                }
                _events.emit(UiEvent.ShowMessage(revMsg))
            }
        }
    }

    fun saveDailyNote(dayIndex: Int, note: String) {
        viewModelScope.launch {
            repository.updateDailyNote(dayIndex, note)
        }
    }

    fun shiftRoutinePlusOne() {
        viewModelScope.launch {
            repository.shiftRoutineByDays(1)
            _events.emit(UiEvent.ShowMessage("রুটিন ১ দিন পিছিয়ে কালকে থেকে নতুন করে সেট করা হয়েছে!"))
        }
    }

    fun undoShiftDay() {
        viewModelScope.launch {
            repository.shiftRoutineByDays(-1)
            _events.emit(UiEvent.ShowMessage("রুটিন শিফট ১ দিন কমানো হয়েছে।"))
        }
    }

    fun setRoutineStartDate(epochDay: Long) {
        viewModelScope.launch {
            repository.setRoutineStartDate(epochDay)
            _events.emit(UiEvent.ShowMessage("Routine start date updated."))
        }
    }

    fun resetRoutineAndLab() {
        viewModelScope.launch {
            repository.resetRoutineAndLab()
            _events.emit(UiEvent.ShowMessage("সম্পূর্ণ রুটিন ও Study Lab রিসেট করা হয়েছে।"))
        }
    }

    fun addExtraMission(dayIndex: Int, title: String) {
        viewModelScope.launch {
            when (val res = repository.addExtraMission(dayIndex, title)) {
                is OperationResult.Success -> _events.emit(UiEvent.ShowMessage("\"${title.trim()}\" মিশন যোগ হয়েছে!"))
                is OperationResult.Error -> _events.emit(UiEvent.ShowMessage(res.message))
            }
        }
    }

    fun toggleExtraMission(id: Long, isDone: Boolean) {
        viewModelScope.launch {
            repository.toggleExtraMission(id, isDone)
        }
    }

    fun deleteExtraMission(id: Long) {
        viewModelScope.launch {
            repository.deleteExtraMission(id)
        }
    }

    // ---------------------------------------------------------
    // Focus Timer Engine (Wall-Clock Accurate)
    // ---------------------------------------------------------
    fun setTimerPreset(minutes: Int) {
        flushElapsedTimerSeconds()
        timerJob?.cancel()
        timerJob = null
        val presetSec = minutes.coerceAtLeast(1) * 60
        _timerState.value = FocusTimerState(
            presetSeconds = presetSec,
            secondsLeft = presetSec,
            isRunning = false,
            sessionDayIndex = null,
            statusMessage = "${DateUtils.toBnNum(minutes)} মিনিটের নতুন সেশন প্রস্তুত"
        )
    }

    fun toggleTimer() {
        val current = _timerState.value
        if (current.isRunning) {
            flushElapsedTimerSeconds()
            timerJob?.cancel()
            timerJob = null
            val latest = _timerState.value
            if (latest.isRunning) {
                _timerState.value = latest.copy(
                    isRunning = false,
                    statusMessage = "সেশন pause করা হয়েছে — Resume চাপলে আবার চলবে"
                )
            }
        } else {
            val activeDayIndex = uiState.value.routine.activeDaySpec.dayIndex
            val targetSessionDay = (current.sessionDayIndex ?: activeDayIndex)
                .coerceIn(0, Master154Routine.ALL_DAYS.lastIndex)
            val startSeconds = if (current.secondsLeft <= 0) current.presetSeconds else current.secondsLeft
            val now = System.currentTimeMillis()
            timerDeadlineMs = now + startSeconds * 1000L
            timerLastTickMs = now
            val daySpec = Master154Routine.ALL_DAYS[targetSessionDay]
            _timerState.value = current.copy(
                secondsLeft = startSeconds,
                isRunning = true,
                sessionDayIndex = targetSessionDay,
                statusMessage = "সময় লগ হচ্ছে: Day ${DateUtils.toBnNum(daySpec.dayNumber)} — ${daySpec.chapterTitle}"
            )
            timerJob?.cancel()
            timerJob = viewModelScope.launch {
                while (true) {
                    delay(500L)
                    tickTimerOnce()
                    if (!_timerState.value.isRunning) break
                }
            }
        }
    }

    fun resetTimer() {
        flushElapsedTimerSeconds()
        timerJob?.cancel()
        timerJob = null
        val defaultSec = 25 * 60
        _timerState.value = FocusTimerState(
            presetSeconds = defaultSec,
            secondsLeft = defaultSec,
            isRunning = false,
            sessionDayIndex = null,
            statusMessage = "নতুন ২৫ মিনিটের সেশন প্রস্তুত"
        )
    }

    private fun flushElapsedTimerSeconds(forceDbFlush: Boolean = true) {
        if (_timerState.value.isRunning) {
            tickTimerOnce(forceDbFlush = forceDbFlush)
        } else if (forceDbFlush) {
            flushPendingTimerToDb(detach = false)
        }
    }

    private fun flushPendingTimerToDb(detach: Boolean) {
        val secs = pendingTimerSeconds
        val dayIdx = pendingTimerDayIndex
        if (secs <= 0L || dayIdx == null) return
        pendingTimerSeconds = 0L
        if (detach) {
            CoroutineScope(Dispatchers.IO + NonCancellable).launch {
                repository.addStudySeconds(dayIdx, secs)
            }
        } else {
            viewModelScope.launch {
                repository.addStudySeconds(dayIdx, secs)
            }
        }
    }

    private fun tickTimerOnce(forceDbFlush: Boolean = false) {
        val state = _timerState.value
        if (!state.isRunning) return
        val now = System.currentTimeMillis()
        val elapsedWholeSeconds = ((now - timerLastTickMs) / 1000L).toInt()
        if (elapsedWholeSeconds > 0) {
            val validSeconds = minOf(elapsedWholeSeconds, state.secondsLeft)
            timerLastTickMs += elapsedWholeSeconds * 1000L
            val sessionDay = state.sessionDayIndex
            if (validSeconds > 0 && sessionDay != null) {
                pendingTimerDayIndex = sessionDay
                pendingTimerSeconds += validSeconds.toLong()
            }
        }
        val remaining = ceil((timerDeadlineMs - now) / 1000.0).toInt().coerceAtLeast(0)
        if (remaining <= 0) {
            timerJob?.cancel()
            timerJob = null
            flushPendingTimerToDb(detach = false)
            pendingTimerDayIndex = null
            _timerState.value = state.copy(
                secondsLeft = 0,
                isRunning = false,
                sessionDayIndex = null,
                statusMessage = "সেশন সম্পন্ন হয়েছে — ভালো কাজ!"
            )
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("ফোকাস সেশন সম্পন্ন হয়েছে! পড়ার সময় সেভ করা হয়েছে।"))
            }
        } else {
            if (forceDbFlush || pendingTimerSeconds >= 15L) {
                flushPendingTimerToDb(detach = false)
            }
            _timerState.value = state.copy(secondsLeft = remaining)
        }
    }

    override fun onCleared() {
        super.onCleared()
        if (_timerState.value.isRunning) {
            val now = System.currentTimeMillis()
            val elapsed = ((now - timerLastTickMs) / 1000L).coerceAtLeast(0L)
                .coerceAtMost(_timerState.value.secondsLeft.toLong())
            if (elapsed > 0L) {
                pendingTimerDayIndex = _timerState.value.sessionDayIndex
                pendingTimerSeconds += elapsed
            }
        }
        flushPendingTimerToDb(detach = true)
    }

    // ---------------------------------------------------------
    // Study Lab Actions (Weekly Goal, Revisions, Exams, Weak Topics)
    // ---------------------------------------------------------
    fun setWeeklyTargetHours(hours: Int) {
        viewModelScope.launch {
            val clamped = hours.coerceIn(1, 80)
            repository.setWeeklyTargetHours(clamped)
            _events.emit(UiEvent.ShowMessage("সাপ্তাহিক লক্ষ্য ${DateUtils.toBnNum(clamped)} ঘণ্টা সেভ হয়েছে।"))
        }
    }

    fun addManualStudyMinutes(minutes: Int) {
        viewModelScope.launch {
            if (minutes !in 1..600) {
                _events.emit(UiEvent.ShowMessage("১ থেকে ৬০০ মিনিটের মধ্যে সময় দাও।"))
                return@launch
            }
            val activeDay = uiState.value.routine.activeDaySpec.dayIndex
            repository.addStudySeconds(activeDay, minutes * 60L)
            _events.emit(UiEvent.ShowMessage("${DateUtils.toBnNum(minutes)} মিনিটের Study Log যোগ হয়েছে।"))
        }
    }

    fun addRevisionPlanForActiveDay() {
        viewModelScope.launch {
            val activeDay = uiState.value.routine.activeDaySpec.dayIndex
            val mode = uiState.value.revisionScheduleMode
            when (val res = repository.addRevisionPlanForDay(activeDay, scheduleMode = mode)) {
                is OperationResult.Success -> _events.emit(
                    UiEvent.ShowMessage(
                        if (mode == RevisionScheduleMode.AUTO_WEEKLY_7D) {
                            "\"${res.data}\"-এর ৭-দিনের Auto Revision শিডিউল যোগ হয়েছে।"
                        } else {
                            "\"${res.data}\"-এর ১-৩-৭-১৫-৩০ দিনের Revision Schedule যোগ হয়েছে।"
                        }
                    )
                )
                is OperationResult.Error -> _events.emit(UiEvent.ShowMessage(res.message))
            }
        }
    }

    fun completeRevisionTask(id: Long) {
        viewModelScope.launch {
            val mode = uiState.value.revisionScheduleMode
            val outcome = repository.completeRevisionTask(id, scheduleMode = mode)
            val msg = if (outcome?.nextCycleNumber != null) {
                "Revision সম্পন্ন! Cycle #${DateUtils.toBnNum(outcome.nextCycleNumber)} অটো শিডিউল হয়েছে (+৭ দিন)।"
            } else {
                "Revision complete হিসেবে সেভ হয়েছে।"
            }
            _events.emit(UiEvent.ShowMessage(msg))
        }
    }

    fun deleteRevisionTask(id: Long) {
        viewModelScope.launch {
            repository.deleteRevisionTask(id)
            _events.emit(UiEvent.ShowMessage("Revision task মুছে ফেলা হয়েছে।"))
        }
    }

    fun addExamResult(
        examName: String,
        subject: String,
        examDateEpochDay: Long,
        obtainedMarks: Double,
        totalMarks: Double,
        onDone: (String?) -> Unit
    ) {
        viewModelScope.launch {
            when (val res = repository.addExamResult(examName, subject, examDateEpochDay, obtainedMarks, totalMarks)) {
                is OperationResult.Success -> {
                    onDone(null)
                    _events.emit(UiEvent.ShowMessage("পরীক্ষার ফলাফল সেভ হয়েছে।"))
                }
                is OperationResult.Error -> onDone(res.message)
            }
        }
    }

    fun deleteExamResult(id: Long) {
        viewModelScope.launch {
            repository.deleteExamResult(id)
            _events.emit(UiEvent.ShowMessage("পরীক্ষার ফলাফল মুছে ফেলা হয়েছে।"))
        }
    }

    suspend fun exportExamResultsCsv(): String = repository.exportExamResultsCsv()

    suspend fun exportDailyStudyReportCsv(): String = repository.exportDailyStudyReportCsv()

    fun addWeakTopic(subject: String, topicTitle: String, problemNote: String, onDone: (String?) -> Unit) {
        viewModelScope.launch {
            when (val res = repository.addWeakTopic(subject, topicTitle, problemNote)) {
                is OperationResult.Success -> {
                    onDone(null)
                    _events.emit(UiEvent.ShowMessage("Weak Topic Notebook-এ সেভ হয়েছে।"))
                }
                is OperationResult.Error -> onDone(res.message)
            }
        }
    }

    fun toggleWeakTopic(id: Long, resolved: Boolean) {
        viewModelScope.launch {
            repository.toggleWeakTopic(id, resolved)
        }
    }

    fun deleteWeakTopic(id: Long) {
        viewModelScope.launch {
            repository.deleteWeakTopic(id)
            _events.emit(UiEvent.ShowMessage("টপিক মুছে ফেলা হয়েছে।"))
        }
    }

    // ---------------------------------------------------------
    // Preferences, Revision Schedule Mode, Reminders & Backup
    // ---------------------------------------------------------
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
        }
    }

    fun setRevisionScheduleMode(mode: RevisionScheduleMode) {
        viewModelScope.launch {
            preferences.setRevisionScheduleMode(mode)
            _events.emit(
                UiEvent.ShowMessage(
                    if (mode == RevisionScheduleMode.AUTO_WEEKLY_7D) {
                        "Auto 7-Day Weekly Revision চালু হয়েছে।"
                    } else {
                        "Classic 1-3-7-15-30 Day Spaced Revision চালু হয়েছে।"
                    }
                )
            )
        }
    }

    fun setRevisionReminder(enabled: Boolean, hour: Int? = null, minute: Int? = null) {
        viewModelScope.launch {
            val currentTime = uiState.value.revisionReminderTime
            val targetHour = (hour ?: currentTime.first).coerceIn(0, 23)
            val targetMinute = (minute ?: currentTime.second).coerceIn(0, 59)
            preferences.setRevisionReminderEnabled(enabled)
            if (hour != null || minute != null) {
                preferences.setRevisionReminderTime(targetHour, targetMinute)
            }
            val app = getApplication<Application>()
            if (enabled) {
                RevisionReminderScheduler.scheduleDailyReminder(app, targetHour, targetMinute)
                _events.emit(
                    UiEvent.ShowMessage(
                        String.format(
                            java.util.Locale.US,
                            "Daily Revision Reminder (%02d:%02d) সেট হয়েছে।",
                            targetHour,
                            targetMinute
                        )
                    )
                )
            } else {
                RevisionReminderScheduler.cancelDailyReminder(app)
                _events.emit(UiEvent.ShowMessage("Daily Revision Reminder বন্ধ করা হয়েছে।"))
            }
        }
    }

    fun sendTestRevisionNotification() {
        val app = getApplication<Application>()
        val intent = Intent(app, RevisionReminderReceiver::class.java).apply {
            action = RevisionReminderScheduler.ACTION_REVISION_ALARM
            putExtra(RevisionReminderScheduler.EXTRA_IS_TEST, true)
        }
        app.sendBroadcast(intent)
        viewModelScope.launch {
            _events.emit(UiEvent.ShowMessage("Test revision notification পাঠানো হয়েছে।"))
        }
    }

    // ---------------------------------------------------------
    // Distraction-Free Focus Watch (Unified Course Player & Playlist Curriculum)
    // ---------------------------------------------------------
    fun setSoundBoostPercent(percent: Int) {
        viewModelScope.launch {
            preferences.setSoundBoostPercent(percent.coerceIn(100, 200))
        }
    }

    fun addOnlineStudySeconds(seconds: Long) {
        if (seconds <= 0L) return
        viewModelScope.launch {
            repository.addOnlineStudySeconds(seconds)
        }
    }

    fun resetGeminiKeyVerification() {
        _geminiKeyVerification.value = GeminiKeyVerificationState.Idle
    }

    fun verifyAndSaveGeminiApiKey(rawKey: String, onVerified: () -> Unit = {}) {
        val cleaned = rawKey.trim()
        if (cleaned.isEmpty()) {
            viewModelScope.launch {
                preferences.setGeminiApiKey("")
                _geminiKeyVerification.value = GeminiKeyVerificationState.Idle
                dismissMentorError()
                _events.emit(UiEvent.ShowMessage("Personal API key cleared. Firebase AI default active."))
                onVerified()
            }
            return
        }
        viewModelScope.launch {
            _geminiKeyVerification.value = GeminiKeyVerificationState.Verifying
            when (val res = mentorService.verifyGeminiApiKeyAndModels(cleaned)) {
                is GeminiKeyVerificationResult.Valid -> {
                    preferences.setGeminiApiKey(cleaned)
                    _geminiKeyVerification.value = GeminiKeyVerificationState.Valid(
                        activeModel = res.activeModel,
                        availableModels = res.availableModels
                    )
                    dismissMentorError()
                    _events.emit(
                        UiEvent.ShowMessage("Gemini API key verified! Active model: ${res.activeModel}")
                    )
                    onVerified()
                }
                is GeminiKeyVerificationResult.InvalidKey -> {
                    _geminiKeyVerification.value = GeminiKeyVerificationState.Error(res.message)
                }
                is GeminiKeyVerificationResult.ProjectRestricted -> {
                    _geminiKeyVerification.value = GeminiKeyVerificationState.Error(res.message)
                }
                is GeminiKeyVerificationResult.ModelUnavailable -> {
                    _geminiKeyVerification.value = GeminiKeyVerificationState.Error(res.message)
                }
                is GeminiKeyVerificationResult.QuotaExceeded -> {
                    _geminiKeyVerification.value = GeminiKeyVerificationState.Error(res.message)
                }
                is GeminiKeyVerificationResult.NetworkError -> {
                    _geminiKeyVerification.value = GeminiKeyVerificationState.Error(res.message)
                }
            }
        }
    }

    fun setGeminiApiKey(apiKey: String) {
        viewModelScope.launch {
            val cleaned = apiKey.trim()
            preferences.setGeminiApiKey(cleaned)
            _geminiKeyVerification.value = GeminiKeyVerificationState.Idle
            _events.emit(
                UiEvent.ShowMessage(
                    if (cleaned.isNotEmpty()) {
                        "Personal Gemini API key saved! Anas Pir এখন সরাসরি চলবে।"
                    } else {
                        "Personal API key cleared. Default Cloud AI active."
                    }
                )
            )
        }
    }

    fun addStudyVideo(
        title: String,
        rawUrl: String,
        subjectLabel: String,
        onDone: (String?) -> Unit
    ) {
        viewModelScope.launch {
            when (val res = repository.addStudyVideo(title, rawUrl, subjectLabel)) {
                is OperationResult.Success -> {
                    val newId = res.data
                    onDone(null)
                    _events.emit(UiEvent.ShowMessage("\"${title.trim()}\" Focus Watch-এ যোগ হয়েছে!"))
                    if (YouTubeUrlParser.parse(rawUrl)?.isPlaylist == true) {
                        refreshPlaylistEpisodes(newId, silent = true)
                    }
                }
                is OperationResult.Error -> onDone(res.message)
            }
        }
    }

    fun refreshPlaylistEpisodes(courseId: Long, silent: Boolean = false) {
        viewModelScope.launch {
            _refreshingCourseId.value = courseId
            try {
                when (val res = repository.refreshPlaylistEpisodes(courseId)) {
                    is OperationResult.Success -> {
                        if (!silent) {
                            _events.emit(
                                UiEvent.ShowMessage("${DateUtils.toBnNum(res.data)}টি লেকচার প্লেলিস্ট থেকে লোড হয়েছে।")
                            )
                        }
                    }
                    is OperationResult.Error -> {
                        if (!silent) {
                            _events.emit(UiEvent.ShowMessage(res.message))
                        }
                    }
                }
            } finally {
                if (_refreshingCourseId.value == courseId) {
                    _refreshingCourseId.value = null
                }
            }
        }
    }

    fun togglePlaylistEpisodeWatched(episodeId: Long, watched: Boolean) {
        viewModelScope.launch {
            repository.togglePlaylistEpisodeWatched(episodeId, watched)
        }
    }

    fun markPlaylistEpisodePlayed(courseId: Long, videoId: String) {
        viewModelScope.launch {
            repository.markPlaylistEpisodePlayed(courseId, videoId)
        }
    }

    fun toggleStudyVideoWatched(id: Long, watched: Boolean) {
        viewModelScope.launch {
            repository.toggleStudyVideoWatched(id, watched)
        }
    }

    fun deleteStudyVideo(id: Long) {
        viewModelScope.launch {
            repository.deleteStudyVideo(id)
            _events.emit(UiEvent.ShowMessage("Saved class removed."))
        }
    }

    suspend fun exportBackupJson(): String = repository.exportBackupJson()

    fun validateBackupJson(json: String): OperationResult<BackupPayload> =
        repository.validateBackupJson(json)

    fun restoreFromPayload(payload: BackupPayload, onDone: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            when (val res = repository.restoreFromBackup(payload)) {
                is OperationResult.Success -> {
                    val msg = "Restored ${payload.subjects.size} subjects, ${payload.totalChaptersCount} chapters, ${payload.missions.size} missions."
                    onDone(true, msg)
                    _events.emit(UiEvent.ShowMessage(msg))
                }
                is OperationResult.Error -> onDone(false, res.message)
            }
        }
    }

    fun resetToDefaultSyllabus() {
        viewModelScope.launch {
            repository.resetToDefaultSyllabus(preserveDeadline = true)
            _events.emit(UiEvent.ShowMessage("Syllabus reset to default HSC Science chapters."))
        }
    }

    // ---------------------------------------------------------
    // Google Sign-In & Offline-First Firestore Sync
    // ---------------------------------------------------------
    fun attemptAutoGoogleSignIn(context: Context) {
        if (attemptedAutoSignIn) return
        attemptedAutoSignIn = true
        runCatching {
            authManager.attemptAutoSignIn(
                context = context,
                scope = viewModelScope,
                onAuthSuccess = { account ->
                    _cloudSyncState.value = _cloudSyncState.value.copy(
                        userUid = account.uid,
                        userEmail = account.email,
                        userDisplayName = account.displayName,
                        isSigningIn = false,
                        syncError = null
                    )
                    syncWithCloudNow(forcePullMerge = true, showToast = false)
                },
                onUnauthenticated = {
                    _cloudSyncState.value = _cloudSyncState.value.copy(isSigningIn = false)
                }
            )
        }
    }

    fun signInWithGoogle(context: Context) {
        if (_cloudSyncState.value.isSigningIn) return
        _cloudSyncState.value = _cloudSyncState.value.copy(isSigningIn = true, syncError = null)
        authManager.onGoogleSignInClicked(
            context = context,
            scope = viewModelScope,
            onAuthSuccess = { account ->
                _cloudSyncState.value = _cloudSyncState.value.copy(
                    userUid = account.uid,
                    userEmail = account.email,
                    userDisplayName = account.displayName,
                    isSigningIn = false,
                    syncError = null
                )
                syncWithCloudNow(forcePullMerge = true, showToast = true)
            },
            onAuthError = { message ->
                _cloudSyncState.value = _cloudSyncState.value.copy(
                    isSigningIn = false,
                    syncError = message
                )
                viewModelScope.launch {
                    _events.emit(UiEvent.ShowMessage(message))
                }
            },
            onAuthCancelled = {
                _cloudSyncState.value = _cloudSyncState.value.copy(isSigningIn = false)
            }
        )
    }

    fun signOutFromGoogle(context: Context) {
        authManager.signOut(
            context = context,
            scope = viewModelScope,
            beforeFirebaseSignOut = {
                if (_cloudSyncState.value.isSignedIn) {
                    runCatching { firestoreSyncRepository.syncBidirectional(repository, forcePullMerge = false) }
                }
                firestoreSyncRepository.resetSessionCache()
            },
            onSignOutComplete = {
                _cloudSyncState.value = _cloudSyncState.value.copy(
                    userUid = null,
                    userEmail = null,
                    userDisplayName = null,
                    isSigningIn = false,
                    isSyncing = false,
                    syncError = null
                )
                viewModelScope.launch {
                    _events.emit(UiEvent.ShowMessage("Signed out from Google cloud sync."))
                }
            }
        )
    }

    fun syncWithCloudNow(forcePullMerge: Boolean = true, showToast: Boolean = true) {
        if (!_cloudSyncState.value.isSignedIn) return
        if (syncJob?.isActive == true) return
        syncJob = viewModelScope.launch {
            _cloudSyncState.value = _cloudSyncState.value.copy(isSyncing = true, syncError = null)
            val result = firestoreSyncRepository.syncBidirectional(
                studyRepository = repository,
                forcePullMerge = forcePullMerge
            )
            result.onSuccess { outcome ->
                preferences.setLastCloudSyncAt(outcome.syncedAtMs)
                _cloudSyncState.value = _cloudSyncState.value.copy(
                    isSyncing = false,
                    lastSyncAtMs = outcome.syncedAtMs,
                    syncError = null
                )
                if (showToast) {
                    _events.emit(UiEvent.ShowMessage("Cloud sync completed."))
                }
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Cloud sync failed."
                _cloudSyncState.value = _cloudSyncState.value.copy(
                    isSyncing = false,
                    syncError = msg
                )
                if (showToast) {
                    _events.emit(UiEvent.ShowMessage("Sync failed: $msg"))
                }
            }
        }
    }

    // ---------------------------------------------------------
    // Anas Pir AI Accountability Mentor (Multi-Turn + Memory)
    // ---------------------------------------------------------
    private var lastFailedMentorPrompt: String? = null
    private var lastFailedMentorBitmap: Bitmap? = null

    fun createNewMentorChat() {
        mentorJob?.cancel()
        mentorJob = null
        lastFailedMentorPrompt = null
        lastFailedMentorBitmap = null
        _mentorUiState.value = MentorUiState.Idle
        viewModelScope.launch {
            val newId = repository.createMentorConversation("New Chat")
            preferences.setActiveMentorConversationId(newId)
        }
    }

    fun selectMentorConversation(conversationId: Long) {
        if (conversationId <= 0L) return
        mentorJob?.cancel()
        mentorJob = null
        lastFailedMentorPrompt = null
        lastFailedMentorBitmap = null
        _mentorUiState.value = MentorUiState.Idle
        viewModelScope.launch {
            preferences.setActiveMentorConversationId(conversationId)
        }
    }

    fun deleteMentorConversation(conversationId: Long) {
        viewModelScope.launch {
            val wasActive = activeConversationId.value == conversationId
            repository.deleteMentorConversation(conversationId)
            if (wasActive) {
                val remaining = repository.getOrCreateActiveConversation(null)
                preferences.setActiveMentorConversationId(remaining.id)
            }
            _events.emit(UiEvent.ShowMessage("Conversation deleted."))
        }
    }

    fun addManualMentorMemory(category: MemoryCategory, content: String) {
        val clean = content.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val key = "manual_${category.name.lowercase()}_${clean.lowercase().hashCode().toUInt()}"
            repository.upsertMentorMemory(
                category = category,
                memoryKey = key,
                content = clean,
                importance = 5,
                sourceConversationId = activeConversationId.value.takeIf { it > 0L }
            )
            _events.emit(UiEvent.ShowMessage("Memory saved for Anas Pir."))
        }
    }

    fun deleteMentorMemory(id: Long) {
        viewModelScope.launch {
            repository.deleteMentorMemory(id)
            _events.emit(UiEvent.ShowMessage("Memory removed."))
        }
    }

    fun requestAutoRealityCheck() {
        sendMentorMessage(
            rawPrompt = "আমার লাইভ অ্যাপের প্রোগ্রেস ডেটা দেখে এখনই একটা ব্রুটাল রিয়ালিটি চেক দাও। কোনো মজা বা দয়া না—সরাসরি আসল অবস্থাটা মুখে বলে দাও আর নেক্সট কী করব অর্ডার দাও।"
        )
    }

    fun retryLastMentorMessage() {
        val prompt = lastFailedMentorPrompt
        val bitmap = lastFailedMentorBitmap
        if (prompt == null && bitmap == null) {
            requestAutoRealityCheck()
        } else {
            sendMentorMessage(
                rawPrompt = prompt.orEmpty(),
                attachedBitmap = bitmap,
                isRetry = true
            )
        }
    }

    fun sendMentorMessage(
        rawPrompt: String,
        attachedBitmap: Bitmap? = null,
        isRetry: Boolean = false
    ) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() && attachedBitmap == null) return
        val effectivePrompt = if (prompt.isNotEmpty()) prompt else "এই ছবিটা দেখে সমস্যাটা সমাধান করে দাও এবং পড়া নিয়ে কড়া নির্দেশ দাও।"

        if (_mentorUiState.value is MentorUiState.Loading || _mentorUiState.value is MentorUiState.Streaming) {
            return
        }

        lastFailedMentorPrompt = effectivePrompt
        lastFailedMentorBitmap = attachedBitmap

        mentorJob?.cancel()
        mentorJob = viewModelScope.launch {
            _mentorUiState.value = MentorUiState.Loading
            var lastStreamedText = ""
            try {
                val conv = repository.getOrCreateActiveConversation(
                    preferredId = activeConversationId.value.takeIf { it > 0L }
                )
                preferences.setActiveMentorConversationId(conv.id)

                val allHistory = repository.getMessagesForConversation(conv.id)
                val lastMessage = allHistory.lastOrNull()
                val alreadyPersistedRetryTurn = isRetry &&
                    lastMessage != null &&
                    lastMessage.isFromUser &&
                    lastMessage.text == effectivePrompt

                val priorHistory = if (alreadyPersistedRetryTurn) {
                    allHistory.dropLast(1)
                } else {
                    allHistory
                }

                if (!alreadyPersistedRetryTurn) {
                    repository.addMentorMessage(
                        conversationId = conv.id,
                        isFromUser = true,
                        text = effectivePrompt,
                        hasImage = attachedBitmap != null
                    )
                    repository.updateConversationTitleIfDefault(conv.id, effectivePrompt)
                }

                val memories = repository.getAllMentorMemories()
                val snapshotState = uiState.value
                mentorService.streamMentorReply(
                    priorMessages = priorHistory,
                    userPrompt = effectivePrompt,
                    attachedBitmap = attachedBitmap,
                    uiState = snapshotState,
                    userApiKey = snapshotState.userGeminiApiKey,
                    memories = memories,
                    conversationSummary = conv.summary
                ).collect { fullTextSoFar ->
                    lastStreamedText = fullTextSoFar
                    _mentorUiState.value = MentorUiState.Streaming(fullTextSoFar)
                }

                if (lastStreamedText.isNotBlank()) {
                    repository.addMentorMessage(
                        conversationId = conv.id,
                        isFromUser = false,
                        text = lastStreamedText
                    )
                    val extracted = MentorMemoryManager.extractCandidateMemories(
                        userPrompt = effectivePrompt,
                        assistantReply = lastStreamedText
                    )
                    extracted.forEach { cand ->
                        repository.upsertMentorMemory(
                            category = cand.category,
                            memoryKey = cand.memoryKey,
                            content = cand.content,
                            importance = cand.importance,
                            sourceConversationId = conv.id
                        )
                    }
                    val updatedMessages = repository.getMessagesForConversation(conv.id)
                    MentorMemoryManager.buildRollingSummaryIfNeeded(
                        existingSummary = conv.summary,
                        allMessages = updatedMessages,
                        lastSummarizedCount = conv.messageCountAtSummary
                    )?.let { (newSummary, countAtSummary) ->
                        repository.updateConversationSummary(conv.id, newSummary, countAtSummary)
                    }
                    lastFailedMentorPrompt = null
                    lastFailedMentorBitmap = null
                    _mentorUiState.value = MentorUiState.Idle
                } else {
                    _mentorUiState.value = MentorUiState.Error("Anas Pir returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Anas Pir streaming timed out", e)
                if (lastStreamedText.isNotBlank()) {
                    val conv = repository.getOrCreateActiveConversation(activeConversationId.value.takeIf { it > 0L })
                    repository.addMentorMessage(conversationId = conv.id, isFromUser = false, text = lastStreamedText)
                    lastFailedMentorPrompt = null
                    lastFailedMentorBitmap = null
                }
                _mentorUiState.value = MentorUiState.Error(
                    "Response timed out. Check your internet connection and tap Retry."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Anas Pir AI call failed", e)
                _mentorUiState.value = MentorUiState.Error(
                    e.localizedMessage ?: "Failed to connect to Anas Pir AI."
                )
            }
        }
    }

    fun dismissMentorError() {
        if (_mentorUiState.value is MentorUiState.Error) {
            _mentorUiState.value = MentorUiState.Idle
        }
    }

    fun clearMentorChat() {
        mentorJob?.cancel()
        mentorJob = null
        lastFailedMentorPrompt = null
        lastFailedMentorBitmap = null
        _mentorUiState.value = MentorUiState.Idle
        viewModelScope.launch {
            val activeId = activeConversationId.value
            if (activeId > 0L) {
                repository.clearConversationMessages(activeId)
            } else {
                repository.clearMentorMessages()
            }
            _events.emit(UiEvent.ShowMessage("Anas Pir chat history cleared."))
        }
    }
}

