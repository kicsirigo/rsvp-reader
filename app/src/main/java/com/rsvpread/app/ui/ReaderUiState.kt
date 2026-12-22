package com.rsvpread.app.ui

import com.rsvpread.app.data.ReaderFontSize
import com.rsvpread.app.data.ReaderThemeStyle
import com.rsvpread.app.domain.RsvpToken
import com.rsvpread.app.domain.RsvpTokenizer

data class ReaderUiState(
    val tokens: List<RsvpToken> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val wpm: Int = 250,
    val warmupEnabled: Boolean = true,
    val isWarmingUp: Boolean = false,
    val themeStyle: ReaderThemeStyle = ReaderThemeStyle.TOKYO_NIGHT,
    val pureAmoled: Boolean = false,
    val fontSize: ReaderFontSize = ReaderFontSize.MEDIUM,
    val isInputSheetOpen: Boolean = false,
    val isSettingsSheetOpen: Boolean = false
) {
    val currentToken: RsvpToken?
        get() = tokens.getOrNull(currentIndex)

    val progress: Float
        get() = when {
            tokens.isEmpty() -> 0f
            tokens.size == 1 -> 1f
            else -> (currentIndex.toFloat() / (tokens.size - 1).toFloat()).coerceIn(0f, 1f)
        }

    val remainingSeconds: Int
        get() = RsvpTokenizer.estimateRemainingSeconds(tokens, currentIndex, wpm)
}
