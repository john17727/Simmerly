package dev.juanrincon.opensimmer.di

import dev.juanrincon.opensimmer.auth.di.authModule
import dev.juanrincon.opensimmer.cookbooks.data.di.cookbookDataModule
import dev.juanrincon.opensimmer.cookbooks.presentation.di.cookbookPresentationModule
import dev.juanrincon.opensimmer.core.di.localModule
import dev.juanrincon.opensimmer.core.di.remoteModule
import dev.juanrincon.opensimmer.initialload.data.di.initialLoadDataModule
import dev.juanrincon.opensimmer.initialload.presentation.di.initialLoadPresentationModule
import dev.juanrincon.opensimmer.offline.di.offlineModule
import dev.juanrincon.opensimmer.profile.di.profileModule
import dev.juanrincon.opensimmer.server.di.serverModule
import dev.juanrincon.opensimmer.recipes.data.di.recipeDataModule
import dev.juanrincon.opensimmer.recipes.edit.data.di.recipeEditDataModule
import dev.juanrincon.opensimmer.recipes.imports.data.di.recipeImportDataModule
import dev.juanrincon.opensimmer.recipes.presentation.di.recipePresentationModule
import dev.juanrincon.opensimmer.reminders.di.remindersModule
import dev.juanrincon.opensimmer.settings.di.settingsModule
import dev.juanrincon.opensimmer.shoppinglists.data.di.shoppingListDataModule
import dev.juanrincon.opensimmer.shoppinglists.presentation.di.shoppingListPresentationModule
import dev.juanrincon.opensimmer.mealplan.data.di.mealPlanDataModule
import dev.juanrincon.opensimmer.mealplan.presentation.di.mealPlanPresentationModule
import dev.juanrincon.opensimmer.timeline.data.di.timelineDataModule
import dev.juanrincon.opensimmer.timeline.presentation.di.timelinePresentationModule
import dev.juanrincon.opensimmer.search.presentation.di.searchModule
import dev.juanrincon.opensimmer.welcome.di.welcomeModule
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.dsl.KoinAppDeclaration

lateinit var openSimmerKoin: KoinApplication

/**
 * Every module the app runs with, so [initKoin] and the tests build the same graph. [platform]
 * can be swapped for a module backed by memory instead of the device's files.
 */
fun appModules(platform: Module = platformModule): List<Module> = listOf(
    appModule,
    platform,
    remoteModule,
    localModule,
    authModule,
    welcomeModule,
    recipeDataModule,
    recipeEditDataModule,
    recipeImportDataModule,
    cookbookDataModule,
    cookbookPresentationModule,
    recipePresentationModule,
    searchModule,
    initialLoadDataModule,
    initialLoadPresentationModule,
    profileModule,
    serverModule,
    settingsModule,
    remindersModule,
    offlineModule,
    shoppingListDataModule,
    shoppingListPresentationModule,
    timelineDataModule,
    mealPlanDataModule,
    mealPlanPresentationModule,
    timelinePresentationModule,
)

fun initKoin(appDeclaration: KoinAppDeclaration = {}) {
    openSimmerKoin = startKoin {
        appDeclaration()
        modules(appModules())
    }
}

fun initKoin() = initKoin {}