package com.medad.reader

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.medad.reader.data.DocumentDao
import com.medad.reader.data.DocumentEntity
import com.medad.reader.data.MedadDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DocumentDaoTest {
    private lateinit var db: MedadDatabase
    private lateinit var dao: DocumentDao

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MedadDatabase::class.java).build()
        dao = db.documentDao()
    }

    @After fun tearDown() = db.close()

    private fun entity(uri: String) =
        DocumentEntity(uri = uri, name = "a.pdf", format = "pdf", sizeBytes = 1, importedAt = 1)

    @Test fun insertIgnoresDuplicateUri() = runBlocking {
        assertTrue(dao.insert(entity("content://a")) > 0)
        assertEquals(-1L, dao.insert(entity("content://a")))
    }

    @Test fun persistsReadingPosition() = runBlocking {
        val id = dao.insert(entity("content://a"))
        dao.updateProgress(id, 7, 20)
        val doc = dao.getById(id)!!
        assertEquals(7, doc.lastPosition)
        assertEquals(20, doc.totalPositions)
    }

    @Test fun favoriteAndPinFlags() = runBlocking {
        val id = dao.insert(entity("content://a"))
        dao.setFavorite(id, true)
        dao.setPinned(id, true)
        dao.setInvertMode(id, 1)
        val doc = dao.getById(id)!!
        assertTrue(doc.isFavorite && doc.isPinned)
        assertEquals(1, doc.invertMode)
    }

    @Test fun deleteRemovesRow() = runBlocking {
        val id = dao.insert(entity("content://a"))
        dao.delete(id)
        assertNull(dao.getById(id))
    }
}
