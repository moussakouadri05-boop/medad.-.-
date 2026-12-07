package com.medad.reader.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.medad.reader.R
import com.medad.reader.data.DocumentEntity
import com.medad.reader.domain.DocumentFormat
import com.medad.reader.reader.HighlightColors

private data class AnnotationRow(
    val id: Long,
    val docId: Long,
    val docName: String,
    val location: String,
    val position: Int,
    val text: String?,
    val colorIndex: Int?,
)

@Composable
fun AnnotationsScreen(vm: AppViewModel, onBack: () -> Unit, onOpenAt: (docId: Long, position: Int) -> Unit) {
    val bookmarks by vm.allBookmarks.collectAsStateWithLifecycle()
    val notes by vm.allNotes.collectAsStateWithLifecycle()
    val highlights by vm.allHighlights.collectAsStateWithLifecycle()
    val docs by vm.documentsById.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }

    @Composable
    fun locationOf(doc: DocumentEntity, position: Int): String = stringResource(
        if (DocumentFormat.fromKey(doc.format) == DocumentFormat.PDF) R.string.position_label_page else R.string.position_label_paragraph,
        position + 1,
    )

    val rows: List<AnnotationRow> = when (tab) {
        0 -> bookmarks.mapNotNull { b ->
            docs[b.docId]?.let { AnnotationRow(b.id, b.docId, it.name, locationOf(it, b.position), b.position, null, null) }
        }
        1 -> notes.mapNotNull { n ->
            docs[n.docId]?.let { AnnotationRow(n.id, n.docId, it.name, locationOf(it, n.position), n.position, n.text, null) }
        }
        else -> highlights.mapNotNull { h ->
            docs[h.docId]?.let { AnnotationRow(h.id, h.docId, it.name, locationOf(it, h.position), h.position, h.snippet, h.colorIndex) }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.statusBarsPadding().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
            }
            Text(
                stringResource(R.string.annotations_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        TabRow(selectedTabIndex = tab) {
            listOf(R.string.tab_bookmarks, R.string.tab_notes, R.string.tab_highlights).forEachIndexed { i, label ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(stringResource(label)) })
            }
        }
        if (rows.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(
                    stringResource(
                        when (tab) {
                            0 -> R.string.empty_bookmarks
                            1 -> R.string.empty_notes
                            else -> R.string.empty_highlights
                        },
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(rows, key = { "$tab-${it.id}" }) { row ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { onOpenAt(row.docId, row.position) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (row.colorIndex != null) {
                                Box(
                                    Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(HighlightColors[row.colorIndex.coerceIn(0, HighlightColors.lastIndex)]),
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(row.docName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(row.location, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                if (row.text != null) {
                                    Text(row.text, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            IconButton(onClick = {
                                when (tab) {
                                    0 -> vm.deleteBookmark(row.id)
                                    1 -> vm.deleteNote(row.id)
                                    else -> vm.deleteHighlight(row.id)
                                }
                            }) {
                                Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.cd_delete))
                            }
                        }
                    }
                }
            }
        }
    }
}
