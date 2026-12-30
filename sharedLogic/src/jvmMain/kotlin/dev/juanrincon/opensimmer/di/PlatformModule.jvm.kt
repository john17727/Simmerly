package dev.juanrincon.opensimmer.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.room3.RoomDatabase
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.core.data.remote.HttpLogging
import dev.juanrincon.opensimmer.core.datastore.createDesktopDataStore
import dev.juanrincon.opensimmer.core.local.desktopDataDirectory
import dev.juanrincon.opensimmer.core.local.getDatabaseBuilder
import dev.juanrincon.opensimmer.reminders.domain.FixedNotificationAccess
import dev.juanrincon.opensimmer.reminders.domain.NoOpReminderAlarms
import dev.juanrincon.opensimmer.reminders.domain.NotificationAccess
import dev.juanrincon.opensimmer.reminders.domain.ReminderAlarms
import dev.juanrincon.opensimmer.offline.data.DesktopOfflineSyncScheduler
import dev.juanrincon.opensimmer.offline.data.OfflinePhotoStore
import dev.juanrincon.opensimmer.recipes.edit.data.DraftPhotoStore
import dev.juanrincon.opensimmer.offline.domain.OfflineSyncScheduler
import org.koin.core.module.Module
import org.koin.dsl.module

actual val platformModule: Module = module {
    single<DataStore<Preferences>> { createDesktopDataStore() }
    single<RoomDatabase.Builder<OpenSimmerDatabase>> { getDatabaseBuilder() }
    // The installed app's launcher sets this property; running from Gradle doesn't.
    single { HttpLogging(enabled = System.getProperty("jpackage.app-path") == null) }
    // Reminders are Android-only for now.
    single<ReminderAlarms> { NoOpReminderAlarms }
    single<NotificationAccess> { FixedNotificationAccess() }
    // CookTimerAlerts is bound in desktopApp, which owns the window, the sound and the notifications.
    single { OfflinePhotoStore(desktopDataDirectory().resolve("offline/photos").absolutePath) }
    single { DraftPhotoStore(desktopDataDirectory().resolve("drafts/photos").absolutePath) }
    single<OfflineSyncScheduler> { DesktopOfflineSyncScheduler(get()) }
}
