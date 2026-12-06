package com.medad.reader.data

import androidx.room.Database
import androidx.room.RoomDatabase

/** Schema version 1. Later phases add entities together with explicit migrations. */
@Database(entities = [DocumentEntity::class], version = 1, exportSchema = false)
abstract class MedadDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
}
