package dev.juanrincon.opensimmer.di

import android.content.pm.ApplicationInfo
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.room3.RoomDatabase
import dev.juanrincon.opensimmer.core.data.datastore.createAndroidDataStore
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.core.data.local.getDatabaseBuilder
import dev.juanrincon.opensimmer.core.data.remote.HttpLogging
import dev.juanrincon.opensimmer.offline.data.OfflinePhotoStore
import dev.juanrincon.opensimmer.recipes.edit.data.DraftPhotoStore
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import java.io.File
import org.koin.dsl.module

actual val platformModule: Module = module {
    single<DataStore<Preferences>> { createAndroidDataStore(get()) }
    single<RoomDatabase.Builder<OpenSimmerDatabase>> { getDatabaseBuilder(get()) }
    single { HttpLogging(enabled = androidContext().applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) }
    // The offline sync scheduler is bound in androidApp, next to its WorkManager worker, and so are
    // the cook timer alerts, next to their alarm receiver.
    single { OfflinePhotoStore(File(androidContext().filesDir, "offline/photos").absolutePath) }
    single { DraftPhotoStore(File(androidContext().filesDir, "drafts/photos").absolutePath) }
}