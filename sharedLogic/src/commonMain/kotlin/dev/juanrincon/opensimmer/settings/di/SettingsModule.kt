package dev.juanrincon.opensimmer.settings.di

import dev.juanrincon.opensimmer.core.domain.ResettableCache
import dev.juanrincon.opensimmer.settings.data.CachedStartChecks
import dev.juanrincon.opensimmer.settings.data.DataStoreLaunchMemory
import dev.juanrincon.opensimmer.settings.data.DataStoreSettingsRepository
import dev.juanrincon.opensimmer.settings.domain.LaunchMemory
import dev.juanrincon.opensimmer.settings.domain.ResolveStartDestination
import dev.juanrincon.opensimmer.settings.domain.SettingsRepository
import dev.juanrincon.opensimmer.settings.domain.StartChecks
import dev.juanrincon.opensimmer.settings.presentation.AmountsViewModel
import dev.juanrincon.opensimmer.settings.presentation.AppStartViewModel
import dev.juanrincon.opensimmer.settings.presentation.OfflineRecipesViewModel
import dev.juanrincon.opensimmer.settings.presentation.RemindersViewModel
import dev.juanrincon.opensimmer.settings.presentation.StartScreenViewModel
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
