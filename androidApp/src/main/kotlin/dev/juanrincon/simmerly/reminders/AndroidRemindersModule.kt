package dev.juanrincon.simmerly.reminders

import dev.juanrincon.simmerly.reminders.domain.NotificationAccess
import dev.juanrincon.simmerly.reminders.domain.ReminderAlarms
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val androidRemindersModule = module {
    single<ReminderAlarms> { AndroidReminderAlarms(androidContext()) }
    single<NotificationAccess> { AndroidNotificationAccess(androidContext()) }
    single { ReminderNotifier(androidContext()) }
}
