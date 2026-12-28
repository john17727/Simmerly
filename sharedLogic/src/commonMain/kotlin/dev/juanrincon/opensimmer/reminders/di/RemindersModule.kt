package dev.juanrincon.opensimmer.reminders.di

import dev.juanrincon.opensimmer.reminders.domain.Reminders
import org.koin.dsl.module

/** [dev.juanrincon.opensimmer.reminders.domain.ReminderAlarms] and
 * [dev.juanrincon.opensimmer.reminders.domain.NotificationAccess] come from the platform. */
val remindersModule = module {
    single { Reminders(get(), get(), get(), get()) }
}
