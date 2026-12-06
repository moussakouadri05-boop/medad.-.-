package com.medad.reader.ui

import android.content.ClipData
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.DateFormat
import android.text.format.Formatter
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.medad.reader.R
import com.medad.reader.data.DocumentEntity
import com.medad.reader.domain.DocumentFormat
import java.util.Date

class DocActions(
    val onOpen: (Long) -> Unit,
    val onFavorite: (DocumentEntity) -> Unit,
    val onPin: (DocumentEntity) -> Unit,
    val onShare: (DocumentEntity) -> Unit,
    val onRemove: (DocumentEntity) -> Unit,
)

@Composable
fun rememberDocActions(vm: AppViewModel, onOpen: (Long) -> Unit): DocActions {
    val context = LocalContext.current
    return remember(vm, onOpen, context) {
        DocActions(
            onOpen = onOpen,
            onFavorite = vm::toggleFavorite,
            onPin = vm::togglePinned,
            onShare = { shareDocument(context, it) },
            onRemove = vm::remove,
        )
    }
}

private fun shareDocument(context: Context, doc: DocumentEntity) {
    val uri = Uri.parse(doc.uri)
    val mime = if (DocumentFormat.fromKey(doc.format) == DocumentFormat.PDF) "application/pdf" else "text/plain"
    val send = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(doc.name, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(Intent.createChooser(send, doc.name))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, R.string.share_failed, Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun DocumentsContent(
    docs: List<DocumentEntity>?,
    grid: Boolean,
    @StringRes emptyTitle: Int,
    @StringRes emptyHint: Int,
    actions: DocActions,
    modifier: Modifier = Modifier,
) {
    when {
        docs == null -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        docs.isEmpty() -> EmptyState(emptyTitle, emptyHint, modifier)
        grid -> LazyVerticalGrid(
            columns = GridCells.Adaptive(165.dp),
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(docs, key = { it.id }) { DocItem(it, grid = true, actions = actions) }
        }
        else -> LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(docs, key = { it.id }) { DocItem(it, grid = false, actions = actions) }
        }
    }
}

@Composable
private fun EmptyState(@StringRes title: Int, @StringRes hint: Int, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun DocItem(doc: DocumentEntity, grid: Boolean, actions: DocActions) {
    val context = LocalContext.current
    var showInfo by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    val meta = Formatter.formatShortFileSize(context, doc.sizeBytes)
    val percent = (doc.progress * 100).toInt()

    Card(
        onClick = { actions.onOpen(doc.id) },
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(18.dp),
    ) {
        if (grid) {
            Column(Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FormatBadge(doc)
                    Spacer(Modifier.weight(1f))
                    FavoriteButton(doc, actions)
                    DocMenu(doc, actions, { showInfo = true }, { confirmRemove = true })
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    doc.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 8.dp),
                )
                Spacer(Modifier.height(4.dp))
                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                ProgressLine(doc, percent)
            }
        } else {
            Row(
                Modifier.padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FormatBadge(doc)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        doc.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    ProgressLine(doc, percent, Modifier.padding(end = 8.dp))
                }
                FavoriteButton(doc, actions)
                DocMenu(doc, actions, { showInfo = true }, { confirmRemove = true })
            }
        }
    }

    if (showInfo) InfoDialog(doc, meta) { showInfo = false }
    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text(stringResource(R.string.remove_title)) },
            text = { Text(stringResource(R.string.remove_message, doc.name)) },
            confirmButton = {
                TextButton(onClick = { confirmRemove = false; actions.onRemove(doc) }) {
                    Text(stringResource(R.string.confirm_remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemove = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun FormatBadge(doc: DocumentEntity) {
    val format = DocumentFormat.fromKey(doc.format)
    Box(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            format.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@Composable
private fun ProgressLine(doc: DocumentEntity, percent: Int, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        LinearProgressIndicator(
            progress = { doc.progress },
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            stringResource(R.string.progress_percent, percent),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FavoriteButton(doc: DocumentEntity, actions: DocActions) {
    IconButton(onClick = { actions.onFavorite(doc) }) {
        Icon(
            imageVector = if (doc.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
            contentDescription = stringResource(R.string.cd_favorite),
            tint = if (doc.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DocMenu(
    doc: DocumentEntity,
    actions: DocActions,
    onInfo: () -> Unit,
    onRemove: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.cd_more))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(
                            if (doc.isFavorite) R.string.menu_favorite_remove else R.string.menu_favorite_add,
                        ),
                    )
                },
                leadingIcon = { Icon(Icons.Outlined.StarBorder, null) },
                onClick = { open = false; actions.onFavorite(doc) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(if (doc.isPinned) R.string.menu_unpin else R.string.menu_pin)) },
                leadingIcon = { Icon(Icons.Outlined.PushPin, null) },
                onClick = { open = false; actions.onPin(doc) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_share)) },
                leadingIcon = { Icon(Icons.Outlined.Share, null) },
                onClick = { open = false; actions.onShare(doc) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_info)) },
                leadingIcon = { Icon(Icons.Outlined.Info, null) },
                onClick = { open = false; onInfo() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.menu_remove)) },
                leadingIcon = { Icon(Icons.Outlined.Delete, null) },
                onClick = { open = false; onRemove() },
            )
        }
    }
}

@Composable
private fun InfoDialog(doc: DocumentEntity, sizeText: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    fun date(ms: Long): String =
        DateFormat.getMediumDateFormat(context).format(Date(ms)) + " " +
            DateFormat.getTimeFormat(context).format(Date(ms))
    val never = stringResource(R.string.info_never)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.info_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoRow(stringResource(R.string.info_name), doc.name)
                InfoRow(stringResource(R.string.info_format), DocumentFormat.fromKey(doc.format).label)
                InfoRow(stringResource(R.string.info_size), sizeText)
                InfoRow(stringResource(R.string.info_imported), date(doc.importedAt))
                InfoRow(
                    stringResource(R.string.info_opened),
                    if (doc.lastOpenedAt > 0) date(doc.lastOpenedAt) else never,
                )
                InfoRow(
                    stringResource(R.string.info_progress),
                    stringResource(R.string.progress_percent, (doc.progress * 100).toInt()),
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
