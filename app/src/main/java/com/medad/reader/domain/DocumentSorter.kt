package com.medad.reader.domain

import com.medad.reader.data.DocumentEntity
import com.medad.reader.data.SortOrder

/** Pinned documents first, then the chosen order. */
fun sortDocuments(documents: List<DocumentEntity>, order: SortOrder): List<DocumentEntity> {
    val byOrder: Comparator<DocumentEntity> = when (order) {
        SortOrder.NAME -> compareBy<DocumentEntity> { it.name.lowercase() }
        SortOrder.IMPORTED -> compareByDescending<DocumentEntity> { it.importedAt }
        SortOrder.OPENED -> compareByDescending<DocumentEntity> { it.lastOpenedAt }
        SortOrder.SIZE -> compareByDescending<DocumentEntity> { it.sizeBytes }
    }
    return documents.sortedWith(compareByDescending<DocumentEntity> { it.isPinned }.then(byOrder))
}
