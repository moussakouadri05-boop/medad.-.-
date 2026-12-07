package com.medad.reader.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.medad.reader.MedadApplication
import com.medad.reader.R
import com.medad.reader.backup.BackupData
import com.medad.reader.backup.BackupException
import com.medad.reader.data.BookmarkEntity
import com.medad.reader.data.HighlightEntity
import com.medad.reader.data.NoteEntity
import android.util.Log
import kotlinx.coroutines.CancellationException
import com.medad.reader.data.AppSettings
import com.medad.reader.data.DocumentEntity
import com.medad.reader.data.ImportResult
import com.medad.reader.data.SortOrder
import com.medad.reader.data.ThemeMode
import com.medad.reader.domain.sortDocuments
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as MedadApplication
    private val repo = app.documentRepository
    private val settingsRepo = app.settingsRepository
    private val annotations = app.annotationRepository
    private val backup = app.backupManager

    val settings: StateFlow<AppSettings> =
        settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query

    /** null while the first database read is pending. */
    val library: StateFlow<List<DocumentEntity>?> =
        combine(repo.documents, _query, settings) { docs, q, s ->
            val filtered = if (q.isBlank()) docs else docs.filter { it.name.contains(q.trim(), ignoreCase = true) }
            sortDocuments(filtered, s.sort)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val favorites: StateFlow<List<DocumentEntity>?> =
        combine(repo.documents, settings) { docs, s -> sortDocuments(docs.filter { it.isFavorite }, s.sort) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val recents: StateFlow<List<DocumentEntity>?> =
        repo.documents
            .map { docs -> docs.filter { it.lastOpenedAt > 0 }.sortedByDescending { it.lastOpenedAt } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val allBookmarks: StateFlow<List<BookmarkEntity>> =
        annotations.allBookmarks.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val allNotes: StateFlow<List<NoteEntity>> =
        annotations.allNotes.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val allHighlights: StateFlow<List<HighlightEntity>> =
        annotations.allHighlights.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val documentsById: StateFlow<Map<Long, DocumentEntity>> =
        repo.documents.map { docs -> docs.associateBy { it.id } }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private val _pendingRestore = MutableStateFlow<BackupData?>(null)
    val pendingRestore: StateFlow<BackupData?> = _pendingRestore

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events

    private val _openRequests = MutableSharedFlow<Long>(extraBufferCapacity = 1)
    val openRequests: SharedFlow<Long> = _openRequests

    fun setQuery(value: String) {
        _query.value = value
    }

    fun importUris(uris: List<Uri>, openFirst: Boolean = false) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            var added = 0
            var existing = 0
            var firstId: Long? = null
            val res = getApplication<Application>()
            for (uri in uris) {
                when (val r = repo.import(uri)) {
                    is ImportResult.Added -> { added++; if (firstId == null) firstId = r.id }
                    is ImportResult.Existing -> { existing++; if (firstId == null) firstId = r.id }
                    is ImportResult.Unsupported -> _events.emit(res.getString(R.string.import_unsupported, r.name))
                    is ImportResult.Failed -> _events.emit(res.getString(R.string.import_failed, r.name))
                }
            }
            if (added > 0) _events.emit(res.getString(R.string.import_added, added))
            if (existing > 0 && added == 0) _events.emit(res.getString(R.string.import_existing, existing))
            val id = firstId
            if (openFirst && id != null) _openRequests.emit(id)
        }
    }

    fun toggleFavorite(doc: DocumentEntity) {
        viewModelScope.launch { repo.setFavorite(doc.id, !doc.isFavorite) }
    }

    fun togglePinned(doc: DocumentEntity) {
        viewModelScope.launch { repo.setPinned(doc.id, !doc.isPinned) }
    }

    fun remove(doc: DocumentEntity) {
        viewModelScope.launch { repo.remove(doc) }
    }

    fun setTheme(value: ThemeMode) { viewModelScope.launch { settingsRepo.setTheme(value) } }
    fun setKeepScreenOn(value: Boolean) { viewModelScope.launch { settingsRepo.setKeepScreenOn(value) } }
    fun setInvertByDefault(value: Boolean) { viewModelScope.launch { settingsRepo.setInvertByDefault(value) } }
    fun setGridView(value: Boolean) { viewModelScope.launch { settingsRepo.setGridView(value) } }
    fun setSort(value: SortOrder) { viewModelScope.launch { settingsRepo.setSort(value) } }
    fun setTextSize(value: Int) { viewModelScope.launch { settingsRepo.setTextSize(value) } }

    fun deleteBookmark(id: Long) { viewModelScope.launch { annotations.deleteBookmark(id) } }
    fun deleteNote(id: Long) { viewModelScope.launch { annotations.deleteNote(id) } }
    fun deleteHighlight(id: Long) { viewModelScope.launch { annotations.deleteHighlight(id) } }

    fun createBackup(uri: Uri) {
        viewModelScope.launch {
            val res = getApplication<Application>()
            try {
                backup.export(uri)
                _events.emit(res.getString(R.string.backup_done))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Backup failed", e)
                _events.emit(res.getString(R.string.backup_failed))
            }
        }
    }

    /** Reads and validates a backup file. Nothing is changed until [confirmRestore]. */
    fun prepareRestore(uri: Uri) {
        viewModelScope.launch {
            val res = getApplication<Application>()
            try {
                _pendingRestore.value = backup.read(uri)
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupException) {
                Log.w(TAG, "Invalid backup: ${e.reason}", e)
                val msg = when (e.reason) {
                    BackupException.Reason.UNSUPPORTED_VERSION -> R.string.restore_unsupported_version
                    BackupException.Reason.TOO_LARGE -> R.string.restore_too_large
                    else -> R.string.restore_invalid
                }
                _events.emit(res.getString(msg))
            } catch (e: Exception) {
                Log.e(TAG, "Could not read backup", e)
                _events.emit(res.getString(R.string.restore_invalid))
            }
        }
    }

    fun cancelRestore() { _pendingRestore.value = null }

    fun confirmRestore() {
        val data = _pendingRestore.value ?: return
        _pendingRestore.value = null
        viewModelScope.launch {
            val res = getApplication<Application>()
            try {
                val r = backup.restore(data)
                _events.emit(
                    res.getString(R.string.restore_done, r.documentsAdded, r.documentsUpdated, r.bookmarks, r.notes, r.highlights),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Restore failed", e)
                _events.emit(res.getString(R.string.restore_failed))
            }
        }
    }

    private companion object {
        const val TAG = "AppViewModel"
    }
}
