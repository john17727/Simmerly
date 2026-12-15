package dev.juanrincon.simmerly.settings.di

import dev.juanrincon.simmerly.core.domain.ResettableCache
import dev.juanrincon.simmerly.settings.data.CachedStartChecks
import dev.juanrincon.simmerly.settings.data.DataStoreLaunchMemory
import dev.juanrincon.simmerly.settings.data.DataStoreSettingsRepository
import dev.juanrincon.simmerly.settings.domain.LaunchMemory
import dev.juanrincon.simmerly.settings.domain.ResolveStartDestination
import dev.juanrincon.simmerly.settings.domain.SettingsRepository
import dev.juanrincon.simmerly.settings.domain.StartChecks
import dev.juanrincon.simmerly.settings.presentation.AmountsViewModel
import dev.juanrincon.simmerly.settings.presentation.AppStartViewModel
import dev.juanrincon.simmerly.settings.presentation.OfflineRecipesViewModel
import dev.juanrincon.simmerly.settings.presentation.RemindersViewModel
import dev.juanrincon.simmerly.settings.presentation.StartScreenViewModel
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.binds
import org.koin.dsl.module

val settingsModule = module {
    single { DataStoreSettingsRepository(get()) } binds arrayOf(SettingsRepository::class, ResettableCache::class)
    single { DataStoreLaunchMemory(get()) } binds arrayOf(LaunchMemory::class, ResettableCache::class)
    single<StartChecks> { CachedStartChecks(get(), get(), get()) }
    factory { ResolveStartDestination(get(), get(), get()) }
    viewModelOf(::AppStartViewModel)
    viewModelOf(::StartScreenViewModel)
    viewModelOf(::AmountsViewModel)
    viewModelOf(::OfflineRecipesViewModel)
    viewModel { RemindersViewModel(get(), get(), get()) }
}
