package dev.juanrincon.simmerly.reminders.di

import dev.juanrincon.simmerly.reminders.domain.Reminders
import org.koin.dsl.module

/** [dev.juanrincon.simmerly.reminders.domain.ReminderAlarms] and
 * [dev.juanrincon.simmerly.reminders.domain.NotificationAccess] come from the platform. */
val remindersModule = module {
    single { Reminders(get(), get(), get(), get()) }
}
