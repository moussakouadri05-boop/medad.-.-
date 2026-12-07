package com.medad.reader.reader

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.medad.reader.MedadApplication
import com.medad.reader.R
import com.medad.reader.data.AppSettings
import com.medad.reader.data.BookmarkEntity
import com.medad.reader.data.DocumentEntity
import com.medad.reader.data.HighlightEntity
import com.medad.reader.data.NoteEntity
import com.medad.reader.data.PageTextEntity
import com.medad.reader.domain.AutoScroll
import com.medad.reader.domain.DocumentFormat
import com.medad.reader.domain.SearchText
import com.medad.reader.domain.TextDecoder
import com.medad.reader.domain.TextMatch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.IOException

sealed interface ReaderState {
    data object Loading : ReaderState
    data class Error(val message: String) : ReaderState
    data class Pdf(val doc: DocumentEntity, val session: PdfSession) : ReaderState
    data class Text(val doc: DocumentEntity, val paragraphs: List<String>) : ReaderState
}

data class SearchUiState(
    val active: Boolean = false,
    val query: String = "",
    val matches: List<TextMatch> = emptyList(),
    val currentIndex: Int = -1,
    val indexing: Boolean = false,
    val indexedPages: Int = 0,
    val totalPages: Int = 0,
    /** True when a fully indexed PDF has no extractable text (scanned pages). */
    val noTextLayer: Boolean = false,
    val failed: Boolean = false,
) {
    val current: TextMatch? get() = matches.getOrNull(currentIndex)
}

private class TextTooLargeException : IOException("Text file too large")

