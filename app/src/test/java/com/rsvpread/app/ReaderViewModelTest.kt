package com.rsvpread.app

import android.net.Uri
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.rsvpread.app.data.DataStoreReaderPreferencesRepository
import com.rsvpread.app.data.DocumentImporter
import com.rsvpread.app.data.ReaderFontSize
import com.rsvpread.app.data.ReaderPreferences
import com.rsvpread.app.data.ReaderPreferencesRepository
import com.rsvpread.app.data.ReaderThemeStyle
import com.rsvpread.app.data.TrainingPace
import com.rsvpread.app.domain.DocumentImportException
import com.rsvpread.app.domain.DocumentSourceType
import com.rsvpread.app.domain.ImportErrorKind
import com.rsvpread.app.domain.ImportedDocument
import com.rsvpread.app.domain.RsvpTokenizer
import com.rsvpread.app.ui.ReaderUiState
import com.rsvpread.app.ui.ReaderViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReaderViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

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
                themeStyle = ReaderThemeStyle.LIGHT,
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
        assertEquals(ReaderThemeStyle.LIGHT, state.themeStyle)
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
        viewModel.setThemeStyle(ReaderThemeStyle.LIGHT)
        viewModel.setPureAmoled(true)
        viewModel.setFontSize(ReaderFontSize.SMALL)
        runCurrent()

        assertFalse(repo.current.warmupEnabled)
        assertEquals(ReaderThemeStyle.LIGHT, repo.current.themeStyle)
        assertTrue(repo.current.pureAmoled)
        assertEquals(ReaderFontSize.SMALL, repo.current.fontSize)

        viewModel.openSettingsSheet()
        assertTrue(viewModel.uiState.value.isSettingsSheetOpen)
        viewModel.closeSettingsSheet()
        assertFalse(viewModel.uiState.value.isSettingsSheetOpen)
    }

    @Test
    fun trainingMode_stepsUpAtSentenceBoundaryWithTrailingEnclosureAndCapsAtTarget() = runTest(testDispatcher) {
        val repo = FakeReaderPreferencesRepository(
            ReaderPreferences(
                wpm = 250,
                warmupEnabled = false,
                trainingEnabled = true,
                trainingTargetWpm = 285,
                trainingPace = TrainingPace.INTENSE // +25 WPM / 250 words
            )
        )
        // Words 0..249 (250 words): no sentence end until word 253 ("end.\"").
        // Words 254..503 (250 words): ends at 503 ("done!)") -> steps 275 -> 285 (capped at 285).
        // Words 504..754 (251 words): already at target 285, sentence end at 753 ("cap?"), counter still resets.
        val words = MutableList(760) { idx ->
            when (idx) {
                253 -> "end.\""
                503 -> "done!)"
                753 -> "cap?"
                else -> "word$idx"
            }
        }
        val recordedWpmAtStep = mutableMapOf<Int, Int>()
        val viewModel = ReaderViewModel(
            preferencesRepository = repo,
            initialSampleText = words.joinToString(" "),
            delayProvider = { ms -> delay(ms) }
        )
        runCurrent()

        viewModel.togglePlayPause()
        runCurrent()

        // Step through tokens one by one via exact delays up to index 755
        while (viewModel.uiState.value.isPlaying && viewModel.uiState.value.currentIndex < 756) {
            val state = viewModel.uiState.value
            recordedWpmAtStep[state.currentIndex] = state.effectiveWpm
            val token = state.currentToken!!
            val delayMs = RsvpTokenizer.delayMs(token, state.effectiveWpm, 1.0f)
            advanceTimeBy(delayMs)
            runCurrent()
        }

        // Before sentence end at index 253, still 250 WPM (word 250..253 wait for sentence end)
        assertEquals(250, recordedWpmAtStep[249])
        assertEquals(250, recordedWpmAtStep[253])
        // Immediately after "end.\"" at index 253 -> 275 WPM at index 254
        assertEquals(275, recordedWpmAtStep[254])
        // After second 250-word block ending at index 503 ("done!)") -> capped at 285 WPM (not 300)
        assertEquals(275, recordedWpmAtStep[503])
        assertEquals(285, recordedWpmAtStep[504])
        assertTrue(viewModel.uiState.value.isTrainingTargetReached)
        // Baseline WPM in DataStore never mutated by auto-step
        assertEquals(250, repo.current.wpm)

        // Counters reset even when already at target (753 "cap?" cleared pending state):
        // Raise target to 320 and back off by 10 words (285 - 25 = 260); should NOT step up on next word
        viewModel.pause()
        viewModel.setTrainingTargetWpm(320)
        viewModel.stepBy(-10)
        assertEquals(260, viewModel.uiState.value.effectiveWpm)
        viewModel.togglePlayPause()
        runCurrent()
        val nextTokenDelay = RsvpTokenizer.delayMs(viewModel.uiState.value.currentToken!!, 260, 1.0f)
        advanceTimeBy(nextTokenDelay)
        runCurrent()
        assertEquals(260, viewModel.uiState.value.effectiveWpm)

        viewModel.pause()
    }

    @Test
    fun trainingMode_unpunctuatedTextAppliesThirtyWordSafetyCap() = runTest(testDispatcher) {
        val repo = FakeReaderPreferencesRepository(
            ReaderPreferences(
                wpm = 250,
                warmupEnabled = false,
                trainingEnabled = true,
                trainingTargetWpm = 450,
                trainingPace = TrainingPace.INTENSE // +25 WPM / 250 words
            )
        )
        // 300 unpunctuated words: block reaches 250 at word index 249 (armed),
        // then safety cap triggers after +30 words at index 279 -> index 280 uses 275 WPM.
        val words = (0 until 300).joinToString(" ") { "plain$it" }
        val viewModel = ReaderViewModel(
            preferencesRepository = repo,
            initialSampleText = words,
            delayProvider = { ms -> delay(ms) }
        )
        runCurrent()

        viewModel.togglePlayPause()
        runCurrent()

        val wpmByIndex = mutableMapOf<Int, Int>()
        while (viewModel.uiState.value.isPlaying) {
            val state = viewModel.uiState.value
            wpmByIndex[state.currentIndex] = state.effectiveWpm
            val token = state.currentToken!!
            advanceTimeBy(RsvpTokenizer.delayMs(token, state.effectiveWpm, 1.0f))
            runCurrent()
        }

        assertEquals(250, wpmByIndex[249])
        assertEquals(250, wpmByIndex[278])
        assertEquals(250, wpmByIndex[279])
        assertEquals(275, wpmByIndex[280])
    }

    @Test
    fun trainingMode_warmupThenTrainingSequencingStartsBlockAfterWord15() = runTest(testDispatcher) {
        val repo = FakeReaderPreferencesRepository(
            ReaderPreferences(
                wpm = 300,
                warmupEnabled = true,
                trainingEnabled = true,
                trainingTargetWpm = 450,
                trainingPace = TrainingPace.INTENSE // +25 WPM / 250 words
            )
        )
        // With 15 warmup words (indices 0..14), block counting starts at index 15.
        // 250th non-warmup word is index 15 + 249 = 264. Put sentence end at 264 and also at 249.
        // Index 249 ("early.") is only the 235th non-warmup word, so it MUST NOT trigger step-up.
        val words = List(275) { idx ->
            when (idx) {
                249 -> "early."
                264 -> "ready."
                else -> "w$idx"
            }
        }
        val viewModel = ReaderViewModel(
            preferencesRepository = repo,
            initialSampleText = words.joinToString(" "),
            delayProvider = { ms -> delay(ms) }
        )
        runCurrent()

        viewModel.togglePlayPause()
        runCurrent()

        val wpmByIndex = mutableMapOf<Int, Int>()
        while (viewModel.uiState.value.isPlaying) {
            val state = viewModel.uiState.value
            wpmByIndex[state.currentIndex] = state.effectiveWpm
            val warmupFactor = if (state.currentIndex < ReaderViewModel.WARMUP_WORDS) {
                RsvpTokenizer.warmupFactorForStep(state.currentIndex, ReaderViewModel.WARMUP_WORDS)
            } else {
                1.0f
            }
            advanceTimeBy(RsvpTokenizer.delayMs(state.currentToken!!, state.effectiveWpm, warmupFactor))
            runCurrent()
        }

        // Still baseline 300 after index 249 because warmup words didn't count toward block
        assertEquals(300, wpmByIndex[250])
        assertEquals(300, wpmByIndex[264])
        // Stepped up to 325 right after 250th post-warmup word at index 264
        assertEquals(325, wpmByIndex[265])
    }

    @Test
    fun trainingMode_stepBackDecrementsLiveWpmClampedToBaselineAndResetsBlock() = runTest(testDispatcher) {
        val repo = FakeReaderPreferencesRepository(
            ReaderPreferences(
                wpm = 250,
                warmupEnabled = false,
                trainingEnabled = true,
                trainingTargetWpm = 450,
                trainingPace = TrainingPace.INTENSE // +25 WPM / 250 words
            )
        )
        // Reach 275 WPM at index 250, advance 100 more words into next block, then stepBy(-10)
        val words = List(550) { idx -> if (idx == 249 || idx == 499) "end$idx." else "w$idx" }
        val viewModel = ReaderViewModel(
            preferencesRepository = repo,
            initialSampleText = words.joinToString(" "),
            delayProvider = { ms -> delay(ms) }
        )
        runCurrent()

        viewModel.togglePlayPause()
        runCurrent()

        // Play until index 350 (100 words into second block at 275 WPM)
        while (viewModel.uiState.value.currentIndex < 350) {
            val state = viewModel.uiState.value
            advanceTimeBy(RsvpTokenizer.delayMs(state.currentToken!!, state.effectiveWpm, 1.0f))
            runCurrent()
        }
        assertEquals(275, viewModel.uiState.value.effectiveWpm)

        // -10 smart backoff reduces live WPM by 25 (275 -> 250) and resets block counter
        viewModel.stepBy(-10)
        assertEquals(340, viewModel.uiState.value.currentIndex)
        assertEquals(250, viewModel.uiState.value.effectiveWpm)

        // Another -10 clamps at baseline 250 (never drops below baseline wpm)
        viewModel.stepBy(-10)
        assertEquals(330, viewModel.uiState.value.currentIndex)
        assertEquals(250, viewModel.uiState.value.effectiveWpm)

        // Play from 330 through index 499 (170 words < 250) -> counter was reset so no step-up at 499
        while (viewModel.uiState.value.currentIndex <= 500 && viewModel.uiState.value.isPlaying) {
            val state = viewModel.uiState.value
            advanceTimeBy(RsvpTokenizer.delayMs(state.currentToken!!, state.effectiveWpm, 1.0f))
            runCurrent()
        }
        assertEquals(250, viewModel.uiState.value.effectiveWpm)
        viewModel.pause()
    }

    @Test
    fun trainingMode_manualWpmOverrideUpdatesLiveAndPersistsWhileAutoStepNeverPersistsBaseline() = runTest(testDispatcher) {
        val repo = FakeReaderPreferencesRepository(
            ReaderPreferences(
                wpm = 250,
                warmupEnabled = false,
                trainingEnabled = true,
                trainingTargetWpm = 500,
                trainingPace = TrainingPace.INTENSE // +25 WPM / 250 words
            )
        )
        val words = List(520) { idx -> if (idx == 249 || idx == 509) "sentence$idx." else "w$idx" }
        val viewModel = ReaderViewModel(
            preferencesRepository = repo,
            initialSampleText = words.joinToString(" "),
            delayProvider = { ms -> delay(ms) }
        )
        runCurrent()

        viewModel.togglePlayPause()
        runCurrent()

        // Play past first block (index 250) -> auto-stepped to 275 WPM
        while (viewModel.uiState.value.currentIndex < 260) {
            val state = viewModel.uiState.value
            advanceTimeBy(RsvpTokenizer.delayMs(state.currentToken!!, state.effectiveWpm, 1.0f))
            runCurrent()
        }
        assertEquals(275, viewModel.uiState.value.effectiveWpm)
        assertEquals(250, viewModel.uiState.value.wpm)
        assertEquals(250, repo.current.wpm)

        // Manual override to 350 WPM updates live speed immediately and persists baseline
        viewModel.setWpm(350)
        runCurrent()
        assertEquals(350, viewModel.uiState.value.wpm)
        assertEquals(350, viewModel.uiState.value.trainingCurrentWpm)
        assertEquals(350, viewModel.uiState.value.effectiveWpm)
        assertEquals(350, repo.current.wpm)

        // Play another full 250-word block (260 -> 510) -> ramps from 350 to 375
        while (viewModel.uiState.value.currentIndex <= 510 && viewModel.uiState.value.isPlaying) {
            val state = viewModel.uiState.value
            advanceTimeBy(RsvpTokenizer.delayMs(state.currentToken!!, state.effectiveWpm, 1.0f))
            runCurrent()
        }
        assertEquals(375, viewModel.uiState.value.effectiveWpm)
        assertEquals(350, repo.current.wpm)
        viewModel.pause()
    }

    @Test
    fun trainingMode_restartAndLoadTextResetLiveTrainingWpmToBaseline() = runTest(testDispatcher) {
        val repo = FakeReaderPreferencesRepository(
            ReaderPreferences(
                wpm = 250,
                warmupEnabled = false,
                trainingEnabled = true,
                trainingTargetWpm = 450,
                trainingPace = TrainingPace.INTENSE
            )
        )
        val words = List(260) { idx -> if (idx == 249) "end." else "w$idx" }
        val viewModel = ReaderViewModel(
            preferencesRepository = repo,
            initialSampleText = words.joinToString(" "),
            delayProvider = { ms -> delay(ms) }
        )
        runCurrent()

        viewModel.togglePlayPause()
        runCurrent()
        while (viewModel.uiState.value.currentIndex < 252) {
            val state = viewModel.uiState.value
            advanceTimeBy(RsvpTokenizer.delayMs(state.currentToken!!, state.effectiveWpm, 1.0f))
            runCurrent()
        }
        assertEquals(275, viewModel.uiState.value.trainingCurrentWpm)
        assertEquals(275, viewModel.uiState.value.effectiveWpm)

        viewModel.restart()
        assertNull(viewModel.uiState.value.trainingCurrentWpm)
        assertEquals(250, viewModel.uiState.value.effectiveWpm)
        assertEquals(0, viewModel.uiState.value.currentIndex)

        // Step up again, then verify loadText() also resets trainingCurrentWpm
        viewModel.togglePlayPause()
        runCurrent()
        while (viewModel.uiState.value.currentIndex < 252) {
            val state = viewModel.uiState.value
            advanceTimeBy(RsvpTokenizer.delayMs(state.currentToken!!, state.effectiveWpm, 1.0f))
            runCurrent()
        }
        assertEquals(275, viewModel.uiState.value.trainingCurrentWpm)

        viewModel.loadText("Fresh document words.")
        assertNull(viewModel.uiState.value.trainingCurrentWpm)
        assertEquals(250, viewModel.uiState.value.effectiveWpm)
    }

    @Test
    fun dataStorePreferencesRepository_persistsAndBoundsTrainingSettings() = runTest(testDispatcher) {
        val prefsFile = tempFolder.newFile("training_prefs.preferences_pb").apply { delete() }
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { prefsFile }
        )
        val repository = DataStoreReaderPreferencesRepository(dataStore)

        val defaults = repository.preferences.first()
        assertFalse(defaults.trainingEnabled)
        assertEquals(450, defaults.trainingTargetWpm)
        assertEquals(TrainingPace.STEADY, defaults.trainingPace)

        repository.setTrainingEnabled(true)
        repository.setTrainingTargetWpm(120) // clamps to min 200
        repository.setTrainingPace(TrainingPace.GENTLE)

        val afterLowClamp = repository.preferences.first()
        assertTrue(afterLowClamp.trainingEnabled)
        assertEquals(200, afterLowClamp.trainingTargetWpm)
        assertEquals(TrainingPace.GENTLE, afterLowClamp.trainingPace)

        repository.setTrainingTargetWpm(1200) // clamps to max 800
        repository.setTrainingPace(TrainingPace.INTENSE)

        val afterHighClamp = repository.preferences.first()
        assertEquals(800, afterHighClamp.trainingTargetWpm)
        assertEquals(TrainingPace.INTENSE, afterHighClamp.trainingPace)

        // Invalid persisted training_pace string falls back to TrainingPace.STEADY
        dataStore.edit { prefs ->
            prefs[stringPreferencesKey("training_pace")] = "UNKNOWN_PACE"
        }
        val afterInvalidPace = repository.preferences.first()
        assertEquals(TrainingPace.STEADY, afterInvalidPace.trainingPace)
    }

    @Test
    fun playback_rapidPauseThenPlayAndAutoPlayLoadTextKeepIsPlayingTrue() = runTest(testDispatcher) {
        val repo = FakeReaderPreferencesRepository(ReaderPreferences(wpm = 300, warmupEnabled = false))
        val viewModel = ReaderViewModel(
            preferencesRepository = repo,
            initialSampleText = "alpha beta gamma delta epsilon",
            delayProvider = { ms -> delay(ms) }
        )
        runCurrent()

        viewModel.togglePlayPause()
        runCurrent()
        assertTrue(viewModel.uiState.value.isPlaying)

        // Rapid pause() + togglePlayPause() before cancelled job's finally runs
        viewModel.pause()
        viewModel.togglePlayPause()
        runCurrent()
        assertTrue(viewModel.uiState.value.isPlaying)

        // Rapid loadText(..., autoPlay = true) while actively playing
        viewModel.loadText("first second third fourth", autoPlay = true)
        runCurrent()
        assertTrue(viewModel.uiState.value.isPlaying)
        assertEquals(0, viewModel.uiState.value.currentIndex)

        advanceTimeBy(200L)
        runCurrent()
        assertTrue(viewModel.uiState.value.isPlaying)
        assertEquals(1, viewModel.uiState.value.currentIndex)

        viewModel.pause()
        assertFalse(viewModel.uiState.value.isPlaying)
    }

    @Test
    fun trainingMode_failedAndEmptyImportUriPreserveTrainingWpmAndBlockProgress() = runTest(testDispatcher) {
        val repo = FakeReaderPreferencesRepository(
            ReaderPreferences(
                wpm = 250,
                warmupEnabled = false,
                trainingEnabled = true,
                trainingTargetWpm = 450,
                trainingPace = TrainingPace.INTENSE // +25 WPM / 250 words
            )
        )
        var nextImportResult: Result<ImportedDocument> = Result.failure(
            DocumentImportException(ImportErrorKind.EMPTY_PDF, "empty")
        )
        val fakeImporter = object : DocumentImporter {
            override suspend fun importUri(uri: Uri): Result<ImportedDocument> = nextImportResult
        }
        val words = List(520) { idx -> if (idx == 249 || idx == 499) "end$idx." else "w$idx" }
        val viewModel = ReaderViewModel(
            preferencesRepository = repo,
            initialSampleText = words.joinToString(" "),
            delayProvider = { ms -> delay(ms) },
            documentImporter = fakeImporter,
            computeDispatcher = testDispatcher
        )
        runCurrent()

        viewModel.togglePlayPause()
        runCurrent()
        // Advance to index 350: stepped to 275 at 249, plus 100 words (250..349) into 2nd block
        while (viewModel.uiState.value.currentIndex < 350) {
            val state = viewModel.uiState.value
            advanceTimeBy(RsvpTokenizer.delayMs(state.currentToken!!, state.effectiveWpm, 1.0f))
            runCurrent()
        }
        viewModel.pause()
        assertEquals(275, viewModel.uiState.value.trainingCurrentWpm)

        // Failed import preserves live training WPM and block progress
        viewModel.importUri(Uri.parse("content://test/broken.pdf"))
        advanceUntilIdle()
        assertEquals(ImportErrorKind.EMPTY_PDF, viewModel.uiState.value.importError)
        assertEquals(275, viewModel.uiState.value.trainingCurrentWpm)

        // Empty-token import also preserves live training WPM and block progress
        nextImportResult = Result.success(
            ImportedDocument(
                title = "Empty",
                text = "   ",
                sourceType = DocumentSourceType.TXT
            )
        )
        viewModel.importUri(Uri.parse("content://test/empty.txt"))
        advanceUntilIdle()
        assertEquals(ImportErrorKind.GENERIC, viewModel.uiState.value.importError)
        assertEquals(275, viewModel.uiState.value.trainingCurrentWpm)

        // Resuming plays remaining 150 words (350..499) and steps up to 300 at word 499
        viewModel.togglePlayPause()
        runCurrent()
        while (viewModel.uiState.value.currentIndex <= 500) {
            val state = viewModel.uiState.value
            advanceTimeBy(RsvpTokenizer.delayMs(state.currentToken!!, state.effectiveWpm, 1.0f))
            runCurrent()
        }
        assertEquals(300, viewModel.uiState.value.trainingCurrentWpm)
        viewModel.pause()
    }

    @Test
    fun trainingMode_defaultSteadyPaceStepsBy15AndRemainingSecondsUsesEffectiveWpm() = runTest(testDispatcher) {
        val repo = FakeReaderPreferencesRepository(
            ReaderPreferences(
                wpm = 250,
                warmupEnabled = false,
                trainingEnabled = true
            )
        )
        val words = List(370) { idx -> if (idx == 349) "steady." else "w$idx" }
        val viewModel = ReaderViewModel(
            preferencesRepository = repo,
            initialSampleText = words.joinToString(" "),
            delayProvider = { ms -> delay(ms) }
        )
        runCurrent()

        assertEquals(TrainingPace.STEADY, viewModel.uiState.value.trainingPace)

        viewModel.togglePlayPause()
        runCurrent()
        while (viewModel.uiState.value.currentIndex < 350) {
            val state = viewModel.uiState.value
            assertEquals(250, state.effectiveWpm)
            advanceTimeBy(RsvpTokenizer.delayMs(state.currentToken!!, state.effectiveWpm, 1.0f))
            runCurrent()
        }

        val afterStep = viewModel.uiState.value
        assertEquals(265, afterStep.effectiveWpm)
        assertEquals(
            RsvpTokenizer.estimateRemainingSeconds(afterStep.tokens, afterStep.currentIndex, 265),
            afterStep.remainingSeconds
        )
        viewModel.pause()

        val uiStateRemaining = ReaderUiState(
            tokens = RsvpTokenizer.tokenize((1..120).joinToString(" ") { "word$it" }),
            currentIndex = 0,
            wpm = 200,
            trainingEnabled = true,
            trainingCurrentWpm = 400
        )
        assertEquals(
            RsvpTokenizer.estimateRemainingSeconds(uiStateRemaining.tokens, 0, 400),
            uiStateRemaining.remainingSeconds
        )
    }

    @Test
    fun trainingMode_disableMidSessionAndStepBackFromNullTrainingWpm() = runTest(testDispatcher) {
        val repo = FakeReaderPreferencesRepository(
            ReaderPreferences(
                wpm = 250,
                warmupEnabled = false,
                trainingEnabled = true,
                trainingTargetWpm = 450,
                trainingPace = TrainingPace.INTENSE
            )
        )
        val words = List(520) { idx -> if (idx == 249 || idx == 399) "end$idx." else "w$idx" }
        val viewModel = ReaderViewModel(
            preferencesRepository = repo,
            initialSampleText = words.joinToString(" "),
            delayProvider = { ms -> delay(ms) }
        )
        runCurrent()

        // stepBy(-10) when trainingCurrentWpm == null clamps to baseline wpm
        viewModel.stepBy(20)
        assertNull(viewModel.uiState.value.trainingCurrentWpm)
        viewModel.stepBy(-10)
        assertEquals(250, viewModel.uiState.value.effectiveWpm)
        viewModel.restart()

        // Play past 250 words to step up to 275, then play 100 more words and disable training mid-session
        viewModel.togglePlayPause()
        runCurrent()
        while (viewModel.uiState.value.currentIndex < 350) {
            val state = viewModel.uiState.value
            advanceTimeBy(RsvpTokenizer.delayMs(state.currentToken!!, state.effectiveWpm, 1.0f))
            runCurrent()
        }
        assertEquals(275, viewModel.uiState.value.trainingCurrentWpm)

        viewModel.setTrainingEnabled(false)
        runCurrent()
        assertFalse(viewModel.uiState.value.trainingEnabled)
        assertNull(viewModel.uiState.value.trainingCurrentWpm)
        assertEquals(250, viewModel.uiState.value.effectiveWpm)

        // Re-enabling starts fresh from baseline with cleared block counter (word 399 is only 50 words later)
        viewModel.setTrainingEnabled(true)
        runCurrent()
        assertNull(viewModel.uiState.value.trainingCurrentWpm)
        while (viewModel.uiState.value.currentIndex <= 400) {
            val state = viewModel.uiState.value
            advanceTimeBy(RsvpTokenizer.delayMs(state.currentToken!!, state.effectiveWpm, 1.0f))
            runCurrent()
        }
        assertEquals(250, viewModel.uiState.value.effectiveWpm)
        viewModel.pause()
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

        override suspend fun setTrainingEnabled(enabled: Boolean) {
            state.update { it.copy(trainingEnabled = enabled) }
        }

        override suspend fun setTrainingTargetWpm(targetWpm: Int) {
            state.update { it.copy(trainingTargetWpm = targetWpm.coerceIn(200, 800)) }
        }

        override suspend fun setTrainingPace(pace: TrainingPace) {
            state.update { it.copy(trainingPace = pace) }
        }
    }
}
