package com.michaelsam94.voiceflow.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.michaelsam94.voiceflow.ai.DraftEvent
import com.michaelsam94.voiceflow.ai.DraftExpense
import com.michaelsam94.voiceflow.ai.DraftTask
import com.michaelsam94.voiceflow.ai.ExtractionResult
import com.michaelsam94.voiceflow.ai.NanoCapabilityStatus
import com.michaelsam94.voiceflow.ai.OnDeviceNanoClient
import com.michaelsam94.voiceflow.ai.RouterOutcome
import com.michaelsam94.voiceflow.ai.SmartHybridAiRouter
import com.michaelsam94.voiceflow.audio.AudioPlaybackState
import com.michaelsam94.voiceflow.audio.AudioPlayerController
import com.michaelsam94.voiceflow.audio.CaptureInputType
import com.michaelsam94.voiceflow.audio.VoiceCaptureManager
import com.michaelsam94.voiceflow.audio.VoiceCaptureState
import com.michaelsam94.voiceflow.data.local.AiEngineUsed
import com.michaelsam94.voiceflow.data.local.AppDatabase
import com.michaelsam94.voiceflow.data.local.CalendarEventEntity
import com.michaelsam94.voiceflow.data.local.ExpenseEntity
import com.michaelsam94.voiceflow.data.local.NoteMode
import com.michaelsam94.voiceflow.data.local.NotebookRepository
import com.michaelsam94.voiceflow.data.local.RouterPreferencesRepository
import com.michaelsam94.voiceflow.data.local.RouterSettings
import com.michaelsam94.voiceflow.data.local.RoutingMode
import com.michaelsam94.voiceflow.data.local.TaskEntity
import com.michaelsam94.voiceflow.data.local.TaskPriority
import com.michaelsam94.voiceflow.data.local.VoiceNoteEntity
import com.michaelsam94.voiceflow.data.local.VoiceNoteWithItems
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class NoteFilter(val label: String) {
    ALL("All"),
    QUICK_LOG("Logs"),
    MEETING_SUMMARY("Meetings")
}

data class ReviewDraft(
    val mode: NoteMode,
    val title: String,
    val transcript: String,
    val audioFilePath: String?,
    val durationMs: Long,
    val overview: String,
    val bullets: List<String>,
    val decisions: List<String>,
    val tags: List<String>,
    val expenses: List<DraftExpense>,
    val tasks: List<DraftTask>,
    val events: List<DraftEvent>,
    val engineUsed: AiEngineUsed
)

sealed interface CapturePipelineUiState {
    data object Idle : CapturePipelineUiState
    data class Processing(val statusMessage: String) : CapturePipelineUiState
    data class Review(val draft: ReviewDraft) : CapturePipelineUiState
    data class BlockedOffline(
        val reason: String,
        val canDownloadNano: Boolean,
        val transcript: String,
        val audioFilePath: String?,
        val durationMs: Long,
        val mode: NoteMode
    ) : CapturePipelineUiState

    data class Error(
        val message: String,
        val transcript: String,
        val audioFilePath: String?,
        val durationMs: Long,
        val mode: NoteMode
    ) : CapturePipelineUiState
}

class InkVoiceViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val repository = NotebookRepository(database.inkVoiceDao())
    private val prefsRepository = RouterPreferencesRepository(application)
    private val nanoClient = OnDeviceNanoClient()
    private val aiRouter = SmartHybridAiRouter(application, nanoClient)
    private val captureManager = VoiceCaptureManager(application, viewModelScope)
    private val audioPlayer = AudioPlayerController(viewModelScope)

    val routerSettings: StateFlow<RouterSettings> = prefsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RouterSettings())

    private val _nanoStatus = MutableStateFlow<NanoCapabilityStatus>(NanoCapabilityStatus.Checking)
    val nanoStatus: StateFlow<NanoCapabilityStatus> = _nanoStatus.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _noteFilter = MutableStateFlow(NoteFilter.ALL)
    val noteFilter: StateFlow<NoteFilter> = _noteFilter.asStateFlow()

    val allNotes: StateFlow<List<VoiceNoteWithItems>> = repository.allNotesWithItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredNotes: StateFlow<List<VoiceNoteWithItems>> = combine(
        allNotes,
        _searchQuery,
        _noteFilter
    ) { notes, query, filter ->
        val trimmed = query.trim().lowercase()
        notes.filter { item ->
            val modeMatch = when (filter) {
                NoteFilter.ALL -> true
                NoteFilter.QUICK_LOG -> item.note.mode == NoteMode.QUICK_LOG
                NoteFilter.MEETING_SUMMARY -> item.note.mode == NoteMode.MEETING_SUMMARY
            }
            val textMatch = trimmed.isBlank() ||
                item.note.title.lowercase().contains(trimmed) ||
                item.note.transcript.lowercase().contains(trimmed) ||
                item.note.summaryOverview.lowercase().contains(trimmed) ||
                item.expenses.any { it.merchantOrDescription.lowercase().contains(trimmed) } ||
                item.tasks.any { it.title.lowercase().contains(trimmed) }
            modeMatch && textMatch
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expenses: StateFlow<List<ExpenseEntity>> = repository.allExpenses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tasks: StateFlow<List<TaskEntity>> = repository.allTasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val events: StateFlow<List<CalendarEventEntity>> = repository.allEvents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val captureState: StateFlow<VoiceCaptureState> = captureManager.state
    val playbackState: StateFlow<AudioPlaybackState> = audioPlayer.state

    private val _captureMode = MutableStateFlow(NoteMode.QUICK_LOG)
    val captureMode: StateFlow<NoteMode> = _captureMode.asStateFlow()

    private val _captureInputType = MutableStateFlow(CaptureInputType.LIVE_DICTATION)
    val captureInputType: StateFlow<CaptureInputType> = _captureInputType.asStateFlow()

    private val _pipelineState = MutableStateFlow<CapturePipelineUiState>(CapturePipelineUiState.Idle)
    val pipelineState: StateFlow<CapturePipelineUiState> = _pipelineState.asStateFlow()

    private val _isReprocessingNote = MutableStateFlow(false)
    val isReprocessingNote: StateFlow<Boolean> = _isReprocessingNote.asStateFlow()

    private val _transientMessage = MutableStateFlow<String?>(null)
    val transientMessage: StateFlow<String?> = _transientMessage.asStateFlow()

    init {
        refreshNanoCapability()
    }

    fun refreshNanoCapability() {
        viewModelScope.launch {
            _nanoStatus.value = NanoCapabilityStatus.Checking
            _nanoStatus.value = nanoClient.checkCapability()
        }
    }

    fun downloadGeminiNano() {
        viewModelScope.launch {
            nanoClient.downloadNanoModel().collect { status ->
                _nanoStatus.value = status
                if (status is NanoCapabilityStatus.Available) {
                    _transientMessage.value = "On-device Gemini Nano is ready."
                }
            }
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setNoteFilter(filter: NoteFilter) {
        _noteFilter.value = filter
    }

    fun setCaptureMode(mode: NoteMode) {
        _captureMode.value = mode
    }

    fun setCaptureInputType(type: CaptureInputType) {
        if (captureState.value.isRecording) {
            captureManager.stopCapture()
        }
        _captureInputType.value = type
    }

    fun startVoiceCapture() {
        val mode = _captureMode.value
        val existingText = captureState.value.combinedTranscript
        when (_captureInputType.value) {
            CaptureInputType.LIVE_DICTATION -> {
                captureManager.startDictation(
                    preferOffline = routerSettings.value.preferOfflineSpeech,
                    continuous = mode == NoteMode.MEETING_SUMMARY,
                    initialText = existingText
                )
            }
            CaptureInputType.AUDIO_TAPE -> {
                captureManager.startAudioTapeRecording(initialText = existingText)
            }
        }
    }

    fun stopVoiceCapture() {
        captureManager.stopCapture()
    }

    fun updateTranscriptText(text: String) {
        captureManager.updateManualText(text)
    }

    fun prefillSamplePrompt(mode: NoteMode, text: String) {
        captureManager.clearSession()
        _captureMode.value = mode
        _captureInputType.value = CaptureInputType.LIVE_DICTATION
        captureManager.updateManualText(text)
        _pipelineState.value = CapturePipelineUiState.Idle
    }

    fun resetCaptureSession() {
        captureManager.clearSession()
        _pipelineState.value = CapturePipelineUiState.Idle
    }

    fun processCurrentCapture() {
        val snapshot = if (captureState.value.isRecording) {
            captureManager.stopCapture()
        } else {
            captureState.value
        }
        val transcript = snapshot.combinedTranscript.trim()
        val audioPath = snapshot.activeAudioPath
        val duration = snapshot.elapsedMs
        val mode = _captureMode.value

        if (transcript.isBlank() && audioPath.isNullOrBlank()) {
            _pipelineState.value = CapturePipelineUiState.Error(
                message = "Speak or type a note first before structuring.",
                transcript = transcript,
                audioFilePath = audioPath,
                durationMs = duration,
                mode = mode
            )
            return
        }

        viewModelScope.launch {
            _pipelineState.value = CapturePipelineUiState.Processing("Preparing Smart Hybrid Router…")
            when (
                val outcome = aiRouter.processVoiceNote(
                    transcript = transcript,
                    audioFilePath = audioPath,
                    mode = mode,
                    settings = routerSettings.value,
                    onStatusUpdate = { status ->
                        _pipelineState.value = CapturePipelineUiState.Processing(status)
                    }
                )
            ) {
                is RouterOutcome.Success -> {
                    val res: ExtractionResult = outcome.result
                    _pipelineState.value = CapturePipelineUiState.Review(
                        ReviewDraft(
                            mode = mode,
                            title = res.title,
                            transcript = res.transcript,
                            audioFilePath = audioPath,
                            durationMs = duration,
                            overview = res.overview,
                            bullets = res.bullets,
                            decisions = res.decisions,
                            tags = res.tags,
                            expenses = res.expenses,
                            tasks = res.tasks,
                            events = res.events,
                            engineUsed = res.engineUsed
                        )
                    )
                }
                is RouterOutcome.BlockedOfflineOnly -> {
                    _pipelineState.value = CapturePipelineUiState.BlockedOffline(
                        reason = outcome.reason,
                        canDownloadNano = outcome.canDownloadNano,
                        transcript = transcript,
                        audioFilePath = audioPath,
                        durationMs = duration,
                        mode = mode
                    )
                }
                is RouterOutcome.Failure -> {
                    _pipelineState.value = CapturePipelineUiState.Error(
                        message = outcome.message,
                        transcript = transcript,
                        audioFilePath = audioPath,
                        durationMs = duration,
                        mode = mode
                    )
                }
            }
        }
    }

    fun switchToHybridAndRetry() {
        viewModelScope.launch {
            prefsRepository.setRoutingMode(RoutingMode.HYBRID_LOCAL_FIRST)
            processCurrentCapture()
        }
    }

    fun updateDraft(transform: (ReviewDraft) -> ReviewDraft) {
        val current = _pipelineState.value as? CapturePipelineUiState.Review ?: return
        _pipelineState.value = CapturePipelineUiState.Review(transform(current.draft))
    }

    fun saveReviewedDraft(onSaved: (Long) -> Unit) {
        val current = _pipelineState.value as? CapturePipelineUiState.Review ?: return
        val draft = current.draft
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val note = VoiceNoteEntity(
                title = draft.title.ifBlank { "Voice Note" },
                mode = draft.mode,
                transcript = draft.transcript,
                audioFilePath = draft.audioFilePath,
                durationMs = draft.durationMs,
                createdAt = now,
                aiEngineUsed = draft.engineUsed,
                summaryOverview = draft.overview,
                summaryBulletsJson = NotebookRepository.encodeStringList(draft.bullets),
                decisionsJson = NotebookRepository.encodeStringList(draft.decisions),
                tagsJson = NotebookRepository.encodeStringList(draft.tags)
            )
            val noteId = repository.saveNoteWithItems(
                note = note,
                expenses = draft.expenses.map {
                    ExpenseEntity(
                        amount = it.amount,
                        currency = it.currency,
                        category = it.category,
                        merchantOrDescription = it.merchantOrDescription,
                        incurredAt = now
                    )
                },
                tasks = draft.tasks.map {
                    TaskEntity(
                        title = it.title,
                        dueDateLabel = it.dueDateLabel,
                        priority = it.priority,
                        createdAt = now
                    )
                },
                events = draft.events.map {
                    CalendarEventEntity(
                        title = it.title,
                        dateTimeLabel = it.dateTimeLabel,
                        participants = it.participants,
                        locationOrNotes = it.locationOrNotes,
                        createdAt = now
                    )
                }
            )
            resetCaptureSession()
            _transientMessage.value = "Saved to local notebook."
            onSaved(noteId)
        }
    }

    fun saveRawNoteLocally(
        transcript: String,
        audioFilePath: String?,
        durationMs: Long,
        mode: NoteMode,
        onSaved: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val cleanText = transcript.trim()
            val fallbackTitle = cleanText.split(Regex("\\s+")).take(6).joinToString(" ")
                .ifBlank { "Audio Recording" }
            val note = VoiceNoteEntity(
                title = fallbackTitle,
                mode = mode,
                transcript = cleanText,
                audioFilePath = audioFilePath,
                durationMs = durationMs,
                createdAt = System.currentTimeMillis(),
                aiEngineUsed = AiEngineUsed.UNPROCESSED
            )
            val noteId = repository.saveNoteWithItems(note, emptyList(), emptyList(), emptyList())
            resetCaptureSession()
            _transientMessage.value = "Raw note saved locally."
            onSaved(noteId)
        }
    }

    fun reprocessSavedNote(noteId: Long) {
        viewModelScope.launch {
            val existing = repository.getNoteWithItemsOnce(noteId) ?: return@launch
            _isReprocessingNote.value = true
            when (
                val outcome = aiRouter.processVoiceNote(
                    transcript = existing.note.transcript,
                    audioFilePath = existing.note.audioFilePath,
                    mode = existing.note.mode,
                    settings = routerSettings.value,
                    onStatusUpdate = {}
                )
            ) {
                is RouterOutcome.Success -> {
                    val res = outcome.result
                    val updatedNote = existing.note.copy(
                        title = res.title,
                        transcript = res.transcript,
                        aiEngineUsed = res.engineUsed,
                        summaryOverview = res.overview,
                        summaryBulletsJson = NotebookRepository.encodeStringList(res.bullets),
                        decisionsJson = NotebookRepository.encodeStringList(res.decisions),
                        tagsJson = NotebookRepository.encodeStringList(res.tags)
                    )
                    val now = System.currentTimeMillis()
                    repository.replaceNoteExtraction(
                        note = updatedNote,
                        expenses = res.expenses.map {
                            ExpenseEntity(
                                amount = it.amount,
                                currency = it.currency,
                                category = it.category,
                                merchantOrDescription = it.merchantOrDescription,
                                incurredAt = existing.note.createdAt
                            )
                        },
                        tasks = res.tasks.map {
                            TaskEntity(
                                title = it.title,
                                dueDateLabel = it.dueDateLabel,
                                priority = it.priority,
                                createdAt = now
                            )
                        },
                        events = res.events.map {
                            CalendarEventEntity(
                                title = it.title,
                                dateTimeLabel = it.dateTimeLabel,
                                participants = it.participants,
                                locationOrNotes = it.locationOrNotes,
                                createdAt = now
                            )
                        }
                    )
                    _transientMessage.value = "Structured with ${res.engineUsed.displayLabel}."
                }
                is RouterOutcome.BlockedOfflineOnly -> {
                    _transientMessage.value = outcome.reason
                }
                is RouterOutcome.Failure -> {
                    _transientMessage.value = outcome.message
                }
            }
            _isReprocessingNote.value = false
        }
    }

    fun getNoteWithItemsFlow(noteId: Long): Flow<VoiceNoteWithItems?> =
        repository.getNoteWithItems(noteId)

    fun deleteNote(note: VoiceNoteEntity, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            if (playbackState.value.activePath == note.audioFilePath) {
                audioPlayer.stop()
            }
            repository.deleteNote(note)
            _transientMessage.value = "Note deleted."
            onDeleted()
        }
    }

    fun toggleAudioPlayback(filePath: String) = audioPlayer.togglePlayPause(filePath)
    fun seekAudio(positionMs: Int) = audioPlayer.seekTo(positionMs)

    fun toggleTaskCompleted(task: TaskEntity) {
        viewModelScope.launch {
            repository.toggleTask(task.id, !task.isCompleted)
        }
    }

    fun addManualTask(title: String, dueLabel: String, priority: TaskPriority) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.addTask(
                TaskEntity(
                    title = title.trim(),
                    dueDateLabel = dueLabel.trim(),
                    priority = priority
                )
            )
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch { repository.deleteTask(taskId) }
    }

    fun addManualExpense(amount: Double, currency: String, category: String, description: String) {
        if (amount <= 0.0 || description.isBlank()) return
        viewModelScope.launch {
            repository.addExpense(
                ExpenseEntity(
                    amount = amount,
                    currency = currency.ifBlank { routerSettings.value.defaultCurrency },
                    category = category,
                    merchantOrDescription = description.trim()
                )
            )
        }
    }

    fun deleteExpense(expenseId: Long) {
        viewModelScope.launch { repository.deleteExpense(expenseId) }
    }

    fun addManualEvent(title: String, dateTimeLabel: String, participants: String, notes: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.addEvent(
                CalendarEventEntity(
                    title = title.trim(),
                    dateTimeLabel = dateTimeLabel.ifBlank { "Upcoming" },
                    participants = participants.trim(),
                    locationOrNotes = notes.trim()
                )
            )
        }
    }

    fun deleteEvent(eventId: Long) {
        viewModelScope.launch { repository.deleteEvent(eventId) }
    }

    fun setRoutingMode(mode: RoutingMode) {
        viewModelScope.launch { prefsRepository.setRoutingMode(mode) }
    }

    fun setPreferOfflineSpeech(preferOffline: Boolean) {
        viewModelScope.launch { prefsRepository.setPreferOfflineSpeech(preferOffline) }
    }

    fun setDefaultCurrency(currency: String) {
        viewModelScope.launch { prefsRepository.setDefaultCurrency(currency) }
    }

    fun clearTransientMessage() {
        _transientMessage.value = null
    }

    fun buildFullNotebookMarkdown(): String {
        val list = allNotes.value
        if (list.isEmpty()) return "VoiceFlow Notebook (Empty)"
        return list.joinToString("\n\n---\n\n") { NotebookRepository.formatNoteAsMarkdown(it) }
    }

    override fun onCleared() {
        super.onCleared()
        nanoClient.close()
        captureManager.stopAll()
        audioPlayer.stop()
    }
}
