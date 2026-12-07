package com.medad.reader.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** A document known to the library. The original file is never copied or modified. */
@Entity(tableName = "documents", indices = [Index(value = ["uri"], unique = true)])
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uri: String,
    val name: String,
    /** Key of [com.medad.reader.domain.DocumentFormat]. */
    val format: String,
    val sizeBytes: Long,
    val importedAt: Long,
    val lastOpenedAt: Long = 0,
    val isFavorite: Boolean = false,
    val isPinned: Boolean = false,
    /** Last reading position (page index for PDF, paragraph index for TXT). */
    val lastPosition: Int = 0,
    val totalPositions: Int = 0,
    /** -1 = follow the app default, 0 = never invert, 1 = always invert. */
    val invertMode: Int = -1,
    /** Seconds the auto-scroll takes to cross its five-page calibration unit. */
    @ColumnInfo(defaultValue = "60") val autoScrollSeconds: Int = 60,
) {
    /** Reading progress in 0f..1f. */
    val progress: Float
        get() = if (totalPositions <= 0) 0f else ((lastPosition + 1f) / totalPositions).coerceIn(0f, 1f)
}
