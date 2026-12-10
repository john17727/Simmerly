package dev.juanrincon.simmerly.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.room3.RoomDatabase
import app.tracktion.core.data.datastore.createNativeDataStore
import dev.juanrincon.simmerly.core.data.local.SimmerlyDatabase
import dev.juanrincon.simmerly.core.data.local.getDatabaseBuilder
import dev.juanrincon.simmerly.reminders.domain.FixedNotificationAccess
import dev.juanrincon.simmerly.reminders.domain.NoOpReminderAlarms
import dev.juanrincon.simmerly.reminders.domain.NotificationAccess
import dev.juanrincon.simmerly.reminders.domain.ReminderAlarms
import dev.juanrincon.simmerly.offline.data.OfflinePhotoStore
import dev.juanrincon.simmerly.offline.data.iosOfflinePhotoDirectory
import dev.juanrincon.simmerly.offline.domain.NoOpOfflineSyncScheduler
import dev.juanrincon.simmerly.offline.domain.OfflineSyncScheduler
import org.koin.core.module.Module
import org.koin.dsl.module

actual val platformModule: Module = module {
    single<DataStore<Preferences>> { createNativeDataStore() }
    single<RoomDatabase.Builder<SimmerlyDatabase>> { getDatabaseBuilder() }
    // Reminders are Android-only for now.
    single<ReminderAlarms> { NoOpReminderAlarms }
    single<NotificationAccess> { FixedNotificationAccess() }
    // The Offline recipes screen isn't on iOS yet; nothing syncs in the background there.
    single { OfflinePhotoStore(iosOfflinePhotoDirectory()) }
    single<OfflineSyncScheduler> { NoOpOfflineSyncScheduler }
}
