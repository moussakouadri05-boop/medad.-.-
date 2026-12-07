package com.medad.reader.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DocumentEntity::class,
        BookmarkEntity::class,
        NoteEntity::class,
        HighlightEntity::class,
        PageTextEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class MedadDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
    abstract fun annotationDao(): AnnotationDao
    abstract fun pageTextDao(): PageTextDao

    companion object {
        /** v1 -> v2: per-document auto-scroll time, bookmarks, notes, highlights, extracted page text. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `documents` ADD COLUMN `autoScrollSeconds` INTEGER NOT NULL DEFAULT 60")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `bookmarks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`docId` INTEGER NOT NULL, `position` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_bookmarks_docId_position` ON `bookmarks` (`docId`, `position`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`docId` INTEGER NOT NULL, `position` INTEGER NOT NULL, `text` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_docId` ON `notes` (`docId`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `highlights` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`docId` INTEGER NOT NULL, `position` INTEGER NOT NULL, `colorIndex` INTEGER NOT NULL, " +
                        "`snippet` TEXT NOT NULL, `createdAt` INTEGER NOT NULL)",
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_highlights_docId_position` ON `highlights` (`docId`, `position`)")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `page_text` (`docId` INTEGER NOT NULL, `pageIndex` INTEGER NOT NULL, " +
                        "`text` TEXT NOT NULL, `source` TEXT NOT NULL, PRIMARY KEY(`docId`, `pageIndex`))",
                )
            }
        }
    }
}
