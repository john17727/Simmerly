package dev.juanrincon.simmerly.settings.di

import dev.juanrincon.simmerly.settings.data.DataStoreSettingsRepository
import dev.juanrincon.simmerly.settings.domain.SettingsRepository
import org.koin.dsl.module

val settingsModule = module {
    single<SettingsRepository> { DataStoreSettingsRepository(get()) }
}
