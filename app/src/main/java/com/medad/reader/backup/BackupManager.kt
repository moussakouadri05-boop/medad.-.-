package com.medad.reader.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.medad.reader.data.BookmarkEntity
import com.medad.reader.data.DocumentEntity
import com.medad.reader.data.HighlightEntity
import com.medad.reader.data.MedadDatabase
import com.medad.reader.data.NoteEntity
import com.medad.reader.data.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.IOException

class BackupManager(
    private val context: Context,
    private val database: MedadDatabase,
    private val settingsRepo: SettingsRepository,
) {
    private val docDao = database.documentDao()
    private val annotationDao = database.annotationDao()

    suspend fun export(uri: Uri) = withContext(Dispatchers.IO) {
        val docs = docDao.getAll().map { d ->
            BackupDocument(
                uri = d.uri, name = d.name, format = d.format, sizeBytes = d.sizeBytes,
                importedAt = d.importedAt, lastOpenedAt = d.lastOpenedAt,
                isFavorite = d.isFavorite, isPinned = d.isPinned,
                lastPosition = d.lastPosition, totalPositions = d.totalPositions,
                invertMode = d.invertMode, autoScrollSeconds = d.autoScrollSeconds,
                bookmarks = annotationDao.bookmarksOf(d.id).map { BackupBookmark(it.position, it.createdAt) },
                notes = annotationDao.notesOf(d.id).map { BackupNote(it.position, it.text, it.createdAt, it.updatedAt) },
                highlights = annotationDao.highlightsOf(d.id).map {
                    BackupHighlight(it.position, it.colorIndex, it.snippet, it.createdAt)
                },
            )
        }
        val data = BackupData(BackupSerializer.CURRENT_VERSION, System.currentTimeMillis(), settingsRepo.settings.first(), docs)
        val json = BackupSerializer.toJson(data)
        val out = context.contentResolver.openOutputStream(uri, "wt") ?: throw FileNotFoundException(uri.toString())
        out.use { it.write(json.toByteArray(Charsets.UTF_8)) }
    }

    /** Parses and validates a backup without changing any local data. */
    suspend fun read(uri: Uri): BackupData = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(uri) ?: throw FileNotFoundException(uri.toString())
        val bytes = input.use { stream ->
            val buffer = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(64 * 1024)
            var total = 0
            while (true) {
                val n = stream.read(chunk)
                if (n < 0) break
                total += n
                if (total > MAX_BACKUP_BYTES) throw BackupException(BackupException.Reason.TOO_LARGE)
                buffer.write(chunk, 0, n)
            }
            buffer.toByteArray()
        }
        BackupSerializer.fromJson(String(bytes, Charsets.UTF_8))
    }

    /**
     * Merges a backup into the library. Nothing is deleted. Documents are matched by URI, then by
     * name and size; positions and flags of matched documents are taken from the backup.
     */
    suspend fun restore(data: BackupData): RestoreSummary = withContext(Dispatchers.IO) {
        var added = 0
        var updated = 0
        var bookmarks = 0
        var notes = 0
        var highlights = 0
        database.withTransaction {
            for (b in data.documents) {
                val existing = docDao.getByUri(b.uri)
                    ?: if (b.sizeBytes > 0) docDao.getByNameAndSize(b.name, b.sizeBytes) else null
                val docId: Long
                if (existing != null) {
                    docDao.update(
                        existing.copy(
                            isFavorite = existing.isFavorite || b.isFavorite,
                            isPinned = existing.isPinned || b.isPinned,
                            lastPosition = b.lastPosition,
                            totalPositions = b.totalPositions,
                            lastOpenedAt = maxOf(existing.lastOpenedAt, b.lastOpenedAt),
                            invertMode = b.invertMode,
                            autoScrollSeconds = b.autoScrollSeconds,
                        ),
                    )
                    docId = existing.id
                    updated++
                } else {
                    val id = docDao.insert(
                        DocumentEntity(
                            uri = b.uri, name = b.name, format = b.format, sizeBytes = b.sizeBytes,
                            importedAt = b.importedAt, lastOpenedAt = b.lastOpenedAt,
                            isFavorite = b.isFavorite, isPinned = b.isPinned,
                            lastPosition = b.lastPosition, totalPositions = b.totalPositions,
                            invertMode = b.invertMode, autoScrollSeconds = b.autoScrollSeconds,
                        ),
                    )
                    if (id < 0) continue
                    docId = id
                    added++
                }
                for (bm in b.bookmarks) {
                    val id = annotationDao.insertBookmark(BookmarkEntity(docId = docId, position = bm.position, createdAt = bm.createdAt))
                    if (id > 0) bookmarks++
                }
                val existingNotes = annotationDao.notesOf(docId)
                for (n in b.notes) {
                    if (existingNotes.any { it.position == n.position && it.text == n.text }) continue
                    annotationDao.insertNote(
                        NoteEntity(docId = docId, position = n.position, text = n.text, createdAt = n.createdAt, updatedAt = n.updatedAt),
                    )
                    notes++
                }
                for (h in b.highlights) {
                    annotationDao.upsertHighlight(
                        HighlightEntity(
                            docId = docId, position = h.position, colorIndex = h.colorIndex,
                            snippet = h.snippet, createdAt = h.createdAt,
                        ),
                    )
                    highlights++
                }
            }
        }
        val s = data.settings
        settingsRepo.setTheme(s.theme)
        settingsRepo.setKeepScreenOn(s.keepScreenOn)
        settingsRepo.setInvertByDefault(s.invertByDefault)
        settingsRepo.setGridView(s.gridView)
        settingsRepo.setSort(s.sort)
        settingsRepo.setTextSize(s.textSize)
        RestoreSummary(added, updated, bookmarks, notes, highlights)
    }

    private companion object {
        const val MAX_BACKUP_BYTES = 50 * 1024 * 1024
    }
}
