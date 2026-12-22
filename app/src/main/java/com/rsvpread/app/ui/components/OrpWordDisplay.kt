package com.rsvpread.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rsvpread.app.R
import com.rsvpread.app.data.ReaderFontSize
import com.rsvpread.app.domain.RsvpToken
import com.rsvpread.app.ui.theme.ReaderTheme

private const val ORP_AXIS_FRACTION = 0.36f
private const val MIN_AUTO_FIT_FONT_SP = 16f
private const val AUTO_FIT_SAFETY_FACTOR = 0.96f

@Composable
fun OrpWordDisplay(
    tokens: List<RsvpToken>,
    currentIndex: Int,
    isPlaying: Boolean,
    fontSize: ReaderFontSize,
    onTogglePlayPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ReaderTheme.palette
    val tapHint = stringResource(R.string.tap_to_play_hint)
    val currentToken = tokens.getOrNull(currentIndex)
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("orp_word_display")
            .semantics { contentDescription = tapHint }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onTogglePlayPause
            )
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top framing hairline with ORP reticle tick locked to ORP_AXIS_FRACTION
        ReticleGuide(
            lineColor = palette.borderSubtle.copy(alpha = 0.45f),
            tickColor = palette.orpAccent.copy(alpha = 0.72f),
            tickBelowLine = true
        )

        Spacer(modifier = Modifier.height(22.dp))

        // Fixed-height word stage anchored on the 36% ORP vertical axis with auto-fit scaling
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp),
            contentAlignment = Alignment.Center
        ) {
            if (currentToken == null || currentToken.text.isEmpty()) {
                Text(
                    text = stringResource(R.string.empty_reader_prompt),
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textSecondary,
                    textAlign = TextAlign.Center
                )
            } else {
                val safeOrp = currentToken.orpIndex.coerceIn(0, currentToken.text.lastIndex)
                val prefix = currentToken.text.substring(0, safeOrp)
                val focusChar = currentToken.text.substring(safeOrp, safeOrp + 1)
                val suffix = currentToken.text.substring(safeOrp + 1)

                val density = LocalDensity.current
                val textMeasurer = rememberTextMeasurer()
                val totalWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val axisX = totalWidthPx * ORP_AXIS_FRACTION

                val baseSizeSp = fontSize.wordSizeSp
                val fitted = remember(prefix, focusChar, suffix, baseSizeSp, totalWidthPx) {
                    val baseStyle = TextStyle(
                        fontSize = baseSizeSp.sp,
                        lineHeight = (baseSizeSp * 1.18f).sp,
                        letterSpacing = 0.2.sp
                    )
                    val prefixWidth = if (prefix.isEmpty()) {
                        0f
                    } else {
                        textMeasurer.measure(
                            text = prefix,
                            style = baseStyle.copy(fontWeight = FontWeight.Medium),
                            maxLines = 1,
                            softWrap = false
                        ).size.width.toFloat()
                    }
                    val focusWidth = textMeasurer.measure(
                        text = focusChar,
                        style = baseStyle.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        softWrap = false
                    ).size.width.toFloat().coerceAtLeast(1f)
                    val suffixWidth = if (suffix.isEmpty()) {
                        0f
                    } else {
                        textMeasurer.measure(
                            text = suffix,
                            style = baseStyle.copy(fontWeight = FontWeight.Medium),
                            maxLines = 1,
                            softWrap = false
                        ).size.width.toFloat()
                    }

                    val availLeft = (axisX - focusWidth / 2f).coerceAtLeast(1f)
                    val availRight = (totalWidthPx - axisX - focusWidth / 2f).coerceAtLeast(1f)

                    val scaleLeft = if (prefixWidth > availLeft) availLeft / prefixWidth else 1f
                    val scaleRight = if (suffixWidth > availRight) availRight / suffixWidth else 1f
                    val rawScale = minOf(1f, scaleLeft, scaleRight)

                    val resolvedSizeSp = if (rawScale < 1f) {
                        (baseSizeSp * rawScale * AUTO_FIT_SAFETY_FACTOR)
                            .coerceAtLeast(MIN_AUTO_FIT_FONT_SP)
                    } else {
                        baseSizeSp
                    }

                    val resolvedFocusWidth = if (resolvedSizeSp == baseSizeSp) {
                        focusWidth
                    } else {
                        textMeasurer.measure(
                            text = focusChar,
                            style = TextStyle(
                                fontSize = resolvedSizeSp.sp,
                                lineHeight = (resolvedSizeSp * 1.18f).sp,
                                letterSpacing = 0.2.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            softWrap = false
                        ).size.width.toFloat().coerceAtLeast(1f)
                    }

                    FittedWordMetrics(
                        fontSizeSp = resolvedSizeSp,
                        leftSlotPx = (axisX - resolvedFocusWidth / 2f).coerceAtLeast(0f),
                        rightSlotPx = (totalWidthPx - axisX - resolvedFocusWidth / 2f).coerceAtLeast(0f)
                    )
                }

                val wordStyle = TextStyle(
                    fontSize = fitted.fontSizeSp.sp,
                    lineHeight = (fitted.fontSizeSp * 1.18f).sp,
                    letterSpacing = 0.2.sp
                )
                val leftSlotDp = with(density) { fitted.leftSlotPx.toDp() }
                val rightSlotDp = with(density) { fitted.rightSlotPx.toDp() }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = prefix,
                        modifier = Modifier
                            .width(leftSlotDp)
                            .testTag("orp_prefix"),
                        style = wordStyle.copy(fontWeight = FontWeight.Medium),
                        color = palette.textPrimary,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                    Text(
                        text = focusChar,
                        modifier = Modifier.testTag("orp_focus_char"),
                        style = wordStyle.copy(fontWeight = FontWeight.Bold),
                        color = palette.orpAccent,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = suffix,
                        modifier = Modifier
                            .width(rightSlotDp)
                            .testTag("orp_suffix"),
                        style = wordStyle.copy(fontWeight = FontWeight.Medium),
                        color = palette.textPrimary,
                        textAlign = TextAlign.Start,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Bottom framing hairline with ORP reticle tick locked to ORP_AXIS_FRACTION
        ReticleGuide(
            lineColor = palette.borderSubtle.copy(alpha = 0.45f),
            tickColor = palette.orpAccent.copy(alpha = 0.72f),
            tickBelowLine = false
        )

        Spacer(modifier = Modifier.height(18.dp))

        // Reserved vertical slot so the ORP reticle stays rock-steady on play/pause
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = !isPlaying && tokens.isNotEmpty(),
                enter = fadeIn(animationSpec = tween(durationMillis = 240)),
                exit = fadeOut(animationSpec = tween(durationMillis = 160))
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ContextStrip(
                        tokens = tokens,
                        currentIndex = currentIndex
                    )
                    Text(
                        text = tapHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary.copy(alpha = 0.58f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

private data class FittedWordMetrics(
    val fontSizeSp: Float,
    val leftSlotPx: Float,
    val rightSlotPx: Float
)

@Composable
private fun ReticleGuide(
    lineColor: Color,
    tickColor: Color,
    tickBelowLine: Boolean
) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(11.dp)
    ) {
        val lineHeightPx = 1.dp.toPx()
        val tickWidthPx = 2.dp.toPx()
        val tickHeightPx = 10.dp.toPx()
        val axisX = size.width * ORP_AXIS_FRACTION

        val lineY = if (tickBelowLine) 0f else size.height - lineHeightPx
        drawRect(
            color = lineColor,
            topLeft = Offset(0f, lineY),
            size = Size(size.width, lineHeightPx)
        )

        val tickY = if (tickBelowLine) lineHeightPx else 0f
        drawRoundRect(
            color = tickColor,
            topLeft = Offset(axisX - tickWidthPx / 2f, tickY),
            size = Size(tickWidthPx, tickHeightPx),
            cornerRadius = CornerRadius(tickWidthPx / 2f, tickWidthPx / 2f)
        )
    }
}

@Composable
private fun ContextStrip(
    tokens: List<RsvpToken>,
    currentIndex: Int
) {
    val palette = ReaderTheme.palette
    val start = (currentIndex - 3).coerceAtLeast(0)
    val end = (currentIndex + 3).coerceAtMost(tokens.lastIndex)

    val contextText = remember(tokens, currentIndex, palette.accentText, palette.textSecondary) {
        buildAnnotatedString {
            if (start > 0) {
                withStyle(SpanStyle(color = palette.textSecondary.copy(alpha = 0.35f))) {
                    append("… ")
                }
            }
            for (i in start..end) {
                val distance = kotlin.math.abs(i - currentIndex)
                val style = if (i == currentIndex) {
                    SpanStyle(
                        color = palette.accentText,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    val fadeAlpha = when (distance) {
                        1 -> 0.72f
                        2 -> 0.52f
                        else -> 0.36f
                    }
                    SpanStyle(
                        color = palette.textSecondary.copy(alpha = fadeAlpha),
                        fontWeight = FontWeight.Normal
                    )
                }
                withStyle(style) {
                    append(tokens[i].text)
                }
                if (i < end) {
                    append(" ")
                }
            }
            if (end < tokens.lastIndex) {
                withStyle(SpanStyle(color = palette.textSecondary.copy(alpha = 0.35f))) {
                    append(" …")
                }
            }
        }
    }

    Text(
        text = contextText,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .testTag("paused_context_strip"),
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}