class ReaderViewModel(
    private val app: MedadApplication,
    private val docId: Long,
) : ViewModel() {
    private val repo = app.documentRepository
    private val settingsRepo = app.settingsRepository
    private val annotations = app.annotationRepository
    private val pageTextDao = app.database.pageTextDao()

    private val _state = MutableStateFlow<ReaderState>(ReaderState.Loading)
    val state: StateFlow<ReaderState> = _state.asStateFlow()

    /** -1 = follow app default, 0 = off, 1 = on. */
    private val _invertMode = MutableStateFlow(-1)
    val invertMode: StateFlow<Int> = _invertMode.asStateFlow()

    private val _autoScrollSeconds = MutableStateFlow(AutoScroll.DEFAULT_SECONDS)
    val autoScrollSeconds: StateFlow<Int> = _autoScrollSeconds.asStateFlow()

    val settings: StateFlow<AppSettings> =
        settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val bookmarks: StateFlow<List<BookmarkEntity>> =
        annotations.bookmarks(docId).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val notes: StateFlow<List<NoteEntity>> =
        annotations.notes(docId).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val highlights: StateFlow<List<HighlightEntity>> =
        annotations.highlights(docId).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _search = MutableStateFlow(SearchUiState())
    val search: StateFlow<SearchUiState> = _search.asStateFlow()

    private var session: PdfSession? = null
    private var searchTexts: List<String> = emptyList()
    private var searchTextsReady = false
    private var isPdf = false
    private var docUri: Uri? = null
    private var searchJob: Job? = null
    private var indexJob: Job? = null

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            val doc = repo.getById(docId)
            if (doc == null) {
                _state.value = ReaderState.Error(app.getString(R.string.err_not_found))
                return@launch
            }
            _invertMode.value = doc.invertMode
            _autoScrollSeconds.value = AutoScroll.clampSeconds(doc.autoScrollSeconds)
            try {
                val uri = Uri.parse(doc.uri)
                docUri = uri
                when (DocumentFormat.fromKey(doc.format)) {
                    DocumentFormat.PDF -> {
                        val s = PdfSession.open(app, uri)
                        session = s
                        isPdf = true
                        _state.value = ReaderState.Pdf(doc, s)
                    }
                    DocumentFormat.TXT -> {
                        val paragraphs = readText(uri)
                        searchTexts = paragraphs
                        searchTextsReady = true
                        _state.value = ReaderState.Text(doc, paragraphs)
                    }
                    DocumentFormat.UNSUPPORTED ->
                        _state.value = ReaderState.Error(app.getString(R.string.err_generic))
                }
                repo.touch(docId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to open ${doc.name}", e)
                _state.value = ReaderState.Error(messageFor(e))
            }
        }
    }

    private suspend fun readText(uri: Uri): List<String> = withContext(Dispatchers.IO) {
        val limit = MAX_TEXT_BYTES + 1
        val bytes = app.contentResolver.openInputStream(uri)?.use { input -> readUpTo(input, limit) }
            ?: throw FileNotFoundException(uri.toString())
        if (bytes.size > MAX_TEXT_BYTES) throw TextTooLargeException()
        TextDecoder.splitParagraphs(TextDecoder.decode(bytes).text)
    }

    /** Reads at most [limit] bytes (InputStream.readNBytes needs API 33, so it is not used). */
    private fun readUpTo(input: java.io.InputStream, limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        var remaining = limit
        while (remaining > 0) {
            val n = input.read(buffer, 0, minOf(buffer.size, remaining))
            if (n < 0) break
            out.write(buffer, 0, n)
            remaining -= n
        }
        return out.toByteArray()
    }

    private fun messageFor(e: Exception): String = when {
        e is TextTooLargeException -> app.getString(R.string.err_too_large, MAX_TEXT_BYTES / (1024 * 1024))
        e is SecurityException && e.message?.contains("password", ignoreCase = true) == true ->
            app.getString(R.string.err_password)
        e is SecurityException || e is FileNotFoundException -> app.getString(R.string.err_missing)
        e is IOException -> app.getString(R.string.err_corrupt)
        else -> app.getString(R.string.err_generic)
    }

    // ---- progress, display, preferences ----

    fun saveProgress(position: Int, total: Int) {
        app.appScope.launch { repo.updateProgress(docId, position, total) }
    }

    fun toggleInvert(currentlyInverted: Boolean) {
        val mode = if (currentlyInverted) 0 else 1
        _invertMode.value = mode
        app.appScope.launch { repo.setInvertMode(docId, mode) }
    }

    fun setTextSize(size: Int) {
        viewModelScope.launch { settingsRepo.setTextSize(size) }
    }

    fun setAutoScrollSeconds(seconds: Int) {
        val value = AutoScroll.clampSeconds(seconds)
        _autoScrollSeconds.value = value
        app.appScope.launch { repo.setAutoScrollSeconds(docId, value) }
    }

    // ---- bookmarks, notes, highlights ----

    fun toggleBookmark(position: Int) {
        app.appScope.launch { annotations.toggleBookmark(docId, position) }
    }

    fun addNote(position: Int, text: String) {
        if (text.isBlank()) return
        app.appScope.launch { annotations.addNote(docId, position, text) }
    }

    fun deleteNote(id: Long) {
        app.appScope.launch { annotations.deleteNote(id) }
    }

    fun setHighlight(position: Int, colorIndex: Int, snippet: String) {
        app.appScope.launch { annotations.setHighlight(docId, position, colorIndex, snippet.take(120)) }
    }

    fun clearHighlight(position: Int) {
        app.appScope.launch { annotations.clearHighlight(docId, position) }
    }

    // ---- search ----

    fun openSearch() {
        _search.update { it.copy(active = true) }
        if (isPdf) ensureIndexed()
    }

    fun closeSearch() {
        searchJob?.cancel()
        indexJob?.cancel()
        _search.value = SearchUiState()
    }

    fun setQuery(query: String) {
        _search.update { it.copy(query = query) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(250)
            runSearch()
        }
    }

    fun nextMatch() = moveMatch(1)
    fun previousMatch() = moveMatch(-1)

    private fun moveMatch(delta: Int) {
        _search.update { s ->
            if (s.matches.isEmpty()) s
            else s.copy(currentIndex = Math.floorMod(s.currentIndex + delta, s.matches.size))
        }
    }

    private suspend fun runSearch() {
        val query = _search.value.query
        if (query.isBlank() || !searchTextsReady) {
            _search.update { it.copy(matches = emptyList(), currentIndex = -1) }
            return
        }
        val matches = withContext(Dispatchers.Default) { SearchText.findInAll(searchTexts, query, tryReversed = isPdf) }
        _search.update { it.copy(matches = matches, currentIndex = if (matches.isEmpty()) -1 else 0) }
    }

    private fun ensureIndexed() {
        if (searchTextsReady || indexJob?.isActive == true) return
        val s = session ?: return
        val uri = docUri ?: return
        val pageCount = s.pageCount
        indexJob = viewModelScope.launch {
            _search.update { it.copy(indexing = true, indexedPages = 0, totalPages = pageCount, failed = false) }
            val buffer = ArrayList<PageTextEntity>()
            try {
                val done = pageTextDao.indexedPages(docId).toSet()
                val missing = (0 until pageCount).filter { it !in done }
                var processed = done.size
                if (missing.isNotEmpty()) {
                    try {
                        PdfTextIndexer.extract(app, uri, missing) { page, text ->
                            buffer.add(PageTextEntity(docId, page, text))
                            processed++
                            if (buffer.size >= 20) {
                                pageTextDao.insertAll(buffer.toList())
                                buffer.clear()
                            }
                            _search.update { it.copy(indexedPages = processed) }
                        }
                    } finally {
                        if (buffer.isNotEmpty()) {
                            withContext(NonCancellable) { pageTextDao.insertAll(buffer.toList()) }
                            buffer.clear()
                        }
                    }
                }
                val rows = pageTextDao.pagesOf(docId)
                val texts = MutableList(pageCount) { "" }
                rows.forEach { if (it.pageIndex in 0 until pageCount) texts[it.pageIndex] = it.text }
                searchTexts = texts
                searchTextsReady = true
                _search.update { it.copy(indexing = false, noTextLayer = texts.all { t -> t.isBlank() }) }
                runSearch()
            } catch (e: CancellationException) {
                _search.update { it.copy(indexing = false) }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Indexing failed", e)
                _search.update { it.copy(indexing = false, failed = true) }
            }
        }
    }

    override fun onCleared() {
        session?.close()
        session = null
    }

    companion object {
        private const val TAG = "ReaderViewModel"
        private const val MAX_TEXT_BYTES = 25 * 1024 * 1024

        fun factory(docId: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                ReaderViewModel(
                    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as MedadApplication,
                    docId,
                )
            }
        }
    }
}
