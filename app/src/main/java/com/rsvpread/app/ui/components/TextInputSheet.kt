package com.rsvpread.app.ui.components

import android.content.ClipboardManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rsvpread.app.R
import com.rsvpread.app.ui.theme.ReaderTabularStyles
import com.rsvpread.app.ui.theme.ReaderTheme

private val WHITESPACE_REGEX = Regex("\\s+")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextInputSheet(
    onDismiss: () -> Unit,
    onStartReading: (String) -> Unit,
    initialText: String = ""
) {
    val palette = ReaderTheme.palette
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draftText by rememberSaveable { mutableStateOf(initialText) }

    val wordCount = remember(draftText) {
        val trimmed = draftText.trim()
        if (trimmed.isEmpty()) 0 else trimmed.split(WHITESPACE_REGEX).size
    }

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
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("text_input_sheet"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header with title and live word count pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.input_sheet_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.textPrimary
                )

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = palette.pillContainer,
                    border = BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.7f))
                ) {
                    Text(
                        text = stringResource(R.string.input_sheet_word_count, wordCount),
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("input_word_count"),
                        style = ReaderTabularStyles.badge,
                        color = if (wordCount > 0) palette.accentText else palette.textSecondary
                    )
                }
            }

            // Multiline text field
            OutlinedTextField(
                value = draftText,
                onValueChange = { draftText = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 240.dp)
                    .testTag("input_text_field"),
                placeholder = {
                    Text(
                        text = stringResource(R.string.input_sheet_placeholder),
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textSecondary.copy(alpha = 0.65f)
                    )
                },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = palette.pillContainer,
                    unfocusedContainerColor = palette.pillContainer,
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.borderSubtle.copy(alpha = 0.75f),
                    cursorColor = palette.accent,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary
                )
            )

            // Secondary actions: Paste from clipboard + Clear
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        val clipText = clipboard?.primaryClip
                            ?.takeIf { it.itemCount > 0 }
                            ?.getItemAt(0)
                            ?.coerceToText(context)
                            ?.toString()
                        if (!clipText.isNullOrBlank()) {
                            draftText = clipText
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("btn_paste_clipboard"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.8f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = palette.pillContainer,
                        contentColor = palette.textPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = ReaderIcons.Paste,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = palette.accentText
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.input_sheet_paste_clipboard),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = { draftText = "" },
                    enabled = draftText.isNotEmpty(),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("btn_clear_text"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        palette.borderSubtle.copy(alpha = if (draftText.isNotEmpty()) 0.8f else 0.35f)
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = palette.pillContainer,
                        contentColor = palette.textPrimary,
                        disabledContentColor = palette.textSecondary.copy(alpha = 0.45f)
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = ReaderIcons.Close,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.input_sheet_clear),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            // Primary CTA
            Button(
                onClick = { onStartReading(draftText) },
                enabled = wordCount > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("btn_start_reading"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent,
                    disabledContainerColor = palette.pillContainer,
                    disabledContentColor = palette.textSecondary.copy(alpha = 0.45f)
                )
            ) {
                Text(
                    text = stringResource(R.string.input_sheet_start),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}
