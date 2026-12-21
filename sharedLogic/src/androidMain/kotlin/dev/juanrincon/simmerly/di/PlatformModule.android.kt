package dev.juanrincon.simmerly.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.room3.RoomDatabase
import dev.juanrincon.simmerly.core.data.datastore.createAndroidDataStore
import dev.juanrincon.simmerly.core.data.local.SimmerlyDatabase
import dev.juanrincon.simmerly.core.data.local.getDatabaseBuilder
import dev.juanrincon.simmerly.offline.data.OfflinePhotoStore
import dev.juanrincon.simmerly.recipes.edit.data.DraftPhotoStore
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import java.io.File
import org.koin.dsl.module

actual val platformModule: Module = module {
    single<DataStore<Preferences>> { createAndroidDataStore(get()) }
    single<RoomDatabase.Builder<SimmerlyDatabase>> { getDatabaseBuilder(get()) }
    // The offline sync scheduler is bound in androidApp, next to its WorkManager worker.
    single { OfflinePhotoStore(File(androidContext().filesDir, "offline/photos").absolutePath) }
    single { DraftPhotoStore(File(androidContext().filesDir, "drafts/photos").absolutePath) }
}