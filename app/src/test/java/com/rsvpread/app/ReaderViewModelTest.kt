package com.rsvpread.app

import com.rsvpread.app.data.ReaderFontSize
import com.rsvpread.app.data.ReaderPreferences
import com.rsvpread.app.data.ReaderPreferencesRepository
import com.rsvpread.app.data.ReaderThemeStyle
import com.rsvpread.app.domain.RsvpTokenizer
import com.rsvpread.app.ui.ReaderViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun init_hydratesPreferencesWithoutOverwritingLoadedTokensOrIndex() = runTest(testDispatcher) {
        val repo = FakeReaderPreferencesRepository(
            ReaderPreferences(
                wpm = 425,
                warmupEnabled = false,
                themeStyle = ReaderThemeStyle.ROSE_PINE,
                pureAmoled = true,
                fontSize = ReaderFontSize.LARGE
            )
        )
        val viewModel = ReaderViewModel(
            preferencesRepository = repo,
            initialSampleText = "one two three four"
        )
        viewModel.stepBy(2)
        runCurrent()

        val state = viewModel.uiState.value
        assertEquals(4, state.tokens.size)
        assertEquals(2, state.currentIndex)
        assertEquals(425, state.wpm)
        assertFalse(state.warmupEnabled)
        assertEquals(ReaderThemeStyle.ROSE_PINE, state.themeStyle)
        assertTrue(state.pureAmoled)
        assertEquals(ReaderFontSize.LARGE, state.fontSize)
    }

    @Test
    fun loadText_resetsStateClosesInputSheetAndSupportsAutoPlay() = runTest(testDispatcher) {
        val repo = FakeReaderPreferencesRepository(ReaderPreferences(wpm = 300, warmupEnabled = false))
        val viewModel = ReaderViewModel(
            preferencesRepository = repo,
            initialSampleText = "alpha beta gamma",
            delayProvider = { ms -> delay(ms) }
        )
        runCurrent()

        viewModel.openInputSheet()
        assertTrue(viewModel.uiState.value.isInputSheetOpen)

        viewModel.loadText("first second third", autoPlay = true)
        assertFalse(viewModel.uiState.value.isInputSheetOpen)
        assertEquals(0, viewModel.uiState.value.currentIndex)
        assertTrue(viewModel.uiState.value.isPlaying)
        assertEquals("first", viewModel.uiState.value.currentToken?.text)

        advanceUntilIdle()
        assertEquals(2, viewModel.uiState.value.currentIndex)
        assertFalse(viewModel.uiState.value.isPlaying)
    }

    @Test
    fun togglePlayPause_playsWithWarmupRampAndRestartsFromEnd() = runTest(testDispatcher) {
        val repo = FakeReaderPreferencesRepository(ReaderPreferences(wpm = 300, warmupEnabled = true))
        val recordedDelays = mutableListOf<Long>()
        val words = (1..18).joinToString(" ") { "word$it" }
        val viewModel = ReaderViewModel(
            preferencesRepository = repo,
            initialSampleText = words,
            delayProvider = { ms ->
                recordedDelays.add(ms)
                delay(ms)
            }
        )
        runCurrent()

        viewModel.togglePlayPause()
        runCurrent()
        assertTrue(viewModel.uiState.value.isPlaying)
        assertTrue(viewModel.uiState.value.isWarmingUp)

        // Advance past all 18 words
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(17, state.currentIndex)
        assertFalse(state.isPlaying)
        assertFalse(state.isWarmingUp)
        assertEquals(18, recordedDelays.size)

        // First word has 0.6x warmup factor (333ms at 300 WPM); 16th word (index 15) has 1.0x (200ms)
        val firstExpected = RsvpTokenizer.delayMs(state.tokens[0], 300, 0.6f)
        val steadyExpected = RsvpTokenizer.delayMs(state.tokens[15], 300, 1.0f)
        assertEquals(firstExpected, recordedDelays[0])
        assertEquals(steadyExpected, recordedDelays[15])
        assertTrue(recordedDelays[0] > recordedDelays[15])

        // Toggling play at the last token restarts from index 0
        viewModel.togglePlayPause()
        runCurrent()
        assertTrue(viewModel.uiState.value.isPlaying)
        assertEquals(0, viewModel.uiState.value.currentIndex)

        viewModel.pause()
        assertFalse(viewModel.uiState.value.isPlaying)
    }

    @Test
    fun setWpm_appliesLiveDuringPlaybackAndPersistsClampedValue() = runTest(testDispatcher) {
        val repo = FakeReaderPreferencesRepository(ReaderPreferences(wpm = 300, warmupEnabled = false))
        val recordedDelays = mutableListOf<Long>()
        val viewModel = ReaderViewModel(
            preferencesRepository = repo,
            initialSampleText = "one two three",
            delayProvider = { ms ->
                recordedDelays.add(ms)
                delay(ms)
            }
        )
        runCurrent()

        viewModel.togglePlayPause()
        runCurrent()
        // First word queued at 300 WPM -> 200ms
        assertEquals(listOf(200L), recordedDelays)

        // Change WPM live to 600 -> 100ms per word
        viewModel.setWpm(600)
        advanceTimeBy(200L)
        runCurrent()

        // Second word uses updated 600 WPM immediately
        assertEquals(listOf(200L, 100L), recordedDelays)
        assertEquals(600, repo.current.wpm)

        // Clamping check
        viewModel.setWpm(1200)
        runCurrent()
        assertEquals(ReaderViewModel.MAX_WPM, viewModel.uiState.value.wpm)
        assertEquals(ReaderViewModel.MAX_WPM, repo.current.wpm)

        viewModel.setWpm(20)
        runCurrent()
        assertEquals(ReaderViewModel.MIN_WPM, viewModel.uiState.value.wpm)
        assertEquals(ReaderViewModel.MIN_WPM, repo.current.wpm)

        viewModel.pause()
    }

    @Test
    fun navigationAndPreferenceSetters_behaveCorrectly() = runTest(testDispatcher) {
        val repo = FakeReaderPreferencesRepository()
        val viewModel = ReaderViewModel(
            preferencesRepository = repo,
            initialSampleText = "a b c d e"
        )
        runCurrent()

        viewModel.stepBy(3)
        assertEquals(3, viewModel.uiState.value.currentIndex)
        assertEquals(0.75f, viewModel.uiState.value.progress, 0.001f)

        viewModel.stepBy(10)
        assertEquals(4, viewModel.uiState.value.currentIndex)
        assertEquals(1.0f, viewModel.uiState.value.progress, 0.001f)

        viewModel.stepBy(-20)
        assertEquals(0, viewModel.uiState.value.currentIndex)
        assertEquals(0.0f, viewModel.uiState.value.progress, 0.001f)

        viewModel.stepBy(2)
        viewModel.restart()
        assertEquals(0, viewModel.uiState.value.currentIndex)

        viewModel.setWarmupEnabled(false)
        viewModel.setThemeStyle(ReaderThemeStyle.ROSE_PINE)
        viewModel.setPureAmoled(true)
        viewModel.setFontSize(ReaderFontSize.SMALL)
        runCurrent()

        assertFalse(repo.current.warmupEnabled)
        assertEquals(ReaderThemeStyle.ROSE_PINE, repo.current.themeStyle)
        assertTrue(repo.current.pureAmoled)
        assertEquals(ReaderFontSize.SMALL, repo.current.fontSize)

        viewModel.openSettingsSheet()
        assertTrue(viewModel.uiState.value.isSettingsSheetOpen)
        viewModel.closeSettingsSheet()
        assertFalse(viewModel.uiState.value.isSettingsSheetOpen)
    }

    private class FakeReaderPreferencesRepository(
        initial: ReaderPreferences = ReaderPreferences()
    ) : ReaderPreferencesRepository {
        private val state = MutableStateFlow(initial)
        override val preferences: Flow<ReaderPreferences> = state

        val current: ReaderPreferences
            get() = state.value

        override suspend fun setWpm(wpm: Int) {
            state.update { it.copy(wpm = wpm) }
        }

        override suspend fun setWarmupEnabled(enabled: Boolean) {
            state.update { it.copy(warmupEnabled = enabled) }
        }

        override suspend fun setThemeStyle(style: ReaderThemeStyle) {
            state.update { it.copy(themeStyle = style) }
        }

        override suspend fun setPureAmoled(enabled: Boolean) {
            state.update { it.copy(pureAmoled = enabled) }
        }

        override suspend fun setFontSize(fontSize: ReaderFontSize) {
            state.update { it.copy(fontSize = fontSize) }
        }
    }
}
