package com.medad.reader.data

import kotlinx.coroutines.flow.Flow

class AnnotationRepository(private val dao: AnnotationDao) {
    fun bookmarks(docId: Long): Flow<List<BookmarkEntity>> = dao.observeBookmarks(docId)
    fun notes(docId: Long): Flow<List<NoteEntity>> = dao.observeNotes(docId)
    fun highlights(docId: Long): Flow<List<HighlightEntity>> = dao.observeHighlights(docId)
    val allBookmarks: Flow<List<BookmarkEntity>> = dao.observeAllBookmarks()
    val allNotes: Flow<List<NoteEntity>> = dao.observeAllNotes()
    val allHighlights: Flow<List<HighlightEntity>> = dao.observeAllHighlights()

    /** Adds the bookmark if absent, removes it if present. */
    suspend fun toggleBookmark(docId: Long, position: Int) {
        val inserted = dao.insertBookmark(BookmarkEntity(docId = docId, position = position, createdAt = System.currentTimeMillis()))
        if (inserted == -1L) dao.deleteBookmarkAt(docId, position)
    }

    suspend fun deleteBookmark(id: Long) = dao.deleteBookmark(id)

    suspend fun addNote(docId: Long, position: Int, text: String) {
        val now = System.currentTimeMillis()
        dao.insertNote(NoteEntity(docId = docId, position = position, text = text.trim(), createdAt = now, updatedAt = now))
    }

    suspend fun deleteNote(id: Long) = dao.deleteNote(id)

    suspend fun setHighlight(docId: Long, position: Int, colorIndex: Int, snippet: String) {
        dao.upsertHighlight(
            HighlightEntity(docId = docId, position = position, colorIndex = colorIndex, snippet = snippet, createdAt = System.currentTimeMillis()),
        )
    }

    suspend fun clearHighlight(docId: Long, position: Int) = dao.deleteHighlightAt(docId, position)
    suspend fun deleteHighlight(id: Long) = dao.deleteHighlight(id)
}
