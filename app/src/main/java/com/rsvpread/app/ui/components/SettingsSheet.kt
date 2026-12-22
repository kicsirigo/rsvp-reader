package com.rsvpread.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rsvpread.app.R
import com.rsvpread.app.data.ReaderFontSize
import com.rsvpread.app.data.ReaderThemeStyle
import com.rsvpread.app.ui.theme.DarkReaderPalette
import com.rsvpread.app.ui.theme.LightReaderPalette
import com.rsvpread.app.ui.theme.ReaderPalette
import com.rsvpread.app.ui.theme.ReaderTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    themeStyle: ReaderThemeStyle,
    pureAmoled: Boolean,
    warmupEnabled: Boolean,
    fontSize: ReaderFontSize,
    onSelectTheme: (ReaderThemeStyle) -> Unit,
    onTogglePureAmoled: (Boolean) -> Unit,
    onToggleWarmup: (Boolean) -> Unit,
    onSelectFontSize: (ReaderFontSize) -> Unit,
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
