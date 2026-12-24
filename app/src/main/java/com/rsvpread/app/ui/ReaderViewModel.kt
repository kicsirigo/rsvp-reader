package com.rsvpread.app.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.rsvpread.app.data.AndroidDocumentImporter
import com.rsvpread.app.data.DataStoreReaderPreferencesRepository
import com.rsvpread.app.data.DocumentImporter
import com.rsvpread.app.data.DocumentLibraryRepository
import com.rsvpread.app.data.FileDocumentLibraryRepository
import com.rsvpread.app.data.ReaderFontSize
import com.rsvpread.app.data.ReaderPreferencesRepository
import com.rsvpread.app.data.ReaderThemeStyle
import com.rsvpread.app.data.TrainingPace
import com.rsvpread.app.domain.DocumentImportException
import com.rsvpread.app.domain.DocumentSection
import com.rsvpread.app.domain.DocumentSourceType
import com.rsvpread.app.domain.ImportErrorKind
import com.rsvpread.app.domain.RsvpTokenizer
import com.rsvpread.app.domain.StoredDocument
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.roundToInt

class ReaderViewModel(
    private val preferencesRepository: ReaderPreferencesRepository,
    initialSampleText: String,
    private val delayProvider: suspend (Long) -> Unit = { delay(it) },
    private val libraryRepository: DocumentLibraryRepository? = null,
    private val documentImporter: DocumentImporter? = null,
    private val defaultPastedTitle: String = "Pasted text",
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ReaderUiState(
            tokens = RsvpTokenizer.tokenize(initialSampleText),
            documentSourceType = DocumentSourceType.SAMPLE
        )
    )
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    private var playbackJob: Job? = null
    private var hasExplicitlyLoadedDocument = false
    private var trainingWordsInBlock = 0
    private var pendingTrainingStepUp = false
    private var trainingWordsSincePending = 0

    init {
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                _uiState.update { state ->
                    state.copy(
                        wpm = prefs.wpm.coerceIn(MIN_WPM, MAX_WPM),
                        warmupEnabled = prefs.warmupEnabled,
                        themeStyle = prefs.themeStyle,
                        pureAmoled = prefs.pureAmoled,
                        fontSize = prefs.fontSize,
                        trainingEnabled = prefs.trainingEnabled,
                        trainingTargetWpm = prefs.trainingTargetWpm.coerceIn(
                            MIN_TRAINING_TARGET_WPM,
                            MAX_TRAINING_TARGET_WPM
                        ),
                        trainingPace = prefs.trainingPace,
                        trainingCurrentWpm = if (prefs.trainingEnabled) state.trainingCurrentWpm else null
                    )
                }
            }
        }

        if (libraryRepository != null) {
            viewModelScope.launch {
                val recent = libraryRepository.loadRecentSummaries()
                val lastDoc = libraryRepository.loadLastActiveDocument()
                if (lastDoc != null && !hasExplicitlyLoadedDocument) {
                    val tokens = withContext(computeDispatcher) {
                        RsvpTokenizer.tokenize(lastDoc.text)
                    }
                    if (!hasExplicitlyLoadedDocument && tokens.isNotEmpty()) {
                        val clampedIndex = lastDoc.currentIndex.coerceIn(0, tokens.lastIndex)
                        _uiState.update { state ->
                            state.copy(
                                tokens = tokens,
                                currentIndex = clampedIndex,
                                documentId = lastDoc.id,
                                documentTitle = lastDoc.title,
                                documentSourceType = lastDoc.sourceType,
                                sections = lastDoc.sections,
                                recentDocuments = recent
                            )
                        }
                        return@launch
                    }
                }
                _uiState.update { it.copy(recentDocuments = recent) }
            }
        }
    }

    fun loadText(
        raw: String,
        autoPlay: Boolean = false,
        title: String? = null,
        sourceType: DocumentSourceType = DocumentSourceType.PASTED,
        sections: List<DocumentSection> = emptyList()
    ) {
        pause()
        resetTrainingCounters()
        hasExplicitlyLoadedDocument = true
        val newTokens = RsvpTokenizer.tokenize(raw)
        val resolvedTitle = title?.trim()?.takeIf { it.isNotBlank() } ?: defaultPastedTitle
        val newId = if (newTokens.isNotEmpty()) UUID.randomUUID().toString() else null

        _uiState.update {
            it.copy(
                tokens = newTokens,
                currentIndex = 0,
                isPlaying = false,
                isWarmingUp = false,
                trainingCurrentWpm = null,
                isInputSheetOpen = false,
                isChaptersSheetOpen = false,
                documentId = newId,
                documentTitle = if (newTokens.isNotEmpty()) resolvedTitle else null,
                documentSourceType = sourceType,
                sections = sections,
                importError = null
            )
        }

        if (newId != null && libraryRepository != null) {
            val stored = StoredDocument(
                id = newId,
                title = resolvedTitle,
                text = raw,
                sourceType = sourceType,
                sections = sections,
                wordCount = newTokens.size,
                currentIndex = 0,
                lastOpenedAt = System.currentTimeMillis()
            )
            viewModelScope.launch {
                val updatedRecent = libraryRepository.saveDocument(stored)
                _uiState.update { it.copy(recentDocuments = updatedRecent) }
            }
        }

        if (autoPlay && newTokens.isNotEmpty()) {
            startPlayback()
        }
    }

    fun importUri(uri: Uri) {
        val importer = documentImporter ?: return
        pause()
        hasExplicitlyLoadedDocument = true
        _uiState.update { it.copy(isImporting = true, importError = null) }

        viewModelScope.launch {
            val result = importer.importUri(uri)
            result.fold(
                onSuccess = { imported ->
                    val tokens = withContext(computeDispatcher) {
                        RsvpTokenizer.tokenize(imported.text)
                    }
                    if (tokens.isEmpty()) {
                        val errorKind = when (imported.sourceType) {
                            DocumentSourceType.PDF -> ImportErrorKind.EMPTY_PDF
                            DocumentSourceType.EPUB -> ImportErrorKind.EMPTY_EPUB
                            DocumentSourceType.PRC -> ImportErrorKind.EMPTY_PRC
                            else -> ImportErrorKind.GENERIC
                        }
                        _uiState.update {
                            it.copy(isImporting = false, importError = errorKind)
                        }
                        return@launch
                    }

                    val newId = UUID.randomUUID().toString()
                    val updatedRecent = if (libraryRepository != null) {
                        libraryRepository.saveDocument(
                            StoredDocument(
                                id = newId,
                                title = imported.title,
                                text = imported.text,
                                sourceType = imported.sourceType,
                                sections = imported.sections,
                                wordCount = tokens.size,
                                currentIndex = 0,
                                lastOpenedAt = System.currentTimeMillis()
                            )
                        )
                    } else {
                        _uiState.value.recentDocuments
                    }

                    resetTrainingCounters()
                    _uiState.update {
                        it.copy(
                            tokens = tokens,
                            currentIndex = 0,
                            isPlaying = false,
                            isWarmingUp = false,
                            trainingCurrentWpm = null,
                            isImporting = false,
                            importError = null,
                            isInputSheetOpen = false,
                            isChaptersSheetOpen = false,
                            documentId = newId,
                            documentTitle = imported.title,
                            documentSourceType = imported.sourceType,
                            sections = imported.sections,
                            recentDocuments = updatedRecent
                        )
                    }
                },
                onFailure = { error ->
                    val errorKind = (error as? DocumentImportException)?.kind ?: ImportErrorKind.GENERIC
                    _uiState.update {
                        it.copy(isImporting = false, importError = errorKind)
                    }
                }
            )
        }
    }

    fun openRecentDocument(documentId: String) {
        val repo = libraryRepository ?: return
        pause()
        hasExplicitlyLoadedDocument = true
        _uiState.update { it.copy(isImporting = true, importError = null) }

        viewModelScope.launch {
            val stored = repo.loadDocumentById(documentId)
            if (stored == null) {
                val recent = repo.loadRecentSummaries()
                _uiState.update { it.copy(isImporting = false, recentDocuments = recent) }
                return@launch
            }

            val tokens = withContext(computeDispatcher) {
                RsvpTokenizer.tokenize(stored.text)
            }
            val clampedIndex = if (tokens.isEmpty()) 0 else stored.currentIndex.coerceIn(0, tokens.lastIndex)
            val updatedRecent = repo.updateProgress(stored.id, clampedIndex)

            resetTrainingCounters()
            _uiState.update {
                it.copy(
                    tokens = tokens,
                    currentIndex = clampedIndex,
                    isPlaying = false,
                    isWarmingUp = false,
                    trainingCurrentWpm = null,
                    isImporting = false,
                    importError = null,
                    isInputSheetOpen = false,
                    isChaptersSheetOpen = false,
                    documentId = stored.id,
                    documentTitle = stored.title,
                    documentSourceType = stored.sourceType,
                    sections = stored.sections,
                    recentDocuments = updatedRecent
                )
            }
        }
    }

    fun togglePlayPause() {
        val state = _uiState.value
        if (state.isPlaying) {
            pause()
            return
        }
        if (state.tokens.isEmpty()) return

        if (state.currentIndex >= state.tokens.lastIndex) {
            _uiState.update { it.copy(currentIndex = 0) }
        }
        startPlayback()
    }

    fun pause() {
        val jobToCancel = playbackJob
        playbackJob = null
        jobToCancel?.cancel()
        _uiState.update { it.copy(isPlaying = false, isWarmingUp = false) }
        persistCurrentProgress()
    }

    fun stepBy(delta: Int) {
        if (delta < 0 && _uiState.value.trainingEnabled) {
            resetTrainingCounters()
        }
        _uiState.update { state ->
            val targetIndex = if (state.tokens.isEmpty()) {
                0
            } else {
                (state.currentIndex + delta).coerceIn(0, state.tokens.lastIndex)
            }
            val nextTrainingWpm = if (delta < 0 && state.trainingEnabled) {
                val currentLive = state.trainingCurrentWpm ?: state.wpm
                (currentLive - state.trainingPace.wpmStep).coerceAtLeast(state.wpm)
            } else {
                state.trainingCurrentWpm
            }
            state.copy(
                currentIndex = targetIndex,
                trainingCurrentWpm = nextTrainingWpm
            )
        }
        persistCurrentProgress()
    }

    fun seekToProgress(fraction: Float) {
        val state = _uiState.value
        if (state.tokens.isEmpty()) return
        val clampedFraction = fraction.coerceIn(0f, 1f)
        val targetIndex = ((state.tokens.size - 1) * clampedFraction)
            .roundToInt()
            .coerceIn(0, state.tokens.lastIndex)
        if (targetIndex != state.currentIndex) {
            _uiState.update { it.copy(currentIndex = targetIndex) }
        }
        persistCurrentProgress()
    }

    fun jumpToSection(section: DocumentSection) {
        pause()
        _uiState.update { state ->
            val target = if (state.tokens.isEmpty()) {
                0
            } else {
                section.startWordIndex.coerceIn(0, state.tokens.lastIndex)
            }
            state.copy(
                currentIndex = target,
                isChaptersSheetOpen = false
            )
        }
        persistCurrentProgress()
    }

    fun restart() {
        pause()
        resetTrainingCounters()
        _uiState.update { it.copy(currentIndex = 0, trainingCurrentWpm = null) }
        persistCurrentProgress()
    }

    fun setWpm(newWpm: Int) {
        val clamped = newWpm.coerceIn(MIN_WPM, MAX_WPM)
        resetTrainingCounters()
        _uiState.update { state ->
            state.copy(
                wpm = clamped,
                trainingCurrentWpm = if (state.trainingEnabled) clamped else null
            )
        }
        viewModelScope.launch {
            preferencesRepository.setWpm(clamped)
        }
    }

    fun setTrainingEnabled(enabled: Boolean) {
        if (!enabled) {
            resetTrainingCounters()
        }
        _uiState.update { state ->
            state.copy(
                trainingEnabled = enabled,
                trainingCurrentWpm = if (enabled) state.trainingCurrentWpm else null
            )
        }
        viewModelScope.launch {
            preferencesRepository.setTrainingEnabled(enabled)
        }
    }

    fun setTrainingTargetWpm(targetWpm: Int) {
        val clamped = targetWpm.coerceIn(MIN_TRAINING_TARGET_WPM, MAX_TRAINING_TARGET_WPM)
        _uiState.update { it.copy(trainingTargetWpm = clamped) }
        viewModelScope.launch {
            preferencesRepository.setTrainingTargetWpm(clamped)
        }
    }

    fun setTrainingPace(pace: TrainingPace) {
        _uiState.update { it.copy(trainingPace = pace) }
        viewModelScope.launch {
            preferencesRepository.setTrainingPace(pace)
        }
    }

    fun setWarmupEnabled(enabled: Boolean) {
        _uiState.update { state ->
            state.copy(
                warmupEnabled = enabled,
                isWarmingUp = if (!enabled) false else state.isWarmingUp
            )
        }
        viewModelScope.launch {
            preferencesRepository.setWarmupEnabled(enabled)
        }
    }

    fun setThemeStyle(style: ReaderThemeStyle) {
        _uiState.update { it.copy(themeStyle = style) }
        viewModelScope.launch {
            preferencesRepository.setThemeStyle(style)
        }
    }

    fun setPureAmoled(enabled: Boolean) {
        _uiState.update { it.copy(pureAmoled = enabled) }
        viewModelScope.launch {
            preferencesRepository.setPureAmoled(enabled)
        }
    }

    fun setFontSize(fontSize: ReaderFontSize) {
        _uiState.update { it.copy(fontSize = fontSize) }
        viewModelScope.launch {
            preferencesRepository.setFontSize(fontSize)
        }
    }

    fun openInputSheet() {
        pause()
        _uiState.update { it.copy(isInputSheetOpen = true, importError = null) }
    }

    fun closeInputSheet() {
        _uiState.update { it.copy(isInputSheetOpen = false, importError = null) }
    }

    fun openSettingsSheet() {
        pause()
        _uiState.update { it.copy(isSettingsSheetOpen = true) }
    }

    fun closeSettingsSheet() {
        _uiState.update { it.copy(isSettingsSheetOpen = false) }
    }

    fun openChaptersSheet() {
        if (_uiState.value.sections.isEmpty()) return
        pause()
        _uiState.update { it.copy(isChaptersSheetOpen = true) }
    }

    fun closeChaptersSheet() {
        _uiState.update { it.copy(isChaptersSheetOpen = false) }
    }

    fun clearImportError() {
        _uiState.update { it.copy(importError = null) }
    }

    private fun persistCurrentProgress() {
        val repo = libraryRepository ?: return
        val state = _uiState.value
        val docId = state.documentId ?: return
        val index = state.currentIndex
        viewModelScope.launch {
            val updated = repo.updateProgress(docId, index)
            _uiState.update { it.copy(recentDocuments = updated) }
        }
    }

    private fun resetTrainingCounters() {
        trainingWordsInBlock = 0
        pendingTrainingStepUp = false
        trainingWordsSincePending = 0
    }

    private fun startPlayback() {
        val oldJob = playbackJob
        playbackJob = null
        oldJob?.cancel()
        _uiState.update {
            it.copy(
                isPlaying = true,
                isWarmingUp = it.warmupEnabled
            )
        }
        val newJob = viewModelScope.launch(start = CoroutineStart.LAZY) {
            val currentJob = coroutineContext[Job]
            var warmupStep = 0
            try {
                while (true) {
                    val state = _uiState.value
                    val token = state.tokens.getOrNull(state.currentIndex) ?: break

                    val warmupActive = state.warmupEnabled && warmupStep < WARMUP_WORDS
                    val warmupFactor = if (warmupActive) {
                        RsvpTokenizer.warmupFactorForStep(warmupStep, WARMUP_WORDS)
                    } else {
                        1.0f
                    }
                    if (state.isWarmingUp != warmupActive) {
                        _uiState.update { it.copy(isWarmingUp = warmupActive) }
                    }

                    val delayMs = RsvpTokenizer.delayMs(
                        token = token,
                        wpm = state.effectiveWpm,
                        warmupFactor = warmupFactor
                    )
                    delayProvider(delayMs)

                    val latest = _uiState.value
                    if (latest.currentIndex >= latest.tokens.lastIndex) {
                        break
                    }

                    var shouldStepUp = false
                    if (!warmupActive && latest.trainingEnabled) {
                        if (!pendingTrainingStepUp) {
                            trainingWordsInBlock++
                            if (trainingWordsInBlock >= latest.trainingPace.intervalWords) {
                                pendingTrainingStepUp = true
                                trainingWordsSincePending = 0
                                if (RsvpTokenizer.isSentenceEnd(token.text)) {
                                    shouldStepUp = true
                                    resetTrainingCounters()
                                }
                            }
                        } else {
                            trainingWordsSincePending++
                            if (RsvpTokenizer.isSentenceEnd(token.text) ||
                                trainingWordsSincePending >= TRAINING_SENTENCE_CAP_WORDS
                            ) {
                                shouldStepUp = true
                                resetTrainingCounters()
                            }
                        }
                    }

                    _uiState.update { current ->
                        val nextIndex = (current.currentIndex + 1)
                            .coerceAtMost(current.tokens.lastIndex.coerceAtLeast(0))
                        val nextTrainingWpm = if (shouldStepUp && current.trainingEnabled) {
                            val currentLive = current.trainingCurrentWpm ?: current.wpm
                            if (currentLive < current.trainingTargetWpm) {
                                (currentLive + current.trainingPace.wpmStep)
                                    .coerceAtMost(current.trainingTargetWpm)
                            } else {
                                current.trainingCurrentWpm
                            }
                        } else {
                            current.trainingCurrentWpm
                        }
                        current.copy(
                            currentIndex = nextIndex,
                            trainingCurrentWpm = nextTrainingWpm
                        )
                    }
                    warmupStep++
                }
            } finally {
                if (playbackJob === currentJob) {
                    playbackJob = null
                    _uiState.update { it.copy(isPlaying = false, isWarmingUp = false) }
                    persistCurrentProgress()
                }
            }
        }
        playbackJob = newJob
        newJob.start()
    }

    companion object {
        const val MIN_WPM = 100
        const val MAX_WPM = 800
        const val MIN_TRAINING_TARGET_WPM = 200
        const val MAX_TRAINING_TARGET_WPM = 800
        const val WARMUP_WORDS = 15
        const val TRAINING_SENTENCE_CAP_WORDS = 30

        fun factory(
            context: Context,
            sampleText: String,
            defaultPastedTitle: String = "Pasted text"
        ): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(ReaderViewModel::class.java)) {
                        return ReaderViewModel(
                            preferencesRepository = DataStoreReaderPreferencesRepository(appContext),
                            initialSampleText = sampleText,
                            libraryRepository = FileDocumentLibraryRepository(appContext),
                            documentImporter = AndroidDocumentImporter(appContext),
                            defaultPastedTitle = defaultPastedTitle
                        ) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
        }
    }
}
