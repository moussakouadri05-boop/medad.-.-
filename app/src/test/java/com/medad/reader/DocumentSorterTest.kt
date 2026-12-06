package com.medad.reader

import com.medad.reader.data.DocumentEntity
import com.medad.reader.data.SortOrder
import com.medad.reader.domain.sortDocuments
import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentSorterTest {
    private fun doc(id: Long, name: String, size: Long = 0, imported: Long = 0, opened: Long = 0, pinned: Boolean = false) =
        DocumentEntity(id = id, uri = "content://x/$id", name = name, format = "pdf", sizeBytes = size,
            importedAt = imported, lastOpenedAt = opened, isPinned = pinned)

    private val docs = listOf(
        doc(1, "b.pdf", size = 10, imported = 3, opened = 1),
        doc(2, "A.pdf", size = 30, imported = 1, opened = 3),
        doc(3, "c.pdf", size = 20, imported = 2, opened = 2),
    )

    private fun ids(order: SortOrder, list: List<DocumentEntity> = docs) = sortDocuments(list, order).map { it.id }

    @Test fun sortsByNameIgnoringCase() = assertEquals(listOf(2L, 1L, 3L), ids(SortOrder.NAME))
    @Test fun sortsByImportDateNewestFirst() = assertEquals(listOf(1L, 3L, 2L), ids(SortOrder.IMPORTED))
    @Test fun sortsByLastOpenedNewestFirst() = assertEquals(listOf(2L, 3L, 1L), ids(SortOrder.OPENED))
    @Test fun sortsBySizeLargestFirst() = assertEquals(listOf(2L, 3L, 1L), ids(SortOrder.SIZE))
    @Test fun pinnedDocumentsComeFirst() {
        val pinned = docs.map { if (it.id == 3L) it.copy(isPinned = true) else it }
        assertEquals(3L, ids(SortOrder.NAME, pinned).first())
    }
    @Test fun progressIsClamped() {
        assertEquals(0f, doc(1, "a").progress, 0f)
        assertEquals(1f, doc(1, "a").copy(lastPosition = 9, totalPositions = 10).progress, 0.0001f)
        assertEquals(0.5f, doc(1, "a").copy(lastPosition = 4, totalPositions = 10).progress, 0.0001f)
    }
}
