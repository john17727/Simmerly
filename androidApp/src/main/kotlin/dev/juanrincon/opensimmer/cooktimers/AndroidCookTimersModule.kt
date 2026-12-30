package dev.juanrincon.opensimmer.cooktimers

import dev.juanrincon.opensimmer.recipes.presentation.cookmode.CookTimerAlerts
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.bind
import org.koin.dsl.module

val androidCookTimersModule = module {
    single { CookTimerNotifier(androidContext()) }
    single { AndroidCookTimerAlerts(androidContext(), get()) } bind CookTimerAlerts::class
}
