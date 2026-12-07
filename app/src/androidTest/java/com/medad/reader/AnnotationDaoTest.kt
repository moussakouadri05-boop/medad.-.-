package com.medad.reader

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.medad.reader.data.AnnotationRepository
import com.medad.reader.data.MedadDatabase
import com.medad.reader.data.NoteEntity
import com.medad.reader.data.PageTextEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AnnotationDaoTest {
    private lateinit var db: MedadDatabase
    private lateinit var repo: AnnotationRepository

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), MedadDatabase::class.java).build()
        repo = AnnotationRepository(db.annotationDao())
    }

    @After fun tearDown() = db.close()

    @Test fun bookmarkToggleAddsThenRemoves() = runBlocking {
        repo.toggleBookmark(1, 5)
        assertEquals(listOf(5), repo.bookmarks(1).first().map { it.position })
        repo.toggleBookmark(1, 5)
        assertTrue(repo.bookmarks(1).first().isEmpty())
    }

    @Test fun notesAndHighlightsPersist() = runBlocking {
        repo.addNote(1, 2, "  نص  ")
        assertEquals("نص", repo.notes(1).first().single().text)
        repo.setHighlight(1, 3, 0, "a")
        repo.setHighlight(1, 3, 2, "a")
        assertEquals(2, repo.highlights(1).first().single().colorIndex)
    }

    @Test fun pageTextRoundTrip() = runBlocking {
        val dao = db.pageTextDao()
        dao.insertAll(listOf(PageTextEntity(1, 0, "a"), PageTextEntity(1, 1, "b")))
        assertEquals(listOf(0, 1), dao.indexedPages(1).sorted())
        assertEquals("b", dao.pagesOf(1)[1].text)
    }
}
