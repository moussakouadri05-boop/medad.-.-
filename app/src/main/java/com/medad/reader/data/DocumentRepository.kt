package com.medad.reader.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.medad.reader.domain.DocumentFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

sealed interface ImportResult {
    data class Added(val id: Long) : ImportResult
    data class Existing(val id: Long) : ImportResult
    data class Unsupported(val name: String) : ImportResult
    data class Failed(val name: String) : ImportResult
}

class DocumentRepository(
    private val context: Context,
    private val dao: DocumentDao,
    private val annotationDao: AnnotationDao,
    private val pageTextDao: PageTextDao,
) {
    val documents: Flow<List<DocumentEntity>> = dao.observeAll()

    suspend fun getById(id: Long): DocumentEntity? = dao.getById(id)

    suspend fun import(uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        var displayName = uri.lastPathSegment ?: uri.toString()
        try {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            } catch (e: SecurityException) {
                // Some providers (e.g. a VIEW intent) do not offer persistable grants.
                Log.w(TAG, "No persistable permission for $uri", e)
            }
            val meta = queryMeta(uri)
            displayName = meta.first
            val format = DocumentFormat.detect(meta.first, context.contentResolver.getType(uri))
            if (format == DocumentFormat.UNSUPPORTED) return@withContext ImportResult.Unsupported(displayName)

            dao.getByUri(uri.toString())?.let { return@withContext ImportResult.Existing(it.id) }

            // A restored library entry whose old URI is no longer readable is re-linked to this file.
            if (meta.second > 0) {
                val old = dao.getByNameAndSize(meta.first, meta.second)
                if (old != null && !isReadable(Uri.parse(old.uri))) {
                    dao.updateUri(old.id, uri.toString())
                    return@withContext ImportResult.Existing(old.id)
                }
            }

            val id = dao.insert(
                DocumentEntity(
                    uri = uri.toString(),
                    name = meta.first,
                    format = format.key,
                    sizeBytes = meta.second,
                    importedAt = System.currentTimeMillis(),
                ),
            )
            if (id == -1L) {
                val existing = dao.getByUri(uri.toString())
                if (existing != null) ImportResult.Existing(existing.id) else ImportResult.Failed(displayName)
            } else {
                ImportResult.Added(id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Import failed for $uri", e)
            ImportResult.Failed(displayName)
        }
    }

    private fun isReadable(uri: Uri): Boolean = try {
        context.contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false
    } catch (e: Exception) {
        Log.d(TAG, "Not readable: $uri", e)
        false
    }

    private fun queryMeta(uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment ?: "document"
        var size = 0L
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0 && !cursor.isNull(nameIdx)) name = cursor.getString(nameIdx)
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
            }
        }
        return name to size
    }

    suspend fun setFavorite(id: Long, value: Boolean) = dao.setFavorite(id, value)
    suspend fun setPinned(id: Long, value: Boolean) = dao.setPinned(id, value)
    suspend fun setInvertMode(id: Long, mode: Int) = dao.setInvertMode(id, mode)
    suspend fun setAutoScrollSeconds(id: Long, seconds: Int) = dao.setAutoScrollSeconds(id, seconds)
    suspend fun updateProgress(id: Long, position: Int, total: Int) = dao.updateProgress(id, position, total)
    suspend fun touch(id: Long) = dao.touch(id, System.currentTimeMillis())

    /** Removes the library entry only. The original file is never touched. */
    suspend fun remove(doc: DocumentEntity) {
        dao.delete(doc.id)
        annotationDao.deleteBookmarksOf(doc.id)
        annotationDao.deleteNotesOf(doc.id)
        annotationDao.deleteHighlightsOf(doc.id)
        pageTextDao.deleteOf(doc.id)
        try {
            context.contentResolver.releasePersistableUriPermission(
                Uri.parse(doc.uri),
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (e: SecurityException) {
            Log.w(TAG, "No persisted permission to release for ${doc.uri}", e)
        }
    }

    private companion object {
        const val TAG = "DocumentRepository"
    }
}
