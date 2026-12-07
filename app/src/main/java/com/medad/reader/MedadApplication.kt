package com.medad.reader

import android.app.Application
import androidx.room.Room
import com.medad.reader.backup.BackupManager
import com.medad.reader.data.AnnotationRepository
import com.medad.reader.data.DocumentRepository
import com.medad.reader.data.MedadDatabase
import com.medad.reader.data.SettingsRepository
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class MedadApplication : Application() {
    /** Scope for writes that must finish even when a screen is closed (e.g. saving progress). */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: MedadDatabase by lazy {
        Room.databaseBuilder(this, MedadDatabase::class.java, "medad.db")
            .addMigrations(MedadDatabase.MIGRATION_1_2)
            .build()
    }
    val documentRepository: DocumentRepository by lazy { DocumentRepository(this, database.documentDao(), database.annotationDao(), database.pageTextDao()) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
    val annotationRepository: AnnotationRepository by lazy { AnnotationRepository(database.annotationDao()) }
    val backupManager: BackupManager by lazy { BackupManager(this, database, settingsRepository) }

    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(applicationContext)
    }
}
