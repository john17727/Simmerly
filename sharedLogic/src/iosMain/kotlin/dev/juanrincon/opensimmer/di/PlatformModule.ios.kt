package dev.juanrincon.opensimmer.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.room3.RoomDatabase
import app.tracktion.core.data.datastore.createNativeDataStore
import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.core.data.local.getDatabaseBuilder
import dev.juanrincon.opensimmer.core.data.remote.HttpLogging
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.CookTimerAlerts
import dev.juanrincon.opensimmer.recipes.presentation.cookmode.IosCookTimerAlerts
import dev.juanrincon.opensimmer.reminders.IosNotificationAccess
import dev.juanrincon.opensimmer.reminders.IosReminderAlarms
import dev.juanrincon.opensimmer.reminders.domain.NotificationAccess
import dev.juanrincon.opensimmer.reminders.domain.ReminderAlarms
import dev.juanrincon.opensimmer.offline.data.OfflinePhotoStore
import dev.juanrincon.opensimmer.recipes.edit.data.DraftPhotoStore
import dev.juanrincon.opensimmer.offline.data.iosOfflinePhotoDirectory
import dev.juanrincon.opensimmer.offline.data.IosOfflineSyncScheduler
import dev.juanrincon.opensimmer.offline.domain.OfflineSyncScheduler
import dev.juanrincon.opensimmer.share.AppGroup
import org.koin.core.module.Module
import org.koin.dsl.module
import kotlin.experimental.ExperimentalNativeApi

@OptIn(ExperimentalNativeApi::class) // Platform.isDebugBinary
actual val platformModule: Module = module {
    single<DataStore<Preferences>> { createNativeDataStore() }
    single<RoomDatabase.Builder<OpenSimmerDatabase>> { getDatabaseBuilder() }
    single { HttpLogging(enabled = Platform.isDebugBinary) }
    single<ReminderAlarms> { IosReminderAlarms() }
    single<NotificationAccess> { IosNotificationAccess() }
    single<CookTimerAlerts> { IosCookTimerAlerts() }
    single { OfflinePhotoStore(iosOfflinePhotoDirectory()) }
    single { DraftPhotoStore(iosOfflinePhotoDirectory().removeSuffix("/offline/photos") + "/drafts/photos") }
    single { IosOfflineSyncScheduler(get()) }
    // Missing only when the app was signed without its app group.
    AppGroup.imports?.let { imports -> single { imports } }
    single<OfflineSyncScheduler> { get<IosOfflineSyncScheduler>() }
}
