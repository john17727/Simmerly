package dev.juanrincon.simmerly.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.room3.RoomDatabase
import dev.juanrincon.simmerly.core.data.local.SimmerlyDatabase
import dev.juanrincon.simmerly.core.datastore.createDesktopDataStore
import dev.juanrincon.simmerly.core.local.getDatabaseBuilder
import dev.juanrincon.simmerly.reminders.domain.FixedNotificationAccess
import dev.juanrincon.simmerly.reminders.domain.NoOpReminderAlarms
import dev.juanrincon.simmerly.reminders.domain.NotificationAccess
import dev.juanrincon.simmerly.reminders.domain.ReminderAlarms
import dev.juanrincon.simmerly.offline.data.DesktopOfflineSyncScheduler
import dev.juanrincon.simmerly.offline.data.OfflinePhotoStore
import dev.juanrincon.simmerly.recipes.edit.data.DraftPhotoStore
import dev.juanrincon.simmerly.offline.domain.OfflineSyncScheduler
import org.koin.core.module.Module
import java.io.File
import org.koin.dsl.module

actual val platformModule: Module = module {
    single<DataStore<Preferences>> { createDesktopDataStore() }
    single<RoomDatabase.Builder<SimmerlyDatabase>> { getDatabaseBuilder() }
    // Reminders are Android-only for now.
    single<ReminderAlarms> { NoOpReminderAlarms }
    single<NotificationAccess> { FixedNotificationAccess() }
    single {
        OfflinePhotoStore(File(System.getProperty("user.home"), ".simmerly/offline/photos").absolutePath)
    }
    single { DraftPhotoStore(File(System.getProperty("user.home"), ".simmerly/drafts/photos").absolutePath) }
    single<OfflineSyncScheduler> { DesktopOfflineSyncScheduler(get()) }
}
