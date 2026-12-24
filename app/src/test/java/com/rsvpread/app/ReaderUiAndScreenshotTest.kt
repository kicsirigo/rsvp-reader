package com.rsvpread.app

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import com.rsvpread.app.data.ReaderFontSize
import com.rsvpread.app.data.ReaderThemeStyle
import com.rsvpread.app.data.TrainingPace
import com.rsvpread.app.domain.DocumentSection
import com.rsvpread.app.domain.DocumentSourceType
import com.rsvpread.app.domain.RecentDocumentSummary
import com.rsvpread.app.domain.RsvpTokenizer
import kotlin.math.roundToInt
import com.rsvpread.app.ui.ReaderScreen
import com.rsvpread.app.ui.ReaderUiState
import com.rsvpread.app.ui.theme.ReaderTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class ReaderUiAndScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleText =
        "Rapid Serial Visual Presentation aligns each word around its Optimal Recognition Point. " +
            "Instead of scanning left to right across a page, your eyes stay anchored on a single calm focal point. " +
            "Punctuation pauses naturally, long words linger a little longer, and a gentle warm-up lets your focus settle in. " +
            "Tap anywhere on the word to pause, adjust your reading speed anytime, or share text directly from any app."

    private val sampleTokens = RsvpTokenizer.tokenize(sampleText)

    private val screenshotDir: File
        get() {
            // Gradle runs unit tests with working dir = <project>/app
            val cwd = File(System.getProperty("user.dir") ?: ".")
            val repoRoot = if (cwd.name == "app") cwd.parentFile else cwd
            return File(repoRoot, "docs/screenshots").apply { mkdirs() }
        }

    @Composable
    private fun ReaderTestHost(
        state: ReaderUiState,
        onStateChange: (ReaderUiState) -> Unit
    ) {
        ReaderTheme(
            themeStyle = state.themeStyle,
            pureAmoled = state.pureAmoled
        ) {
            ReaderScreen(
                uiState = state,
                onTogglePlayPause = {
                    val nextPlaying = !state.isPlaying
                    onStateChange(
                        state.copy(
                            isPlaying = nextPlaying,
                            isWarmingUp = nextPlaying && state.warmupEnabled
                        )
                    )
                },
                onRestart = {
                    onStateChange(state.copy(currentIndex = 0, isPlaying = false, isWarmingUp = false))
                },
                onStepBack = {
                    val next = (state.currentIndex - 10).coerceAtLeast(0)
                    onStateChange(state.copy(currentIndex = next))
                },
                onStepForward = {
                    val next = (state.currentIndex + 10).coerceAtMost((state.tokens.size - 1).coerceAtLeast(0))
                    onStateChange(state.copy(currentIndex = next))
                },
                onSeekToProgress = { fraction ->
                    val maxIdx = (state.tokens.size - 1).coerceAtLeast(0)
                    val target = (maxIdx * fraction.coerceIn(0f, 1f)).roundToInt().coerceIn(0, maxIdx)
                    onStateChange(state.copy(currentIndex = target))
                },
                onWpmChange = { wpm -> onStateChange(state.copy(wpm = wpm)) },
                onOpenInputSheet = {
                    onStateChange(state.copy(isPlaying = false, isWarmingUp = false, isInputSheetOpen = true))
                },
                onCloseInputSheet = {
                    onStateChange(state.copy(isInputSheetOpen = false))
                },
                onLoadText = { raw ->
                    onStateChange(
                        state.copy(
                            tokens = RsvpTokenizer.tokenize(raw),
                            currentIndex = 0,
                            isPlaying = false,
                            isWarmingUp = false,
                            isInputSheetOpen = false
                        )
                    )
                },
                onImportUri = {},
                onOpenRecentDocument = {},
                onOpenChaptersSheet = {
                    onStateChange(state.copy(isPlaying = false, isWarmingUp = false, isChaptersSheetOpen = true))
                },
                onCloseChaptersSheet = {
                    onStateChange(state.copy(isChaptersSheetOpen = false))
                },
                onJumpToSection = { section ->
                    val maxIdx = (state.tokens.size - 1).coerceAtLeast(0)
                    onStateChange(
                        state.copy(
                            currentIndex = section.startWordIndex.coerceIn(0, maxIdx),
                            isChaptersSheetOpen = false
                        )
                    )
                },
                onOpenSettingsSheet = {
                    onStateChange(state.copy(isPlaying = false, isWarmingUp = false, isSettingsSheetOpen = true))
                },
                onCloseSettingsSheet = {
                    onStateChange(state.copy(isSettingsSheetOpen = false))
                },
                onSelectTheme = { style -> onStateChange(state.copy(themeStyle = style)) },
                onTogglePureAmoled = { enabled -> onStateChange(state.copy(pureAmoled = enabled)) },
                onToggleWarmup = { enabled -> onStateChange(state.copy(warmupEnabled = enabled)) },
                onSelectFontSize = { size -> onStateChange(state.copy(fontSize = size)) },
                onToggleTraining = { enabled ->
                    onStateChange(
                        state.copy(
                            trainingEnabled = enabled,
                            trainingCurrentWpm = if (enabled) state.trainingCurrentWpm else null
                        )
                    )
                },
                onTrainingTargetWpmChange = { target ->
                    onStateChange(state.copy(trainingTargetWpm = target.coerceIn(200, 800)))
                },
                onSelectTrainingPace = { pace -> onStateChange(state.copy(trainingPace = pace)) },
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    @Test
    fun readerScreen_rendersInitialWordAndControls() {
        var state by mutableStateOf(
            ReaderUiState(
                tokens = sampleTokens,
                currentIndex = 10, // "Recognition"
                wpm = 300
            )
        )

        composeTestRule.setContent {
            ReaderTestHost(state = state, onStateChange = { state = it })
        }

        composeTestRule.onNodeWithTag("word_progress").assertTextEquals("11 / ${sampleTokens.size} words")
        composeTestRule.onNodeWithTag("orp_prefix", useUnmergedTree = true).assertTextEquals("Rec")
        composeTestRule.onNodeWithTag("orp_focus_char", useUnmergedTree = true).assertTextEquals("o")
        composeTestRule.onNodeWithTag("orp_suffix", useUnmergedTree = true).assertTextEquals("gnition")
        composeTestRule.onNodeWithTag("paused_context_strip", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("wpm_readout").assertTextEquals("300 WPM")
        composeTestRule.onNodeWithTag("btn_play_pause").assertIsDisplayed()
    }

    @Test
    fun readerScreen_togglePlayPause_togglesPlayingAndWarmupBadge() {
        var state by mutableStateOf(
            ReaderUiState(
                tokens = sampleTokens,
                currentIndex = 9,
                isPlaying = false,
                warmupEnabled = true
            )
        )

        composeTestRule.setContent {
            ReaderTestHost(state = state, onStateChange = { state = it })
        }

        composeTestRule.onNodeWithTag("btn_play_pause").performClick()
        composeTestRule.waitForIdle()

        assertTrue(state.isPlaying)
        assertTrue(state.isWarmingUp)
        composeTestRule.onNodeWithTag("warmup_badge").assertIsDisplayed()

        // Tapping the ORP word stage pauses playback
        composeTestRule.onNodeWithTag("orp_word_display").performClick()
        composeTestRule.waitForIdle()

        assertFalse(state.isPlaying)
        assertFalse(state.isWarmingUp)
        composeTestRule.onNodeWithTag("paused_context_strip", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun readerScreen_stepForwardBackAndRestart_updatesIndex() {
        var state by mutableStateOf(
            ReaderUiState(
                tokens = sampleTokens,
                currentIndex = 0
            )
        )

        composeTestRule.setContent {
            ReaderTestHost(state = state, onStateChange = { state = it })
        }

        composeTestRule.onNodeWithTag("btn_step_forward").performClick()
        composeTestRule.waitForIdle()
        assertEquals(10, state.currentIndex)
        composeTestRule.onNodeWithTag("word_progress").assertTextEquals("11 / ${sampleTokens.size} words")

        composeTestRule.onNodeWithTag("btn_step_forward").performClick()
        composeTestRule.waitForIdle()
        assertEquals(20, state.currentIndex)

        composeTestRule.onNodeWithTag("btn_step_back").performClick()
        composeTestRule.waitForIdle()
        assertEquals(10, state.currentIndex)

        composeTestRule.onNodeWithTag("btn_restart").performClick()
        composeTestRule.waitForIdle()
        assertEquals(0, state.currentIndex)
        composeTestRule.onNodeWithTag("word_progress").assertTextEquals("1 / ${sampleTokens.size} words")
    }

    @Test
    fun settingsSheet_opensAndSwitchesToLightTheme() {
        var state by mutableStateOf(
            ReaderUiState(
                tokens = sampleTokens,
                currentIndex = 9,
                themeStyle = ReaderThemeStyle.DARK,
                pureAmoled = false,
                warmupEnabled = true,
                fontSize = ReaderFontSize.MEDIUM
            )
        )

        composeTestRule.setContent {
            ReaderTestHost(state = state, onStateChange = { state = it })
        }

        composeTestRule.onNodeWithTag("btn_open_settings").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("switch_pure_amoled").performClick()
        composeTestRule.onNodeWithTag("theme_light").performClick()
        composeTestRule.onNodeWithTag("font_size_large").performClick()
        composeTestRule.waitForIdle()

        assertEquals(ReaderThemeStyle.LIGHT, state.themeStyle)
        assertTrue(state.pureAmoled)
        assertEquals(ReaderFontSize.LARGE, state.fontSize)
    }

    @Test
    fun textInputSheet_opensAndLoadsCustomText() {
        var state by mutableStateOf(
            ReaderUiState(
                tokens = sampleTokens,
                currentIndex = 5
            )
        )

        composeTestRule.setContent {
            ReaderTestHost(state = state, onStateChange = { state = it })
        }

        composeTestRule.onNodeWithTag("btn_open_input").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("text_input_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("input_text_field")
            .performTextInput("Focus sharpens reading speed effortlessly.")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("input_word_count").assertTextContains("5 words")
        composeTestRule.onNodeWithTag("btn_start_reading").performClick()
        composeTestRule.waitForIdle()

        assertFalse(state.isInputSheetOpen)
        assertEquals(5, state.tokens.size)
        assertEquals(0, state.currentIndex)
        assertEquals("Focus", state.currentToken?.text)
        composeTestRule.onNodeWithTag("word_progress").assertTextEquals("1 / 5 words")
    }

    @Test
    fun longCompoundWord_autoFitsWithoutHorizontalOverflow() {
        val longTokens = RsvpTokenizer.tokenize("megvalósíthatóságáról")
        var state by mutableStateOf(
            ReaderUiState(
                tokens = longTokens,
                currentIndex = 0,
                fontSize = ReaderFontSize.LARGE
            )
        )

        composeTestRule.setContent {
            ReaderTestHost(state = state, onStateChange = { state = it })
        }

        val suffixLayout = composeTestRule
            .onNodeWithTag("orp_suffix", useUnmergedTree = true)
            .fetchSemanticsNode()
            .let { node ->
                val results = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                node.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action?.invoke(results)
                results.firstOrNull()
            }

        assertTrue("Expected suffix text layout result", suffixLayout != null)
        assertFalse("Long word suffix must not overflow horizontally", suffixLayout!!.didOverflowWidth)
    }

    @Test
    fun chaptersSheet_opensAndJumpsToSelectedSection() {
        val sections = listOf(
            DocumentSection("Chapter 1 · Foundations", 0),
            DocumentSection("Chapter 2 · Rhythm", 25)
        )
        var state by mutableStateOf(
            ReaderUiState(
                tokens = sampleTokens,
                currentIndex = 0,
                documentTitle = "Deep Focus",
                documentSourceType = DocumentSourceType.EPUB,
                sections = sections
            )
        )

        composeTestRule.setContent {
            ReaderTestHost(state = state, onStateChange = { state = it })
        }

        composeTestRule.onNodeWithTag("btn_open_chapters").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chapters_sheet").assertIsDisplayed()

        composeTestRule.onNodeWithTag("chapter_item_1").performClick()
        composeTestRule.waitForIdle()

        assertFalse(state.isChaptersSheetOpen)
        assertEquals(25, state.currentIndex)
    }

    @Test
    fun settingsSheet_trainingToggleExpandsControlsUpdatesTargetAndPace() {
        var state by mutableStateOf(
            ReaderUiState(
                tokens = sampleTokens,
                currentIndex = 9,
                trainingEnabled = false,
                trainingTargetWpm = 450,
                trainingPace = TrainingPace.STEADY
            )
        )

        composeTestRule.setContent {
            ReaderTestHost(state = state, onStateChange = { state = it })
        }

        composeTestRule.onNodeWithTag("btn_open_settings").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("switch_training").assertIsDisplayed()
        composeTestRule.onNodeWithTag("training_controls_section").assertDoesNotExist()

        composeTestRule.onNodeWithTag("switch_training").performClick()
        composeTestRule.mainClock.advanceTimeBy(500L)
        composeTestRule.waitForIdle()

        assertTrue(state.trainingEnabled)
        composeTestRule.onNodeWithTag("training_controls_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("training_target_readout").assertTextEquals("450 WPM")
        composeTestRule.onNodeWithTag("training_target_slider").assertIsDisplayed()
        composeTestRule.onNodeWithTag("training_pace_gentle").assertIsDisplayed()
        composeTestRule.onNodeWithTag("training_pace_steady").assertIsDisplayed()
        composeTestRule.onNodeWithTag("training_pace_intense").assertIsDisplayed()

        composeTestRule.onNodeWithTag("training_pace_intense").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(TrainingPace.INTENSE, state.trainingPace)

        composeTestRule.onNodeWithTag("training_pace_gentle").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(TrainingPace.GENTLE, state.trainingPace)

        composeTestRule.onNodeWithTag("training_target_slider")
            .performScrollTo()
            .performSemanticsAction(SemanticsActions.SetProgress) { it(612f) }
        composeTestRule.waitForIdle()
        assertEquals(600, state.trainingTargetWpm)
        composeTestRule.onNodeWithTag("training_target_readout").assertTextEquals("600 WPM")
    }

    @Test
    fun readerTopBar_trainingBadgeShowsProgressAndTargetReached() {
        var state by mutableStateOf(
            ReaderUiState(
                tokens = sampleTokens,
                currentIndex = 10,
                wpm = 250,
                trainingEnabled = true,
                trainingCurrentWpm = 265,
                trainingTargetWpm = 450
            )
        )

        composeTestRule.setContent {
            ReaderTestHost(state = state, onStateChange = { state = it })
        }

        composeTestRule.onNodeWithTag("wpm_readout").assertTextEquals("265 WPM")
        composeTestRule.onNodeWithTag("training_badge").assertIsDisplayed()
        composeTestRule.onNode(
            hasText("265 → 450 WPM") and hasAnyAncestor(hasTestTag("training_badge")),
            useUnmergedTree = true
        ).assertIsDisplayed()

        state = state.copy(trainingCurrentWpm = 450)
        composeTestRule.waitForIdle()

        assertTrue(state.isTrainingTargetReached)
        composeTestRule.onNodeWithTag("wpm_readout").assertTextEquals("450 WPM")
        composeTestRule.onNodeWithTag("training_badge").assertIsDisplayed()
        composeTestRule.onNode(
            hasText("450 WPM") and hasAnyAncestor(hasTestTag("training_badge")),
            useUnmergedTree = true
        ).assertIsDisplayed()
    }

    @Test
    @Config(sdk = [35], qualifiers = "hu-rHU-w412dp-h915dp-xxhdpi")
    fun settingsSheet_hungarianLocaleRendersEgyenletesWithoutClipping() {
        var state by mutableStateOf(
            ReaderUiState(
                tokens = sampleTokens,
                currentIndex = 9,
                trainingEnabled = true,
                trainingTargetWpm = 450,
                trainingPace = TrainingPace.STEADY,
                isSettingsSheetOpen = true
            )
        )

        composeTestRule.setContent {
            ReaderTestHost(state = state, onStateChange = { state = it })
        }
        settleUi()

        composeTestRule.onNodeWithText("Sebességtréning").assertIsDisplayed()
        composeTestRule.onNodeWithTag("training_pace_gentle").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("training_pace_steady").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("training_pace_intense").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithText("Kíméletes", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Egyenletes", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Intenzív", useUnmergedTree = true).assertIsDisplayed()

        val steadyLayout = composeTestRule
            .onNodeWithText("Egyenletes", useUnmergedTree = true)
            .fetchSemanticsNode()
            .let { node ->
                val results = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
                results.firstOrNull()
            }

        assertTrue("Expected Hungarian 'Egyenletes' text layout result", steadyLayout != null)
        assertFalse("Hungarian 'Egyenletes' must not overflow or ellipsize", steadyLayout!!.hasVisualOverflow)
    }

    @Test
    fun readerTopBar_warmupAndTrainingBadgesDoNotOverlapDuringFocusMode() {
        var state by mutableStateOf(
            ReaderUiState(
                tokens = sampleTokens,
                currentIndex = 9,
                isPlaying = true,
                isWarmingUp = true,
                wpm = 350,
                warmupEnabled = true,
                trainingEnabled = true,
                trainingCurrentWpm = 350,
                trainingTargetWpm = 450,
                documentTitle = "Deep Focus",
                sections = listOf(DocumentSection("Chapter 1 · Focus", 0))
            )
        )

        composeTestRule.setContent {
            ReaderTestHost(state = state, onStateChange = { state = it })
        }
        settleUi()

        composeTestRule.onNodeWithTag("top_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("warmup_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("training_badge").assertIsDisplayed()

        val warmupBounds = composeTestRule.onNodeWithTag("warmup_badge").getBoundsInRoot()
        val trainingBounds = composeTestRule.onNodeWithTag("training_badge").getBoundsInRoot()
        val overlaps = warmupBounds.left < trainingBounds.right &&
            warmupBounds.right > trainingBounds.left &&
            warmupBounds.top < trainingBounds.bottom &&
            warmupBounds.bottom > trainingBounds.top
        assertFalse("Warm-up and training badges must not overlap", overlaps)
    }

    @Test
    fun captureAllScreenshots_fullWindowConsistentSize() {
        val sampleSections = listOf(
            DocumentSection("Chapter 1 · Focus", 0),
            DocumentSection("Chapter 2 · Rhythm", 28)
        )
        val sampleRecent = listOf(
            RecentDocumentSummary(
                id = "1",
                title = "Deep Focus.epub",
                sourceType = DocumentSourceType.EPUB,
                wordCount = 42800,
                currentIndex = 12840,
                lastOpenedAt = 2000L
            ),
            RecentDocumentSummary(
                id = "2",
                title = "Cognitive Load Notes.pdf",
                sourceType = DocumentSourceType.PDF,
                wordCount = 6420,
                currentIndex = 2890,
                lastOpenedAt = 1000L
            )
        )
        var state by mutableStateOf(
            ReaderUiState(
                tokens = sampleTokens,
                currentIndex = 10, // "Recognition"
                isPlaying = false,
                wpm = 300,
                warmupEnabled = true,
                isWarmingUp = false,
                themeStyle = ReaderThemeStyle.DARK,
                pureAmoled = false,
                fontSize = ReaderFontSize.MEDIUM,
                documentTitle = "Deep Focus",
                documentSourceType = DocumentSourceType.EPUB,
                sections = sampleSections,
                recentDocuments = sampleRecent
            )
        )

        composeTestRule.setContent {
            ReaderTestHost(state = state, onStateChange = { state = it })
        }

        // 01: Dark theme (Rosé Pine palette), paused on "Recognition", reticle + context strip + controls
        settleUi()
        val shot1 = captureFullWindowBitmap()
        savePng(shot1, "01_reader_dark.png")

        // 02: Dark theme, Focus Mode playing with dimmed chrome, warm-up & training badges
        state = state.copy(
            currentIndex = 9, // "Optimal"
            isPlaying = true,
            isWarmingUp = true,
            wpm = 350,
            trainingEnabled = true,
            trainingCurrentWpm = 350,
            trainingTargetWpm = 450
        )
        settleUi()
        val shot2 = captureFullWindowBitmap()
        savePng(shot2, "02_reader_focus_playing.png")

        // 03: Light theme (warm paper), paused on "Optimal"
        state = state.copy(
            currentIndex = 9, // "Optimal"
            isPlaying = false,
            isWarmingUp = false,
            wpm = 325,
            trainingEnabled = false,
            trainingCurrentWpm = null,
            themeStyle = ReaderThemeStyle.LIGHT
        )
        settleUi()
        val shot3 = captureFullWindowBitmap()
        savePng(shot3, "03_reader_light.png")

        // 04: SettingsSheet open over Dark theme with expanded Speed Training controls
        state = state.copy(
            currentIndex = 10, // "Recognition"
            isPlaying = false,
            isWarmingUp = false,
            wpm = 300,
            themeStyle = ReaderThemeStyle.DARK,
            pureAmoled = false,
            warmupEnabled = true,
            fontSize = ReaderFontSize.MEDIUM,
            trainingEnabled = true,
            trainingCurrentWpm = null,
            trainingTargetWpm = 450,
            trainingPace = TrainingPace.STEADY,
            isSettingsSheetOpen = true
        )
        settleUi()
        val shot4 = captureFullWindowBitmap()
        savePng(shot4, "04_settings_sheet.png")

        // Verify exact consistent full-screen dimensions across all 4 screenshots
        assertTrue("Screenshot width must be positive", shot1.width > 0)
        assertTrue("Screenshot height must be positive", shot1.height > 0)
        assertEquals(shot1.width, shot2.width)
        assertEquals(shot1.height, shot2.height)
        assertEquals(shot1.width, shot3.width)
        assertEquals(shot1.height, shot3.height)
        assertEquals(shot1.width, shot4.width)
        assertEquals(shot1.height, shot4.height)
    }

    private fun settleUi() {
        composeTestRule.mainClock.advanceTimeBy(800L)
        ShadowLooper.idleMainLooper()
        composeTestRule.waitForIdle()
        ShadowLooper.idleMainLooper()
    }

    private fun captureFullWindowBitmap(): Bitmap {
        ShadowLooper.idleMainLooper()
        composeTestRule.waitForIdle()
        ShadowLooper.idleMainLooper()

        val rootNodes = composeTestRule.onAllNodes(isRoot(), useUnmergedTree = false).fetchSemanticsNodes()
        val baseView = (rootNodes.first().root as? ViewRootForTest)?.view?.rootView
            ?: error("Main Compose root is not a ViewRootForTest")

        val fullBitmap = Bitmap.createBitmap(
            baseView.width.coerceAtLeast(1),
            baseView.height.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(fullBitmap)
        baseView.draw(canvas)

        for (i in 1 until rootNodes.size) {
            val overlayView = (rootNodes[i].root as? ViewRootForTest)?.view?.rootView ?: continue
            val overlayBitmap = Bitmap.createBitmap(
                overlayView.width.coerceAtLeast(1),
                overlayView.height.coerceAtLeast(1),
                Bitmap.Config.ARGB_8888
            )
            overlayView.draw(Canvas(overlayBitmap))
            val left = ((fullBitmap.width - overlayBitmap.width) / 2f).coerceAtLeast(0f)
            val top = (fullBitmap.height - overlayBitmap.height).toFloat().coerceAtLeast(0f)
            canvas.drawBitmap(overlayBitmap, left, top, null)
        }
        return fullBitmap
    }

    private fun savePng(bitmap: Bitmap, filename: String) {
        val outFile = File(screenshotDir, filename)
        FileOutputStream(outFile).use { stream ->
            assertTrue("Failed to write $filename", bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream))
        }
    }
}
