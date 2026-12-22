package com.rsvpread.app.ui.components

import android.content.ClipboardManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rsvpread.app.R
import com.rsvpread.app.domain.DocumentSourceType
import com.rsvpread.app.domain.ImportErrorKind
import com.rsvpread.app.domain.RecentDocumentSummary
import com.rsvpread.app.ui.theme.ReaderTabularStyles
import com.rsvpread.app.ui.theme.ReaderTheme

private val WHITESPACE_REGEX = Regex("\\s+")
private val IMPORT_MIME_TYPES = arrayOf(
    "application/epub+zip",
    "application/pdf",
    "application/x-mobipocket-ebook",
    "application/vnd.palm",
    "application/octet-stream",
    "text/plain"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextInputSheet(
    recentDocuments: List<RecentDocumentSummary>,
    isImporting: Boolean,
    importError: ImportErrorKind?,
    onDismiss: () -> Unit,
    onStartReading: (String) -> Unit,
    onImportUri: (Uri) -> Unit,
    onOpenRecentDocument: (String) -> Unit,
    initialText: String = ""
) {
    val palette = ReaderTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportUri(uri)
        }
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
        TextInputSheetContent(
            recentDocuments = recentDocuments,
            isImporting = isImporting,
            importError = importError,
            onStartReading = onStartReading,
            onPickFile = { openDocumentLauncher.launch(IMPORT_MIME_TYPES) },
            onOpenRecentDocument = onOpenRecentDocument,
            initialText = initialText
        )
    }
}

@Composable
internal fun TextInputSheetContent(
    recentDocuments: List<RecentDocumentSummary>,
    isImporting: Boolean,
    importError: ImportErrorKind?,
    onStartReading: (String) -> Unit,
    onPickFile: () -> Unit,
    onOpenRecentDocument: (String) -> Unit,
    initialText: String = "",
    modifier: Modifier = Modifier
) {
    val palette = ReaderTheme.palette
    val context = LocalContext.current
    var draftText by rememberSaveable { mutableStateOf(initialText) }

    val wordCount = remember(draftText) {
        val trimmed = draftText.trim()
        if (trimmed.isEmpty()) 0 else trimmed.split(WHITESPACE_REGEX).size
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
            .testTag("text_input_sheet"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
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

        // Import EPUB / PDF / TXT button
        OutlinedButton(
            onClick = onPickFile,
            enabled = !isImporting,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("btn_import_file"),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = palette.pillContainer,
                contentColor = palette.textPrimary
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
        ) {
            if (isImporting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = palette.accent
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.input_sheet_importing),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accentText
                )
            } else {
                Icon(
                    imageVector = ReaderIcons.FileImport,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = palette.accentText
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.input_sheet_import_file),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary
                )
            }
        }

        if (importError != null) {
            val errorRes = when (importError) {
                ImportErrorKind.EMPTY_PDF -> R.string.import_error_empty_pdf
                ImportErrorKind.EMPTY_EPUB -> R.string.import_error_empty_epub
                ImportErrorKind.EMPTY_PRC -> R.string.import_error_empty_prc
                ImportErrorKind.DRM_PROTECTED -> R.string.import_error_drm_protected
                ImportErrorKind.GENERIC -> R.string.import_error_generic
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("import_error_banner"),
                shape = RoundedCornerShape(12.dp),
                color = palette.orpAccent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, palette.orpAccent.copy(alpha = 0.45f))
            ) {
                Text(
                    text = stringResource(errorRes),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary
                )
            }
        }

        // Multiline text field
        OutlinedTextField(
            value = draftText,
            onValueChange = { draftText = it },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 128.dp, max = 200.dp)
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
                    modifier = Modifier.size(17.dp),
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
            enabled = wordCount > 0 && !isImporting,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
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

        // Recent documents (last 5 saved locally with resume progress)
        if (recentDocuments.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.input_sheet_recent_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textSecondary
                )

                recentDocuments.forEachIndexed { index, doc ->
                    RecentDocumentRow(
                        doc = doc,
                        onClick = { onOpenRecentDocument(doc.id) },
                        modifier = Modifier.testTag("recent_doc_$index")
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentDocumentRow(
    doc: RecentDocumentSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ReaderTheme.palette
    val typeLabel = when (doc.sourceType) {
        DocumentSourceType.EPUB -> "EPUB"
        DocumentSourceType.PDF -> "PDF"
        DocumentSourceType.PRC -> "PRC"
        DocumentSourceType.TXT -> "TXT"
        else -> "TEXT"
    }

    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = palette.pillContainer,
        border = BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = ReaderIcons.BookOpen,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = palette.accentText
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(
                        R.string.input_sheet_recent_progress,
                        doc.progressPercent,
                        doc.wordCount
                    ),
                    style = ReaderTabularStyles.badge,
                    color = palette.textSecondary
                )
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = palette.cardSurface,
                border = BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.5f))
            ) {
                Text(
                    text = typeLabel,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    style = ReaderTabularStyles.badge,
                    color = palette.accentText
                )
            }
        }
    }
}
