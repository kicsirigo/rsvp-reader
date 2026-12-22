package com.rsvpread.app.domain

enum class DocumentSourceType {
    SAMPLE,
    PASTED,
    SHARED,
    TXT,
    EPUB,
    PDF,
    PRC
}

data class DocumentSection(
    val title: String,
    val startWordIndex: Int
)

data class ImportedDocument(
    val title: String,
    val text: String,
    val sourceType: DocumentSourceType,
    val sections: List<DocumentSection> = emptyList()
)

data class RecentDocumentSummary(
    val id: String,
    val title: String,
    val sourceType: DocumentSourceType,
    val wordCount: Int,
    val currentIndex: Int,
    val lastOpenedAt: Long
) {
    val progressPercent: Int
        get() = if (wordCount <= 1) {
            0
        } else {
            ((currentIndex.coerceIn(0, wordCount - 1).toFloat() / (wordCount - 1).toFloat()) * 100f)
                .toInt()
                .coerceIn(0, 100)
        }
}

data class StoredDocument(
    val id: String,
    val title: String,
    val text: String,
    val sourceType: DocumentSourceType,
    val sections: List<DocumentSection>,
    val wordCount: Int,
    val currentIndex: Int,
    val lastOpenedAt: Long
)

enum class ImportErrorKind {
    GENERIC,
    EMPTY_PDF,
    EMPTY_EPUB,
    EMPTY_PRC,
    DRM_PROTECTED
}

class DocumentImportException(
    val kind: ImportErrorKind,
    message: String? = null,
    cause: Throwable? = null
) : Exception(message, cause)
