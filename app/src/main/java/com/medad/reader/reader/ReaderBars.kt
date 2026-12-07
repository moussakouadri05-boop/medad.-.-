package com.medad.reader.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.medad.reader.R
import com.medad.reader.data.NoteEntity
import java.util.Locale

enum class AutoScrollMode { IDLE, RUNNING, PAUSED }

@Composable
fun SearchTopBar(
    state: SearchUiState,
    onQuery: (String) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onClose: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Surface(tonalElevation = 3.dp, shadowElevation = 2.dp) {
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(bottom = 4.dp)) {
            Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close_search))
                }
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQuery,
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.search_in_document)) },
                    modifier = Modifier.weight(1f).focusRequester(focus),
                )
                val count = when {
                    state.query.isBlank() -> ""
                    state.matches.isEmpty() -> if (state.indexing) "…" else stringResource(R.string.search_no_results)
                    else -> stringResource(R.string.reader_position, state.currentIndex + 1, state.matches.size)
                }
                Text(count, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 6.dp))
                IconButton(onClick = onPrevious, enabled = state.matches.isNotEmpty()) {
                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(R.string.cd_prev_match))
                }
                IconButton(onClick = onNext, enabled = state.matches.isNotEmpty()) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.cd_next_match))
                }
            }
            if (state.indexing) {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    LinearProgressIndicator(
                        progress = { if (state.totalPages == 0) 0f else state.indexedPages.toFloat() / state.totalPages },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        stringResource(R.string.search_indexing, state.indexedPages, state.totalPages),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            if (state.noTextLayer) {
                Text(
                    stringResource(R.string.search_no_text_layer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            if (state.failed) {
                Text(
                    stringResource(R.string.search_failed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
fun AutoScrollPanel(
    seconds: Int,
    mode: AutoScrollMode,
    isPdf: Boolean,
    onSeconds: (Int) -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
) {
    Surface(tonalElevation = 3.dp) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                stringResource(if (isPdf) R.string.auto_hint_pdf else R.string.auto_hint_text),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { onSeconds(seconds - 60) }) { Text(stringResource(R.string.auto_minus_minute)) }
                TextButton(onClick = { onSeconds(seconds - 5) }) { Text(stringResource(R.string.auto_minus_seconds)) }
                Text(
                    String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60),
                    style = MaterialTheme.typography.titleLarge,
                )
                TextButton(onClick = { onSeconds(seconds + 5) }) { Text(stringResource(R.string.auto_plus_seconds)) }
                TextButton(onClick = { onSeconds(seconds + 60) }) { Text(stringResource(R.string.auto_plus_minute)) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                when (mode) {
                    AutoScrollMode.IDLE -> Button(onClick = onStart) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.auto_start))
                    }
                    AutoScrollMode.RUNNING -> {
                        FilledTonalButton(onClick = onPause) {
                            Icon(Icons.Outlined.Pause, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.auto_pause))
                        }
                        Spacer(Modifier.width(12.dp))
                        TextButton(onClick = onStop) {
                            Icon(Icons.Outlined.Stop, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.auto_stop))
                        }
                    }
                    AutoScrollMode.PAUSED -> {
                        Button(onClick = onResume) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.auto_resume))
                        }
                        Spacer(Modifier.width(12.dp))
                        TextButton(onClick = onStop) {
                            Icon(Icons.Outlined.Stop, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.auto_stop))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HighlightPalette(selected: Int, onSelect: (Int) -> Unit, onClose: () -> Unit) {
    Surface(tonalElevation = 3.dp) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.highlight_hint),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.weight(1f),
            )
            HighlightColors.forEachIndexed { index, color ->
                Box(
                    Modifier
                        .padding(horizontal = 4.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            BorderStroke(if (index == selected) 3.dp else 1.dp, if (index == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                            CircleShape,
                        )
                        .clickable { onSelect(index) },
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close))
            }
        }
    }
}

@Composable
fun NotesDialog(
    locationLabel: String,
    notes: List<NoteEntity>,
    onAdd: (String) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notes_title, locationLabel)) },
        text = {
            Column {
                notes.forEach { note ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(note.text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        IconButton(onClick = { onDelete(note.id) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.cd_delete))
                        }
                    }
                }
                if (notes.isNotEmpty()) Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(R.string.note_new)) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onAdd(text); text = "" },
                enabled = text.isNotBlank(),
            ) { Text(stringResource(R.string.note_add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cd_close)) } },
    )
}
