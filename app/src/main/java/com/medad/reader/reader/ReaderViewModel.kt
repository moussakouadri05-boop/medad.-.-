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
import com.medad.reader.data.DocumentEntity
import com.medad.reader.domain.DocumentFormat
import com.medad.reader.domain.TextDecoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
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

private class TextTooLargeException : IOException("Text file too large")

class ReaderViewModel(
    private val app: MedadApplication,
    private val docId: Long,
) : ViewModel() {
    private val repo = app.documentRepository
    private val settingsRepo = app.settingsRepository

    private val _state = MutableStateFlow<ReaderState>(ReaderState.Loading)
    val state: StateFlow<ReaderState> = _state.asStateFlow()

    /** -1 = follow app default, 0 = off, 1 = on. */
    private val _invertMode = MutableStateFlow(-1)
    val invertMode: StateFlow<Int> = _invertMode.asStateFlow()

    val settings: StateFlow<AppSettings> =
        settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private var session: PdfSession? = null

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
            try {
                val uri = Uri.parse(doc.uri)
                when (DocumentFormat.fromKey(doc.format)) {
                    DocumentFormat.PDF -> {
                        val s = PdfSession.open(app, uri)
                        session = s
                        _state.value = ReaderState.Pdf(doc, s)
                    }
                    DocumentFormat.TXT -> {
                        val paragraphs = readText(uri)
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
