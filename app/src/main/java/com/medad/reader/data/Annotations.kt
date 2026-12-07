package com.medad.reader.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** App-managed annotations. They live in the app database; original documents are never modified. */
@Entity(tableName = "bookmarks", indices = [Index(value = ["docId", "position"], unique = true)])
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val docId: Long,
    /** Page index (PDF) or paragraph index (TXT). */
    val position: Int,
    val createdAt: Long,
)

@Entity(tableName = "notes", indices = [Index(value = ["docId"])])
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val docId: Long,
    val position: Int,
    val text: String,
    val createdAt: Long,
    val updatedAt: Long,
)

/** Paragraph-level highlight (TXT only in this release). */
@Entity(tableName = "highlights", indices = [Index(value = ["docId", "position"], unique = true)])
data class HighlightEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val docId: Long,
    val position: Int,
    val colorIndex: Int,
    val snippet: String,
    val createdAt: Long,
)

/** Extracted page text used for search. [source] is "text" now and "ocr" in a later phase. */
@Entity(tableName = "page_text", primaryKeys = ["docId", "pageIndex"])
data class PageTextEntity(
    val docId: Long,
    val pageIndex: Int,
    val text: String,
    val source: String = "text",
)
