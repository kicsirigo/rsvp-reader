package com.rsvpread.app.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.rsvpread.app.data.DataStoreReaderPreferencesRepository
import com.rsvpread.app.data.ReaderFontSize
import com.rsvpread.app.data.ReaderPreferencesRepository
import com.rsvpread.app.data.ReaderThemeStyle
import com.rsvpread.app.domain.RsvpTokenizer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ReaderViewModel(
    private val preferencesRepository: ReaderPreferencesRepository,
    initialSampleText: String,
    private val delayProvider: suspend (Long) -> Unit = { delay(it) }
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ReaderUiState(tokens = RsvpTokenizer.tokenize(initialSampleText))
    )
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    private var playbackJob: Job? = null

    init {
        viewModelScope.launch {
            preferencesRepository.preferences.collect { prefs ->
                _uiState.update { state ->
                    state.copy(
                        wpm = prefs.wpm.coerceIn(MIN_WPM, MAX_WPM),
                        warmupEnabled = prefs.warmupEnabled,
                        themeStyle = prefs.themeStyle,
                        pureAmoled = prefs.pureAmoled,
                        fontSize = prefs.fontSize
                    )
                }
            }
        }
    }

    fun loadText(raw: String, autoPlay: Boolean = false) {
        pause()
        val newTokens = RsvpTokenizer.tokenize(raw)
        _uiState.update {
            it.copy(
                tokens = newTokens,
                currentIndex = 0,
                isPlaying = false,
                isWarmingUp = false,
                isInputSheetOpen = false
            )
        }
        if (autoPlay && newTokens.isNotEmpty()) {
            startPlayback()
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
        playbackJob?.cancel()
        playbackJob = null
        _uiState.update { it.copy(isPlaying = false, isWarmingUp = false) }
    }

    fun stepBy(delta: Int) {
        _uiState.update { state ->
            if (state.tokens.isEmpty()) {
                state.copy(currentIndex = 0)
            } else {
                val target = (state.currentIndex + delta).coerceIn(0, state.tokens.lastIndex)
                state.copy(currentIndex = target)
            }
        }
    }

    fun restart() {
        pause()
        _uiState.update { it.copy(currentIndex = 0) }
    }

    fun setWpm(newWpm: Int) {
        val clamped = newWpm.coerceIn(MIN_WPM, MAX_WPM)
        _uiState.update { it.copy(wpm = clamped) }
        viewModelScope.launch {
            preferencesRepository.setWpm(clamped)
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
        _uiState.update { it.copy(isInputSheetOpen = true) }
    }

    fun closeInputSheet() {
        _uiState.update { it.copy(isInputSheetOpen = false) }
    }

    fun openSettingsSheet() {
        pause()
        _uiState.update { it.copy(isSettingsSheetOpen = true) }
    }

    fun closeSettingsSheet() {
        _uiState.update { it.copy(isSettingsSheetOpen = false) }
    }

    private fun startPlayback() {
        playbackJob?.cancel()
        _uiState.update {
            it.copy(
                isPlaying = true,
                isWarmingUp = it.warmupEnabled
            )
        }
        playbackJob = viewModelScope.launch {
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
                        wpm = state.wpm,
                        warmupFactor = warmupFactor
                    )
                    delayProvider(delayMs)

                    val latest = _uiState.value
                    if (latest.currentIndex >= latest.tokens.lastIndex) {
                        break
                    }
                    _uiState.update { current ->
                        val next = (current.currentIndex + 1)
                            .coerceAtMost(current.tokens.lastIndex.coerceAtLeast(0))
                        current.copy(currentIndex = next)
                    }
                    warmupStep++
                }
            } finally {
                _uiState.update { it.copy(isPlaying = false, isWarmingUp = false) }
            }
        }
    }

    companion object {
        const val MIN_WPM = 100
        const val MAX_WPM = 800
        const val WARMUP_WORDS = 15

        fun factory(context: Context, sampleText: String): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(ReaderViewModel::class.java)) {
                        return ReaderViewModel(
                            preferencesRepository = DataStoreReaderPreferencesRepository(appContext),
                            initialSampleText = sampleText
                        ) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
        }
    }
}
