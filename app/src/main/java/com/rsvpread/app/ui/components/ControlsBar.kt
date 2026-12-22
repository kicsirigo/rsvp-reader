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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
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
    hasSections: Boolean,
    onTogglePlayPause: () -> Unit,
    onRestart: () -> Unit,
    onStepBack: () -> Unit,
    onStepForward: () -> Unit,
    onSeekToProgress: (Float) -> Unit,
    onOpenChaptersSheet: () -> Unit,
    onWpmChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ReaderTheme.palette
    val playButtonElevation by animateDpAsState(
        targetValue = if (isPlaying) 2.dp else 8.dp,
        animationSpec = tween(durationMillis = 220),
        label = "playElevation"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ScrubbableProgressBar(
            progress = progress,
            enabled = hasTokens,
            onSeek = onSeekToProgress,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("reading_progress")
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
                iconSize = 19.dp,
                onClick = onRestart,
                modifier = Modifier.testTag("btn_restart")
            )

            TransportIconButton(
                icon = ReaderIcons.SkipBack10,
                contentDescription = stringResource(R.string.action_jump_back),
                enabled = hasTokens,
                size = 48.dp,
                iconSize = 20.dp,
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
                    .size(64.dp)
                    .testTag("btn_play_pause")
                    .semantics { contentDescription = playPauseDesc },
                shape = CircleShape,
                color = if (hasTokens) palette.accent else palette.pillContainer,
                contentColor = if (hasTokens) palette.onAccent else palette.textSecondary,
                shadowElevation = if (hasTokens) playButtonElevation else 0.dp
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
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
                            modifier = Modifier
                                .size(24.dp)
                                .offset(x = if (playing) 0.dp else 1.dp)
                        )
                    }
                }
            }

            TransportIconButton(
                icon = ReaderIcons.SkipForward10,
                contentDescription = stringResource(R.string.action_jump_forward),
                enabled = hasTokens,
                size = 48.dp,
                iconSize = 20.dp,
                onClick = onStepForward,
                modifier = Modifier.testTag("btn_step_forward")
            )

            if (hasSections) {
                TransportIconButton(
                    icon = ReaderIcons.Chapters,
                    contentDescription = stringResource(R.string.action_chapters),
                    enabled = true,
                    size = 44.dp,
                    iconSize = 19.dp,
                    onClick = onOpenChaptersSheet,
                    modifier = Modifier.testTag("btn_open_chapters")
                )
            } else {
                // Symmetric spacer matching Restart button width so Play/Pause stays optically centered
                Spacer(modifier = Modifier.size(44.dp))
            }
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
private fun ScrubbableProgressBar(
    progress: Float,
    enabled: Boolean,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ReaderTheme.palette
    val currentOnSeek by rememberUpdatedState(onSeek)
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progress) }

    val targetProgress = if (isDragging) dragFraction else progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = if (isDragging) 0 else 140),
        label = "readingProgress"
    )
    val thumbRadiusDp by animateDpAsState(
        targetValue = if (isDragging) 7.dp else 5.dp,
        animationSpec = tween(durationMillis = 120),
        label = "progressThumbRadius"
    )
    val seekDesc = stringResource(R.string.progress_seek_description)

    Box(
        modifier = modifier
            .height(26.dp)
            .semantics { contentDescription = seekDesc }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val width = size.width.toFloat().coerceAtLeast(1f)
                    currentOnSeek((offset.x / width).coerceIn(0f, 1f))
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        dragFraction = (offset.x / width).coerceIn(0f, 1f)
                        currentOnSeek(dragFraction)
                    },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        dragFraction = (change.position.x / width).coerceIn(0f, 1f)
                        currentOnSeek(dragFraction)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
        ) {
            val trackHeight = 4.dp.toPx()
            val trackY = (size.height - trackHeight) / 2f
            val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

            drawRoundRect(
                color = palette.pillContainer,
                topLeft = Offset(0f, trackY),
                size = Size(size.width, trackHeight),
                cornerRadius = corner
            )

            val activeWidth = (size.width * animatedProgress).coerceIn(0f, size.width)
            if (activeWidth > 0f) {
                drawRoundRect(
                    color = palette.accent,
                    topLeft = Offset(0f, trackY),
                    size = Size(activeWidth, trackHeight),
                    cornerRadius = corner
                )
            }

            if (enabled) {
                val radius = thumbRadiusDp.toPx()
                val thumbX = activeWidth.coerceIn(radius, (size.width - radius).coerceAtLeast(radius))
                drawCircle(
                    color = palette.accent,
                    radius = radius,
                    center = Offset(thumbX, size.height / 2f)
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
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}
