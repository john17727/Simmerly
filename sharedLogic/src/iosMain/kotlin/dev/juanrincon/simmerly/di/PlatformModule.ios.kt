package dev.juanrincon.simmerly.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.room3.RoomDatabase
import app.tracktion.core.data.datastore.createNativeDataStore
import dev.juanrincon.simmerly.core.data.local.SimmerlyDatabase
import dev.juanrincon.simmerly.core.data.local.getDatabaseBuilder
import dev.juanrincon.simmerly.reminders.IosNotificationAccess
import dev.juanrincon.simmerly.reminders.IosReminderAlarms
import dev.juanrincon.simmerly.reminders.domain.NotificationAccess
import dev.juanrincon.simmerly.reminders.domain.ReminderAlarms
import dev.juanrincon.simmerly.offline.data.OfflinePhotoStore
import dev.juanrincon.simmerly.recipes.edit.data.DraftPhotoStore
import dev.juanrincon.simmerly.offline.data.iosOfflinePhotoDirectory
import dev.juanrincon.simmerly.offline.data.IosOfflineSyncScheduler
import dev.juanrincon.simmerly.offline.domain.OfflineSyncScheduler
import dev.juanrincon.simmerly.share.AppGroup
import org.koin.core.module.Module
import org.koin.dsl.module

actual val platformModule: Module = module {
    single<DataStore<Preferences>> { createNativeDataStore() }
    single<RoomDatabase.Builder<SimmerlyDatabase>> { getDatabaseBuilder() }
    single<ReminderAlarms> { IosReminderAlarms() }
    single<NotificationAccess> { IosNotificationAccess() }
    single { OfflinePhotoStore(iosOfflinePhotoDirectory()) }
    single { DraftPhotoStore(iosOfflinePhotoDirectory().removeSuffix("/offline/photos") + "/drafts/photos") }
    single { IosOfflineSyncScheduler(get()) }
    // Missing only when the app was signed without its app group.
    AppGroup.imports?.let { imports -> single { imports } }
    single<OfflineSyncScheduler> { get<IosOfflineSyncScheduler>() }
}
