package com.medad.reader

import android.app.Application
import androidx.room.Room
import com.medad.reader.data.DocumentRepository
import com.medad.reader.data.MedadDatabase
import com.medad.reader.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class MedadApplication : Application() {
    /** Scope for writes that must finish even when a screen is closed (e.g. saving progress). */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: MedadDatabase by lazy {
        Room.databaseBuilder(this, MedadDatabase::class.java, "medad.db").build()
    }
    val documentRepository: DocumentRepository by lazy { DocumentRepository(this, database.documentDao()) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(this) }
}
