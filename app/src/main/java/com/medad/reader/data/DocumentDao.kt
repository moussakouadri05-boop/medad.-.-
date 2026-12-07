package com.medad.reader.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Update
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents")
    fun observeAll(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents")
    suspend fun getAll(): List<DocumentEntity>

    @Query("SELECT * FROM documents WHERE name = :name AND sizeBytes = :size LIMIT 1")
    suspend fun getByNameAndSize(name: String, size: Long): DocumentEntity?

    @Update
    suspend fun update(entity: DocumentEntity)

    @Query("UPDATE documents SET uri = :uri WHERE id = :id")
    suspend fun updateUri(id: Long, uri: String)

    @Query("UPDATE documents SET autoScrollSeconds = :seconds WHERE id = :id")
    suspend fun setAutoScrollSeconds(id: Long, seconds: Int)

    @Query("SELECT * FROM documents WHERE id = :id")
    suspend fun getById(id: Long): DocumentEntity?

    @Query("SELECT * FROM documents WHERE uri = :uri")
    suspend fun getByUri(uri: String): DocumentEntity?

    /** Returns the new row id, or -1 if the URI already exists. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: DocumentEntity): Long

    @Query("UPDATE documents SET isFavorite = :value WHERE id = :id")
    suspend fun setFavorite(id: Long, value: Boolean)

    @Query("UPDATE documents SET isPinned = :value WHERE id = :id")
    suspend fun setPinned(id: Long, value: Boolean)

    @Query("UPDATE documents SET invertMode = :mode WHERE id = :id")
    suspend fun setInvertMode(id: Long, mode: Int)

    @Query("UPDATE documents SET lastPosition = :position, totalPositions = :total WHERE id = :id")
    suspend fun updateProgress(id: Long, position: Int, total: Int)

    @Query("UPDATE documents SET lastOpenedAt = :time WHERE id = :id")
    suspend fun touch(id: Long, time: Long)

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun delete(id: Long)
}
