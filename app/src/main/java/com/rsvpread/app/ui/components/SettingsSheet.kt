package com.rsvpread.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rsvpread.app.R
import com.rsvpread.app.data.ReaderFontSize
import com.rsvpread.app.data.ReaderThemeStyle
import com.rsvpread.app.data.TrainingPace
import com.rsvpread.app.ui.theme.DarkReaderPalette
import com.rsvpread.app.ui.theme.LightReaderPalette
import com.rsvpread.app.ui.theme.ReaderPalette
import com.rsvpread.app.ui.theme.ReaderTabularStyles
import com.rsvpread.app.ui.theme.ReaderTheme
import kotlin.math.roundToInt

private const val MIN_TRAINING_TARGET_WPM = 200f
private const val MAX_TRAINING_TARGET_WPM = 800f
private const val TRAINING_TARGET_STEP = 25
private const val TRAINING_TARGET_SLIDER_STEPS = 23

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    themeStyle: ReaderThemeStyle,
    pureAmoled: Boolean,
    warmupEnabled: Boolean,
    fontSize: ReaderFontSize,
    trainingEnabled: Boolean,
    trainingTargetWpm: Int,
    trainingPace: TrainingPace,
    onSelectTheme: (ReaderThemeStyle) -> Unit,
    onTogglePureAmoled: (Boolean) -> Unit,
    onToggleWarmup: (Boolean) -> Unit,
    onSelectFontSize: (ReaderFontSize) -> Unit,
    onToggleTraining: (Boolean) -> Unit,
    onTrainingTargetWpmChange: (Int) -> Unit,
    onSelectTrainingPace: (TrainingPace) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = ReaderTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.cardSurface,
        contentColor = palette.textPrimary,
        dragHandle = {
            Surface(
                modifier = Modifier.padding(vertical = 12.dp),
                color = palette.borderSubtle,
                shape = RoundedCornerShape(999.dp)
            ) {
                Spacer(modifier = Modifier.size(width = 36.dp, height = 4.dp))
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("settings_sheet"),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall,
                color = palette.textPrimary
            )

            // Theme selector section
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.settings_theme_label),
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textSecondary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ThemeOptionCard(
                        title = stringResource(R.string.settings_theme_dark),
                        previewPalette = DarkReaderPalette,
                        selected = themeStyle == ReaderThemeStyle.DARK,
                        onClick = { onSelectTheme(ReaderThemeStyle.DARK) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_dark")
                    )

                    ThemeOptionCard(
                        title = stringResource(R.string.settings_theme_light),
                        previewPalette = LightReaderPalette,
                        selected = themeStyle == ReaderThemeStyle.LIGHT,
                        onClick = { onSelectTheme(ReaderThemeStyle.LIGHT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_light")
                    )
                }
            }

            // Switches group card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = palette.pillContainer,
                border = BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsToggleRow(
                        title = stringResource(R.string.settings_amoled_title),
                        subtitle = stringResource(R.string.settings_amoled_subtitle),
                        checked = pureAmoled && themeStyle == ReaderThemeStyle.DARK,
                        enabled = themeStyle == ReaderThemeStyle.DARK,
                        onCheckedChange = onTogglePureAmoled,
                        switchTag = "switch_pure_amoled"
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(1.dp)
                            .background(palette.borderSubtle.copy(alpha = 0.35f))
                    )

                    SettingsToggleRow(
                        title = stringResource(R.string.settings_warmup_title),
                        subtitle = stringResource(R.string.settings_warmup_subtitle),
                        checked = warmupEnabled,
                        onCheckedChange = onToggleWarmup,
                        switchTag = "switch_warmup"
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(1.dp)
                            .background(palette.borderSubtle.copy(alpha = 0.35f))
                    )

                    SettingsToggleRow(
                        title = stringResource(R.string.settings_training_title),
                        subtitle = stringResource(R.string.settings_training_subtitle),
                        checked = trainingEnabled,
                        onCheckedChange = onToggleTraining,
                        switchTag = "switch_training"
                    )

                    AnimatedVisibility(
                        visible = trainingEnabled,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 16.dp)
                                .testTag("training_controls_section"),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(palette.borderSubtle.copy(alpha = 0.35f))
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_training_target_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textSecondary
                                )
                                Text(
                                    text = stringResource(R.string.wpm_value, trainingTargetWpm),
                                    modifier = Modifier.testTag("training_target_readout"),
                                    style = ReaderTabularStyles.wpmReadout,
                                    color = palette.accentText
                                )
                            }

                            Slider(
                                value = trainingTargetWpm.toFloat()
                                    .coerceIn(MIN_TRAINING_TARGET_WPM, MAX_TRAINING_TARGET_WPM),
                                onValueChange = { rawValue ->
                                    val snapped = ((rawValue / TRAINING_TARGET_STEP).roundToInt() * TRAINING_TARGET_STEP)
                                        .coerceIn(
                                            MIN_TRAINING_TARGET_WPM.toInt(),
                                            MAX_TRAINING_TARGET_WPM.toInt()
                                        )
                                    if (snapped != trainingTargetWpm) {
                                        onTrainingTargetWpmChange(snapped)
                                    }
                                },
                                valueRange = MIN_TRAINING_TARGET_WPM..MAX_TRAINING_TARGET_WPM,
                                steps = TRAINING_TARGET_SLIDER_STEPS,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("training_target_slider"),
                                colors = SliderDefaults.colors(
                                    thumbColor = palette.accent,
                                    activeTrackColor = palette.accent,
                                    inactiveTrackColor = palette.borderSubtle.copy(alpha = 0.5f),
                                    activeTickColor = Color.Transparent,
                                    inactiveTickColor = Color.Transparent
                                )
                            )

                            Text(
                                text = stringResource(R.string.settings_training_pace_label),
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textSecondary
                            )

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = palette.cardSurface,
                                border = BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.65f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    TrainingPaceSegment(
                                        title = stringResource(R.string.settings_training_pace_gentle),
                                        detail = stringResource(R.string.settings_training_pace_gentle_detail),
                                        selected = trainingPace == TrainingPace.GENTLE,
                                        onClick = { onSelectTrainingPace(TrainingPace.GENTLE) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("training_pace_gentle")
                                    )
                                    TrainingPaceSegment(
                                        title = stringResource(R.string.settings_training_pace_steady),
                                        detail = stringResource(R.string.settings_training_pace_steady_detail),
                                        selected = trainingPace == TrainingPace.STEADY,
                                        onClick = { onSelectTrainingPace(TrainingPace.STEADY) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("training_pace_steady")
                                    )
                                    TrainingPaceSegment(
                                        title = stringResource(R.string.settings_training_pace_intense),
                                        detail = stringResource(R.string.settings_training_pace_intense_detail),
                                        selected = trainingPace == TrainingPace.INTENSE,
                                        onClick = { onSelectTrainingPace(TrainingPace.INTENSE) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("training_pace_intense")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Word size segmented pills
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.settings_font_size_label),
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textSecondary
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = palette.pillContainer,
                    border = BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.65f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FontSizeSegment(
                            label = stringResource(R.string.settings_font_small),
                            selected = fontSize == ReaderFontSize.SMALL,
                            onClick = { onSelectFontSize(ReaderFontSize.SMALL) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("font_size_small")
                        )
                        FontSizeSegment(
                            label = stringResource(R.string.settings_font_medium),
                            selected = fontSize == ReaderFontSize.MEDIUM,
                            onClick = { onSelectFontSize(ReaderFontSize.MEDIUM) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("font_size_medium")
                        )
                        FontSizeSegment(
                            label = stringResource(R.string.settings_font_large),
                            selected = fontSize == ReaderFontSize.LARGE,
                            onClick = { onSelectFontSize(ReaderFontSize.LARGE) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("font_size_large")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeOptionCard(
    title: String,
    previewPalette: ReaderPalette,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activePalette = ReaderTheme.palette
    val borderColor = if (selected) activePalette.accent else activePalette.borderSubtle.copy(alpha = 0.65f)
    val containerColor = if (selected) activePalette.cardSurfaceHighlighted else activePalette.pillContainer

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(width = if (selected) 1.5.dp else 1.dp, color = borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ColorSwatchDot(color = previewPalette.backgroundTop, borderColor = previewPalette.borderSubtle)
                    ColorSwatchDot(color = previewPalette.cardSurface, borderColor = previewPalette.borderSubtle)
                    ColorSwatchDot(color = previewPalette.accent, borderColor = Color.Transparent)
                    ColorSwatchDot(color = previewPalette.orpAccent, borderColor = Color.Transparent)
                }

                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(activePalette.accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = ReaderIcons.Check,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = activePalette.onAccent
                        )
                    }
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = activePalette.textPrimary
            )
        }
    }
}

@Composable
private fun ColorSwatchDot(
    color: Color,
    borderColor: Color
) {
    Box(
        modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(color)
            .then(
                if (borderColor != Color.Transparent) {
                    Modifier.border(1.dp, borderColor.copy(alpha = 0.8f), CircleShape)
                } else {
                    Modifier
                }
            )
    )
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTag: String,
    enabled: Boolean = true
) {
    val palette = ReaderTheme.palette

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, role = Role.Switch, onClick = { onCheckedChange(!checked) })
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }

        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(switchTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.cardSurface,
                uncheckedBorderColor = palette.borderSubtle
            )
        )
    }
}

