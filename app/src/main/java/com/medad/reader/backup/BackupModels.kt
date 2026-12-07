package com.medad.reader.backup

import com.medad.reader.data.AppSettings

data class BackupBookmark(val position: Int, val createdAt: Long)
data class BackupNote(val position: Int, val text: String, val createdAt: Long, val updatedAt: Long)
data class BackupHighlight(val position: Int, val colorIndex: Int, val snippet: String, val createdAt: Long)

data class BackupDocument(
    val uri: String,
    val name: String,
    val format: String,
    val sizeBytes: Long,
    val importedAt: Long,
    val lastOpenedAt: Long,
    val isFavorite: Boolean,
    val isPinned: Boolean,
    val lastPosition: Int,
    val totalPositions: Int,
    val invertMode: Int,
    val autoScrollSeconds: Int,
    val bookmarks: List<BackupBookmark> = emptyList(),
    val notes: List<BackupNote> = emptyList(),
    val highlights: List<BackupHighlight> = emptyList(),
)

data class BackupData(
    val version: Int,
    val createdAt: Long,
    val settings: AppSettings,
    val documents: List<BackupDocument>,
) {
    val bookmarkCount: Int get() = documents.sumOf { it.bookmarks.size }
    val noteCount: Int get() = documents.sumOf { it.notes.size }
    val highlightCount: Int get() = documents.sumOf { it.highlights.size }
}

data class RestoreSummary(
    val documentsAdded: Int,
    val documentsUpdated: Int,
    val bookmarks: Int,
    val notes: Int,
    val highlights: Int,
)

class BackupException(val reason: Reason, detail: String? = null) : Exception(detail ?: reason.name) {
    enum class Reason { NOT_JSON, WRONG_FORMAT, UNSUPPORTED_VERSION, CORRUPT, TOO_LARGE }
}
