package com.medad.reader.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface PageTextDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rows: List<PageTextEntity>)

    @Query("SELECT pageIndex FROM page_text WHERE docId = :docId")
    suspend fun indexedPages(docId: Long): List<Int>

    @Query("SELECT * FROM page_text WHERE docId = :docId ORDER BY pageIndex")
    suspend fun pagesOf(docId: Long): List<PageTextEntity>

    @Query("DELETE FROM page_text WHERE docId = :docId")
    suspend fun deleteOf(docId: Long)
}