@Composable
private fun FontSizeSegment(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ReaderTheme.palette
    Surface(
        onClick = onClick,
        modifier = modifier.height(40.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) palette.accent else Color.Transparent,
        contentColor = if (selected) palette.onAccent else palette.textSecondary
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun TrainingPaceSegment(
    title: String,
    detail: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ReaderTheme.palette
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) palette.accent else Color.Transparent,
        contentColor = if (selected) palette.onAccent else palette.textSecondary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val baseStyle = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
            val textMeasurer = rememberTextMeasurer()

            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val maxWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val fittedFontSize = remember(title, selected, maxWidthPx) {
                    val baseSp = 12f
                    val measuredWidth = textMeasurer.measure(
                        text = title,
                        style = baseStyle.copy(fontSize = baseSp.sp),
                        maxLines = 1,
                        softWrap = false
                    ).size.width.toFloat()
                    if (measuredWidth <= maxWidthPx) {
                        baseSp.sp
                    } else {
                        val scaled = (baseSp * (maxWidthPx / measuredWidth) * 0.94f)
                            .coerceIn(9f, baseSp)
                        scaled.sp
                    }
                }

                Text(
                    text = title,
                    style = baseStyle.copy(fontSize = fittedFontSize),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    // Retain non-null onTextLayout so SemanticsActions.GetTextLayoutResult reads the laid-out TextLayoutResult accurately.
                    onTextLayout = {}
                )
            }
            Text(
                text = detail,
                style = ReaderTabularStyles.badge,
                color = if (selected) palette.onAccent.copy(alpha = 0.85f) else palette.textSecondary.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
