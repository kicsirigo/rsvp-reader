package com.rsvpread.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rsvpread.app.R
import com.rsvpread.app.domain.DocumentSection
import com.rsvpread.app.ui.theme.ReaderTabularStyles
import com.rsvpread.app.ui.theme.ReaderTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChaptersSheet(
    documentTitle: String?,
    sections: List<DocumentSection>,
    currentSectionIndex: Int,
    onSelectSection: (DocumentSection) -> Unit,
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
        ChaptersSheetContent(
            documentTitle = documentTitle,
            sections = sections,
            currentSectionIndex = currentSectionIndex,
            onSelectSection = onSelectSection
        )
    }
}

@Composable
internal fun ChaptersSheetContent(
    documentTitle: String?,
    sections: List<DocumentSection>,
    currentSectionIndex: Int,
    onSelectSection: (DocumentSection) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = ReaderTheme.palette

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
            .testTag("chapters_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.chapters_sheet_title),
                style = MaterialTheme.typography.headlineSmall,
                color = palette.textPrimary
            )
            if (!documentTitle.isNullOrBlank()) {
                Text(
                    text = documentTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 380.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(sections) { index, section ->
                val isCurrent = index == currentSectionIndex
                Surface(
                    onClick = { onSelectSection(section) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chapter_item_$index"),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isCurrent) palette.cardSurfaceHighlighted else palette.pillContainer,
                    border = BorderStroke(
                        width = if (isCurrent) 1.5.dp else 1.dp,
                        color = if (isCurrent) palette.accent else palette.borderSubtle.copy(alpha = 0.55f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = section.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isCurrent) palette.accentText else palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.chapters_word_position, section.startWordIndex + 1),
                                style = ReaderTabularStyles.badge,
                                color = palette.textSecondary
                            )
                        }

                        if (isCurrent) {
                            Icon(
                                imageVector = ReaderIcons.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = palette.accentText
                            )
                        }
                    }
                }
            }
        }
    }
}
