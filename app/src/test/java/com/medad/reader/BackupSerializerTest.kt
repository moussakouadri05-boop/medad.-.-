package com.medad.reader

import com.medad.reader.backup.BackupBookmark
import com.medad.reader.backup.BackupData
import com.medad.reader.backup.BackupDocument
import com.medad.reader.backup.BackupException
import com.medad.reader.backup.BackupHighlight
import com.medad.reader.backup.BackupNote
import com.medad.reader.backup.BackupSerializer
import com.medad.reader.data.AppSettings
import com.medad.reader.data.SortOrder
import com.medad.reader.data.ThemeMode
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class BackupSerializerTest {
    private val sample = BackupData(
        version = 1,
        createdAt = 1234L,
        settings = AppSettings(ThemeMode.DARK, keepScreenOn = false, invertByDefault = true, gridView = false, sort = SortOrder.NAME, textSize = 26),
        documents = listOf(
            BackupDocument(
                uri = "content://docs/1", name = "كتاب.pdf", format = "pdf", sizeBytes = 99, importedAt = 1, lastOpenedAt = 2,
                isFavorite = true, isPinned = false, lastPosition = 7, totalPositions = 20, invertMode = 1, autoScrollSeconds = 45,
                bookmarks = listOf(BackupBookmark(3, 10)),
                notes = listOf(BackupNote(4, "ملاحظة \"مهمة\"\nسطر ثانٍ", 11, 12)),
                highlights = listOf(BackupHighlight(5, 2, "مقتطف", 13)),
            ),
        ),
    )

    @Test fun roundTripPreservesEverything() {
        assertEquals(sample, BackupSerializer.fromJson(BackupSerializer.toJson(sample)))
    }

    @Test fun countsAreDerivedFromDocuments() {
        assertEquals(1, sample.bookmarkCount)
        assertEquals(1, sample.noteCount)
        assertEquals(1, sample.highlightCount)
    }

    private fun reasonOf(text: String): BackupException.Reason {
        try {
            BackupSerializer.fromJson(text)
        } catch (e: BackupException) {
            return e.reason
        }
        fail("expected BackupException")
        throw IllegalStateException()
    }

    @Test fun rejectsNonJson() = assertEquals(BackupException.Reason.NOT_JSON, reasonOf("not json"))

    @Test fun rejectsOtherJson() = assertEquals(BackupException.Reason.WRONG_FORMAT, reasonOf("{\"a\":1}"))

    @Test fun rejectsNewerVersion() {
        val json = JSONObject(BackupSerializer.toJson(sample)).put("version", 99).toString()
        assertEquals(BackupException.Reason.UNSUPPORTED_VERSION, reasonOf(json))
    }

    @Test fun rejectsIncompleteDocuments() {
        val root = JSONObject(BackupSerializer.toJson(sample))
        root.getJSONArray("documents").getJSONObject(0).remove("uri")
        assertEquals(BackupException.Reason.CORRUPT, reasonOf(root.toString()))
    }

    @Test fun missingSettingsIsCorrupt() {
        val root = JSONObject(BackupSerializer.toJson(sample))
        root.remove("settings")
        assertEquals(BackupException.Reason.CORRUPT, reasonOf(root.toString()))
    }
}
