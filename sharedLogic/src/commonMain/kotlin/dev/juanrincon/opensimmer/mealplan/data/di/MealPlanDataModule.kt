package dev.juanrincon.opensimmer.mealplan.data.di

import dev.juanrincon.opensimmer.core.data.local.OpenSimmerDatabase
import dev.juanrincon.opensimmer.core.di.AuthClient
import dev.juanrincon.opensimmer.core.domain.ResettableCache
import dev.juanrincon.opensimmer.mealplan.data.DefaultMealPlanRepository
import dev.juanrincon.opensimmer.mealplan.data.HouseholdPreferencesStore
import dev.juanrincon.opensimmer.mealplan.data.local.MealPlanEntryDao
import dev.juanrincon.opensimmer.mealplan.data.remote.MealPlanNetworkClient
import dev.juanrincon.opensimmer.mealplan.domain.MealPlanRepository
import org.koin.dsl.binds
import org.koin.dsl.module

internal val mealPlanDataModule = module {
    single { MealPlanNetworkClient(get(qualifier = AuthClient)) }
    single<MealPlanEntryDao> { get<OpenSimmerDatabase>().mealPlanEntryDao() }
    single { HouseholdPreferencesStore(get()) }
    single { DefaultMealPlanRepository(get(), get(), get(), get(), get(), get<OpenSimmerDatabase>().recipeDao()) } binds arrayOf(
        MealPlanRepository::class,
        ResettableCache::class,
    )
}
