package com.medad.reader.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AnnotationDao {
    @Query("SELECT * FROM bookmarks WHERE docId = :docId ORDER BY position")
    fun observeBookmarks(docId: Long): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeAllBookmarks(): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE docId = :docId")
    suspend fun bookmarksOf(docId: Long): List<BookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBookmark(bookmark: BookmarkEntity): Long

    @Query("DELETE FROM bookmarks WHERE docId = :docId AND position = :position")
    suspend fun deleteBookmarkAt(docId: Long, position: Int)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: Long)

    @Query("SELECT * FROM notes WHERE docId = :docId ORDER BY position, createdAt")
    fun observeNotes(docId: Long): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY updatedAt DESC")
    fun observeAllNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE docId = :docId")
    suspend fun notesOf(docId: Long): List<NoteEntity>

    @Insert
    suspend fun insertNote(note: NoteEntity): Long

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNote(id: Long)

    @Query("SELECT * FROM highlights WHERE docId = :docId")
    fun observeHighlights(docId: Long): Flow<List<HighlightEntity>>

    @Query("SELECT * FROM highlights ORDER BY createdAt DESC")
    fun observeAllHighlights(): Flow<List<HighlightEntity>>

    @Query("SELECT * FROM highlights WHERE docId = :docId")
    suspend fun highlightsOf(docId: Long): List<HighlightEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHighlight(highlight: HighlightEntity): Long

    @Query("DELETE FROM highlights WHERE docId = :docId AND position = :position")
    suspend fun deleteHighlightAt(docId: Long, position: Int)

    @Query("DELETE FROM highlights WHERE id = :id")
    suspend fun deleteHighlight(id: Long)

    @Query("DELETE FROM bookmarks WHERE docId = :docId")
    suspend fun deleteBookmarksOf(docId: Long)

    @Query("DELETE FROM notes WHERE docId = :docId")
    suspend fun deleteNotesOf(docId: Long)

    @Query("DELETE FROM highlights WHERE docId = :docId")
    suspend fun deleteHighlightsOf(docId: Long)
}
