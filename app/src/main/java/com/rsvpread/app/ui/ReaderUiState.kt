package com.rsvpread.app.ui

import com.rsvpread.app.data.ReaderFontSize
import com.rsvpread.app.data.ReaderThemeStyle
import com.rsvpread.app.data.TrainingPace
import com.rsvpread.app.domain.DocumentSection
import com.rsvpread.app.domain.DocumentSourceType
import com.rsvpread.app.domain.ImportErrorKind
import com.rsvpread.app.domain.RecentDocumentSummary
import com.rsvpread.app.domain.RsvpToken
import com.rsvpread.app.domain.RsvpTokenizer

data class ReaderUiState(
    val tokens: List<RsvpToken> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val wpm: Int = 250,
    val warmupEnabled: Boolean = true,
    val isWarmingUp: Boolean = false,
    val themeStyle: ReaderThemeStyle = ReaderThemeStyle.DARK,
    val pureAmoled: Boolean = false,
    val fontSize: ReaderFontSize = ReaderFontSize.MEDIUM,
    val trainingEnabled: Boolean = false,
    val trainingTargetWpm: Int = 450,
    val trainingPace: TrainingPace = TrainingPace.STEADY,
    val trainingCurrentWpm: Int? = null,
    val isInputSheetOpen: Boolean = false,
    val isSettingsSheetOpen: Boolean = false,
    val isChaptersSheetOpen: Boolean = false,
    val documentId: String? = null,
    val documentTitle: String? = null,
    val documentSourceType: DocumentSourceType = DocumentSourceType.SAMPLE,
    val sections: List<DocumentSection> = emptyList(),
    val recentDocuments: List<RecentDocumentSummary> = emptyList(),
    val isImporting: Boolean = false,
    val importError: ImportErrorKind? = null
) {
    val currentToken: RsvpToken?
        get() = tokens.getOrNull(currentIndex)

    val effectiveWpm: Int
        get() = if (trainingEnabled) (trainingCurrentWpm ?: wpm) else wpm

    val isTrainingTargetReached: Boolean
        get() = trainingEnabled && effectiveWpm >= trainingTargetWpm

    val progress: Float
        get() = if (tokens.size <= 1) {
            0f
        } else {
            (currentIndex.toFloat() / (tokens.size - 1).toFloat()).coerceIn(0f, 1f)
        }

    val remainingSeconds: Int
        get() = RsvpTokenizer.estimateRemainingSeconds(tokens, currentIndex, effectiveWpm)

    val currentSectionIndex: Int
        get() = sections.indexOfLast { it.startWordIndex <= currentIndex }
            .coerceAtLeast(if (sections.isNotEmpty()) 0 else -1)

    val currentSectionTitle: String?
        get() = sections.getOrNull(currentSectionIndex)?.title
}
