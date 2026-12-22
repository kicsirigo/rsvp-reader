package com.rsvpread.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rsvpread.app.R
import com.rsvpread.app.data.ReaderFontSize
import com.rsvpread.app.domain.RsvpToken
import com.rsvpread.app.ui.theme.ReaderTheme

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
        // Top framing hairline with center ORP reticle tick
        ReticleGuide(
            lineColor = palette.borderSubtle.copy(alpha = 0.45f),
            tickColor = palette.orpAccent.copy(alpha = 0.72f),
            tickBelowLine = true
        )

        Spacer(modifier = Modifier.height(22.dp))

        // Fixed-height word stage anchored on the horizontal center axis
        Box(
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

                val wordSize = fontSize.wordSizeSp.sp
                val baseWordStyle = TextStyle(
                    fontSize = wordSize,
                    lineHeight = (fontSize.wordSizeSp * 1.18f).sp,
                    letterSpacing = 0.2.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = prefix,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("orp_prefix"),
                        style = baseWordStyle.copy(fontWeight = FontWeight.Medium),
                        color = palette.textPrimary,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                    Text(
                        text = focusChar,
                        modifier = Modifier.testTag("orp_focus_char"),
                        style = baseWordStyle.copy(fontWeight = FontWeight.Bold),
                        color = palette.orpAccent,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = suffix,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("orp_suffix"),
                        style = baseWordStyle.copy(fontWeight = FontWeight.Medium),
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

        // Bottom framing hairline with center ORP reticle tick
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

@Composable
private fun ReticleGuide(
    lineColor: androidx.compose.ui.graphics.Color,
    tickColor: androidx.compose.ui.graphics.Color,
    tickBelowLine: Boolean
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (!tickBelowLine) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(10.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(tickColor)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(lineColor)
        )
        if (tickBelowLine) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(10.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(tickColor)
            )
        }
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
