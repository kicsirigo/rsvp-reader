package com.rsvpread.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rsvpread.app.R
import com.rsvpread.app.ui.theme.ReaderTabularStyles
import com.rsvpread.app.ui.theme.ReaderTheme
import kotlin.math.roundToInt

private const val MIN_WPM = 100f
private const val MAX_WPM = 800f
private const val WPM_STEP = 25
private const val WPM_SLIDER_STEPS = 27

@Composable
fun ControlsBar(
    progress: Float,
    isPlaying: Boolean,
    wpm: Int,
    hasTokens: Boolean,
    onTogglePlayPause: () -> Unit,
    onRestart: () -> Unit,
    onStepBack: () -> Unit,
    onStepForward: () -> Unit,
    onWpmChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ReaderTheme.palette
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 140),
        label = "readingProgress"
    )
    val playButtonElevation by animateDpAsState(
        targetValue = if (isPlaying) 3.dp else 10.dp,
        animationSpec = tween(durationMillis = 220),
        label = "playElevation"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape)
                .testTag("reading_progress"),
            color = palette.accent,
            trackColor = palette.pillContainer,
            strokeCap = StrokeCap.Round,
            drawStopIndicator = {}
        )

        // Transport controls row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TransportIconButton(
                icon = ReaderIcons.Restart,
                contentDescription = stringResource(R.string.action_restart),
                enabled = hasTokens,
                size = 44.dp,
                iconSize = 20.dp,
                onClick = onRestart,
                modifier = Modifier.testTag("btn_restart")
            )

            TransportIconButton(
                icon = ReaderIcons.SkipBack10,
                contentDescription = stringResource(R.string.action_jump_back),
                enabled = hasTokens,
                size = 48.dp,
                iconSize = 22.dp,
                onClick = onStepBack,
                modifier = Modifier.testTag("btn_step_back")
            )

            val playPauseDesc = stringResource(
                if (isPlaying) R.string.action_pause else R.string.action_play
            )
            Surface(
                onClick = onTogglePlayPause,
                enabled = hasTokens,
                modifier = Modifier
                    .size(68.dp)
                    .testTag("btn_play_pause")
                    .semantics { contentDescription = playPauseDesc },
                shape = CircleShape,
                color = if (hasTokens) palette.accent else palette.pillContainer,
                contentColor = if (hasTokens) palette.onAccent else palette.textSecondary,
                shadowElevation = if (hasTokens) playButtonElevation else 0.dp
            ) {
                AnimatedContent(
                    targetState = isPlaying,
                    transitionSpec = {
                        (fadeIn(tween(150)) + scaleIn(initialScale = 0.85f, animationSpec = tween(150))) togetherWith
                            (fadeOut(tween(120)) + scaleOut(targetScale = 0.85f, animationSpec = tween(120)))
                    },
                    label = "playPauseIcon",
                    contentAlignment = Alignment.Center
                ) { playing ->
                    Icon(
                        imageVector = if (playing) ReaderIcons.Pause else ReaderIcons.Play,
                        contentDescription = null,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            TransportIconButton(
                icon = ReaderIcons.SkipForward10,
                contentDescription = stringResource(R.string.action_jump_forward),
                enabled = hasTokens,
                size = 48.dp,
                iconSize = 22.dp,
                onClick = onStepForward,
                modifier = Modifier.testTag("btn_step_forward")
            )

            // Symmetric spacer matching Restart button width so Play/Pause stays optically centered
            Spacer(modifier = Modifier.size(44.dp))
        }

        // WPM control card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = palette.cardSurface,
            border = BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.65f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.wpm_value, wpm),
                        modifier = Modifier.testTag("wpm_readout"),
                        style = ReaderTabularStyles.wpmReadout,
                        color = palette.textPrimary
                    )
                }

                Slider(
                    value = wpm.toFloat().coerceIn(MIN_WPM, MAX_WPM),
                    onValueChange = { rawValue ->
                        val snapped = ((rawValue / WPM_STEP).roundToInt() * WPM_STEP)
                            .coerceIn(MIN_WPM.toInt(), MAX_WPM.toInt())
                        if (snapped != wpm) {
                            onWpmChange(snapped)
                        }
                    },
                    valueRange = MIN_WPM..MAX_WPM,
                    steps = WPM_SLIDER_STEPS,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wpm_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.pillContainer,
                        activeTickColor = Color.Transparent,
                        inactiveTickColor = Color.Transparent
                    )
                )
            }
        }
    }
}

@Composable
private fun TransportIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    size: Dp,
    iconSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ReaderTheme.palette
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .size(size)
            .semantics { this.contentDescription = contentDescription },
        shape = CircleShape,
        color = palette.cardSurface,
        contentColor = if (enabled) palette.textPrimary else palette.textSecondary.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.6f))
    ) {
        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}
