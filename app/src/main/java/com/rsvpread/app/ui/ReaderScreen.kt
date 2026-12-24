package com.rsvpread.app.ui

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rsvpread.app.R
import com.rsvpread.app.data.ReaderFontSize
import com.rsvpread.app.data.ReaderThemeStyle
import com.rsvpread.app.data.TrainingPace
import com.rsvpread.app.domain.DocumentSection
import com.rsvpread.app.ui.components.ChaptersSheet
import com.rsvpread.app.ui.components.ControlsBar
import com.rsvpread.app.ui.components.OrpWordDisplay
import com.rsvpread.app.ui.components.ReaderIcons
import com.rsvpread.app.ui.components.SettingsSheet
import com.rsvpread.app.ui.components.TextInputSheet
import com.rsvpread.app.ui.theme.ReaderTabularStyles
import com.rsvpread.app.ui.theme.ReaderTheme

@Composable
fun ReaderScreen(
    uiState: ReaderUiState,
    onTogglePlayPause: () -> Unit,
    onRestart: () -> Unit,
    onStepBack: () -> Unit,
    onStepForward: () -> Unit,
    onSeekToProgress: (Float) -> Unit,
    onWpmChange: (Int) -> Unit,
    onOpenInputSheet: () -> Unit,
    onCloseInputSheet: () -> Unit,
    onLoadText: (String) -> Unit,
    onImportUri: (Uri) -> Unit,
    onOpenRecentDocument: (String) -> Unit,
    onOpenChaptersSheet: () -> Unit,
    onCloseChaptersSheet: () -> Unit,
    onJumpToSection: (DocumentSection) -> Unit,
    onOpenSettingsSheet: () -> Unit,
    onCloseSettingsSheet: () -> Unit,
    onSelectTheme: (ReaderThemeStyle) -> Unit,
    onTogglePureAmoled: (Boolean) -> Unit,
    onToggleWarmup: (Boolean) -> Unit,
    onSelectFontSize: (ReaderFontSize) -> Unit,
    onToggleTraining: (Boolean) -> Unit,
    onTrainingTargetWpmChange: (Int) -> Unit,
    onSelectTrainingPace: (TrainingPace) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ReaderTheme.palette

    // Focus Mode: dim top bar & bottom controls smoothly during playback so eyes lock onto ORP
    val chromeAlpha by animateFloatAsState(
        targetValue = if (uiState.isPlaying) 0.22f else 1f,
        animationSpec = tween(durationMillis = if (uiState.isPlaying) 450 else 180),
        label = "focusChromeAlpha"
    )

    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(
            palette.backgroundTop,
            palette.backgroundMid,
            palette.backgroundBottom
        )
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundBrush)
            .systemBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: reading progress + document title + paste/import + settings actions
            ReaderTopBar(
                documentTitle = uiState.documentTitle,
                currentSectionTitle = uiState.currentSectionTitle,
                wordCount = uiState.tokens.size,
                currentIndex = uiState.currentIndex,
                remainingSeconds = uiState.remainingSeconds,
                isWarmingUp = uiState.isWarmingUp,
                trainingEnabled = uiState.trainingEnabled,
                effectiveWpm = uiState.effectiveWpm,
                trainingTargetWpm = uiState.trainingTargetWpm,
                isTrainingTargetReached = uiState.isTrainingTargetReached,
                onOpenInputSheet = onOpenInputSheet,
                onOpenSettingsSheet = onOpenSettingsSheet,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = chromeAlpha }
                    .testTag("top_bar")
            )

            // Center ORP stage — always stays at full contrast
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                OrpWordDisplay(
                    tokens = uiState.tokens,
                    currentIndex = uiState.currentIndex,
                    isPlaying = uiState.isPlaying,
                    fontSize = uiState.fontSize,
                    onTogglePlayPause = onTogglePlayPause
                )
            }

            // Bottom transport & WPM controls
            ControlsBar(
                progress = uiState.progress,
                isPlaying = uiState.isPlaying,
                wpm = uiState.effectiveWpm,
                hasTokens = uiState.tokens.isNotEmpty(),
                hasSections = uiState.sections.isNotEmpty(),
                onTogglePlayPause = onTogglePlayPause,
                onRestart = onRestart,
                onStepBack = onStepBack,
                onStepForward = onStepForward,
                onSeekToProgress = onSeekToProgress,
                onOpenChaptersSheet = onOpenChaptersSheet,
                onWpmChange = onWpmChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = chromeAlpha }
                    .testTag("controls_bar")
            )
        }
    }

    if (uiState.isInputSheetOpen) {
        TextInputSheet(
            recentDocuments = uiState.recentDocuments,
            isImporting = uiState.isImporting,
            importError = uiState.importError,
            onDismiss = onCloseInputSheet,
            onStartReading = onLoadText,
            onImportUri = onImportUri,
            onOpenRecentDocument = onOpenRecentDocument
        )
    }

    if (uiState.isChaptersSheetOpen && uiState.sections.isNotEmpty()) {
        ChaptersSheet(
            documentTitle = uiState.documentTitle,
            sections = uiState.sections,
            currentSectionIndex = uiState.currentSectionIndex,
            onSelectSection = onJumpToSection,
            onDismiss = onCloseChaptersSheet
        )
    }

    if (uiState.isSettingsSheetOpen) {
        SettingsSheet(
            themeStyle = uiState.themeStyle,
            pureAmoled = uiState.pureAmoled,
            warmupEnabled = uiState.warmupEnabled,
            fontSize = uiState.fontSize,
            trainingEnabled = uiState.trainingEnabled,
            trainingTargetWpm = uiState.trainingTargetWpm,
            trainingPace = uiState.trainingPace,
            onSelectTheme = onSelectTheme,
            onTogglePureAmoled = onTogglePureAmoled,
            onToggleWarmup = onToggleWarmup,
            onSelectFontSize = onSelectFontSize,
            onToggleTraining = onToggleTraining,
            onTrainingTargetWpmChange = onTrainingTargetWpmChange,
            onSelectTrainingPace = onSelectTrainingPace,
            onDismiss = onCloseSettingsSheet
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReaderTopBar(
    documentTitle: String?,
    currentSectionTitle: String?,
    wordCount: Int,
    currentIndex: Int,
    remainingSeconds: Int,
    isWarmingUp: Boolean,
    trainingEnabled: Boolean,
    effectiveWpm: Int,
    trainingTargetWpm: Int,
    isTrainingTargetReached: Boolean,
    onOpenInputSheet: () -> Unit,
    onOpenSettingsSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ReaderTheme.palette
    val displayedWord = if (wordCount == 0) 0 else (currentIndex + 1).coerceAtMost(wordCount)
    val remainingText = formatRemainingTime(remainingSeconds)

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (!documentTitle.isNullOrBlank()) {
                val subtitle = if (!currentSectionTitle.isNullOrBlank()) {
                    "$documentTitle · $currentSectionTitle"
                } else {
                    documentTitle
                }
                Text(
                    text = subtitle,
                    modifier = Modifier.testTag("document_title"),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accentText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = stringResource(R.string.word_progress, displayedWord, wordCount),
                modifier = Modifier.testTag("word_progress"),
                style = ReaderTabularStyles.wordProgress,
                color = palette.textPrimary
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = remainingText,
                    modifier = Modifier.testTag("time_remaining"),
                    style = ReaderTabularStyles.timeRemaining,
                    color = palette.textSecondary
                )

                AnimatedVisibility(
                    visible = isWarmingUp,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(180))
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = palette.pillContainer,
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("warmup_badge"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = ReaderIcons.Sparkle,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = palette.accentText
                            )
                            Text(
                                text = stringResource(R.string.warmup_active_badge),
                                style = ReaderTabularStyles.badge,
                                color = palette.accentText
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = trainingEnabled,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(180))
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = palette.pillContainer,
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("training_badge"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isTrainingTargetReached) ReaderIcons.Check else ReaderIcons.Training,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = palette.accentText
                            )
                            Text(
                                text = if (isTrainingTargetReached) {
                                    stringResource(R.string.wpm_value, effectiveWpm)
                                } else {
                                    stringResource(R.string.training_badge_progress, effectiveWpm, trainingTargetWpm)
                                },
                                style = ReaderTabularStyles.badge,
                                color = palette.accentText,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val pasteLabel = stringResource(R.string.action_paste_text)
            Surface(
                onClick = onOpenInputSheet,
                modifier = Modifier
                    .testTag("btn_open_input")
                    .semantics { contentDescription = pasteLabel },
                shape = RoundedCornerShape(999.dp),
                color = palette.cardSurface,
                contentColor = palette.textPrimary,
                border = BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.65f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = ReaderIcons.FileImport,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = palette.accentText
                    )
                    Text(
                        text = pasteLabel,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            val settingsLabel = stringResource(R.string.action_settings)
            Surface(
                onClick = onOpenSettingsSheet,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("btn_open_settings")
                    .semantics { contentDescription = settingsLabel },
                shape = CircleShape,
                color = palette.cardSurface,
                contentColor = palette.textPrimary,
                border = BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.65f))
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = ReaderIcons.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun formatRemainingTime(remainingSeconds: Int): String {
    val safeSeconds = remainingSeconds.coerceAtLeast(0)
    val minutes = safeSeconds / 60
    val seconds = safeSeconds % 60
    return if (minutes > 0) {
        stringResource(R.string.time_remaining_minutes, minutes, seconds)
    } else {
        stringResource(R.string.time_remaining_seconds, seconds)
    }
}
