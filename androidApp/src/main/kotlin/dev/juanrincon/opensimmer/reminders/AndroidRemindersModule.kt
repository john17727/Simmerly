package dev.juanrincon.opensimmer.reminders

import dev.juanrincon.opensimmer.offline.AndroidOfflineSyncScheduler
import dev.juanrincon.opensimmer.offline.domain.OfflineSyncScheduler
import dev.juanrincon.opensimmer.reminders.domain.NotificationAccess
import dev.juanrincon.opensimmer.reminders.domain.ReminderAlarms
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val androidRemindersModule = module {
    single<ReminderAlarms> { AndroidReminderAlarms(androidContext()) }
    single<NotificationAccess> { AndroidNotificationAccess(androidContext()) }
    single { ReminderNotifier(androidContext()) }
    single<OfflineSyncScheduler> { AndroidOfflineSyncScheduler(androidContext()) }
}
